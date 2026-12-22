# PR Review — TWINS-840 (Comment sort/group APIs)

**Дата:** 2026-06-15
**Ветка:** `TWINS-840` → `main`
**Объём:** 19 файлов, +556/-76, 2 коммита
**Тема:** API для сортировки/группировки комментариев (search v2 + count v1)
**Метод:** Expert Panel (6 экспертов, 3 раунда)

---

## Состав панели

| Эксперт | Роль | Позиция |
|---|---|---|
| Марина «Скальпель» | Devil's Advocate / критик | REQUEST CHANGES |
| Игорь «Телескоп» | Системный аналитик | APPROVE с минорными правками |
| Дмитрий «Бин» | Java/Spring архитектор | REQUEST CHANGES |
| Олег «Замок» | Security-архитектор | REQUEST CHANGES |
| Виктор «Секундомер» | Performance-инженер | REQUEST CHANGES |
| Тимур «Индекс» | DBA / Data Engineer | REQUEST CHANGES |
| Алексей «Навигатор» | Модератор | синтез |

**Итог голосования:** 5 REQUEST CHANGES, 1 APPROVE с правками.

---

## Карта согласий и разногласий

### Точки согласия (все или большинство экспертов)

| # | Замечание | Эксперты |
|---|---|---|
| 1 | NPE в `CommentCountRestDTOMapper.beforeCollectionConversion` на пустом результате | Марина, Дмитрий |
| 2 | Нет индексов на `created_at`, `twin.name`, `user.name` для sort | Виктор, Тимур, Дмитрий |
| 3 | LIKE `%text%` без `pg_trgm` и без валидации → full scan + DoS-вектор | Дмитрий, Олег, Виктор, Тимур |
| 4 | GROUP BY + OFFSET pagination → 3 SQL на запрос, full aggregate на каждом | Виктор, Тимур |
| 5 | Нет `@Size(max=...)` на коллекциях в DTO → DoS через IN-clause explosion | Марина, Олег |
| 6 | Дублирование `CommentSearchDTO` и `CommentSearchRqDTOv1` (+ два идентичных маппера) | Марина, Игорь |
| 7 | Нет characterization-тестов на permission filtering | Марина, Дмитрий |
| 8 | `CommentSearchService` не имеет `@LogExecutionTime`/`@Slf4j` (нарушение консистентности с `AttachmentSearchService`) | Игорь |

### Главные разногласия (разрешены в Раунде 2)

| # | Спор | Разрешение |
|---|---|---|
| A | Игорь APPROVE vs остальные REQUEST CHANGES | Игорь смотрел на архитектуру (паттерн соблюдён), остальные — на конкретные баги. **Решение: REQUEST CHANGES подтверждён — архитектурная зрелость не отменяет production-багов.** |
| B | Марина: "security regression в `twinSpecOnly`" | **Опровергнуто фактами:** grep по кодовой базе не нашёл других мест, использующих `TwinCommentEntity.Fields.twin` для спецификаций. Переименование `twin` → `twinSpecOnly` безопасно на уровне кода. Гипотеза снята. Но **характеризации тесты по-прежнему нужны**. |
| C | Дмитрий/Тимур: "нужно `@Transactional(readOnly=true)`" | **Ослаблено:** `AttachmentSearchService` — эталон паттерна — не имеет этой аннотации. Паттерн в `SearchService`'ах в проекте отсутствует. Это nice-to-have improvement, не блокер. |
| D | Дмитрий: "включить virtual threads" | **Не блокер:** virtual threads не включены нигде в проекте. Это проектное решение, не PR-специфичное. |
| E | Олег: "DOMAIN_TWINS_VIEW_ALL обходит BA isolation — критично" | **Подтверждено как design decision**, требует ADR и явной документации. Не блокер merge, но требуется отдельный тикет. |

---

## Раунд 2 — Столкновение (ключевые моменты)

### Марина vs Игорь: "архитектура vs баги"

**Марина:** «Игорь, ты говоришь APPROVE, но у нас NPE в `beforeCollectionConversion` на пустом результате. Это production crash в первый же день».

**Игорь:** «Архитектурно паттерн `EntitySearchService<S,E,SF,GF>` соблюдён идеально — 5 предыдущих эпизодов (#1014, #1017, #1020, #1025, refactor Count API) привели к зрелой абстракции. CommentSearchService — чистое применение».

**Навигатор:** «Игорь прав про архитектуру. Но NPE — это не архитектурный вопрос, это конкретный баг. Архитектурная зрелость не отменяет необходимости фиксов. **Решение: REQUEST CHANGES**».

### Марина C2 опровергнута данными

**Марина (Раунд 1):** «Переименование `twin` → `twinSpecOnly` могло сломать permission-фильтр — security-sensitive change без теста».

**Навигатор (проверка):** grep по кодовой базе показал — НЕТ других мест, использующих `TwinCommentEntity.Fields.twin` (без суффикса) в спецификациях. Старый код в `CommentService` полностью удалён, новый `CommentSearchService` использует `twinSpecOnly` корректно. **Гипотеза C2 снята**.

**Марина:** «Принимаю. Но characterization-тесты всё равно нужны — переименование поля в reflection-based коде хрупкое».

### Дмитрий vs проект: virtual threads

**Дмитрий:** «Spring Boot 3.5 + Java 21 без virtual threads — это преступление против производительности».

**Навигатор:** Virtual threads не включены нигде в проекте (`spring.threads.virtual.enabled` отсутствует в `application*.properties`). Это решение на уровне проекта, не PR. **Не блокер для этого merge** — но конструктивное замечание для отдельного тикета.

### Тимур и Виктор: индексы — блокер

**Тимур:** «Ветка добавляет 3 новых API, которые подразумевают query patterns, для которых в БД нет ни одного соответствующего индекса. Я не дам APPROVE без миграции».

**Виктор:** «Согласен. `ORDER BY created_at` без индекса = Sort на каждом запросе. `LIKE '%text%'` без pg_trgm = Seq Scan + CPU regex. Без миграции — деградация production при росте данных».

**Игорь:** «Индексы можно добавить отдельной миграцией в main после merge — это инфраструктурный вопрос».

**Навигатор:** «Индексы **существенно эксплуатируются** новыми API (sort по `createdAt`, `twinName`, `authorUserName`; count с GROUP BY `twin_id`). По мнению DBA и performance-инженера — это часть этого PR, не отдельный тикет. **Блокер для merge** — должна быть миграция в той же ветке или параллельном PR'е, который merge'ится одновременно».

### Олег vs проект: audit logging

**Олег:** «Для multi-tenant SaaS отсутствие audit logging на `/count/v1` и `/search/v2` — недопустимо. NIST SP 800-92».

**Навигатор:** «Audit logging не реализован ни в одном другом SearchController в проекте (TwinSearchController, AttachmentSearchController — проверено). Требовать его именно в этом PR — нарушать консистентность. **Не блокер**, но отдельный тикет на audit infrastructure для всех search endpoints».

---

## Финальная позиция

### **REQUEST CHANGES — merge невозможен без фиксов блокеров**

**Архитектурно решение качественное** (Игорь прав): чистое применение сложившегося паттерна `EntitySearchService`, единообразие с `AttachmentSearchService`, правильное deprecation v1 endpoint. Но это не освобождает от production-багов.

---

## Блокеры (Critical — обязательны до merge)

### B1. NPE в `CommentCountRestDTOMapper.beforeCollectionConversion`
**Файл:** `core/src/main/java/org/twins/core/mappers/rest/comment/CommentCountRestDTOMapper.java:60-65`

```java
var entities = srcCollection.stream().map(CountResult::getEntity).toList();
var someCount = srcCollection.iterator().next();  // ← NoSuchElementException на пустой коллекции
```

Любой запрос count, возвращающий 0 групп (последняя страница пагинации, пустой фильтр) роняет endpoint. Также: при `groupFields=null/empty` `entity` будет null — `loadUser(List.of(null))` → NPE внутри `userService.load`.

**Fix:** добавить guard в начале метода:
```java
if (srcCollection.isEmpty()) return;
```
И отдельно проверить, что `entity != null` в каждой строке перед `loadUser/loadTwin`.

### B2. LIKE wildcard injection в `checkFieldLikeIn`
**Файл:** `core/src/main/java/org/twins/core/dao/specifications/CommonSpecification.java:554-567`

```java
Predicate predicate = cb.like(cb.lower(...), name.toLowerCase(), escapeChar);
```

`escapeChar` передаётся, но **входная строка `name` не экранируется** — `%` и `_` работают как wildcards. Клиент может прислать `textLikeList=["%"]` и получить dump всех comments. Это LIKE injection (CWE-89-подобная).

**Fix:** экранировать вход перед `cb.like`:
```java
String escaped = name.replaceAll("[\\\\%_]", "\\\\$0");
```
Или использовать `EscapeCharacter.DEFAULT` из Spring Data JPA.

### B3. Нет `@Size` на коллекциях в DTO → DoS через IN-clause explosion
**Файлы:** `CommentSearchDTO.java`, `CommentSearchRqDTOv1.java`

`Set<UUID> twinIdList`, `idList`, `createdByUserIdList` — без ограничения размера. 100 000 UUID → PostgreSQL упадёт по лимиту параметров (65535) или OOM.

**Fix:** на каждое collection-поле:
```java
@Size(max = 1000)
private Set<UUID> twinIdList;
```

### B4. Нет миграции с индексами под новые query patterns
**Должна быть миграция в этой ветке (или параллельном merge'имом PR):**

```sql
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- Sort по умолчанию (default CommentSortField.createdAt)
CREATE INDEX IF NOT EXISTS idx_twin_comment_created_at
    ON twin_comment (created_at DESC);

-- Sort по changedAt
CREATE INDEX IF NOT EXISTS idx_twin_comment_changed_at
    ON twin_comment (changed_at DESC);

-- Sort по authorUserName (через JOIN user)
CREATE INDEX IF NOT EXISTS idx_user_name ON "user" (name);

-- Sort по twinName (через JOIN twin)
CREATE INDEX IF NOT EXISTS idx_twin_name ON twin (name);

-- LIKE %text% (если textLikeList используется в проде)
CREATE INDEX IF NOT EXISTS idx_twin_comment_text_trgm
    ON twin_comment USING GIN (text gin_trgm_ops);

-- Covering для count grouped by twinId
CREATE INDEX IF NOT EXISTS idx_twin_comment_twin_id_created_at
    ON twin_comment (twin_id, created_at DESC);

ANALYZE twin_comment;
```

**Обоснование:** 4 из 6 экспертов независимо указали на это. Без индексов `ORDER BY created_at` = Sort node на каждом запросе, `LIKE '%text%'` = Seq Scan, sort по `twinName/authorUserName` = filesort.

---

## High — исправить до merge или fast-follow (1-2 дня)

### H1. Нет тестов
0 тестов в `core/src/test/java/**/comment/**`. Security-sensitive refactoring (переименование поля `twin` → `twinSpecOnly`) без characterization-теста — риск.

**Минимум:**
- Integration test на `CommentCountController` с пустым результатом (покрыть B1).
- Unit test на `CommentSearchService.createFilterSpecification` с permission check (обе ветки: с/без `DOMAIN_TWINS_VIEW_ALL`).
- Test на LIKE injection (покрыть B2): `textLikeList=["%"]` должен вернуть то же, что пустой фильтр, не dump всех записей.

### H2. Удалить/депрекейтить непагинированный overload `countByGroupFields`
**Файл:** `core/src/main/java/org/twins/core/service/EntitySearchService.java:75-84`

Метод публичный, без лимита, без пагинации → готовый DoS-вектор. В текущей ветке не вызывается, но торчит как публичный API.

**Fix:** `@Deprecated` + javadoc warning, либо ограничение на максимальное число групп.

### H3. `@Slf4j` + `@LogExecutionTime` на `CommentSearchService`
**Файл:** `core/src/main/java/org/twins/core/service/comment/CommentSearchService.java`

Эталон паттерна `AttachmentSearchService` имеет:
```java
@Slf4j
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
```

CommentSearchService — нет. Нарушение консистентности. Покрытие тяжёлых запросов логированием отсутствует.

### H4. Убрать избыточный `@Lazy` на классе `CommentSearchService`
Нет циклической зависимости — никто не инжектит CommentSearchService обратно в его зависимости. `@Lazy` создаёт ложный сигнал «здесь цикл».

### H5. Hard cap на offset/limit в `SimplePagination`
`SimplePagination.ALL` = `Integer.MAX_VALUE` → OOM risk при `count` API. Минимум: clamp limit на уровне контроллеров (500 для search, 100 для count).

---

## Medium — fast-follow (1-2 недели)

### M1. Дублирование DTO и мапперов
`CommentSearchRqDTOv1` ≡ `CommentSearchDTO` по полям. `CommentSearchRqRestDTOMapper` ≡ `CommentSearchDTORestDTOMapper` по логике.

**Fix:** `CommentSearchRqDTOv1 extends CommentSearchDTO` (после удаления deprecated v1) или generic-базовый маппер.

### M2. N+1 на `getTwin().getTwinClass()` в `CommentActionService.loadCommentActions(Collection)`
**Файл:** `core/src/main/java/org/twins/core/service/comment/CommentActionService.java:195`

```java
twinClassEntity = twinComment.getTwin().getTwinClass();  // LAZY fetch per comment
```

На 50 комментариев с 10 уникальными twin → 10 SELECT twin_class. Решение: bulk-load twinClass в `TwinService.load` или `@BatchSize(size=50)` на `TwinEntity.twinClass`.

### M3. Документировать `DOMAIN_TWINS_VIEW_ALL` semantics
Permission обходит BA-isolation внутри domain. Нужен ADR + явное role-assignment policy + логирование использования.

### M4. CORS allowlist
`@CrossOrigin(origins = "*", maxAge = 3600)` на private endpoints — заменить `"*"` на явный список доверенных origins из конфига.

### M5. Squash двух коммитов
Оба коммита "TWINS-840: comment sort/group APIs" — нарушение Conventional Commits. Объединить с одним осмысленным сообщением.

### M6. Rate limiting на `/count/v1`
Дорогая операция (3 SQL, GROUP BY). Минимум 10 req/min per user, 60 req/min per BA. Либо через API gateway, либо Bucket4j в приложении.

---

## Low — nice-to-have

- L1. Javadoc/`@Schema` на enums `CommentSortField`, `CommentGroupField`.
- L2. `Collections.EMPTY_SET` → `Collections.emptySet()` в `CommentActionService.java:66`.
- L3. Документировать в Swagger, что `groupFields=null` → общий count.
- L4. `@Transactional(readOnly = true)` на `search/count*` (не нарушает паттерн — это improvement).
- L5. Включить virtual threads на уровне проекта (отдельный тикет, не этого PR).
- L6. Audit logging для search endpoints (отдельный тикет на всю search-инфраструктуру).
- L7. Sunset date для `/private/comment/search/v1` (создать тикет).
- L8. `countDistinctMultiple` в `CountQueryExecutor:141` (`//todo think over, this is not good idea to load records in memory`) — рефакторить на SQL-level count.

---

## Что хорошего в PR

- ✅ Архитектурный паттерн `EntitySearchService<S,E,SF,GF>` применён чисто, консистентно с другими SearchService.
- ✅ Deprecation v1 endpoint сделан правильно (явная аннотация, документация).
- ✅ Multi-tenant isolation работает корректно (verified через код specifications).
- ✅ Mass assignment protection через Bean-мапперы, нет прямого доступа к entity.
- ✅ Pagination реализована через стандартный `SimplePagination`.
- ✅ Контроллеры минимальные — вся логика в сервисах.
- ✅ Permission checks встроены в specification.
- ✅ Mapper context pattern — узнаваемый, единый с остальной кодовой базой.
- ✅ Большой рефакторинг (CommentService → CommentSearchService) идёт в правильном направлении.

---

## План действий

### До merge (минимум)
1. **B1** — пофиксить NPE (15 минут).
2. **B2** — пофиксить LIKE injection в `CommonSpecification.checkFieldLikeIn` (30 минут + тест).
3. **B3** — добавить `@Size` на коллекции в DTO (20 минут).
4. **B4** — миграция с индексами (1 час + проверка на стейдже).
5. **H1** — минимальный набор тестов (B1+B2+B3+permission check) — 2-3 часа.
6. **H3** — `@Slf4j` + `@LogExecutionTime` (5 минут).

### В том же спринте (fast-follow)
7. **H2** — депрекейтить непагинированный overload.
8. **H4** — убрать `@Lazy` с класса.
9. **H5** — hard cap pagination.
10. **M5** — squash коммитов.

### Отдельные тикеты
- M1, M2, M3, M4, M6, L1-L8.

---

## Top-3 риска (если смержить как есть)

1. **Production crash** на count API при пустом результате (B1) — первый же клиент, ищущий последнюю страницу, упадёт.
2. **LIKE injection** (B2) — клиент может сдампить все comments через `textLikeList=["%"]`, что в multi-tenant = data leak.
3. **Performance degradation при росте данных** (B4) — без индексов API будет работать сейчас, но при достижении 1M+ comments sort + LIKE станут секундными.

## Top-3 рекомендации

1. **Миграция с индексами обязательна в этом PR** (или параллельном, merge'имом одновременно).
2. **Characterization-тесты на permission filtering** — это security-sensitive refactor, тесты не обсуждаются.
3. **Squash коммитов в один с conventional-commit сообщением** — текущая история бесполезна для `git log`.

---

## Ключевые источники

- [OWASP API Security Top 10:2025 — A01 Broken Access Control](https://owasp.org/Top10/2025/A01_2025-Broken_Access_Control/)
- [OWASP Multi-Tenant Security Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Multi_Tenant_Security_Cheat_Sheet.html)
- [N+1 Problem in Hibernate — Baeldung](https://www.baeldung.com/spring-hibernate-n1-problem)
- [Spring Data JPA Specification — Vlad Mihalcea](https://vladmihalcea.com/spring-data-jpa-specification/)
- [Pagination with an OFFSET is Better Without OFFSET — Franck Pachot](https://dev.to/franckpachot/pagination-with-an-offset-is-better-without-offset-5fah)
- [Tips for Tuning Postgres LIKE & ILIKE Queries via pg_trgm](https://techcommunity.microsoft.com/blog/adforpostgresql/tips-for-tuning-postgres-like--ilike-queries-via-pg-trgm-on-azure/4069179)
- [Spring Boot Red Flags — Stackademic](https://blog.stackademic.com/spring-boot-red-flags-13-things-you-should-never-do-e8a2474b8560)
- [API Versioning Best Practices — Gravitee](https://www.gravitee.io/blog/api-versioning-best-practices)
- [The Hidden Cost of COUNT(*) in Spring Boot Pagination](https://blog.stackademic.com/the-hidden-cost-of-count-in-spring-boot-pagination-and-how-to-fix-it-2e0a39bf8d90)

---

## Полные протоколы Раунда 1 (по экспертам)

Подробные отчёты каждого эксперта с query plan analysis, STRIDE threat model, N+1 audit, чек-листами антипаттернов сохранены в контексте сессии (не дублируются в файл).
