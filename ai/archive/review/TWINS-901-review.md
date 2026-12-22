# Протокол экспертной панели — TWINS-901 pre-merge review

**Дата:** 2026-07-30
**Задача:** Code review ветки `origin/TWINS-901` перед мержем в `origin/main`
**Тип:** Code-review (Java/Spring + PostgreSQL/Flyway)
**Объект:** 1 коммит `8b318d02c` «TWINS-901: notification active flag» (+33/−10, 12 файлов)
**Вердикт панели:** 🔴 **НЕ МЕРЖИТЬ в текущем виде** — 2 независимо-блокирующих дефекта + 1 feature-блокер. После минимальных правок (4 точки) — мержить.

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор-фасилитатор (основной контекст)
- **Марина «Скальпель»** — критик / Devil's Advocate
- **Игорь «Телескоп»** — системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring enterprise — *подключён: JPA/Hibernate-семантика, мапперы, lifecycle поля*
- **Тимур «Индекс»** — Data/DBA — *подключён: DDL/миграция, индекс, rollback, Flyway-ops*

Security и Performance как отдельные роли не подключались — изменений в auth/permissions нет (`@ProtectedBy` уже на контроллере), а единственный performance-вопрос (bool-индекс) покрыт DBA.

---

## Суть изменения

Добавлен флаг `active` (Boolean) в `history_notification`. Назначение:
- планировщик `HistoryNotificationTask` пропускает неактивные (`active=false`) нотификации;
- `active` можно фильтровать в Search API (`Ternary`);
- `active` можно задавать при create/update.

Затронутые файлы: `HistoryNotificationEntity`, `HistoryNotificationRepository` (2 метода → `...AndActiveTrue`), `HistoryNotificationTask`, 3 DTO, 3 маппера, `HistoryNotificationSearchService`, новая миграция.

---

## Найденные проблемы в коде (с file:line)

### 🔴 P0-1. Create роняет NOT NULL-constraint (production-инцидент)
**Файлы:** `HistoryNotificationEntity.java` (новое поле), `HistoryNotificationSaveDTOReverseMapper.java:27`, `HistoryNotificationService.java:124-141`

`@Column(name = "active") private Boolean active;` — wrapper **без Java-дефолта**; класс имеет `@DynamicUpdate`, но **не** `@DynamicInsert`. Колонка в БД — `active boolean default true not null`.

Create-путь: `HistoryNotificationCreateController` → `CreateDTOReverseMapper` делегирует в `SaveDTOReverseMapper.map()`, который делает `new HistoryNotificationEntity()...setActive(src.getActive())`. Если клиент **не прислал** `active` → `src.getActive() == null` → `entity.active = null` → Hibernate INSERT шлёт **явный NULL** (DEFAULT применяется только при отсутствии колонки в INSERT) → `null value in column "active" violates not-null constraint` → HTTP 500.

Первый же `POST /private/history_notification/v1` без `active` в теле падает.
**Источники:** [Baeldung: Default Column Values in JPA](https://www.baeldung.com/jpa-default-column-values), [SO #73585075](https://stackoverflow.com/questions/73585075/why-is-a-non-null-postgres-column-with-default-throwing-a-constraint-error), [Hibernate forum](https://forum.hibernate.org/viewtopic.php?p=2212123).

### 🔴 P0-2. Миграция не применяется Flyway-ом (старт приложения падает)
**Файл:** `db/migration_backlog/V1.4.329.01__history_notification_active.sql`

- `spring.flyway.locations` **не задан** ни в properties, ни в Java-конфиге → дефолт `classpath:db/migration`. Каталог `db/migration_backlog` Flyway **не сканирует** (это staging-буфер).
- Версия `V1.4.329.01` **ниже головки** `V1.4.348.02`, а `flyway.outOfOrder=true` **не установлен** → даже после переноса «как есть» Flyway выбросит `ValidateMigrateException`.
- Дополнительно: на dev-профилях (`localhost`, `onsdev2`, `onstest`) `spring.flyway.enabled=false`.
- `spring.jpa.hibernate.ddl-auto=validate` (`application.properties:34`) на **всех** профилях → при отсутствии колонки Hibernate fail-fast **на старте**, а не на первом запросе.

→ После мержа без правок приложение **не поднимется** на prod/stage.
**Источники:** [Flyway naming strategy (dev.to)](https://dev.to/kirekov/flyway-migrations-naming-strategy-in-a-big-project-51fp), [Redgate: outOfOrder](https://documentation.red-gate.com/fd/flyway-out-of-order-setting-277579015.html).

### 🔴 P0-3. Update не применяет `active` — флаг недостижим через REST (feature-блокер)
**Файл:** `HistoryNotificationService.java:143-174`

В `updateHistoryNotification` для `active` **нет** `updateEntityFieldByValue` (есть для 8 полей, строки 159-166). Существующая сущность грузится (`findEntitiesSafe:150`), но значение `active` из DTO никогда не копируется в persist-сущность. → **Деактивировать нотификацию через `PUT` нельзя**, хотя именно «пропуск неактивных планировщиком» — заявленный use case. Заявленная фича через API не работает.

### 🟡 P1-4. Индекс на boolean — cargo-cult
**Файл:** миграция, `CREATE INDEX idx_history_notification_active ON history_notification(active)`

B-tree на boolean (кардинальность 2 + перекос `default true`) — планировщик его не использует; таблица `history_notification` по природе «schema_map» (десятки/сотни строк), scheduler-запрос уже покрыт FK-индексами `V1.4.165.01` (`history_type_id`, `twin_class_id`, `twin_class_field_id`, `notification_schema_id`). Индекс = overhead на INSERT/UPDATE/VACUUM без пользы. `active` — не FK (правило CLAUDE.md «индекс на каждый FK» неприменимо).
**Источники:** [PG docs: Partial Indexes](https://www.postgresql.org/docs/current/indexes-partial.html), [PG: Don't Rush to Index BOOLEAN](https://medium.com/@anton_ds/postgresql-dont-rush-to-index-boolean-columns-00059894735d).

### 🟡 P1-5. Нет тестов на новое поведение
Существующие `SchedulerHistoryNotificationTaskCleanerTest`, `SchedulerHistoryNotificationTaskRunnerTest` не покрывают: фильтрацию по `active=true`, маппинг `active`, create с/без `active`, Ternary-фильтр в search. Регрессию (случайно убранный `AndActiveTrue`) поймают только на prod.

### 🟡 P2-6. Нарушение конвенции имени миграции
Файл `V1.4.329.01__history_notification_active.sql` — без тикета в имени. Соседи в backlog: `V1.4.xxx.01__TWINS-899_…`, `__TWINS-900_…`; вся `db/migration/` — с префиксом `TWINS-NNN_`.

### 🟡 P2-7. Wildcard static-import
`HistoryNotificationSearchService`: `import static ...CommonSpecification.*;` вместо 3 явных — противоречит консистентности (в остальных `*SearchService` — явные импорты), расширяет поверхность коллизий.

### 🟢 P3-8. `@Column(name="active")` без `nullable=false`
DDL говорит NOT NULL, entity молчит. Косметика.

### ✅ Что сделано хорошо
- Идемпотентная миграция (`IF NOT EXISTS`); DDL-шаг `ADD COLUMN ... DEFAULT true NOT NULL` на PG 11+ — metadata-only, безопасен на любых объёмах.
- Derived-нейминг `...AndActiveTrue` следует Spring Data; единственный caller (`HistoryNotificationTask`) обновлён.
- Search через `Ternary` + `checkTernary` — паттерн соблюдён (как в `ProjectionSearchService`, `TwinTriggerSearchService`).
- DTO add-only (output) / optional (search) — backward-compatible по Jackson.
- Конфликтов слияния с 13 опережающими коммитами main нет (`git merge-tree` чист).

---

## Раунд 1 — Разведка (независимые позиции)

### Дмитрий «Бин» (Java)
**Позиция:** Не мержить. Два бага: 🔴 create роняет NOT NULL (production-инцидент); 🔴 update игнорирует `active` (фича недостижима). Фикс #1 — `private boolean active = true;` + `@Column(nullable=false)` (по прецеденту V1.3.148.01). Фикс #2 — `updateEntityFieldByValue` для active.
**Ключевой вопрос к панели:** подтверждает ли конвенцию примитив `boolean = true`? (не сломает ли сигнатуру setter'а в мапперах?)

### Тимур «Индекс» (DBA)
**Позиция:** Не мержить. Миграция — фикция (не та папка + out-of-order версия); bool-индекс — мусор. Перенести в `db/migration/V1.4.349.01__TWINS-901_…`, удалить bool-индекс (или partial composite под EXPLAIN ANALYZE), добавить `ANALYZE`, задокументировать rollback.
**Ключевой вопрос:** размер `history_notification` на проде (нужен ли composite вообще).

### Марина «Скальпель» (критик)
**Позиция:** Не мержить. Подтвердила оба P0 + out-of-order. Steel-man «мерджить как есть» опровергнут (DEFAULT не спасает против явного NULL; промоушен миграции не подтверждён). **Флагнула:** смена `Boolean`→`boolean` меняет сигнатуру setter'а → auto-unbox `null` → NPE; примитив — не drop-in.
**Ключевой вопрос:** update-флоу создаёт `new` entity или грузит существующий?

### Игорь «Телескоп» (аналитик)
**Позиция:** Не мержить. Merge-readiness заблокирован **5 независимыми** условиями. `ddl-auto=validate` → SPOF на старте. P0-3 — **тиражирование** известного долга (`TwinFactoryMultiplierEntity` уже имеет тот же wrapper-под-NOT NULL). Предложил ADR: «тип поля = nullability колонки». Нет тестов.

### Точки напряжения (выявлены Навигатором)
1. **Форма фикса P0-1:** примитив `boolean = true` (Дмитрий, Игорь) vs «примитив небезопасен — NPE/ломает update-omit» (Марина). Разрешено верификацией в Раунде 2.
2. **Индекс:** «следовать правилу CLAUDE.md» vs «bool-индекс — мусор» (Тимур). Разрешено в Раунде 2.
3. **Update-путь (Сценарий D):** new-entity-risk (Марина) vs update-не-применяет-active (Дмитрий). Верифицировано.

---

## Раунд 2 — Столкновение

**Дмитрий vs Марина (форма фикса):** Дмитрий/Игорь — каноничный `private boolean active = true;`. Марина — NPE при auto-unboxing `null` в `.setActive(src.getActive())`.

**Верификация Навигатором (`HistoryNotificationService.java:143-174`) разрешила спор и углубила его:**
- Update **грузит** существующую сущность (`findEntitiesSafe:150`) → Сценарий D (new-entity) **отпадает**.
- **НО** все 8 updatable-полей — wrapper'ы, и контракт эндпоинта: `updateEntityFieldByValue(null,...)` = **«не прислал → не менять»**.
- Значит `boolean` (примитив) **невозможен**: `getActive()` никогда не null → `updateEntityFieldByValue` всегда применит → `omit` на update молча перезатрёт `false` → регрессия.
- Вывод: `active` обязан остаться **wrapper `Boolean`** (null = omit на update), а create-default должен жить в **сервисе**, не в поле. Прецедент V1.3.148.01 (`TwinRecompute*` — примитив) **неприменим**, т.к. те сущности не имеют общего create/update-маппера с omit-семантикой.

**Тимур vs CLAUDE.md (индекс):** `active` — не FK; правило «индекс на FK» не работает. Bool-индекс удаляется единогласно.

**Steel-man Марины («DDL-шаг безопасен») подтверждён частично:** да, `ADD COLUMN DEFAULT` metadata-only на PG 11+. Но это единственное, что работает — INSERT/старт падают.

**Итог Раунда 2:** консенсус по всем P0/P1; разногласие по форме фикса разрешено верификацией в пользу **wrapper + default в сервисе**.

## Раунд 3 — Углубление (финальная спецификация фикса)

Безопасный фикс P0-1, уважающий и create-default, и update-omit:
- Entity: оставить **wrapper**, добавить `nullable=false`.
- `validateEntity`, ветка `beforeSave`: `if (entity.getActive() == null) entity.setActive(true);` — единый инвариант, покрывает create.
- `updateHistoryNotification`: добавить `updateEntityFieldByValue` для `active` (null-skip уважает omit).

---

## Синтез

### Ключевые выводы
1. Коммит содержит **2 независимо-блокирующих дефекта** (create-NOT NULL + миграция-фикция) и **1 feature-блокер** (update не применяет active). Ни один не угадан — все прямо следуют из механики Hibernate/Flyway и подтверждены верификацией.
2. `ddl-auto=validate` превращает «миграция не там» из рантайм-ошибки в **отказ старта приложения**.
3. Наивный фикс «примитив по прецеденту» **неправилен** для updatable-поля с общим маппером — нужна wrapper+сервис-default. Это нетривиальный инсайт, ради которого и собиралась панель.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Поддержка |
|---|---|---|---|---|
| 1 | **P0-1 фикс:** `@Column(name="active", nullable=false) private Boolean active;` + в `validateEntity` (beforeSave) `if(getActive()==null) setActive(true)` | 🔴 Блокер | create без active → NOT NULL violation → 500 | Дмитрий, Марина, Игорь, Тимур |
| 2 | **P0-3 фикс:** в `updateHistoryNotification` (после :166) добавить `updateEntityFieldByValue(sourceEntity.getActive(), entity, ::getActive, ::setActive, Fields.active, changesHelper)` | 🔴 Блокер | иначе деактивация через REST недостижима — фича не работает | Дмитрий (все подтвердили) |
| 3 | **P0-2 фикс:** перенести миграцию в `db/migration/V1.4.349.01__TWINS-901_history_notification_active.sql` (версия > 348, тикет в имени) | 🔴 Блокер | иначе старт падает на validate | Тимур, Игорь, Марина |
| 4 | **P1-4:** удалить `idx_history_notification_active`; partial/composite `(history_type_id, twin_class_id, notification_schema_id) WHERE active=true` — только под подтверждённый `EXPLAIN ANALYZE` | 🟡 Высокий | bool-индекс = overhead без selectivity | Тимур (все) |
| 5 | **P1-5:** 2 теста — scheduler-фильтрация (active=false не возвращается) + create без active (по умолчанию true, не падает) | 🟡 Высокий | регрессию иначе ловят только на prod | Игорь |
| 6 | **P2-7:** откатить wildcard static-import к 3 явным | 🟡 Средний | консистентность code-style | Дмитрий, Марина, Игорь |
| 7 | **Nice-to-have:** `@Schema` дополнить default/обязательностью; log-line «skipped N inactive» в scheduler | 🟢 Низкий | debug регрессий у клиентов | Игорь |

### Конкретный код/SQL

**Минимальная безопасная миграция** (`db/migration/V1.4.349.01__TWINS-901_history_notification_active.sql`):
```sql
-- TWINS-901: skip inactive notifications in HistoryNotificationTask
-- rollback: ALTER TABLE history_notification DROP COLUMN IF EXISTS active;
ALTER TABLE history_notification
    ADD COLUMN IF NOT EXISTS active boolean DEFAULT true NOT NULL;
ANALYZE history_notification;
-- index: удалён (bool, низкая selectivity); partial composite — только под EXPLAIN ANALYZE
```

**Entity** (`HistoryNotificationEntity.java`):
```java
@Column(name = "active", nullable = false)
private Boolean active;
```

**Create-default** (`HistoryNotificationService.validateEntity`, ветка beforeSave, ~строка 89):
```java
if (entity.getActive() == null) {
    entity.setActive(true);
}
```

**Update-применение** (`HistoryNotificationService.updateHistoryNotification`, после строки 166):
```java
updateEntityFieldByValue(sourceEntity.getActive(), entity,
        HistoryNotificationEntity::getActive, HistoryNotificationEntity::setActive,
        HistoryNotificationEntity.Fields.active, changesHelper);
```

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|---|---|---|---|---|
| Забыть перенести миграцию из backlog | Высокая | Старт падает | Перенести в рамках этого PR (рекомендация #3) | Автор PR |
| Фикс примитивом ломает update-omit | — | Регрессия | wrapper + default в сервисе (фикс #1) | Backend |
| Скрытый техдолг: 12 сущностей с `Boolean active` под NOT NULL | Средняя | Спящий баг | Отдельный тикет + ADR «тип поля = nullability колонки» | Архитектор |
| Нет замера размера `history_notification` | — | Неясна нужность composite-индекса | `SELECT count(*)` на проде перед добавлением индекса | DBA |

### Инсайты
- **Наивный «фикс по прецеденту» здесь вреден.** Прецедент V1.3.148.01 (примитив) выглядит как готовое решение, но неприменим к updatable-полю с общим create/update-маппером. Панель предотвратила внесение регрессии в update-семантику.
- **P0-1 — тиражирование известного долга**, а не новая ошибка: `TwinFactoryMultiplierEntity` и др. уже живут с тем же wrapper-под-NOT NULL. Стоит ADR-level решение.
- **Маленький коммит ≠ безопасный.** +33/−10, 12 файлов — и 3 блокирующих проблемы. Площадь обманчива.

### Нерешённые разногласия
Нет. Единственное содержательное расхождение (форма фикса P0-1) разрешено верификацией кода в Раунде 2.

---

## Финальные позиции экспертов

- **Дмитрий «Бин»:** Не мержить без фикса create-NOT NULL и update-применения active. Форму фикса уточняю: учитывая общий update-маппер, wrapper + default в `validateEntity` безопаснее моего изначального «примитива».
- **Тимур «Индекс»:** Миграцию — в `db/migration/V1.4.349.01__TWINS-901_…`, bool-индекс удалить, добавить `ANALYZE` + rollback-комментарий. Composite — только под замеры.
- **Марина «Скальпель»:** Не мержить как есть. Оба P0 подтверждены; мой флаг про setter-сигнатуру оказался ключевым — он направил панель к wrapper-фиксу, а не к наивному примитиву.
- **Игорь «Телескоп»:** Merge-readiness заблокирован по 5 осям. Минимум до мержа: фикс P0-1, P0-2, P0-3 + 2 теста. Отдельно — ADR по nullability.

---

## Источники
1. [Baeldung — Default Column Values in JPA](https://www.baeldung.com/jpa-default-column-values)
2. [SO — non-null Postgres column with default throwing constraint error](https://stackoverflow.com/questions/73585075/why-is-a-non-null-postgres-column-with-default-throwing-a-constraint-error)
3. [Hibernate forum — Inserting null as default values](https://forum.hibernate.org/viewtopic.php?p=2212123)
4. [SO — JPA Hibernate inserting null when default is set](https://stackoverflow.com/questions/39979698/jpa-hibernate-is-inserting-null-when-default-value-is-set-on-field)
5. [Baeldung — Guide to @DynamicInsert](https://www.baeldung.com/spring-data-dynamicinsert)
6. [PostgreSQL docs — Partial Indexes](https://www.postgresql.org/docs/current/indexes-partial.html)
7. [PG — Don't Rush to Index BOOLEAN Columns](https://medium.com/@anton_ds/postgresql-dont-rush-to-index-boolean-columns-00059894735d)
8. [depesz — PG11 fast ADD COLUMN with non-null default](https://www.depesz.com/2018/04/04/waiting-for-postgresql-11-fast-alter-table-add-column-with-a-non-null-default/)
9. [Flyway naming strategy in a big project (dev.to)](https://dev.to/kirekov/flyway-migrations-naming-strategy-in-a-big-project-51fp)
10. [Redgate — Flyway outOfOrder](https://documentation.red-gate.com/fd/flyway-out-of-order-setting-277579015.html)
11. [Martin Fowler — Parallel Change](https://martinfowler.com/bliki/ParallelChange.html)

---

*Протокол сгенерирован навыком «Экспертная панель». Файлы для правок: `HistoryNotificationEntity.java`, `HistoryNotificationService.java` (validateEntity + updateHistoryNotification), `HistoryNotificationSearchService.java` (import), миграция (перенос).*
