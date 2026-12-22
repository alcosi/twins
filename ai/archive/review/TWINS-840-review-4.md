# Протокол экспертной панели

**Дата:** 2026-06-05
**Задача:** Ревью коммита 7f5a13a2 — "TWINS-840: twin status search"
**Тип:** Код-ревью

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор
- **Марина «Скальпель»** — Критик / Devil's Advocate
- **Игорь «Телескоп»** — Системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot архитектор — *Причина: Spring Boot 3.5, JPA, Service Layer рефакторинг*
- **Тимур «Индекс»** — Data Engineer/DBA — *Причина: GROUP BY queries, JPA Criteria, query optimization*
- **Олег «Замок»** — Security-архитектор — *Причина: input validation, tenant isolation, API security*

---

## Исследовательская база

### Ключевые источники
1. [Spring Data JPA Specification Using Generics](https://blog.stackademic.com/spring-jpa-specification-using-generics-to-implement-dynamic-queries-55a766a91280) — *Использовал: Дмитрий, Игорь*
2. [Spring Data JPA #1858: count ignores GROUP BY](https://github.com/spring-projects/spring-data-jpa/issues/1858) — *Использовал: Тимур, Марина*
3. [Spring Data JPA #2361: Pagination broken with groupBy](https://github.com/spring-projects/spring-data-jpa/issues/2361) — *Использовал: Игорь, Дмитрий*
4. [OWASP API Security Project](https://owasp.org/www-project-api-security/) — *Использовал: Олег*
5. [Spring Data JPA Specifications and SQL Injection](https://stackoverflow.com/questions/51508896/spring-data-jpa-specifications-and-sql-injection) — *Использовал: Олег*
6. [Oracle Java 24: Safe Casting with instanceof and switch](https://docs.oracle.com/en/java/javase/24/language/safe-casting-instanceof-and-switch.html) — *Использовал: Дмитрий*
7. [PostgreSQL GROUP BY Performance](https://oneuptime.com/blog/post/2026-01-25-postgresql-group-by-performance/view) — *Использовал: Тимур*
8. [Indexing for LIKE Queries in PostgreSQL](https://www.yugabyte.com/blog/postgresql-like-query-performance-variations/) — *Использовал: Тимур*
9. [From Try/Catch Chaos to Clean APIs](https://medium.com/@mohamed.mourad/from-try-catch-chaos-to-clean-apis-global-exception-handling-in-spring-boot-6e82b3314e40) — *Использовал: Дмитрий*
10. [API Versioning in Spring](https://spring.io/blog/2025/09/16/api-versioning-in-spring) — *Использовал: Игорь, Дмитрий*

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель»
**Позиция:** БЛОКИРОВАТЬ — содержит подтверждённые баги
**Найденные проблемы:**
- ClassCastException при group by `type` — `(StatusType) o` в `mapGroupedField()`
- NPE при пустых groupFields в count
- Дублирование loadClass в mapper (batch + individual)
- Wildcard import
- Дублирование DTO TwinStatusSearchDTOv1 = TwinStatusSearchRqDTOv1
**Ключевой вопрос:** Проверены ли другие mapGroupedField реализации на enum-cast?

### Игорь «Телескоп»
**Позиция:** ПРИНЯТЬ С ДОРАБОТКОЙ
**Найденные проблемы:**
- NoSuchElementException в `beforeCollectionConversion()` при пустой коллекции
- Нарушение слоистости: `TwinStatusSearch` (domain) → `TwinStatusEntity` (dao)
- Дублирование мапперов для обратной совместимости
- Отсутствие `@Transactional(readOnly=true)` на count
- Swagger schema для v2 показывает v1 response type
**Ключевой вопрос:** Почему `EntitySearch<E>` параметризуется entity-классом в domain-слое?

### Дмитрий «Бин»
**Позиция:** ПРИНЯТЬ С ДОРАБОТКОЙ — после фикса production-багов
**Найденные проблемы:**
- NoSuchElementException — production-баг (пустая коллекция)
- Null entities в batch load
- Unsafe casts без instanceof/паттерн-матчинга
- Wildcard import
- Дублирование DTO
- Отсутствие `@Valid` на `@RequestBody`
- Код-дублирование try-catch (системная проблема)
- Неявная зависимость от AuthService через базовый класс
**Ключевой вопрос:** Почему нет `@ControllerAdvice` для глобальной обработки исключений?

### Тимур «Индекс»
**Позиция:** ПРИЕМЛЕМО — архитектура верная, проблемы превентивные
**Найденные проблемы:**
- Дублирующиеся LEFT JOIN в I18nSpecification (до 8 вместо 4)
- JOIN на twin_class только для domain-фильтрации
- Отсутствие DISTINCT в CountQueryExecutor
- Нет индекса на `inheritable`
- LIKE '%pattern%' не использует B-tree индекс
**Ключевой вопрос:** Какой паттерн JOIN считать стандартом — `root.join()` или `findOrCreateJoin`?

### Олег «Замок»
**Позиция:** НЕЛЬЗЯ МЕРЖИТЬ — критический дефицит input validation
**Найденные проблемы:**
- Отсутствие @Valid/@Size на всех DTO (OWASP API4)
- Семантическая LIKE-инъекция (wildcard bypass)
- Отсутствие длины строк в LIKE-полях
- Generic catch(Exception) — маскирует аномалии
- Отсутствие audit-логирования на count endpoint
**Ключевой вопрос:** Почему `BulkheadFilter` не защищает от oversized коллекций в одном запросе?

### Точки напряжения (выявлены Навигатором)
1. **Enum-cast баг** — Марина утверждает 100% воспроизводимость ClassCastException, другие эксперты тоже нашли unsafe casts
2. **Input validation** — Олег считает блокером, другие — нет (системная проблема)
3. **NoSuchElementException** — Игорь и Дмитрий сошлись: production-баг
4. **i18n JOIN дублирование** — Тимур единственный акцентирует, системная проблема I18nSpecification

---

## Раунд 2 — Столкновение

### Повестка
1. Enum-cast баг — подтвердить или опровергнуть
2. Input validation — блокер или follow-up?
3. NoSuchElementException — приоритет фикса
4. i18n JOIN дублирование — масштаб проблемы

### Подтверждение enum-cast бага

**Исследование кодовой базы подтвердило баг:**
- `TwinStatusEntity.type` аннотирован `@Enumerated(EnumType.STRING)` — JPA хранит как VARCHAR
- `CountQueryExecutor` использует `CriteriaQuery<Object[]>` — GROUP BY возвращает String
- `mapGroupedField()`: `case type -> entity.setType((StatusType) o)` — каст String→StatusType = ClassCastException
- `TwinClassEntity.ownerType` использует `@Convert` (не `@Enumerated`) — поэтому в TwinClass проблем нет
- Другие реализации `mapGroupedField` (TwinSearch, TwinClass) не имеют enum-полей в GROUP BY — баг уникален для TwinStatus

### Input validation дискуссия

**Олег:** "Отсутствие @Valid — OWASP API4, нельзя мержить."
**Дмитрий:** "В проекте НИ ОДИН search DTO не имеет @Size. Делать исключение для этого коммита — непоследовательно."
**Марина:** "Поддерживаю Дмитрия. BulkheadFilter снижает поверхность атаки."
**Тимур:** "При текущих объёмах — не crash, degradation. Согласен на follow-up."

**Компромисс:** Не блокер мержа, обязательный P1 follow-up тикет на ВСЕ search DTO.

### Статус разногласий
- **Консенсус:** enum-cast баг — подтверждён, нужен фикс; NoSuchElementException — блокер
- **Компромисс:** input validation — не блокер, P1 follow-up
- **Раскол:** i18n JOIN дублирование — Тимур считает важным, другие согласны на follow-up

---

## Раунд 3 — Углубление

### Фокус: i18n JOIN дублирование + системные паттерны

**Тимур:** "При nameLike + nameNotLike создаётся 4 LEFT JOIN вместо 2. На ~1000 записей незаметно, но при росте — деградация."
**Марина:** "Это проблема I18nSpecification, не этого коммита. Фиксить нужно централизованно."
**Игорь:** "Заведём тикет на рефакторинг I18nSpecification."

**Относительно DISTINCT в CountQueryExecutor:**
**Тимур:** "При текущей модели данных дублирование маловероятно, но `query.distinct(true)` — одна строка страховки."
**Дмитрий:** "Согласен, дешёвая защита."

### Статус
- i18n JOIN — системный техдолг, P2 follow-up
- DISTINCT в CountQueryExecutor — желательно добавить

---

## Quality Gates

- [x] Все 5 экспертов высказались
- [x] Марина нашла контраргументы: оспорила приоритет input validation, подтвердила enum-cast баг через Pre-Mortem
- [x] Антипаттерны проверены: Java (10/10 проверено), Data (10/10), Security (7/10 применимо)
- [x] Рекомендации конкретные: pattern matching, guard checks, @Valid, DISTINCT
- [x] Риски с mitigation strategies
- [x] Источники с URL: 10+
- [x] Разногласия документированы

---

## Синтез

### Ключевые выводы

1. **Архитектурное направление верное** — унификация через `EntitySearchService<S,E,SF,GF>` правильный шаг, согласованный с предыдущим коммитом 21610f8c6.

2. **Подтверждён production-баг**: `(StatusType) o` в `mapGroupedField()` вызовет ClassCastException при group by `type`, т.к. CriteriaQuery возвращает String для `@Enumerated(EnumType.STRING)`.

3. **Подтверждён potential-баг**: `srcCollection.iterator().next()` без `hasNext()` в `TwinStatusCountRestDTOMapper.beforeCollectionConversion()` — NoSuchElementException при пустом результате GROUP BY.

4. **Domain isolation не нарушена** — перенос AuthService в базовый класс корректен, `domainId` берётся из auth-контекста, пользователь не может подменить.

5. **Input validation — системный техдолг** — не специфичен для этого коммита, требует P1 follow-up на все search DTO.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Файл |
|---|-------------|-----------|-------------|------|
| 1 | Исправить enum-cast в `mapGroupedField()` — String→enum конвертация | **Критический** | ClassCastException при group by type | `TwinStatusSearchService.java:107` |
| 2 | Добавить guard в `beforeCollectionConversion()` — isEmpty() + фильтрация null | **Критический** | NoSuchElementException/NPE | `TwinStatusCountRestDTOMapper.java:48` |
| 3 | Убрать дублирующий `loadClass` в `map()` — batch достаточен | **Высокий** | Лишние SQL-запросы | `TwinStatusCountRestDTOMapper.java:39-41` |
| 4 | Заменить unsafe casts на pattern matching (Java 21) | **Высокий** | Защита от регрессии | `TwinStatusSearchService.java:107` |
| 5 | Добавить @Valid + @Size на все search DTO | **Высокий** (follow-up) | OWASP API4, DoS через oversized коллекции | Все DTO |
| 6 | Заменить wildcard import на конкретные | **Средний** | Читаемость при ревью | `TwinStatusSearchController.java:26` |
| 7 | Добавить DISTINCT в CountQueryExecutor | **Средний** | Защита от неверного COUNT | `CountQueryExecutor.java` |
| 8 | Рефакторинг I18nSpecification — переиспользование JOIN | **Средний** (follow-up) | Дублирующиеся LEFT JOIN | `I18nSpecification.java` |
| 9 | Добавить индекс на `inheritable` | **Низкий** | GROUP BY без индексной поддержки | Migration |
| 10 | Завести тикет на удаление deprecated v1 endpoint | **Низкий** | Техдолг без timeline | — |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation |
|------|------------|---------|------------|
| Enum-cast crash при group by `type` | Высокая (100% при использовании) | 500 ошибка | Исправить `mapGroupedField` |
| NoSuchElementException при пустом count | Средняя | 500 ошибка | Guard в `beforeCollectionConversion` |
| DoS через oversized коллекции в DTO | Средняя | PostgreSQL degradation | @Size + @Valid (follow-up) |
| Некорректный COUNT при дублирующихся i18n JOIN | Низкая | Неверный бизнес-результат | DISTINCT (follow-up) |
| Деградация при росте twin_status | Низкая | Медленные запросы | Индексы, pg_trgm (follow-up) |

### Инсайты

1. `TwinClassEntity.ownerType` использует `@Convert`, а не `@Enumerated` — поэтому в TwinClassSearchService проблем нет. Команда уже знает об этом паттерне, но не применила к StatusType.
2. `I18nSpecification` имеет два паттерна JOIN: `root.join()` (старый) и `findOrCreateJoin` (новый) — техдолг, который стоит унифицировать.
3. `BulkheadFilter` обеспечивает rate limiting на уровне запросов, но не на уровне "тяжести" запроса — архитектурный gap.
4. В проекте нет `@ControllerAdvice` — все контроллеры используют ручной try-catch. Это сознательный выбор, но каждый новый endpoint усугубляет техдолг.

### Нерешённые разногласия

- Олег считает input validation блокером мержа, остальные — нет. Компромисс: обязательный P1 follow-up.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** Коммит содержит минимум два подтверждённых бага (enum-cast + NPE). После фикса `mapGroupedField` и `beforeCollectionConversion` — можно мержить. Deprecated v1 endpoint нужен план удаления.
- **Игорь «Телескоп»:** Архитектурно правильное направление. Основные проблемы — enum-cast и empty collection guard. После фикса — одобряю.
- **Дмитрий «Бин»:** Код использует Java 21, но не использует pattern matching. Исправить unsafe casts, добавить guards — и можно мержить. @Valid — на следующий спринт.
- **Тимур «Индекс»:** Query patterns в целом корректны. Индекс на `inheritable` и pg_trgm — на будущее. После фикса enum-cast и NPE — одобряю.
- **Олег «Замок»:** Domain isolation не нарушена. Input validation — обязательный P1 follow-up, не блокер. После фикса enum-cast + NPE — можно мержить.

---

## Источники

1. [Spring Data JPA Specification Using Generics](https://blog.stackademic.com/spring-jpa-specification-using-generics-to-implement-dynamic-queries-55a766a91280)
2. [Spring Data JPA #1858: count ignores GROUP BY](https://github.com/spring-projects/spring-data-jpa/issues/1858)
3. [Spring Data JPA #2361: Pagination broken with groupBy](https://github.com/spring-projects/spring-data-jpa/issues/2361)
4. [OWASP API Security Project](https://owasp.org/www-project-api-security/)
5. [OWASP Top 10:2025 Introduction](https://owasp.org/Top10/2025/0x00_2025-Introduction/)
6. [Spring Boot Security Best Practices — Snyk](https://snyk.io/blog/spring-boot-security-best-practices/)
7. [Spring Data JPA Specifications and SQL Injection — StackOverflow](https://stackoverflow.com/questions/51508896/spring-data-jpa-specifications-and-sql-injection)
8. [Oracle Java 24: Safe Casting with instanceof and switch](https://docs.oracle.com/en/java/javase/24/language/safe-casting-instanceof-and-switch.html)
9. [PostgreSQL GROUP BY Performance](https://oneuptime.com/blog/post/2026-01-25-postgresql-group-by-performance/view)
10. [Indexing for LIKE Queries in PostgreSQL](https://www.yugabyte.com/blog/postgresql-like-query-performance-variations/)
11. [From Try/Catch Chaos to Clean APIs](https://medium.com/@mohamed.mourad/from-try-catch-chaos-to-clean-apis-global-exception-handling-in-spring-boot-6e82b3314e40)
12. [API Versioning in Spring](https://spring.io/blog/2025/09/16/api-versioning-in-spring)
13. [Baeldung: Unchecked Cast Warning](https://www.baeldung.com/java-warning-unchecked-cast)
14. [NIST SP 800-207 — Zero Trust Architecture](https://nvlpubs.nist.gov/nistpubs/specialpublications/NIST.SP.800-207.pdf)
15. [JPA Specifications with Group By Aggregation](https://artur.rocks/jpa-specifications-with-group-by-aggregation/)

---

*Протокол сгенерирован навыком «Экспертная панель»*
