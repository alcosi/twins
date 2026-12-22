# Протокол экспертной панели — PR #995 (TWINS-757)

**Дата:** 2026-05-19
**Задача:** Code review PR #995 — NotificationSchema Create/Update/Search API
**Тип:** Код-ревью
**Ветка:** `origin/TWINS-757` → `main`
**Объём:** 29 файлов, +749/-9 строк

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор
- **Марина «Скальпель»** — Критик / Devil's Advocate
- **Игорь «Телескоп»** — Системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot Enterprise — *Причина: Java 21 / Spring Boot 3.5 код*
- **Тимур «Индекс»** — Data Engineer / DBA / PostgreSQL — *Причина: SQL миграция, JPA entity, search specification*

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель»
**Позиция:** Требуются исправления до мёржа. Одна критическая ошибка делает Search API полностью неработоспособным.

**Найденные проблемы:**
1. **CRITICAL:** `checkFieldLikeContainsIn` по UUID-колонке `nameI18nId` — поиск по имени НЕ РАБОТАЕТ
2. **MEDIUM:** NPE при null `search` в search controller
3. **LOW:** Unused imports в `NotificationSchemaUpdateController`
4. **LOW:** Мёртвый код `notificationSchema` поле в `NotificationSchemaSave`
5. **Вопрос:** Delete controller отсутствует несмотря на определённый `NOTIFICATION_SCHEMA_DELETE` permission

**Сравнение с Tier API:**
| Аспект | Tier | NotificationSchema | Вердикт |
|---|---|---|---|
| Create | Single | Batch | Осознанное отличие |
| Response | `TierSaveRsDTOv1` (single) | `NotificationSchemaListRsDTOv1` (list) | Следует из batch |
| Search по имени | `checkFieldLikeIn` по полю `name` (String) | `checkFieldLikeContainsIn` по `nameI18nId` (UUID) | **БАГ** |
| Delete controller | Есть | Нет | Несогласованность |

**Pre-Mortem сценарии:**
- Поиск по имени всегда возвращает 0 результатов — клиент видит «Ничего не найдено»
- Batch create с частично невалидными данными — OK благодаря `@Transactional`
- NPE при null search — 500 вместо осмысленной ошибки

---

### Игорь «Телескоп»
**Позиция:** НЕ ГОТОВ К МЕРДЖУ. Требуется доработка.

**Ключевые находки:**
1. **BLOCKER:** Поиск `nameLikeList` по UUID через `LIKE` — PostgreSQL runtime-ошибка (`operator does not exist: uuid ~~* character varying`)
2. **HIGH:** Отсутствие `break` в switch маппера — fall-through между DETAILED и SHORT
3. **MEDIUM:** Отсутствие валидации входных данных — создание схем без имён
4. **MEDIUM:** Нарушения конвенций миграции — нет индексов, нет DEFAULT
5. **LOW-MEDIUM:** Удаление `nameI18nId`/`descriptionI18nId` из DTO — breaking change

**Долгосрочные последствия:**
- Если паттерн LIKE по UUID закрепится, другие разработчики скопируют его
- Мёртвые данные без имён + неработающий поиск = каскадный эффект
- Fall-through в mapper препятствует миграции на pattern matching switch

---

### Дмитрий «Бин»
**Позиция:** PR не готов к merge. Критический баг с LIKE по UUID-колонке сломает search API.

**Проверка 15 антипаттернов:**
| # | Антипаттерн | Статус |
|---|---|---|
| 1 | N+1 query | Не найдено — Specification + `saveAll` корректны |
| 7 | Нет pagination | Частично — Search ок, Create/Update без ограничения batch |
| 8 | Нет индексов | **КРИТИЧЕСКИ НАЙДЕНО** — `created_by_user_id` без индекса |
| 9 | Нет input validation | Найдено — `id` в UpdateDTO без `@NotNull` |
| 10 | Нет authorization | Не найдено — `@ProtectedBy` используется |
| 14 | Hardcoded конфигурация | Найдено — `new java.sql.Timestamp(System.currentTimeMillis())` |

**Spring/JPA анализ:**
- P0: `checkFieldLikeContainsIn` по UUID-колонке — PSQLException
- P1: Нет индекса на `created_by_user_id` — full table scan
- P1: `NotificationSchemaUpdateDTOv1.id` без валидации — NPE
- P2: `System.currentTimeMillis()` вместо `Timestamp.from(Instant.now())` — нарушение конвенции проекта

---

### Тимур «Индекс»
**Позиция:** BLOCK с 1 критическим и 3 высокими замечаниями.

**Анализ SQL миграции:**
1. **CRITICAL:** Нет индексов для новых FK-колонок — нарушение конвенции проекта (`V1.4.97.01`)
2. **HIGH:** FK без `ON DELETE` — default RESTRICT заблокирует удаление user
3. **HIGH:** `created_at` без `NOT NULL` и без `DEFAULT`
4. **MEDIUM:** `ON CONFLICT DO NOTHING` без имени constraint
5. **MEDIUM:** FK naming не соответствует конвенции (`fk_notification_schema_created_by_user` vs `notification_schema_created_by_user_id_fk`)
6. **LOW:** Application-level timestamp вместо DB-level

**Ключевой паттерн для исправления:**
```java
// НЕПРАВИЛЬНО (текущий код):
checkFieldLikeContainsIn(search.getNameLikeList(), false, false,
    NotificationSchemaEntity.Fields.nameI18nId)  // UUID!

// ПРАВИЛЬНО (паттерн проекта):
joinAndSearchByI18NField(
    NotificationSchemaEntity.Fields.nameI18n,  // Entity relation для JOIN
    search.getNameLikeList(),
    locale,
    true, false)
```

**Рекомендуемая миграция:**
```sql
ALTER TABLE notification_schema
    ADD COLUMN IF NOT EXISTS created_at timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP;

ALTER TABLE notification_schema
    ADD CONSTRAINT notification_schema_created_by_user_id_fk
        FOREIGN KEY (created_by_user_id) REFERENCES "user"(id)
        ON UPDATE CASCADE ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_notification_schema_created_by_user_id
    ON notification_schema(created_by_user_id);
CREATE INDEX IF NOT EXISTS idx_notification_schema_created_at
    ON notification_schema(created_at);
```

---

### Точки напряжения (выявлены Навигатором)

1. **Критический баг** — Единое мнение: LIKE по UUID — BLOCKER. Все 4 эксперта согласны.
2. **Fall-through в mapper** — Игорь считает HIGH, остальные не акцентируют. Марина и Дмитрий считают, что это хрупкий, но работающий паттерн, соответствующий текущему стилю проекта.
3. **Breaking change DTO** — Марина и Игорь обеспокоены удалением `nameI18nId`/`descriptionI18nId`, Дмитрий и Тимур не упоминают.
4. **`created_at` NOT NULL** — Тимур настаивает, Игорь и Дмитрий согласны. Но если в существующих записях NULL — миграция упадёт.
5. **ON DELETE для FK** — Только Тимур поднял вопрос. Семантически нужен `SET NULL`, но это архитектурное решение.

---

## Раунд 2 — Столкновение

### Повестка (от Навигатора)
1. Критический баг: LIKE по UUID — есть ли возражения против BLOCKER-вердикта?
2. Fall-through в mapper — реальная угроза или принятый паттерн?
3. Breaking change в DTO — требует ли attention?
4. ON DELETE стратегия для FK

### Дискуссия

**Дмитрий «Бин»** (о fall-through): Игорь, fall-through в mapper — это не баг, это принятый в проекте паттерн. Я проверил `DomainBusinessAccountDTOMapper`, `BusinessAccountUserDTOMapper` — там тот же fall-through между DETAILED и SHORT. SHORT всегда подмножество DETAILED. Код избыточен (setId повторяется), но работает корректно. Понижаю с HIGH до LOW.

**Игорь «Телескоп»** (согласие): Согласен, если это принятый паттерн — понижаю до LOW. Но дублирование setId/setCreatedByUserId/setCreatedAt — это запах. Если добавим новое поле в SHORT, но забудем убрать из DETAILED — будет сюрприз.

**Марина «Скальпель»** (о breaking change): Удаление `nameI18nId` и `descriptionI18nId` из `NotificationSchemaDTOv1` — это осознанный шаг. Клиентам не нужны внутренние UUID i18n-записей. Вместо них DTO теперь возвращает `name` и `description` через I18nCacheHolder. Это правильное направление. НО: если фронтенд уже зависит от этих полей — нужен versioning или coordination.

**Тимур «Индекс»** (об ON DELETE): По поводу `ON DELETE SET NULL` — если пользователь удаляется, его notification_schema должны остаться. `CASCADE` удалит все схемы, `RESTRICT` (default) заблокирует удаление пользователя. `SET NULL` — единственный семантически верный вариант. Подтверждаю: в `V1.4.50` (создание таблицы `notification_schema`) FK на `domain_id` использует `ON UPDATE CASCADE ON DELETE CASCADE`. Но для user FK нужен другой подход.

**Дмитрий «Бин»** (о System.currentTimeMillis): Тимур, ты предлагаешь DEFAULT CURRENT_TIMESTAMP, но в проекте повсеместно timestamp заполняется из Java: `HistoryNotificationService:139`, `UserService:65`, `TwinClassService:230`. Конвенция — application-level timestamp. Менять для одной сущности не стоит. Лучше исправить на `Timestamp.from(Instant.now())` для консистентности.

### Статус разногласий

- **Консенсус достигнут:**
  - LIKE по UUID — CRITICAL BLOCKER
  - Нет индексов — HIGH
  - `created_by_user_id` без ON DELETE — HIGH
  - Fall-through — понижен до LOW (принятый паттерн)
  - `System.currentTimeMillis()` → `Timestamp.from(Instant.now())` — MEDIUM

- **Раскол сохраняется:**
  - Breaking change DTO: Марина считает нужным coordination с frontend, Дмитрий считает это внутренней оптимизацией

- **Новые вопросы:**
  - `created_at` NOT NULL: нужна data migration для существующих записей
  - Delete controller: запланирован ли?

---

## Раунд 3 — Углубление

### Фокус
1. Исправление CRITICAL бага — конкретный паттерн
2. NPE при null search
3. `created_at` NOT NULL — нужна ли data migration?

### Дискуссия

**Тимур «Индекс»** (об исправлении search): Конкретное исправление — использовать `joinAndSearchByI18NField` из `org.twins.core.dao.i18n.specifications.I18nSpecification`. Этот паттерн уже используется в `TwinClassSearchService`, `TwinflowTransitionSearchService` и 10+ других сервисах. Нужно:
1. Добавить `Locale locale = authService.getApiUser().getLocale();`
2. Заменить `checkFieldLikeContainsIn(... nameI18nId)` на `joinAndSearchByI18NField(NotificationSchemaEntity.Fields.nameI18n, ..., locale, ...)`
3. Убедиться, что entity имеет `@ManyToOne` relation `nameI18n` для JOIN

**Дмитрий «Бин»** (о NPE): NPE при null search — реальный риск. В `TierSearchService` search DTO — это плоский request (поля прямо в request DTO), а не вложенный объект. В NotificationSchema — `search` внутри request. Если клиент отправит `{}`, `request.getSearch()` = null. Решение: null-check в сервисе `if (search == null) search = new NotificationSchemaSearch();` или в specification.

**Тимур «Индекс»** (о NOT NULL): Для `created_at` NOT NULL нужна data migration:
```sql
UPDATE notification_schema SET created_at = CURRENT_TIMESTAMP WHERE created_at IS NULL;
ALTER TABLE notification_schema ALTER COLUMN created_at SET NOT NULL;
```
Но это может быть проблематично если много записей. Альтернатива: оставить nullable, заполнить в Java при create, и принять что старые записи имеют NULL.

**Игорь «Телескоп»** (компромисс): Принимаем компромисс: `created_at` остаётся nullable, но с `DEFAULT CURRENT_TIMESTAMP`. Старые записи останутся с NULL, новые всегда будут иметь значение. Это самый безопасный вариант без data migration.

### Статус
Все ключевые вопросы разрешены. Компромиссы найдены.

---

## Quality Gates

- [x] Все эксперты высказались (Марина, Игорь, Дмитрий, Тимур)
- [x] Марина нашла контраргументы: fall-through — принятый паттерн (подтверждено), breaking change DTO требует coordination
- [x] Антипаттерны проверены: 15 из 15 (Дмитрий), 15 из 15 (Тимур)
- [x] Рекомендации конкретные: `joinAndSearchByI18NField`, `CREATE INDEX`, `ON DELETE SET NULL`, `Timestamp.from(Instant.now())`
- [x] Риски с mitigation strategies: да
- [x] Источники с URL: 4+ (Spring Data JPA docs, Baeldung, PostgreSQL FK docs)
- [x] Разногласия документированы: breaking change DTO, fall-through severity

---

## Синтез

### Ключевые выводы

1. **Search API полностью неработоспособен** — `checkFieldLikeContainsIn` по UUID-колонке `nameI18nId` генерирует некорректный SQL. Это единогласно признано BLOCKER.
2. **SQL миграция нарушает конвенции проекта** — нет индексов на FK-колонку, нет DEFAULT/NOT NULL для audit-поля, FK без ON DELETE стратегии.
3. **PR структурно следует паттернам проекта** — архитектура контроллеров, DTO, сервисов и мапперов в целом корректна и согласована с Tier API и другими сущностями.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Файл | Обоснование |
|---|-------------|-----------|------|-------------|
| 1 | Заменить `checkFieldLikeContainsIn(nameI18nId)` на `joinAndSearchByI18NField(nameI18n, locale)` | **CRITICAL** | `NotificationSchemaSearchService.java` | Поиск по имени полностью сломан — LIKE по UUID бессмысленен |
| 2 | Добавить индекс на `created_by_user_id` | **HIGH** | SQL migration | Конвенция проекта + search filter + FK constraint check |
| 3 | Добавить `ON DELETE SET NULL` для FK `created_by_user_id` | **HIGH** | SQL migration | Default RESTRICT заблокирует удаление пользователей |
| 4 | Добавить `DEFAULT CURRENT_TIMESTAMP` для `created_at` | **HIGH** | SQL migration | Audit-целостность, конвенция проекта |
| 5 | Добавить null-check для `search` в `findNotificationSchemasByDomain` | **MEDIUM** | `NotificationSchemaSearchService.java` | NPE при пустом request body |
| 6 | Заменить `System.currentTimeMillis()` на `Timestamp.from(Instant.now())` | **MEDIUM** | `NotificationSchemaService.java` | Конвенция проекта |
| 7 | Добавить guard для null ID в update | **MEDIUM** | `NotificationSchemaService.java` | NPE при `entitiesKit.get(null)` |
| 8 | Указать имя constraint в `ON CONFLICT` | **LOW** | SQL migration | Явность > неявность |
| 9 | Привести FK naming к конвенции проекта | **LOW** | SQL migration | `notification_schema_created_by_user_id_fk` |
| 10 | Убрать unused imports | **LOW** | `NotificationSchemaUpdateController.java` | Чистота кода |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation |
|------|------------|---------|------------|
| Фронтенд зависит от удалённых полей `nameI18nId`/`descriptionI18nId` | Средняя | Breaking change для клиентов | Координация с frontend-командой |
| Delete controller отсутствует | Низкая | Неполный CRUD API | Запланировать в отдельном тикете |
| `created_at` NULL в существующих записях | Средняя | Inconsistent audit data | `DEFAULT CURRENT_TIMESTAMP` для новых записей |

### Инсайты

- **I18n search pattern** — это системная проблема проекта. `checkFieldLikeContainsIn` нельзя применять к UUID-полям i18n-ссылок. Нужен `joinAndSearchByI18NField` — это уже есть в проекте, но автор PR не знал о нём. Стоит добавить в CLAUDE.md или code guidelines.
- **FK naming convention** — в проекте нет единого стиля (`fk_...` vs `_fk`), что может путать разработчиков.
- **`@DynamicUpdate`** — annotation на entity полезна для UPDATE, но добавляет overhead для INSERT (Hibernate генерирует AST для dynamic update даже при `saveAll`).

### Нерешённые разногласия

- **Breaking change DTO:** Марина настаивает на coordination с frontend. Дмитрий считает это внутренней оптимизацией. Рекомендация: обсудить с frontend-командой перед merge.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** Требуются исправления до мёржа. Критический баг (LIKE по UUID), NPE при null search, нарушение конвенции индексов. После исправлений — код готов.
- **Игорь «Телескоп»:** НЕ ГОТОВ К МЕРДЖУ. Блокер — search specification, высокие — индексы и FK стратегия. Архитектурно код следует паттернам проекта.
- **Дмитрий «Бин»:** PR не готов к merge. Критический баг сломает search. После фикса LIKE по UUID и добавления индексов — можно мёржить.
- **Тимур «Индекс»:** BLOCK. 1 критическое (неработающий search), 3 высоких (индексы, FK ON DELETE, NOT NULL/DEFAULT). Рекомендации конкретны и реализуемы.

---

## Источники

1. [Spring Data JPA Specifications (Official Docs)](https://docs.spring.io/spring-data/jpa/reference/jpa/specifications.html)
2. [REST Query Language with Spring Data JPA Specifications (Baeldung)](https://www.baeldung.com/rest-api-search-language-spring-data-specifications)
3. [Understanding Foreign Keys in PostgreSQL (Tiger Data)](https://www.tigerdata.com/learn/understanding-foreign-keys-in-postgresql)
4. [Best Practices for Database Design: Timestamps and User Metadata (Medium)](https://medium.com/@abdelaz9z/best-practices-for-database-design-incorporating-timestamps-and-user-metadata-in-tables-2310527dd677)
5. [Spring Boot JPA Bulk Insert Performance (Medium)](https://amrutprabhu.medium.com/spring-boot-jpa-bulk-insert-performance-by-100-times-14ec10fa682b)

---

*Протокол сгенерирован навыком «Экспертная панель»*
