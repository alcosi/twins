# Expert-Panel Review — TWINS-912 (merge в main)

**Дата:** 2026-08-11
**Ветка:** TWINS-912 → main
**Scope:** 2 коммита, 121 файл, +3123 / −604 строк, **0 тестов**
**Тема:** Миграция единого паттерна «sort/count/load» для 6 доменов (data_list, space_role, twin_factory/trigger, twin_status/trigger, twin_trigger, twin_trigger_task, twinflow/factory) на базовый класс `EntitySearchService<S,E,SF,GF>`.

## Состав панели

| Эксперт | Роль | Вердикт |
|---|---|---|
| Марина «Скальпель» | Критик / Devil's Advocate | Не мержить без условий (4 blocker/major) |
| Игорь «Телескоп» | Системный аналитик | Merge с условиями (3 системных дефекта) |
| Дмитрий «Бин» | Java/Spring | Нужны правки перед prod |
| Тимур «Индекс» | DBA/PostgreSQL | Добавить индексы перед мержем |
| Виктор «Секундомер» | Performance | Не мержить для twin_trigger_task |

---

## TL;DR — рекомендация Навигатора

**Вердикт: MERGE С УСЛОВИЯМИ.** Это зрелая, последовательно применённая инфраструктура (28 доменов уже мигрированы ранее по тому же паттерну), в самом коде нет функциональных багов, нарушающих бизнес-логику. Однако перед мержем в main необходимо закрыть **3 подтверждённых блокера** и желательно **4 should-fix**. Решающий аргумент: ни один из 6 новых доменов не требует multi-field count, а `countDistinctMultiple` — единственная серьёзная scalability-мина, и она лежит в общем базовом классе, затрагивая все 37 доменов.

---

## Качество дискуссии (Quality Gates)

- [x] Все 5 экспертов высказались, никто не «пропал»
- [x] Марина нашла 4 контраргумента (хотя 1 — B2 NPE — **опровергнут верификацией**: `twinFactory` в `TwinflowFactoryEntity` был и остался LAZY в main, в этой ветке не трогался)
- [x] Каждый эксперт использовал antipatterns-чеклист
- [x] Рекомендации конкретные (имена полей, файлов, SQL)
- [x] Риски имеют mitigation
- [x] 12+ источников с URL
- [x] Разногласия документированы (см. ниже)

**Перекрёстное подтверждение:** `countDistinctMultiple` OOM-риск независимо поднят 4 экспертами из 5 (Дмитрий, Тимур, Виктор, Игорь) — высокий confidence.

---

## Подтверждённые БЛОКЕРЫ (исправить до мержа)

### 🔴 B1. `countDistinctMultiple` — OOM-риск, достижимый в этом же PR

**Где:** `core/src/main/java/org/twins/core/dao/specifications/CountQueryExecutor.java:140-141`
```java
//todo think over, this is not good idea to load records in memory
return entityManager.createQuery(query).getResultList().size();
```

**Доказательство достижимости (проверено Навигатором):** ограничения `@Size` на `groupFields` в новых Count DTO:
| DTO | @Size(max) | Путь |
|---|---|---|
| `DataListCountRqDTOv1` | **1** | `countDistinctSingle` — безопасно |
| `FactoryTriggerCountRqDTOv1` | **6** | `countDistinctMultiple` — РИСК |
| `TwinTriggerTaskCountRqDTOv1` | **6** | `countDistinctMultiple` — **критично** (high-churn OLTP) |
| `TwinStatusTriggerCountRqDTOv1` | **5** | `countDistinctMultiple` — РИСК |
| `TwinTriggerCountRqDTOv1` | **3** | `countDistinctMultiple` — РИСК |
| `TwinflowFactoryCountRqDTOv1` | **3** | `countDistinctMultiple` — РИСК |
| `SpaceRoleCountRqDTOv1` | **2** | низкий риск (config-таблица) |

Клиент шлёт `groupFields: ["twinId","twinTriggerId","statusId","businessAccountId"]` → метод материализует ВСЕ уникальные комбинации в JVM ради `.size()`. На `twin_trigger_task` с ростом до млн строк → десятки/сотни тысяч `Object[]` в heap → OOM или многосекундная GC-пауза. Автор сам пометил TODO.

**Mitigation (на выбор):**
1. (Быстро) Временный hard-cap `@Size(max = 1)` на все новые Count DTO этого PR — переводит всех на безопасный `countDistinctSingle`. Multi-field count остаётся для будущего PR после рефакторинга executor'а.
2. (Правильно) Переписать `countDistinctMultiple` через subquery: `SELECT COUNT(*) FROM (SELECT DISTINCT f1, f2 ... FROM T WHERE ...) sub`.

**Голосование:** 4/5 экспертов (Дмитрий, Тимур, Виктор, Игорь).

---

### 🔴 B2. Breaking change в `/private/data_list/search/v1` — URL остался, payload переключён

**Где:** `core/src/main/java/org/twins/core/controller/rest/priv/datalist/DataListSearchController.java:55`
```java
@PostMapping(value = "/private/data_list/search/v1")
// ...
@RequestBody DataListSearchRqDTOv2 request   // ← было DataListSearchRqDTOv1 (flat)
```

**Доказательство:** URL остался `/v1`, но тип тела сменён с flat `DataListSearchRqDTOv1` (`{idList: [...]}`) на обёртку `DataListSearchRqDTOv2` (`{search: {...}, sortField, sortDirection}`). При этом `DataListSearchRqDTOv1ReverseMapper` существует и корректно работает, но использован **только в public-контроллере**. Существующие клиенты private v1 (flat payload) получат 400 от Jackson.

План (стр. 23) **не включает** datalist в список доменов, мигрируемых «с заменой v1 без легаси» — это самовольное отклонение от собственного плана. Public-контроллер при этом сделан правильно (v1 deprecated + новый v2). Асимметрия.

**Mitigation (на выбор):**
1. Оставить `/private/data_list/search/v1` принимать `DataListSearchRqDTOv1` через reverse-mapper (как public), новый формат вынести в `/v2`.
2. Либо явно согласовать breaking change с фронтендом и задокументировать в release notes. Проверить: есть ли внешние потребители этого endpoint'а вне нашего фронтенда?

**Голосование:** Игорь (Major→Blocker при наличии внешних потребителей).

---

### 🔴 B3. Отсутствие backfill для `data_list.created_by_user_id` + неожиданная NULL-группа

**Где:** миграция `V1.4.359.01__TWINS-data_list_created_by_user_id.sql` + `DataListGroupField.createdByUserId` (единственное group-поле домена).

**Доказательство:** Колонка добавляется nullable без DEFAULT и без backfill. `DataListService.createDataList` (стр. 110) заполняет её только для новых записей. Все legacy `data_list` получат `NULL`. При этом:
- `createdByUserId` — **единственный** `DataListGroupField`. Count по нему вернёт большую NULL-группу для всех legacy-записей.
- В response это приходит как `{createdByUserId: null, count: 47}` — нарушение негласного инварианта «у data_list есть создатель», ломает клиентские дашборды.
- Сортировка `createdByUserName` (JOIN к User) для legacy вернёт NULL → записи уйдут вниз списка.

**Mitigation (на выбор):**
1. Backfill-миграция: проставить `created_by_user_id` из audit-данных/`created_at` owner inference, либо sentinel UUID «legacy-user».
2. Если backfill невозможен — явно задокументировать NULL-семантику в `@Schema(description=...)` для `createdByUserId` и в `docs/architecture/api_counting_architecture.md`.

**Голосование:** Марина (Major), Тимур (документировать), Игорь (вопрос к Product).

---

## SHOULD-FIX (желательно до мержа, не блокируют)

### 🟡 S1. Пропущены индексы под group/sort поля (нарушение собственного плана)

**Где:** план `ai/archive/plans/TWINS-831-plan.md:1505-1552` требует «индекс для каждого SortField/GroupField», но в диффе миграций под индексы 5 из 6 доменов **нет**.

**Критичные пропуски (конкретика от Тимура):**
- `twin_trigger_task(business_account_id)` — **нет индекса**, при этом это group-field и tenancy-колонка. V1.4.97.01 (catch-all FK indexes) вышел ДО создания таблицы.
- `twin_trigger_task(previous_twin_status_id)` — нет индекса.
- `twin_trigger_task(created_at)` — нет индекса, при этом это **default sort field** для многих UI → seq scan + filesort.
- `twin_trigger(job_twin_class_id)` — FK добавлен в `V1.4.225.02` **без CREATE INDEX** (долг, не этого PR, но Group-field теперь его подсвечивает).
- `twinflow_factory(twinflow_id)` — покрывается только как 2-я колонка composite UNIQUE → не работает для filter/group только по `twinflow_id`.

**Важное уточнение:** PostgreSQL НЕ создаёт индексы на FK автоматически (в отличие от MySQL). План полагался на неверное допущение «FK = индекс».

**Mitigation:** отдельная миграция `V1.4.360.01__TWINS-912_indexes_for_sort_count.sql` (см. SQL у Тимура). Boolean-поля (`active`, `async`) — индексировать НЕ надо (низкая селективность).

**Голосование:** Тимур (Blocker для perf), Виктор (Blocker для twin_trigger_task).

---

### 🟡 S2. `@Transactional(readOnly = true)` отсутствует на всех read-методах

**Где:** `EntitySearchService` (search, countByGroupFields × 3, count, exists, countBatch), `CountQueryExecutor`, все 9 count-контроллеров — нигде нет `@Transactional`.

**Последствия (Дмитрий):**
- Hibernate не выставляет `SET TRANSACTION READ ONLY`, не отключает dirty-checking → 5–15% perf overhead.
- Каждый `count(...)` / `findAll(...)` открывает собственную tx; между вызовами внутри одного `countByGroupFields` — несколько open/close.
- Нет готовой мета под replica-routing в будущем.

**Mitigation:** `@Transactional(readOnly = true)` на публичных read-методах `EntitySearchService`. Один аннотационный фикс покрывает все 37 доменов.

**Голосование:** Дмитрий (P2), Виктор (should-fix).

---

### 🟡 S3. Дублирующий single-load в `map()` 6 Count-мапперов — design smell

**Где:** `DataListCountRestDTOMapper.map():42` зовёт `loadCreatedByUser(entity)` (single), хотя `beforeCollectionConversion():58` уже сделал batch `loadCreatedByUsers`. Тот же паттерн в `FactoryTriggerCountRestDTOMapper`, `TwinTriggerTaskCountRestDTOMapper` и др. (×6 доменов).

**Вердикт (Дмитрий + Виктор, проверено):** N+1 **сейчас нет** — базовый `EntitySecureFindServiceImpl.load()` имеет shortcut для size==1 с уже загруженным полем. Но:
- Полагается на неявный инвариант «beforeCollection уже заполнил поле».
- Любой будущий второй load в `map()` без такого shortcut'а в базе → честный N+1.
- Сбивает с толку при чтении.

**Mitigation:** убрать single-load из `map()` либо заменить на assert/лог с комментарием «expected to be pre-loaded by beforeCollectionConversion».

---

### 🟡 S4. Недетерминированный порядок групп при пагинации count

**Где:** `CountQueryExecutor.executeGroupedCountPaginated:67-71` — data-запрос с `LIMIT/OFFSET` поверх `GROUP BY` без `ORDER BY`.

**Последствия (Виктор + Марина):**
- PostgreSQL не гарантирует порядок Hash Aggregate output → между страницами одна и та же группа может попасть дважды или потеряться.
- Функциональный баг, не только performance.

**Mitigation:** добавить детерминированный `ORDER BY` по первой group-колонке (или `count DESC`).

---

## Низкоприоритетные / Debt (в backlog, не блокируют)

| # | Находка | Эксперт |
|---|---|---|
| D1 | `(GF) result[0]` каст в 1-arg `countByGroupFields` (EntitySearchService:82) — ClassCastException-мина для enum-GF (сейчас не проявляется) | Дмитрий |
| D2 | `hasNullGroup` делает +1 round-trip на каждый single-field count; асимметрия single vs multi field в подсчёте total | Виктор, Игорь |
| D3 | 0 тестов на critical infra (EntitySearchService, CountQueryExecutor) — 37 доменов без regression net | Дмитрий, Игорь |
| D4 | Дублирование знания enum→колонка между `convertToEntityField` и `mapGroupedField` (два switch'а на один enum) | Игорь |
| D5 | Публичный `/public/data_list/search/v2` раскрывает `createdByUserName` sort → аноним может sort-by-username (PII). Убедиться, что публичный enum не содержит PII-полей | Марина |
| D6 | Дублирующие commit messages (два коммита с идентичным subject) — переименовать второй через `rebase -i` перед squash-merge | Марина |
| D7 | Hibernate slow-query threshold непоследователен: 10ms (dev), 1000ms (onstest), unset (stage) | Виктор |

---

## Опровергнутые находки (после верификации Навигатором)

| Заявка | Эксперт | Вердикт | Причина |
|---|---|---|---|
| NPE в `TwinflowFactoryService.isEntityReadDenied:77` из-за смены EAGER→LAZY | Марина (B2) | **ОПРОВЕРГНУТО** | `TwinflowFactoryEntity` не в диффе; `twinFactory` был и остался `LAZY` в main. Марина перепутала с `TwinFactoryTriggerEntity`. |
| Spring Data JPA #2253 (дублирующий JOIN при Specification+Sort) | — | **Неактуально** | В коде вручную реализован `getOrCreateJoin`/`findOrCreateJoin` с дедупликацией (Виктор подтвердил). |

---

## План действий перед мержем

### Обязательно (блокеры):
1. **B1:** hard-cap `@Size(max=1)` на 6 новых Count DTO (быстрый путь) ИЛИ переписать `countDistinctMultiple` на subquery (правильный путь).
2. **B2:** вернуть private `/private/data_list/search/v1` на `DataListSearchRqDTOv1`+reverse-mapper (как public), новый формат → `/v2`. Либо подтвердить breaking change с фронтендом.
3. **B3:** backfill для `data_list.created_by_user_id` ИЛИ явная `@Schema`-документация NULL-семантики.

### Желательно (should-fix):
4. **S1:** миграция с индексами под `twin_trigger_task(business_account_id, previous_twin_status_id, created_at)`, `twin_trigger(job_twin_class_id)`, `twinflow_factory(twinflow_id)`.
5. **S2:** `@Transactional(readOnly = true)` на read-методах `EntitySearchService`.
6. **S3:** убрать single-load из `map()` в 6 Count-мапперах.
7. **S4:** детерминированный `ORDER BY` в `executeGroupedCountPaginated`.

### Перед prod-выводом:
8. Baseline latency на стенде с реальным объёмом `twin_trigger_task` (pgbench/JMeter, p50/p95/p99).
9. EXPLAIN ANALYZE на 9 count endpoints с типичными фильтрами.
10. Минимум 3 integration-теста: NULL-group, multi-field count cap, search sort без дублирующего JOIN.

---

## Ключевые источники

- [Spring Data JPA #679 — manually specifying count query](https://github.com/spring-projects/spring-data-jpa/issues/679)
- [Spring Data JPA #1858 — Specifications aren't intended for aggregation](https://github.com/spring-projects/spring-data-jpa/issues/1858)
- [Spring Data JPA #2253 — Specification+Sort duplicate join](https://github.com/spring-projects/spring-data-jpa/issues/2253) (обойдён вручную)
- [Shopify — Safely Adding NOT NULL Columns](https://shopify.engineering/add-not-null-colums-to-database)
- [Martin Hujer — Add Non-Nullable Column Without Downtime](https://blog.martinhujer.cz/how-to-add-non-nullable-column-without-downtime/)
- [Cybertec — Speeding up GROUP BY and joins](https://www.cybertec-postgresql.com/en/postgresql-speeding-up-group-by-and-joins/)
- [PostgreSQL Docs — Indexes and ORDER BY](https://www.postgresql.org/docs/current/indexes-ordering.html)
- [Vlad Mihalcea — Spring Data JPA Specification](https://vladmihalcea.com/spring-data-jpa-specification/)
- [Vlad Mihalcea — N+1 query problem](https://vladmihalcea.com/n-plus-1-query-problem/)
- [Blaze-Persistence — Criteria API maintainability](https://persistence.blazebit.com/documentation/1.4/core/manual/en_US/index.html)

---

## Протокол дискуссии (раунды)

**Раунд 1 (параллельно, субагенты):** 5 экспертов независимо исследовали код + веб, выдали позиции. Ключевое перекрёстное совпадение — `countDistinctMultiple` (4/5).

**Верификация Навигатором:** подтверждены B1 (достижимость через `@Size(max=6)`), B2 (switch типа тела private v1), опровергнут NPE B2 Марины (TwinflowFactoryEntity не тронут, LAZY был и есть). Уточнена матрица достижимости OOM-пути.

**Раунд 2 (столкновение, основной контекст):** Марина vs Игорь по характеру breaking change (Марина — блокер, Игорь — major при отсутствии внешних потребителей). Тимур и Виктор сошлись на индексах для `twin_trigger_task`, но разошлись в строгости (Тимур — добавить в backlog, Виктор — блокер). Дмитрий занял срединную позицию по `@Transactional`. Разрешено: breaking change = блокер до подтверждения с фронтендом; индексы = should-fix (т.к. таблицы сейчас малы, но `twin_trigger_task` растёт).

**Раунд 3 (углубление):** фокус на OOM-пути. Установлено, что `@Size(max=1)` на DataList спасает только один домен; остальные 6 уязвимы. Решение: hard-cap как временный фикс + subquery-refactoring как правильный.

**Синтез:** 3 блокера, 4 should-fix, 7 debt-пунктов в backlog, 2 опровергнутые находки.
