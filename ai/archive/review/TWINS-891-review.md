# PR Review — head_twin_id FK-ordering fix

**Дата:** 2026-07-22
**Объект ревью:** незакоммиченные правки перед мержем в `main` (FK-ordering для `twin_head_twin_id_fk`)
**Скилл:** expert-panel
**Вердикт панели:** 🟡 **ОДОБРИТЬ С УСЛОВИЯМИ** (3 must-fix блокера до мержа; 4 strongly recommended)

---

## Рекомендация первым абзацем (dense)

Правка решает реальный инцидент (FK violation при батч-сохранении новых twin, ссылающихся друг на друга через `head_twin_id`) и сделана в **едином choke-point** сохранения (`saveTwinEntitiesAndFlush`) — coverage по write-path полный. Но фикс **лечит симптом, а не root cause** (FK `NOT DEFERRABLE` на self-reference), опирается на **недокументированный** порядок INSERT в Hibernate и **содержит собственную дыру**: twin с `headTwinId != null`, но `hierarchyTree == null` получает `depth 0`, сортируется **первым** и всё равно нарушает FK. До мержа обязательно: (1) runtime-assertion перед сортировкой; (2) тест через реальный путь (factory/API) + с `order_inserts=true`; (3) удалить мёртвый `saveEntitiesAndFlush`. Долгосрочно — миграция `ALTER CONSTRAINT twin_head_twin_id_fk DEFERRABLE INITIALLY DEFERRED` как root-cause fix (зафиксировать в ADR).

---

## Состав панели

| Эксперт | Роль | Вердикт |
|---|---|---|
| Марина «Скальпель» | Критик / Devil's Advocate | BLOCK с условиями |
| Игорь «Телескоп» | Системный аналитик | Approve с условиями |
| Дмитрий «Бин» | Java/Spring, JPA/Hibernate | Approve с условиями |
| Тимур «Индекс» | DBA / PostgreSQL | Условное неодобрение (План А — миграция) |
| Алексей «Навигатор» | Модератор (основной контекст) | — |

---

## Контекст правок

Проблема: при батч-сохранении новых `TwinEntity`, ссылающихся друг на друга через `head_twin_id`, FK `twin_head_twin_id_fk` (**NOT DEFERRABLE**) нарушается — child INSERT-ится раньше head-parent из-за недетерминированного порядка `ConcurrentHashMap.entrySet()` в `TwinChangesCollector`.

Решение автора:
- `TwinChangesService.saveTwinEntitiesAndFlush` — собирает twin из collector в `List`, сортирует по depth `hierarchyTree` (head-first), затем `saveAllAndFlush`.
- `TwinService.sortByHierarchyDepth` — `Comparator.comparingInt` по `hierarchyTree.split("\\.").length` asc; null → depth 0.
- `TwinService.createTwinEntity` — `initRootHierarchy` для без-head twin.
- `TwinHeadService.initRootHierarchy` — `hierarchyTree = <own id>`.
- `FactoryProcessorImpl.applyHeadHierarchyGuard` — после multipliers: для новых TwinCreate с `headTwinId != null && headTwin == null` → bulk `loadHead` + `setHead`.
- Два multipliers (`...WithDepth`, `...AndClassChange`) — `setHead` / `initRootHierarchy` при копировании.
- `TwinService.getPermissionSchemaSpaceId` — guard `if (twinClass == null) return null`.
- Тест `TwinChangesHeadFkOrderingIntegrationTest` — цепочка 20 twin через `applyChanges`.

**Верифицированные факты (модератор, из первоисточников):**
- FK `NOT DEFERRABLE`: `V1.3.98.01__TWINS_init.sql:8133` — `FOREIGN KEY (head_twin_id) REFERENCES twin(id) ON UPDATE CASCADE ON DELETE CASCADE`, без `DEFERRABLE`. Ни одного precedent `DEFERRABLE` в 416 миграциях.
- Триггер `hierarchyupdatetreetrigger AFTER INSERT OR UPDATE OF head_twin_id` → `hierarchyprocesstreeupdate()` → на INSERT `hierarchyUpdateTreeHard(NEW.id, hierarchyDetectTree(NEW.id))`. Функция `hierarchyupdatetreehard` (`:572-578`) **сама** выставляет `hierarchy_tree`, `permission_schema_space_id`, `twinflow_schema_space_id`, `twin_class_schema_space_id`, `alias_space_id`. **НЕ трогает `permission_schema_id`.**
- **Маппинг `head`:** `headTwinId` — обычная `@Column` UUID (`TwinEntity:90-91`); `headTwin` — `@Transient` (`:412-415`); `@ManyToOne TwinEntity headTwin` через `head_twin_id` **закомментирован** (`:208-210`). ⇒ Hibernate **не знает** о FK-зависимости → не делает dependency-sorting → **сортировка автора — необходимое условие, не оптимизация.**
- `twinClass` — `@ManyToOne(fetch = FetchType.EAGER)` (`TwinEntity:184-186`) ⇒ после `loadHead` head-а из БД `getTwinClass() != null`.
- `saveAllAndFlushAndLog(Iterable)` → `repository.saveAllAndFlush(entities)` (`EntitySmartService:312`).
- Generic `saveEntitiesAndFlush` (`TwinChangesService:217`) — **мёртвый код** (вызовов нет).
- Конфиг `hibernate.order_inserts`: `false` в `application.properties` и тестах; **`true`** в `dev`/`localhost`/`stage`/`onsdev2`/`onstest`.

---

## Раунд 1 — Независимые позиции (изолированные субагенты)

### Марина «Скальпель» — BLOCK с условиями
- **R1/A3 (предположительно КРИТИЧНЫЙ):** `applyHeadHierarchyGuard` → `loadHead` → `setHead` → `getPermissionSchemaSpaceId` якобы возвращает null → перезаписывает `permissionSchemaSpaceId` в null → «security regression».
- **A1/A2/R2:** `createTwinEntity` и `sortByHierarchyDepth` не защищают случай `headTwinId != null && hierarchyTree == null` (failure mode c) — twin получает depth 0, сортируется первым, FK violation всё равно.
- **R3:** `hibernate.order_inserts=true` ломает гарантию порядка INSERT.
- **A5:** мёртвый `saveEntitiesAndFlush`.
- **A7/A8:** тестовая поверхность узкая, assert только на presence, не на корректность `hierarchy_tree`/permission.
- Позиция: DDL-fix (`DEFERRABLE INITIALLY DEFERRED`) как primary, Java-sort как defense-in-depth; иначе block.

### Игорь «Телескоп» — Approve с условиями
- **Coverage по write-path ПОЛНЫЙ** — все сохранения идут через единый choke-point (сильная сторона).
- **Coverage по init-paths фрагментирован** — anti-pattern «Diffused Invariant»: правило «каждый новый twin обязан иметь populated hierarchyTree» размазано по 4+ местам без enforcement. NPE-risk в `MultiplierIsolatedCopy:61`.
- **failure mode (c)** — главный непокрытый случай; нужен runtime assertion.
- **`order_inserts` расхождение** main=false / профили=true — поведение test ≠ prod.
- ATAM-таблица: app-sort vs DEFERRABLE vs `@ManyToOne+cascade` → рекомендует гибрид (app-sort + миграция safety-net).
- Условия: assertion, выровнять `order_inserts`, удалить мёртвый код, ADR, централизовать инвариант.

### Дмитрий «Бин» — Approve с условиями
- **Краеугольный камень:** `headTwin` — `@Transient`, `@ManyToOne` закомментирован ⇒ Hibernate не знает о зависимости ⇒ сортировка обязательна.
- Порядок INSERT: при `order_inserts=false` = registration order = порядок списка (фикс детерминирован); при `order_inserts=true` — группировка по entity-type, внутри одного типа порядок формально не задокументирован (Hibernate: «does not record the user operation order»).
- N+1-аудит: `loadHead` — bulk (хорошо); `sortByHierarchyDepth` — `split("\\.")` компилирует regex на каждый compare (предвычислить в `Map`).
- Условия: тест с `order_inserts=true`, precompute depth, параметризация тестов (chain/star/diamond).

### Тимур «Индекс» — Условное неодобрение
- NOT DEFERRABLE FK проверяется **end-of-statement** (AFTER ROW `RI_FKey_check_ins`) ⇒ parent-first сортировка действительно работает (parent уже в таблице к моменту child INSERT).
- **Root-cause fix:** `ALTER CONSTRAINT twin_head_twin_id_fk DEFERRABLE INITIALLY DEFERRED` — одна строка, решает полностью (включая будущие cyclic-кейсы). Цена: ACCESS EXCLUSIVE LOCK на `twin` (метадата-only в PG≥9.4, но нужен `lock_timeout`/maintenance window) — вероятно причина, почему автор не пошёл этим путём.
- Риски: O(N²) `hierarchyDetectTree` на deep chain, mixed-batch, concurrency-gap (две перекрёстные транзакции), хрупкость к `order_inserts`.
- План А: миграция + app-sort как defense-in-depth. План Б (если миграция нельзя): доп. тесты mixed/concurrent + ADR + единый builder.

---

## Раунды 2–3 — Столкновение и углубление

### Точка напряжения ① — Block vs Approve-with-conditions
Марина блокирует из-за R1 (security regression). **Верификация модератора снимает этот аргумент:**
- `twinClass` — `FetchType.EAGER` ⇒ после `loadHead` head-а из БД `getTwinClass() != null` ⇒ null-ветка `getPermissionSchemaSpaceId` **недостижима**.
- Триггер `hierarchyupdatetreehard` всё равно пересчитывает `permission_schema_space_id` AFTER INSERT ⇒ БД-состояние корректно независимо от Java.
- ⇒ «security regression» в БД не произойдёт. **Позиция «block» не держится.**

**Остаток R1 (валидный, средний риск):** `setHead:162` перезаписывает `permissionSchemaId` (НЕ space) из head; триггер его **не** пересчитывает. Если multiplier выставил `permissionSchemaId` до guard'а — значение уйдёт в БД от head. Guard стоит ДО pipelines, так что риск узкий, но нужен тест на permission-инвариант.

### Точка напряжения ② — Консенсус: симптом vs root cause
Все четверо: фикс лечит порядок INSERT, а root cause — `NOT DEFERRABLE` FK на self-reference. Каноническое решение — `DEFERRABLE INITIALLY DEFERRED`.

### Точка напряжения ③ — failure mode (c) не защищён
Игорь + Марина: twin с `headTwinId != null && hierarchyTree == null` → depth 0 → первый в sort → FK violation. Покрытие init-paths фрагментировано (TwinflowTransitionService:661, TwinTriggerService:190 — непроверены). ⇒ **нужен runtime assertion** в `saveTwinEntitiesAndFlush` перед sort — единственная точка, гарантированно ловящая все пути.

### Разрешение — миграция сейчас vs потом
`ALTER CONSTRAINT` требует ACCESS EXCLUSIVE LOCK на жирную `twin`, precedent DEFERRABLE в репо отсутствует (негласная конвенция). ⇒ миграция — **отдельная задача**, не блокер мержа. Сейчас: app-sort + assertion + тесты. Миграцию + ADR — следующим шагом.

---

## Quality Gates (Шаг 4)

- [x] Все 4 эксперта высказались
- [x] Марина дала контраргументы (R1–R8), включая контр-версию к собственному R1 после верификации
- [x] Каждый эксперт прошёлся по своим antipatterns
- [x] Рекомендации конкретные (assertion, `DEFERRABLE INITIALLY DEFERRED`, `Pattern.compile`, тест с `order_inserts=true`)
- [x] Риски имеют mitigation
- [x] ≥2 веб-источника с URL у каждого эксперта
- [x] Разногласия документированы (block vs approve; миграция сейчас vs потом)

---

## Ключевые выводы (консенсус)

1. **Фикс правильный по сути** и решает инцидент; coverage по write-path полный (один choke-point).
2. **Сортировка — необходимое условие, не оптимизация:** Hibernate не знает о self-FK (`headTwin` `@Transient`).
3. **Фикс лечит симптом:** root cause — `NOT DEFERRABLE` FK. Долгосрочное решение — `DEFERRABLE INITIALLY DEFERRED`.
4. **Инвариант «populated hierarchyTree» размазан** по 4+ местам без enforcement — fragile.
5. **Собственная дыра фикса (failure mode c)** не закрыта — нужен assertion.
6. **Тест ≠ прод:** `order_inserts=false` в тесте, `true` в окружениях; тест идёт через голый `applyChanges`, не через factory/API.

---

## Рекомендации (приоритезированы)

### 🔴 MUST (блокеры до мержа)

**M1. Runtime-assertion перед сортировкой.** В `TwinChangesService.saveTwinEntitiesAndFlush` перед `sortByHierarchyDepth`:
```java
for (TwinEntity t : twins) {
    if (t.getHeadTwinId() != null && t.getHierarchyTree() == null) {
        throw new ServiceException(ErrorCodeTwins.INCONSISTENT_STATE,
            "twin " + t.getId() + " has headTwinId but hierarchyTree is null — call setHead/initRootHierarchy before save");
    }
}
```
Закрывает failure mode (c) — единственная точка, ловящая ВСЕ пути создания.

**M2. Тест через реальный путь + с `order_inserts=true`.** Текущий тест воспроизводит только голый `applyChanges` с manually-построенной цепочкой. Добавить:
- `@TestPropertySource(properties = "hibernate.order_inserts=true")` вариант (или параметризацию) — доказать, что фикс держится на prod-конфиге.
- Хотя бы один end-to-end через factory multiplier (`MultiplierIsolatedCopyWithDepth`) или `TwinCreate` API с указанным `headTwinId`, БЕЗ ручного `setHead`.
- assert на корректность `hierarchy_tree` и `permissionSchemaSpaceId != null` после сохранения (не только presence).

**M3. Удалить мёртвый `saveEntitiesAndFlush`** (`TwinChangesService:217`). Иначе через полгода его «восстановят» и получат неотсортированный flush.

### 🟡 SHOULD (strongly recommended, до мержа или сразу после)

**S1. Миграция root-cause (следующим PR):**
```sql
ALTER TABLE public.twin
    ALTER CONSTRAINT twin_head_twin_id_fk DEFERRABLE INITIALLY DEFERRED;
```
Metadata-only в PG≥9.4, но с `lock_timeout` + retry / maintenance window. App-sort оставить как defense-in-depth. Зафиксировать решение в ADR `ai/review/ADR-head-twin-fk-ordering.md` (почему app-sort + почему/когда миграция).

**S2. Выровнять `hibernate.order_inserts`** между `application.properties` (`false`) и profile-файлами (`true`), либо явно задокументировать причину расхождения. Поведение test ≠ prod — скрытый риск.

**S3. Precompute depth** — не вычислять `split("\\.")` в comparator:
```java
Map<TwinEntity,Integer> depth = new HashMap<>();
for (TwinEntity t : twins) depth.put(t, hierarchyTreeDepth(t));
twins.sort(Comparator.comparingInt(depth::get));
```
(+ `Pattern.compile("\\.")` в static field.)

**S4. `Objects.requireNonNull` в `TwinHeadService.setHead`** — защитить от null `headTwin.getHierarchyTree()` (NPE/битое дерево, если head — новый unsaved twin).

**S5. Верифицировать непокрытые пути создания:** `TwinflowTransitionService:661`, `TwinTriggerService:190`, `DomainInitiator*` — идут ли они через factory guard / `createTwinEntity`. Если нет — добавить инициализацию hierarchyTree или тест.

### 🟢 NICE-TO-HAVE

- N1. Централизовать инвариант в `TwinHeadService.initHierarchyForNewTwin(twin)` с жёстким контрактом, вызывать из `saveTwinEntitiesAndFlush` (устранить «Diffused Invariant»).
- N2. Документировать в `TwinEntity.java`, что `hierarchyTree` — in-memory hint, пересчитывается БД-триггером (два источника правды сейчас скрыты).
- N3. Параметризация теста по форме графа (chain/star/diamond/forest), не одна chain-20.
- N4. Cycle-detection в `setHead`/`applyChanges` (защита от A↔B head-циклов между одновременными запросами).

---

## Риски и открытые вопросы

| # | Риск | Вероятность | Severity | Mitigation |
|---|---|---|---|---|
| F1 | failure mode (c): twin с head без hierarchyTree → FK violation | Средняя | Высокая | **M1** assertion |
| F2 | `order_inserts=true` переупорядочит INSERT → FK violation вернётся | Низкая (стабильный sort внутри entity-type) | Высокая | **M2** тест + **S1** миграция |
| F3 | Новый путь создания twin без init hierarchyTree | Средняя (со временем растёт) | Высокая | **M1** + **N1** централизация |
| F4 | `permissionSchemaId` перезаписан из head (in-memory → БД) | Низкая (guard до pipelines) | Средняя | тест permission-инварианта |
| F5 | head-цикл между одновременными транзакциями | Низкая | Средняя | **S1** миграция (DEFERRED решает) / **N4** |
| F6 | `hierarchyDetectTree` O(N²) на deep/wide batch | Низкая (N=20 ок) | Низкая | стресc-тест chain-500 |

**Открытые вопросы:**
- Почему `headTwin` убран в `@Transient`? (LAZY-proxy cycles на self-reference?) Если вернуть `@ManyToOne` через `head_twin_id` `insertable=false, updatable=false`, Hibernate сам делал бы dependency-sorting.
- Допустимы ли head-циклы бизнес-логикой? Если нет — нужна явная проверка графа до sort.
- Есть ли другие NOT DEFERRABLE self-FK в схеме (`twin_class.head_twin_class_id_fk` и т.п.) с тем же классом бага?

---

## Инсайты

1. **Тест green ≠ правка валидна.** Тест на 20-цепочке проходит, но не покрывает реальный инцидент (factory multipliers со смешанными in/out-of-scope heads) и не проверяет корректность `hierarchy_tree`/permission — только presence.
2. **`hierarchyTree` — поле с двойной личностью:** persisted-колонка, но семантически in-memory hint (БД-триггер переписывает). Любой код, читающий его ДО flush, читает hint; ПОСЛЕ flush — БД-truth. Это источник всего класса ошибок.
3. **Конфиг-расхождение `order_inserts`** — скрытый контракт: фикс тестировали на `false`, в проде — `true`. Сам по себе не ломает (стабильный sort внутри entity-type), но маскирует разницу test/prod.
4. **Панельная ценность:** Марина подняла R1 как «security regression / block»; модераторская верификация по исходникам (EAGER `twinClass` + БД-триггер) **опровергла** security-часть и понизила до среднего риска. Без cross-check блокирующий вердикт был бы ошибочным.

---

## Источники

- Hibernate insert order: [discourse.hibernate.org](https://discourse.hibernate.org/t/about-the-order-of-sql-execution-when-flushing-to-the-database/1425), [SO 12616336](https://stackoverflow.com/questions/12616336/how-is-hibernate-deciding-order-of-update-insert-delete), [Vlad Mihalcea — flush order](https://vladmihalcea.com/hibernate-facts-knowing-flush-operations-order-matters/), [Hibernate batching guide](https://docs.hibernate.org/orm/5.2/userguide/html_single/chapters/batch/Batching.html), [SO order_inserts default](https://stackoverflow.com/questions/27755461/why-is-hibernate-batching-order-inserts-order-updates-disabled-by-default)
- PostgreSQL DEFERRABLE FK: [SET CONSTRAINTS](https://www.postgresql.org/docs/current/sql-set-constraints.html), [Cybertec — circular FK](https://www.cybertec-postgresql.com/en/foreign-keys/), [begriffs — deferrable in depth](https://begriffs.com/posts/2017-08-27-deferrable-sql-constraints.html), [emmer.dev](https://emmer.dev/blog/deferrable-constraints-in-postgresql/)
- Batch insert trade-offs: [Vlad Mihalcea — batch insert/update](https://vladmihalcea.com/how-to-batch-insert-and-update-statements-with-hibernate/), [Baeldung](https://www.baeldung.com/jpa-hibernate-batch-insert-update)

---

## Файлы (абсолютные пути)

- `core/src/main/java/org/twins/core/service/TwinChangesService.java` — `:230-253` (sort), `:217` (мёртвый код)
- `core/src/main/java/org/twins/core/service/twin/TwinService.java` — `:607-626` (guards), `:2374-2384` (sortByHierarchyDepth)
- `core/src/main/java/org/twins/core/service/twin/TwinHeadService.java` — `:156-178` (setHead / initRootHierarchy)
- `core/src/main/java/org/twins/core/featurer/factory/factoryprocessor/FactoryProcessorImpl.java` — `:149-169` (applyHeadHierarchyGuard)
- `core/src/main/java/org/twins/core/featurer/factory/multiplier/MultiplierIsolatedCopyWithDepth.java` — `:236-258`
- `core/src/main/java/org/twins/core/featurer/factory/multiplier/MultiplierIsolatedCopyWithDepthAndClassChange.java` — `:339-360`
- `core/src/main/java/org/twins/core/dao/twin/TwinEntity.java` — `:90-91` (headTwinId), `:184-186` (twinClass EAGER), `:208-215` (закомментированные @ManyToOne), `:412-415` (headTwin @Transient)
- `core/src/main/java/org/cambium/service/EntitySecureFindServiceImpl.java` — `:437` (load → bulk findEntitiesSafe)
- `core/src/main/java/org/cambium/service/EntitySmartService.java` — `:312` (saveAllAndFlushAndLog)
- `core/src/main/resources/db/migration/V1.3.98.01__TWINS_init.sql` — `:507-524` (trigger fn), `:557-603` (hierarchyupdatetreehard), `:8133` (FK), `:6301` (trigger)
- `core/src/test/java/org/twins/core/integration/service/twin/TwinChangesHeadFkOrderingIntegrationTest.java`
- `core/src/main/resources/application*.properties` — `order_inserts` расхождение
