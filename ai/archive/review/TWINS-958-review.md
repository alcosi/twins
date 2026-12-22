# Протокол экспертной панели

**Дата:** 2026-12-02
**Задача:** Code review ветки TWINS-958 перед мержем в main (configured search для twin_status + рефакторинг GroupConfiguredRqDTOv1)
**Тип:** Код-ревью
**Цель ревью:** коммит `b545d745b`, `git diff main..HEAD` — 30 файлов, +650/−65

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор (работал в основном контексте)
- **Марина «Скальпель»** — Критик / Devil's Advocate — *стресс-тест дифа, поиск недоделок и нарушений конвенций*
- **Игорь «Телескоп»** — Системный аналитик — *зависимости, контрактная стабильность JSON/Swagger/TypeScript, константные ряды*

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot — *причина: весь диф — Java-код (DAO, сервисы, контроллеры, DTO, featurer)*
- **Тимур «Индекс»** — PostgreSQL/DBA — *причина: новая backlog-миграция, схема/индексы/FK/seed, проверка на живой БД*
- **Олег «Замок»** — Security — *причина: 3 новых REST-эндпоинта, доменная изоляция, BOLA/IDOR на searchId*

---

## Исследовательская база

### Ключевые источники
1. OWASP API Security Top 10 2023, API1 — Broken Object Level Authorization — https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/ — *Олег*
2. OWASP IDOR / A01 Broken Access Control — https://owasp.org/www-community/attacks/insecure_direct_object_reference , https://top10.owasp.org/2021/A01_2021-Broken_Access_Control/ — *Олег*
3. Spring method security (class-level annotations, self-invocation) — https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html , https://www.baeldung.com/spring-security-method-security — *Олег*
4. ORDER BY injection / whitelist через enum — https://www.baeldung.com/sql-injection , https://jdriven.com/blog/2017/10/sql-injection-prepared-statement-not-enough — *Олег*
5. Red Gate — Flyway Validate / duplicate version fail-fast — https://www.red-gate.com/hub/product-learning/flyway/flyways-validate-command-explained-simply/ , https://github.com/flyway/flyway/issues/3335 , https://github.com/flyway/flyway/issues/96 — *Игорь, Тимур, Марина*
6. PostgreSQL hstore docs + hstore vs jsonb — https://www.postgresql.org/docs/current/hstore.html , https://www.citusdata.com/blog/2016/07/14/choosing-nosql-hstore-json-jsonb/ — *Тимур*
7. FK index coverage (PostgreSQL не индексирует child-side FK автоматически) — https://encore.dev/articles/postgres-foreign-key-indexes , https://db-blog.web.cern.ch/blog/franck-pachot/2018-09-unindexed-foreign-keys-oracle-and-postgresql — *Тимур*
8. ON DELETE CASCADE vs RESTRICT — https://www.postgresql.org/docs/current/ddl-constraints.html , https://dev.to/tbson87/on-delete-set-null-vs-cascade-vs-restrict-in-postgresql-which-to-use-1n6l — *Тимур*
9. Lombok @EqualsAndHashCode callSuper при наследовании — https://www.baeldung.com/java-lombok-equalsandhashcode , https://projectlombok.org/features/EqualsAndHashCode , https://stackoverflow.com/questions/28175013 — *Дмитрий*
10. Offset/keyset пагинация Spring Data JPA — https://thorben-janssen.com/offset-and-keyset-pagination-with-spring-data-jpa/ , https://thorben-janssen.com/pagination-jpa-hibernate/ — *Дмитрий*
11. OpenAPI inheritance/allOf + Jackson flatten inherited properties — https://swagger.io/docs/specification/v3_0/data-models/inheritance-and-polymorphism/ , https://github.com/FasterXML/jackson-databind/issues/1608 , https://apisyouwonthate.com/blog/breaking-change-detection-in-openapi/ — *Дмитрий, Игорь, Марина*
12. Детерминированные id для seed-данных — https://milanjovanovic.tech/blog/seeding-data-ef-core , https://shimul.dev/en/blog/uuid5_idempotency/ — *Игорь*

### Ключевые факты из исследования
- Duplicate versioned migration фейлит Flyway на validate до применения; в проекте backlog НЕ входит в `spring.flyway.locations` (default `classpath:db/migration`, application.properties:70-71) → дубликаты инертны до релизной перенумерации.
- Jackson сериализует унаследованные поля «плоско»; перенос sort/sortDirection в родителя не меняет JSON-контракт; springdoc строит схему по цепочке наследования, `@Schema(name=...)` неизменён.
- PostgreSQL не создаёт индекс на child-side FK автоматически — правило «индекс на каждый FK» обязательно; в миграции покрытие 4/4.
- OWASP BOLA: tenant из серверной сессии, object-level check на каждый запрос — в дифе реализовано двумя контурами (см. анализ Олега).

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель»
**Позиция:** Мержить (по существу approve). Компилируется (`:twins-core:compileJava` exit 0), SQL прогнан на локальной PG в rolled-back транзакции, построчное соответствие эталону twin_comment/data_list_option, копипаст-остатков нет.
**Найденные нарушения:** 6 миноров — коммит под чужим тикетом (TWINS-957 вместо TWINS-958); ренеймы backlog СОЗДАЛИ 2 пары дубликатов версий; naming `statusSorterFeaturerId` vs шаблон `commentSorterFeaturerId`; рассинхрон description featurer_type 62 SQL↔аннотация; GroupConfiguredRqDTOv1 не задокументирован; test gap (narrowing-тест).
**Ключевой вопрос:** ренеймы TWINS-957 `.03/.04→.01/.02` — новая конвенция «per-ticket с .01» или ошибка?

### Игорь «Телескоп»
**Позиция:** Мержить с правками (обе — МИНОРы, могут идти follow-up). Контрактная стабильность рефакторинга подтверждена (Jackson/springdoc/TS-генератор), константные ряды чистые (featurer 61/62/6101/6201, UNLIMITED 001..007), все @SearchFilter-поля покрыты generic-сканом.
**Найденные риски:** 3 минора — устаревший счётчик «five» в docs/architecture/configured_search_architecture.md:98; дубликаты версий backlog; хрупкость TS-генератора к промежуточным предкам вне dto/rest (характеристика инфры, не дефект).
**Ключевой вопрос:** consumer (face/permission) для twin_status_search планируется в scope или таблицы сознательно API-first?

### Дмитрий «Бин»
**Позиция:** Мержить. «Учебниковый пример следования шаблону»: N+1 нет (предикаты одним bulk-запросом, ~4 запроса на вызов), валидация и права на месте, цепочка equals/hashCode корректна, @Transactional отсутствует и это правильно (read-only), миграция по всем SQL-конвенциям.
**Найденные антипаттерны:** 4 минора — дубликаты backlog-версий; logNormal vs logShort разнобой с эталоном; отсутствие SpecOnly на domain_id в header-entity (дрейф всего семейства, не новый дефект); отсутствие тестов на новый configured search. Наблюдение: недетерминированный порядок предикатов (findByTwinStatusSearchId без ORDER BY — как у эталонов).
**Ключевой вопрос:** стоит ли заводить задачу на кэширование header+predicates (−2 запроса на configured-hit)?

### Тимур «Индекс»
**Позиция:** Мержить. Схема — точная копия новейшего эталона V1.4.394.03 (comment): FK inline, IF NOT EXISTS, индексы 4/4 на FK, hstore, CASCADE/RESTRICT осмысленно, детерминированный seed `...0014-...007` совпадает с SystemIds, featurer id чистые (живая БД: max featurer_type=62, max featurer=6201), `\d` на живом PG подтверждает исполняемость.
**Найденные антипаттерны:** 1 минор — дубликаты backlog-версий (созданы ренеймами ветки; инертно до релиза, хронология 953/957 инвертирована).
**Ключевой вопрос:** релизная перенумерация учитывает обе пары дубликатов? Не убрать ли их уже в ветке?

### Олег «Замок»
**Позиция:** Мержить. Threat-модель по STRIDE пройдена: BOLA на searchId закрыта двумя контурами (isEntityReadDenied через checkDomainAccessDenied + скоупинг результата по domainId звонящего из ApiUser), UNLIMITED-шорткат происходит до чтения строки и не даёт привилегий сверх free-search, whitelist sort/group через enum, featurer-выбор только серверный, narrow restriction-only (@SearchFilter scan: narrowSet ⊆ main, Ternary, Map<UUID,Boolean>).
**Найденные антипаттерны:** 4 минора — enumeration oracle в statusDetails (baseline); нет @Size на params Map (паритет); validateEntity всегда true (fail-open, не эксплуатируемо без CRUD); нет cap на pagination limit (платформенный baseline).
**Ключевой вопрос:** доменный guard в validateEntity — закладывать сейчас (fail-closed) или при появлении CRUD?

### Точки напряжения (выявлены Навигатором)
1. **Дубликаты backlog-версий** — Игорь/Тимур: «вернуть уникальность в ветке»; Марина: «ренеймы выглядят намеренными, вопрос владельцу процесса»; Дмитрий: «инертно до релиза».
2. **validateEntity fail-open** — Олег: «гард из 5 строк сейчас»; Дмитрий: «YAGNI — CRUD не существует».
3. **Enumeration oracle** — Олег: «унифицировать statusDetails»; Игорь: «baseline платформы, отклонение от семейства хуже».

---

## Раунд 2 — Столкновение

### Повестка (от Навигатора)
Три пересекающихся спора: нумерация backlog, validateEntity-guard, enumeration oracle.

### Дискуссия
**Марина:** Мой контраргумент — трассируемость: коммит `b545d745b` озаглавлен «TWINS-957», контент — TWINS-958. И ренеймы TWINS-957 `.03→.01`, `.04→.02` *уменьшили* уникальность backlog: на main дубликатов не было, ветка их создала.
**Игорь:** Предлагал TWINS-958 → `.03`, но Тимур показал инвертированную хронологию (953 раньше 957) — точечная правка смысла не восстановит, только полный re-sequence. Дешевле не трогать и положиться на установленный процесс перенумерации при релизе. Меняю позицию на «документировать, не чинить».
**Тимур:** Согласен: backlog-позиция не блокер ревью, перенумерация при релизе — установленный процесс. Если ренеймы 957 — осознанная конвенция «per-ticket с .01», дубликаты неизбежны by design; реальный фикс — CI-gate на уникальность версий при переносе в migration/.
**Марина:** Принимаю: вопрос конвенции адресован владельцу процесса, панель его не решит. Фиксируем как нерешённое разногласие + релиз-нота.
**Олег:** По validateEntity: сегодня не эксплуатируемо (CRUD нет, строки только из миграций), но `isDomainAccessDenied(null)` трактует null-домен как «доступен всем» — при появлении CRUD доменный админ создаст общедоступную строку.
**Дмитрий:** Чистый YAGNI. Guard для несуществующего API — спекулятивная сложность. Правильное место — acceptance criteria будущего CRUD-тикета.
**Марина:** Поддерживаю Дмитрия с поправкой: acceptance criteria не живёт, пока не записано. Записываем в протокол как must-have для CRUD-тикета.
**Олег:** Принимаю аргумент паритета и по enumeration oracle тоже — baseline `EntitySecureFindServiceImpl`, UUID-идентификаторы делают перебор нереальным (2^122). Снимаю до «платформенный follow-up, низкий приоритет».

### Статус разногласий (итог Навигатора)
- **Консенсус достигнут:** нумерацию backlog не чиним в ветке (документируем + релиз-нота); validateEntity-guard не вводим (записываем как must-have для будущего CRUD); enumeration oracle — платформенный follow-up.
- **Раскол сохраняется:** конвенция нумерации backlog («per-ticket с .01» vs уникальная последовательность) — вопрос владельцу процесса.
- **Новые вопросы:** нет.

---

## Раунд 3 — Углубление

### Фокус
Какие cheap-правки делать ДО мержа, что — follow-up.

### Дискуссия
**Игорь:** Два doc-фикса стоят минуты и предотвращают дрейф: счётчик «five→six» (docs/architecture/configured_search_architecture.md:98) и абзац про GroupConfiguredRqDTOv1 в docs/conventions/dto_code_convention.md — иначе следующий имплементатор скопирует старый паттерн и разнесёт sort/sortDirection обратно по наследникам.
**Марина:** Плюс выравнивание description featurer_type 62 ('Order twin statuses search' в SQL vs 'Order twin status search' в аннотации TwinStatusSorter.java:10) — если есть sync аннотация→БД, перезапишется inconsistent.
**Дмитрий:** Не против, но оба docs-фикса — уровень «можно в том же PR», merge ради них не задерживать.
**Тимур:** Данных-рисков нет, миграция pre-tested на живом PG. Релизный чек-лист: пункт «разрулить две пары .01/.02».
**Олег:** Критические контуры закрыты; хочу в протоколе пометку «guard в validateEntity обязателен при появлении CRUD».

### Статус
Консенсус: **MERGE с желательными правками** — 3 cheap-фикса рекомендованы (2 docs + 1 description), решение за владельцем ветки; остальное — follow-up.

---

## Quality Gates ✓

- [x] Все выбранные эксперты высказались (5/5)
- [x] Марина «Скальпель» нашла контраргументы: тикет коммита, регрессия уникальности backlog ренеймами, doc-gap рефакторинга GroupConfiguredRqDTOv1, naming-девиации полей entity
- [x] Каждый эксперт использовал свои antipatterns (Дмитрий 15/15, Тимур 15/15, Олег 15/15; Марина/Игорь — проектные чеклисты)
- [x] Рекомендации конкретные (file:line, имена классов, версии файлов)
- [x] Риски с mitigation strategies
- [x] Источники с URL: 25+
- [x] Разногласия документированы

---

## Найденные проблемы в коде

Блокеров и мажоров нет. Консолидированный список (дедупликация по экспертам):

| # | Severity | Проблема | Где | Рекомендация | Кто нашёл |
|---|----------|----------|-----|--------------|-----------|
| 1 | МИНОР | Дубликаты версий backlog: два `V1.4.xxx.01` (TWINS-957 grouping + TWINS-958) и два `V1.4.xxx.02` (TWINS-953 + TWINS-957 filter); созданы ренеймами этой ветки; инертно до релиза (backlog вне Flyway locations) | core/src/main/resources/db/migration_backlog/ | Релиз-нота: перенумеровать при переносе в db/migration/; опционально — CI-gate на уникальность; вопрос конвенции — владельцу процесса | Все 5 |
| 2 | МИНОР | Коммит `b545d745b` озаглавлен «TWINS-957», контент — TWINS-958 | git history | Переименовать PR/коммит при squash | Марина |
| 3 | МИНОР | Устаревший счётчик «All five non-twin implementations» — с twin_status их шесть | docs/architecture/configured_search_architecture.md:98 | «five→six» или формулировка без счётчика (желательно до мержа) | Игорь |
| 4 | МИНОР | GroupConfiguredRqDTOv1 не задокументирован; следующий имплементатор скопирует старый паттерн | docs/conventions/dto_code_convention.md (§3.3/§5.3) | Абзац про новый базовый DTO (желательно до мержа) | Марина |
| 5 | МИНОР | Description featurer_type 62: SQL 'Order twin statuses search' ≠ аннотация 'Order twin status search' | миграция backlog ↔ TwinStatusSorter.java:10 | Выровнять (1 слово, желательно до мержа) | Марина |
| 6 | МИНОР | Naming: `statusSorterFeaturerId`/`statusFinderFeaturerId` vs шаблон `commentSorterFeaturerId` | TwinStatusSearchEntity.java:33-36, TwinStatusSearchPredicateEntity.java:30-33 | Опционально переименовать ради шаблона (follow-up) | Марина |
| 7 | МИНОР | `entity.logNormal()` в isEntityReadDenied vs `logShort()` у comment/user-эталонов — разнобой уже существует среди эталонов (datalist/class используют logNormal) | TwinStatusSearchConfigService.java:44 | Не дефект; наблюдение за семейство | Дмитрий (опровг. Игорь) |
| 8 | МИНОР | validateEntity всегда true — fail-open; `isDomainAccessDenied(null)` трактует null-домен как «доступен всем»; при появлении CRUD доменный админ создаст общедоступную строку | TwinStatusSearchConfigService.java:48-50 | MUST-HAVE для будущего CRUD configured searches: доменный guard (domainId == текущий домен, null только для системной UNLIMITED) | Олег |
| 9 | МИНОР | Enumeration oracle: UUID_UNKNOWN возвращает разный statusDetails для «not found» vs «not allowed in current domain» (baseline платформы, UUID делает перебор нереальным) | EntitySecureFindServiceImpl.java:314-320 → ApiController.java:49,65-67 | Платформенный follow-up (низкий приоритет): унифицировать statusDetails, детали — в серверный лог | Олег |
| 10 | МИНОР | params Map<String,String> без @Size — паритет со всеми reference-эндпоинтами; сегодня params игнорируется Stub-файндером | SearchConfiguredRqDTOv1.java:15-16 | Задокументировать в docs/architecture/configured_search_architecture.md: будущие finder'ы обязаны трактовать params как untrusted (typed-парсинг, запрет интерполяции в native SQL) | Олег |
| 11 | МИНОР | Нет верхнего cap на pagination limit (validateOffsetLimit проверяет только limit>=1) — ресурсная exhaustion-уязвимость, baseline всех paginated API | PaginationUtils.java:92-97 | Платформенная задача: max cap (например 10k) + мониторинг | Олег |
| 12 | МИНОР | Test gap: TwinStatusSearch не покрыт narrowing-тестом / smoke-тестом configured-эндпоинтов | core/src/test/java/org/twins/core/unit/service/ConfiguredSearchServiceNarrowingTest.java | Опционально: 2-3 кейса (Ternary inheritable + twinClassIdMap) | Марина, Дмитрий |
| 13 | НАБЛЮДЕНИЕ | findByTwinStatusSearchId без ORDER BY — порядок предикатов недетерминирован (как у эталонов); актуально только при order-sensitive finders | TwinStatusSearchPredicateRepository.java | ORDER BY при появлении order-sensitive finders | Дмитрий |
| 14 | НАБЛЮДЕНИЕ | SpecOnly на domain_id в header-entity отсутствует — дрейф всего семейства search-header'ов (у эталона то же) | TwinStatusSearchEntity.java:30-31 | Отдельная задача на семейство (не этого PR) | Дмитрий |
| 15 | НАБЛЮДЕНИЕ | TS-генератор объявляет поля только собственного класса; промежуточный предок вне dto/rest/face молча сломал бы генерацию — новый предок размещён правильно | buildSrc/.../GenerateTypeScriptDTOsTask.groovy | Характеристика инфры, не дефект | Игорь |

---

## Синтез

### Ключевые выводы
1. **Реализация — эталонный экземпляр рецепта configured search.** Построчное соответствие twin_comment (V1.4.394.03) / data_list_option: DAO со SpecOnly-триплетом, сервис с 8 хуками без своей логики, whitelist sort/group через enum, детерминированный UNLIMITED-seed совпадает с SystemIds, миграция по всем SQL-конвенциям и pre-tested на живом PG, компиляция exit 0.
2. **Рефакторинг GroupConfiguredRqDTOv1 контрактно безопасен.** JSON/Swagger/TypeScript не дрейфуют (Jackson flatten inherited + extends-цепочка в TS-генераторе), все 6 наследников сохранили `@EqualsAndHashCode(callSuper=true)` и свои `@Schema(name)`; пропущенных наследников с sort/sortDirection не осталось.
3. **Security-контуры закрыты в двойном контуре.** BOLA на searchId закрыта object-level check + скоупингом результата из ApiUser; UNLIMITED не даёт привилегий сверх free-search; narrow restriction-only; featurer-выбор только серверный; @ProtectedBy идентичен эталонам.
4. **Все находки — МИНОРы/наблюдения** (15 суммарно, из них 3 рекомендованы до мержа, остальные — follow-up/baseline). Блокеров и мажоров панель не нашла.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|-------------|-----------|-------------|------------------|
| 1 | Merge в main | Критический | Блокеров/мажоров нет; код, миграция, контракты, security проверены с file:line | Все 5 |
| 2 | Желательные правки до мержа (3 cheap-фикса): docs «five→six» (configured_search_architecture.md:98), абзац про GroupConfiguredRqDTOv1 в dto_code_convention.md, выровнять description featurer_type 62 SQL↔аннотация | Высокий (необязательный) | Предотвращают дрейф конвенций; стоимость минимальна; решение за владельцем ветки | Игорь, Марина |
| 3 | Переименовать PR/коммит под TWINS-958 при squash | Средний | Трассируемость истории | Марина |
| 4 | Релиз-нота: перенумеровать backlog (.01×2, .02×2) при переносе в db/migration/; вопрос конвенции нумерации — владельцу процесса; опционально CI-gate | Средний | Flyway упадёт с DUPLICATE_VERSIONED_MIGRATION, если перенести как есть | Все 5 |
| 5 | Follow-up задачи: guard в validateEntity при появлении CRUD (must-have AC); narrowing-тесты для TwinStatusSearch; naming statusSorterFeaturerId→twinStatusSorterFeaturerId (опционально); SpecOnly на domain_id для семейства search-header'ов; эталон DataListOptionSearchPredicateEntity подтянуть до SpecOnly-триплета | Низкий | Закрывают класс рисков до того, как он активируется | Олег, Марина, Дмитрий |
| 6 | Платформенные задачи (вне PR): унификация statusDetails UUID_UNKNOWN; cap на pagination limit; @Size на params Map; кэширование header+predicates (−2 запроса на configured-hit) | Низкий | Baseline-гэпы платформы, не регрессия дифа | Олег, Дмитрий |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|------|------------|---------|------------|----------|
| Перенос backlog в migration/ без перенумерации → Flyway startup fail | Средняя (только если 953/957/958 в одном релизе без перенумерации) | Startup окружения падает | Релиз-нота + установленный процесс перенумерации; опционально CI-gate | Релиз-процесс |
| CRUD configured searches без доменного guard → cross-domain общедоступные строки | Низкая сейчас, высокая при появлении CRUD | Утечка конфигурации поиска между доменами | Guard как must-have AC CRUD-тикета | Будущий тикет |
| Будущие TwinStatusFinder'ы с params Map<String,String> — активный untrusted вход | Зависит от roadmap | Инъекции через params | Документировать требование typed-парсинга в configured_search_architecture.md; code review шаблона finder | Архитектура |
| Хронология backlog инвертирована (953 на .02 после ренеймов 957 на .01/.02) — вводит в заблуждение | Низкая | Путаница при релизе | Ответ владельца процесса на вопрос конвенции | Владелец процесса |

### Инсайты
- Новый код в двух местах НОВЕЕ эталона: полный SpecOnly-триплет в predicate-entity (у DataListOptionSearchPredicateEntity — EAGER @ManyToOne без @Deprecated/@Transient — эталон отстал, нужна отдельная задача) и исправленная опечатка логирования (у эталона «id» без двоеточия).
- Twin_status — первый справочник из candidates-листа с configured search; API forward-compatible: реальные finder/sorter featurer'ы добавятся только миграциями + featurer-классами, без касания сервиса.
- Кэширование header+predicates — недорогая возможность экономии 2 запросов на каждый configured-hit по всему семейству.
- Двойной security-контур (object-level check + data-level scoping из ApiUser) — образцовая реализация OWASP BOLA «tenant from server-side session»; стоит зафиксировать как стандарт семейства.

### Нерешённые разногласия
- **Конвенция нумерации backlog:** ренеймы TWINS-957 `.03/.04→.01/.02` выглядят как конвенция «per-ticket с .01» (Марина: вопрос владельцу) vs уникальная последовательность (Игорь/Тимур до консенсуса Раунда 2). Панель сошлась на «документировать, не чинить»; окончательное решение — за владельцем процесса. Какой бы ни была конвенция, релизный перенос обязан перенумеровать обе пары дубликатов.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** Мержить с желательными правками. Код построчно соответствует эталону, компилируется, SQL валиден, контракт API не сломан. Мои 6 находок — косметика/процесс; №1 (тикет коммита) и №2 (backlog-дубликаты) — cheap to fix, высокая ценность для трассируемости и релиза.
- **Игорь «Телескоп»:** Мержить с правками. Контракты REST/swagger/TypeScript не дрейфуют, константные ряды продолжены без коллизий, детерминизм seed обеспечен. Единственный системный долг — дубликаты версий в backlog, инертен до релиза и устраним перенумерацией.
- **Дмитрий «Бин»:** Мержить. Учебниковый пример следования шаблону: ни одного N+1, валидация и права на месте, equals/hashCode корректны, read-only без лишних транзакций. 4 минора — косметика и процессные напоминания.
- **Тимур «Индекс»:** Мержить. Схема — точная копия новейшего эталона, все SQL-стандарты выполнены, id-пространства чистые, живой \d подтверждает исполняемость. Рекомендую разрулить нумерацию backlog до релиза, чтобы перенос был механическим.
- **Олег «Замок»:** Мержить. Все критические контуры (permission check, BOLA, доменный скоупинг, whitelist sort/group, серверный featurer-выбор) проверены по коду и закрыты. 4 минора — follow-up, три из них baseline/паритет, не регрессия дифа.

---

## Источники

1. https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/
2. https://www.imperva.com/blog/understanding-the-owasp-api-security-top-10-why-bola-is-the-number-one-risk-for-apis/
3. https://owasp.org/www-community/attacks/insecure_direct_object_reference
4. https://top10.owasp.org/2021/A01_2021-Broken_Access_Control/
5. https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html
6. https://www.baeldung.com/spring-security-method-security
7. https://www.baeldung.com/sql-injection
8. https://jdriven.com/blog/2017/10/sql-injection-prepared-statement-not-enough
9. https://www.red-gate.com/hub/product-learning/flyway/flyways-validate-command-explained-simply/
10. https://github.com/flyway/flyway/issues/3335
11. https://github.com/flyway/flyway/issues/96
12. https://documentation.red-gate.com/flyway/reference/exit-codes-and-error-codes/general-error-codes
13. https://www.postgresql.org/docs/current/hstore.html
14. https://www.citusdata.com/blog/2016/07/14/choosing-nosql-hstore-json-jsonb/
15. https://encore.dev/articles/postgres-foreign-key-indexes
16. https://db-blog.web.cern.ch/blog/franck-pachot/2018-09-unindexed-foreign-keys-oracle-and-postgresql
17. https://www.postgresql.org/docs/current/ddl-constraints.html
18. https://dev.to/tbson87/on-delete-set-null-vs-cascade-vs-restrict-in-postgresql-which-to-use-1n6l
19. https://thorben-janssen.com/offset-and-keyset-pagination-with-spring-data-jpa/
20. https://thorben-janssen.com/pagination-jpa-hibernate/
21. https://goldlapel.com/grounds/spring-java/spring-pagination-join-fetch-memory
22. https://www.baeldung.com/java-lombok-equalsandhashcode
23. https://projectlombok.org/features/EqualsAndHashCode
24. https://stackoverflow.com/questions/28175013/lombok-inheritance-with-equalsandhashcode
25. https://swagger.io/docs/specification/v3_0/data-models/inheritance-and-polymorphism/
26. https://myscale.com/blog/mastering-openapi-allof-union-type-definitions/
27. https://github.com/FasterXML/jackson-databind/issues/1608
28. https://apisyouwonthate.com/blog/breaking-change-detection-in-openapi/
29. https://www.cubic.dev/standards/spring-boot
30. https://www.zero-downtime-schema.com/database-migration-fundamentals-tool-selection/schema-version-control-basics/resolving-migration-version-conflicts-during-merges/
31. https://milanjovanovic.tech/blog/seeding-data-ef-core
32. https://shimul.dev/en/blog/uuid5_idempotency/
33. https://jorgeiglopez.com/blog/predictably-unique-deterministic-uuids/

---

*Протокол сгенерирован навыком «Экспертная панель»*
