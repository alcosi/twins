# Экспертная панель: code review ветки TWINS-941 (мерж в main)

**Дата:** 2026-12-04
**Задача:** code review ветки TWINS-941 (Grouped Twin Search: `POST /private/twin/search/grouped/v1` — flat twin-поиск + in-memory группировка в дерево 1..3 уровня, потолок 5000 twins + overflow limit+1) перед мержем в main
**Тип:** Код-ревью
**Скоуп:** `git diff 07be4a6ac..HEAD` — 63 файла, +3674/-88; плюс staged-изменение `EntitySearchService` (prepareSearch в findAllUnpaged). Компиляция main+test sources: OK (JDK 21).

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор (ведущий контекст; ad-hoc верификация спорных claims по коду)
- **Марина «Скальпель»** — Критик / Devil's Advocate — *позиция: NO-MERGE до 2 блокеров*
- **Игорь «Телескоп»** — Системный аналитик — *позиция: MERGE WITH CONDITIONS*

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot — *Причина: весь diff — Java/Spring/JPA* — *позиция: MERGE после 1 блокера (11203)*
- **Тимур «Индекс»** — Data/DBA PostgreSQL — *Причина: SQL-миграция featurer-проводки, запросы, индексы* — *позиция: NO-MERGE до 2 блокеров*
- **Виктор «Секундомер»** — Performance — *Причина: heavy-read endpoint без пагинации, in-memory aggregation* — *позиция: MERGE с условиями (baseline для sign-off)*

---

## Исследовательская база

### Ключевые источники
1. Martin Fowler — ParallelChange — https://martinfowler.com/bliki/ParallelChange.html — *Игорь*: expand/contract требует безопасности каждого промежуточного состояния — здесь не выполнено
2. Pete Hodgson — Expand/Contract migration — https://blog.thepete.net/blog/2023/12/05/expand/contract-making-a-breaking-change-without-a-big-bang/ — *Игорь*
3. OpenTelemetry .NET cardinality limits — https://opentelemetry.io/docs/languages/dotnet/metrics/best-practices/ — *Марина*: silent overflow vs hard failure; cardinality explosion не ограничена размером входа
4. MongoDB `$group` memory overflow — https://stackoverflow.com/questions/69127323/memory-overflow-error-when-using-aggregate-and-group-queries — *Марина*: hard failure модель (выбранная в TWINS-941) корректна
5. ClickHouse high-cardinality trap — https://clickhouse.com/resources/engineering/high-cardinality-slow-observability-challenge — *Марина*
6. Baeldung — N+1 problem in Hibernate — https://www.baeldung.com/spring-hibernate-n1-problem — *Дмитрий*
7. JavaNexus — Common Spring Data JPA Mistakes — https://javanexus.com/blog/common-spring-data-jpa-mistakes — *Дмитрий*
8. Stack Overflow — facets + pagination API patterns — https://stackoverflow.com/questions/58068995/building-a-search-api-that-supports-facets-as-well-as-pagination — *Игорь*: hard ceiling вместо deep pagination — индустриальный паттерн
9. pganalyze — IN vs ANY — https://pganalyze.com/blog/5mins-postgres-performance-in-vs-any — *Тимур*: длинные IN-списки → parse/plan overhead, мусор в pg_stat_statements
10. Andy Atkinson — Big IN clauses — https://andyatkinson.com/big-problems-big-in-clauses-postgresql-ruby-on-rails — *Тимур*
11. Stormatics — ORDER BY + LIMIT — https://stormatics.tech/blogs/performance-impact-of-using-order-by-with-limit-in-postgresql — *Виктор*: top-N heapsort; без индекса — полный scan+sort выборки
12. API slow in production vs locally — https://tomosu.ai/blogs/api-slow-in-production-fast-locally.html — *Виктор*: latency ≈ (1+N)×RTT, бюджет запросов на эндпоинт

### Ключевые факты из исследования
- Потолок выборки + overflow-маркер limit+1 без count-запроса — признанный индустриальный паттерн (аналог 10k ceiling Elasticsearch); отсутствие пагинации — осознанное ADR-решение, не дефект.
- Количество групповых комбинаций не ограничено размером входной выборки (cardinality explosion) — главный риск in-memory grouping.
- expand/contract (Parallel Change) требует, чтобы код-без-миграции и миграция-без-кода были безопасными состояниями.

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель» (критик)
**Позиция:** NO-MERGE до двух блокеров: (1) `checkCompatibleSorter` — exact class equals → hard 400 для сортировок owner/assignee/creator до миграции; дизайн-док врёт про окно; (2) процессный — staged prepareSearch должен попасть в коммит, иначе DBU-дыра.
**Найденные проблемы:** 🔴×2 (сортер, staged), 🟡×5 (empty-key при COUNT DESC противоречит доку+тесту; нет бюджета узлов дерева — комбинаторный взрыв k1×k2×k3; checkGroupable пропускает multi-user, extractKeys кинет 400 после fetch; flavor-окно = молчаливая порча ключей; ноль интеграционных тестов), 🔵×4 (swagger «one class»; memberSorts null direction/дубликаты; keyTypeOf → IllegalStateException; пробелы покрытия).
**Pre-mortem:** топ-1 — миграция отложена, все экраны сортировки по owner падают 400, док утверждает что окно безобидно; топ-2 — запрос-амуниция [link m:n, tags, markers] раздувает дерево до миллионов визитов.
**Ключевой вопрос:** допустим ли «backward-link → empty key навсегда» без маркера в ответе; контракт «sum of children > parent» — нужен ли explicit-флаг multiValued?

### Игорь «Телескоп» (аналитик)
**Позиция:** MERGE WITH CONDITIONS (4 условия: 11203 → свободный код; исправить секцию Regression window; ослабить checkCompatibleSorter до assignable; swagger + integration-тест).
**Анализ:** архитектурная целостность высокая — группировка изолирована на storage/typer уровне, граф зависимостей acyclic, конвенции (load-в-parent, mapper-postpone, SpecOnly) соблюдены; blast radius рефакторинга TwinSearchService после миграции — паритетный. Окно миграции жёстче документа: user-сорты = hard fail (`TwinSorterTwinField.java:50`), flavor = семантически неверные группы (head вместо option). TAGS/MARKERS sort: silent no-op → 400 (тихое breaking nuance). Дубликат 11203 с PAGINATION_OFFSET_ERROR. Техдолг: полуэкстракция TwinFieldService, два group-key пути (SQL vs in-memory), 3-view result object, baseFieldValuesKit не инвалидируется при смене relation.
**Ключевой вопрос:** подтвердить/опровергнуть состояние sorter/typer id на контурах; разделить миграцию на expand/contract?

### Дмитрий «Бин» (Java)
**Позиция:** MERGE после одного блокера — конфликт 11203 (`ErrorCodeTwins.java:126-127`, `byCode` недетерминирован). Настоятельно: swagger-строки «one class».
**Анализ:** N+1 исключён конструктивно (bulk loader помечает ВСЕ элементы, включая пустые — lazy fallback недостижим); сервис stateless/потокобезопасен; валидация/авторизация ок; тесты сильные (1799 строк). Регрессионное окно оценил как «старые featurer'ы, неверный порядок, без падения» — **опровергнуто верификацией** (см. Раунд 2). Миноры: locale через thread-local в сортерах (hidden dependency против параметра), повторный deserialize dynamic полей в multi-branch (CPU, не query), тестовые пробелы (duplicate levels, null search).
**Ключевой вопрос:** FE осознаёт ли семантику count (сумма детей ≥ parent)? В handoff.

### Тимур «Индекс» (БД)
**Позиция:** NO-MERGE до двух блокеров: (1) **`SystemEntityBootstrapData` не синхронизирован — bootstrap откатывает миграцию при КАЖДОМ рестарте** (ApplicationReadyEvent после Flyway; saveAll→merge→UPDATE для assigned-id без @Version; enabled=true во всех профилях); (2) **countGroup для TAGS/MARKERS падает в runtime на /group count API** (provider строит join с ON twinClassFieldId, которого нет у TwinTagEntity/TwinMarkerEntity → IllegalArgumentException при построении запроса).
**Анализ:** миграция SQL корректна (idempotent, guarded, FK-порядок), ~4-12 round-trips на запрос — хорошая bulk-архитектура; индексное покрытие достаточное, **`twin_created_at_id_index` (V1.4.399.01, TWINS-953) существует**; endpoint — конечный OLTP-read, не скрытый OLAP.
**Ключевой вопрос:** чинить provider для tags/markers или временно снять groupable-флаг?

### Виктор «Секундомер» (perf)
**Позиция:** MERGE с условиями; формальный sign-off только с baseline-числами (k6/p50/p99/payload).
**Анализ:** бюджет ~10-20 запросов на вызов — здраво; assemble/sort алгоритмически чисты; N+1 держится на тонком инварианте «loadFields покрывает storage каждого уровня». Проблемы: 🔴 нет нагрузочного baseline; 🟡 over-fetch — Mater.load тянет ВСЕ поля storage-типа (без фильтра fieldId), Link load — все forward-линки + dst-twins (без фильтра linkId); 🟡 unbounded fan-out (5000×k³ записей twinIdList, payload до сотен МБ); 🟡 нет метрик/таймера эндпоинта; нет индекса на created_at **(опровергнуто Тимуром — V1.4.399.01)**.
**Ключевой вопрос:** нужны реальные кардинальности продакшена (twins/domain, полей на twin, линков, типовой k multi-select).

### Точки напряжения (выявлены Навигатором)
1. **Характер окна миграции для user-сортов** — Марина+Игорь: hard 400; Дмитрий: soft деградация порядка.
2. **«Empty key always last» vs COUNT DESC** — Марина: документ противоречит коду и тесту; нужно контрактное решение.
3. **Fan-out** — Марина: hard cap с 400; Виктор: метрика + warn-порог, non-blocking.
4. **Tags/markers provider** — Тимур: починить provider; Игорь (на вопрос Тимура): либо снять groupable-флаг.
5. **Индекс created_at** — Виктор: нет индекса (локальная БД); Тимур: индекс есть в миграции V1.4.399.01.
6. **Load-test baseline** — Виктор: обязателен для sign-off; остальные: follow-up.

---

## Верификация Навигатора (ad-hoc, по коду)

Спорные утверждения проверены непосредственно по исходникам ветки:

| # | Утверждение | Вердикт |
|---|---|---|
| 1 | user-сорты до миграции: hard 400 vs soft деградация | **Hard 400.** `TwinSorterTwinField.java:50` — `.equals(TwinFieldStorageTwin.class)` exact; `TwinFieldStorageTwinUser extends TwinFieldStorageTwin` (subclass); `FieldTyper.getStorageType()` резолвит declared generic (FieldTyper.java:74-75). До миграции owner/assignee/creator = sorter 4107 + typer 1322 → `TwinSorter.createSort` (:34) бросает TWIN_CLASS_FIELD_SORTER_IS_INCOMPATIBLE. Бьёт по **существующим** search-эндпоинтам (pre-branch switch работал). Марина+Игорь правы, Дмитрий опровгнут |
| 2 | Status/class до миграции | **Soft только.** `FieldTyperBaseStatusField.java:21` и `FieldTyperBaseTwinClassField.java:21` объявляют exact `TwinFieldStorageTwin` → check проходит, UUID-порядок |
| 3 | Name/description/external_id/created_at/id | Не затронуты: typers 1321/1325/1327 — exact `TwinFieldStorageTwin`. Hard-fail ограничен owner/assignee/creator |
| 4 | Flavor до миграции | **Silent wrong grouping.** Typer 1323 = `FieldTyperBaseHeadField` (storage TwinFieldStorageTwinHead) читает headTwin → группы по head_twin_id с key type TWIN вместо DATA_LIST_OPTION. checkGroupable проходит (storage наследует countGroup от TwinFieldStorageTwin, FLAVOR groupable) |
| 5 | Дубликат 11203 | Подтверждён: `ErrorCodeTwins.java:126` SEARCH_RESULT_LIMIT_EXCEEDED(11203) vs :127 PAGINATION_OFFSET_ERROR(11203); 11204 занят (GROUP_COUNT_LIMIT_EXCEEDED) → свободный 11205 |
| 6 | Bootstrap откатывает миграцию | **Подтверждён.** `SystemEntityBootstrapData.java:63-74` держит 4107/4101/1323 для шести base-строк; ветка файл НЕ меняет; `SystemEntityBootstrapRunner` на ApplicationReadyEvent (после Flyway); `TwinClassFieldEntity` без @Version → saveAll = merge → UPDATE; `twins.system-entity.bootstrap.enabled=true` без профильных переопределений. **Окно регрессии никогда не закроется** — каждый рестарт возвращает 4107/4101/1323 |
| 7 | Tags/markers countGroup crash | **Подтверждён.** `TwinEntity.BasicField` (:682-683) TAGS/MARKERS groupable=true (новое в ветке); `TwinSearchService.resolveGroupProviders` (:354-364) → storage.countGroup → `countGroupByColumn` → `TwinSpecification.getOrCreateFieldJoin` (:641) безусловно `.on(equal(tfJoin.get("twinClassFieldId"), fieldId))`; у TwinTagEntity/TwinMarkerEntity атрибута twinClassFieldId НЕТ → IllegalArgumentException на /group count API. In-memory grouped search не вызывает provider.apply — не пострадает; unit-тест проверяет только конструкцию provider'а |
| 8 | Empty key всегда последний | **Противоречие подтверждено.** `counts()` (TwinGroupedSearchService.java:216-227): nulls-last только в tie-break (compareRaw); при COUNT DESC пустая группа с max count первая; тест :465 закрепляет; док (строка 103) обещает обратное |
| 9 | checkGroupable vs extractKeys | **Подтверждено для multi-user.** `TwinFieldStorageUser.countGroup` (:58) != null → валидация проходит; `extractKeys` (TwinGroupLevel.java:49-78) умеет Link/Select/Single → FieldValueUser (multi) → 400 «is not countable» ПОСЛЕ fetch до 5000 строк |
| 10 | Staged prepareSearch = DBU-гард | **Подтверждён.** `TwinSearchService.prepareSearch` (:167-168) → detectSystemClassSearchCheck; без staged-изменения findAllUnpaged гард пропустит → утечка системных USER/BUSINESS_ACCOUNT twins в classless search |
| 11 | Индекс created_at | **Виктор опровгнут Тимуром.** `twin_created_at_id_index` существует в V1.4.399.01 (TWINS-953); локальная БД просто отстаёт от backlog-миграций. Платформенный индексный пункт снят |
| 12 | Компиляция | `./gradlew compileJava compileTestJava` (JDK 21) — exit 0 |

---

## Раунд 2 — Столкновение

### Повестка (от Навигатора)
Шесть точек напряжения; для каждой — код-верификация уже на столе (таблица выше). Требуется: уступки от опровгнутых позиций, выбор стратегии фиксов, контрактные решения.

### Дискуссия

**Навигатор:** Точка №1 закрыта данными — окно миграции для user-сортов это hard 400 на существующих эндпоинтах, не «неверный порядок». Дмитрий, твоя оценка?

**Дмитрий:** Признаю — трассировка `.equals` на Class против subclass однозначна, моя оценка была неверна. Это меняет приоритет: блокер, не minor. Но мой вывод о миграции «в той же версии» остаётся: backlog-конвенция «переношу вручную при сборке версии» даёт атомарность кода и миграции в одной поставке.

**Тимур:** Атомарность поставки НЕ спасает, и вот почему — блокер №1: bootstrap на ApplicationReadyEvent (после Flyway) делает saveAll→merge→UPDATE по статическим данным. `SystemEntityBootstrapData` в ветке не тронут — там до сих пор 4107/4101/1323. Рестарт приложения ПОСЛЕ применения миграции возвращает проводку обратно. Окно не «pre-migration», оно **permanent-per-restart**. Дмитрий, подтверди merge-семантику для assigned-id без @Version.

**Дмитрий:** Подтверждаю: Spring Data `save()` для сущности с non-null @Id и без @Version/Persistable → `merge` → Hibernate SELECT+UPDATE. Без изменения `SystemEntityBootstrapData` миграция бесполезна. Это самый коварный баг ревью — он бы проявился только после первого рестарта прода, и выглядел бы как «миграция не применилась». Меняет приоритет: это архитектурный блокер, не «данных».

**Марина:** Усиливаю: именно так пре-мортем №1 и выглядел — только теперь он не «миграция отложена», а «рестарт любого контура». Стратегия фикса не «или-или», а **оба слоя**: (а) `SystemEntityBootstrapData` — синхронизировать id (owner/assignee/creator→4108, status→4109, class→4110, flavor→4111, typer flavor→1359) — primary fix, закрывает все среды с bootstrap; (б) SQL-миграция остаётся как guarded backfill для сред с выключенным bootstrap; (в) `checkCompatibleSorter` → `isAssignableFrom` — safety net для любой stale-проводки (включая ручные правки БД и bootstrap-disabled контуры). Три слоя, каждый дешёвый.

**Игорь:** Согласен с тремя слоями. Замечу: с синхронизированным bootstrap блокер Марины про checkCompatibleSorter теряет достижимость (4107 больше не привязан к user-полям), но isAssignableFrom всё равно стоит взять — это однострочная страховка против всего класса «проводка отстала от кода». По expand/contract: bootstrap-sync это и есть «expand» шаг, который мы пропустили.

**Навигатор:** Консенсус: три слоя (bootstrap-sync + backfill-миграция + isAssignableFrom). Следующая точка — tags/markers provider crash.

**Тимур:** Мой блокер №2: `countGroupByColumn` для tags/markers строит join с ON-фильтром по twinClassFieldId — атрибута нет, запрос не собирается. Решение: кастомный provider без ON-фильтра (для tags/markers коллекция сама по себе «поле» — фильтровать нечем). Вопрос Игорю: чиним provider или снимаем groupable-флаг с TAGS/MARKERS?

**Игорь:** Снять флаг нельзя: `checkGroupable` требует `countGroup != null` — тогда уровни tags/markers в grouped search (заявленная фича, есть в таблице дизайн-дока) начнут отваливаться с 400. Значит чиним provider: вариант `countGroupByColumn` без ON-фильтра (или параметр «skipFieldFilter») в TwinFieldStorage — несколько строк.

**Марина:** Правильно. И добавлю зуб: unit-тест `TwinFieldStorageTagTest` проверяет только конструкцию provider'а — это тест-призрак, он гарантировал бы баг навсегда. Тест должен ПРИМЕНЯТЬ provider к criteria-запросу (или integration-тест на реальной БД). Провайдер без runtime-применения = нетест.

**Дмитрий:** Согласен. Это второй аргумент за integration-тест: он поймал бы и crash provider'а, и bootstrap-откат (ApplicationReadyEvent в Spring Boot Test тоже срабатывает).

**Навигатор:** Консенсус: чинить provider (не снимать флаг) + тест с применением. Точка — «empty key always last» vs COUNT DESC.

**Марина:** Код и тест :465 говорят «пустая группа по размеру», документ (строка 103) говорит «всегда последняя». FE будет проектировать по тексту документа — я настаиваю на кодовом фиксе: в `counts()` empty key всегда последний независимо от count, и тест переименовать/переписать. Альтернатива — переписать контракт, но тогда FE получит непредсказуемый рендеринг: пустая группа «внутри» списка по неочевидному правилу.

**Игорь:** Контрактно «всегда последняя» — предсказуемее для FE и консистентно с VALUE-режимом. Тест `countSortUsesSizeThenKeyAndKeepsALargerEmptyGroupFirst` закрепляет неправильное поведение — переименование теста подтвердит, что изменение осознанное. Голосую за фикс компаратора.

**Дмитрий:** Фикс — три строки (empty-check до compareCount). За кодовый фикс.

**Виктор:** По перфу безразлично — те же O(k log k). Воздерживаюсь, но согласен с предсказуемостью контракта.

**Навигатор:** Консенсус: фикс компаратора (empty last во всех режимах) + обновление теста; документ остаётся истиной. Точка — fan-out budget.

**Марина:** Дерево не ограничено MAX_TWINS: k1×k2×k3 визитов; [link m:n, tags, markers] — запрос-амуниция. Требую hard cap на суммарные placements (например 100k) → 400 SEARCH_RESULT_LIMIT_EXCEEDED-семейства. Это контрактная защита, не «задокументированный риск».

**Виктор:** Не против hard cap — но предлагал метрику+warn как non-blocking. Согласен уступить: cap ~100k placements это ~15 строк и защита от 100-МБ payload; плюс мой log.info с (twinsFetched, groups, leafPlacements, fetchMs) — те же 5 строк дают RED-основу. Оба сразу, дёшево.

**Игорь:** Поддерживаю cap: без него единственный лимит (5000 twins) не покрывает главный вектор отказа эндпоинта. В таблицу trade-offs: reliability +1, cost контракта +1 поле ошибки.

**Навигатор:** Консенсус: placements budget (100k) + лог-счётчики — условия мержа. Точка — checkGroupable multi-user.

**Марина:** Multi-user dynamic поля проходят валидацию и падают 400 после fetch до 5000 строк. В /group count API user-поле groupable — клиент законно ожидает того же от grouped search. Два пути: поддержать multi-user ключи в extractKeys (одинаково с link) или отвергать на валидации fail-fast.

**Игорь:** Поддержка multi-user в extractKeys — это расширение фичи; в этой ветке out of scope. Fail-fast в checkGroupable — минимальный корректный фикс: ошибка до fetch, контракт с /group API выровнен отрицанием («multi-value user не поддержан — 400 TWIN_SEARCH_CONFIG_INCORRECT до fetch»). Follow-up тикет на поддержку.

**Дмитрий:** Согласен, fail-fast дешёвый и убирает «400 после дорогого fetch».

**Навигатор:** Консенсус: reject multi-user в checkGroupable (fail-fast), поддержка — follow-up. Точка — индекс created_at и baseline.

**Тимур:** Виктор, твой «нет индекса на created_at» опровгнут: `twin_created_at_id_index` существует в V1.4.399.01 (TWINS-953) — твоя локальная БД просто не прогнала backlog-миграции. Пункт снимается.

**Виктор:** Принимаю — данные против наблюдения. Снимаю платформенный индексный пункт. Но baseline-позиция остаётся: у эндпоинта без пагинации с in-memory агрегацией нет ни одного числа. Минимум — smoke на локальной seeded БД (2319 twins) с EXPLAIN ANALYZE fetch'а; полноценный k6 на стенде — follow-up до включения фичи в нагрузочные сценарии.

**Марина:** Компромисс приемлем: формальный baseline как follow-up тикет, smoke — в комментарий PR. Не блокер, но задокументированный резерв.

**Навигатор:** Консенсус: smoke+EXPLAIN локально сейчас, k6 baseline — follow-up тикет; резерв Виктора документируется. Последнее — staged prepareSearch.

**Марина:** Процессный блокер: контракт фичи зависит от незакоммиченного файла. Мерж без него = DBU-утечка. Условие: коммит до мержа; в PR-чеклист.

**Навигатор:** Без возражений — условие мержа.

### Статус разногласий (итог Навигатора)
- **Консенсус достигнут:** трёхслойный фикс проводки (bootstrap-sync + backfill + isAssignableFrom); provider-fix для tags/markers; empty-last в компараторе; fail-fast multi-user; placements budget + логи; 11203 → 11205; swagger-строки; integration-тест; commit staged-файла.
- **Раскол сохраняется:** формальный perf sign-off Виктора без baseline (панель принимает как документированный резерв, не блокер).
- **Новые вопросы:** нужен ли marker «backward-link values не загружены platform-wide» в ответе — записано в техдолг/ADR, без решения.

---

## Раунд 3 — Углубление: план фиксов и условия мержа

### Фокус
Детализация условий мержа: порядок, границы скоупа, что уходит в follow-up.

### Дискуссия

**Игорь:** Порядок фиксов не критичен, кроме двух связок: (а) bootstrap-sync и isAssignableFrom смысла не имеют по отдельности — единый коммит проводки; (б) provider-fix tags/markers и тест-применение — единый коммит. Остальное независимо. Всё — одна итерация в этой же ветке.

**Дмитрий:** Проверяю границы скоупа: bootstrap-sync — 6 строк данных (owner/assignee/creator→4108, status→4109, class→4110, flavor→4111+typer 1359); HEAD_ID остаётся 1323/4107 — head typer ветка не меняет, и HEAD non-sortable (metadata-gate до сортёра) — конфликт недостижим. ALIASES/TAGS/MARKERS на 4101-stub — checkCompatible=true — ок.

**Тимур:** По SQL: после bootstrap-sync guarded updates V1.4.399.05 становятся backfill-ом — оставляем как есть, idempotent. Rollback-план: 6 строк, ручной тривиальный — фиксируем в PR-описании. Отдельно: flavor typer в bootstrap меняем 1323→1359 — только вместе с sorter 4111, иначе typer 1359 (storage TwinFieldStorageTwinFlavor) со sorter 4101-stub — ок, но без сортировки по i18n-имени.

**Марина:** По тестам: integration-тест (testcontainers) обязателен в условиях — минимум: grouped search с уровнем tags/markers (ловит provider-crash), flavor-уровень post-migration (ловит bootstrap-откат), составной memberSort + tie-breaker, overflow на limit+1. Это не «полное покрытие», это противоядие от трёх блокеров.

**Виктор:** По budget: значение 100k placements — компромисс: типовой запрос (2-3 single-value уровня) даёт ≤15k; злонамеренный m:n×tags×markers при k=10 даёт 5M — cap отсекает на 100k с 400. Значение задокументировать в дизайн-доке рядом с MAX_TWINS.

**Игорь:** По документу: секцию Regression window переписать полностью — три состояния (bootstrap-synced env / backfilled env / stale env) и поведение каждого; плюс строка про permanent-per-restart урок. Документ — образцовый ADR, именно поэтому неточность в нём недопустима.

**Навигатор:** Follow-up границы: locale-thread-local, memberSorts null/дубликаты, keyTypeOf→ServiceException, null basicField default, over-fetch фильтры (Mater fieldId / link linkId), IN→ANY(array), MAX_TWINS→config, RED-метрики, k6 baseline, backward-link marker, equals/hashCode у TwinFieldStorage, baseFieldValuesKit инвалидация при смене relation, тестовые пробелы (duplicate levels, null search, head level, TWIN_CLASS i18n, COUNT ASC, multi-user, pre-migration), TAGS/MARKERS sort breaking-nuance в handoff. Всё — отдельные тикеты, не блокеры.

### Статус
Полный консенсус по плану; резерв Виктора (baseline) задокументирован.

---

## Quality Gates ✓

- [x] Все 5 экспертов высказались (Марина, Игорь, Дмитрий, Тимур, Виктор)
- [x] Марина нашла контраргументы: hard-fail сортёра против «мягкого окна» Дмитрия; empty-key против документа; checkGroupable/extractKeys дыра; pre-mortem ×5
- [x] Антипаттерны проверены: Дмитрий 15/15, Тимур 15/15, Виктор 15/15 — суммарно 🔴×4 🟡×9 подтверждено, остальное «не применимо» с обоснованием
- [x] Рекомендации конкретные: featurer id (4108-4111, 1359), file:line, SQL-правки, значения (100k placements, 11205)
- [x] Риски с mitigation strategies — таблица ниже
- [x] Источники с URL: 12
- [x] Разногласия документированы: hard vs soft окно (решено данными), empty-key контракт (решено), baseline (резерв), индекс created_at (опровгнут данными), provider-fix vs flag-removal (решено)
- [x] Спорные claims верифицированы Навигатором по коду (12-пунктная таблица)

---

## Найденные проблемы в коде (сводная таблица)

| # | Severity | Проблема | Файл:место | Fix |
|---|---|---|---|---|
| 1 | 🔴 блокер | Дубликат error code 11203 (SEARCH_RESULT_LIMIT_EXCEEDED vs PAGINATION_OFFSET_ERROR) — недетерминированный byCode | ErrorCodeTwins.java:126-127 | Перевыдать 11205 |
| 2 | 🔴 блокер | SystemEntityBootstrapData не синхронизирован: bootstrap (ApplicationReadyEvent, после Flyway) откатывает миграцию V1.4.399.05 на каждом рестарте → permanent hard-fail user-сортов + flavor-группировка по head навсегда | core/…/bootstrap/SystemEntityBootstrapData.java:63-74 | owner/assignee/creator→4108, status→4109, class→4110, flavor→4111, flavor typer→1359 |
| 3 | 🔴 блокер | countGroup для TAGS/MARKERS: provider строит join с ON twinClassFieldId — атрибута нет у TwinTagEntity/TwinMarkerEntity → IllegalArgumentException на /group count API (groupable=true новое в BasicField:682-683) | TwinFieldStorageTag.java:67, TwinFieldStorageMarker.java:69, TwinSpecification.java:641 | Provider без ON-фильтра; тест с применением provider'а к criteria |
| 4 | 🔴 блокер | checkCompatibleSorter exact equals: до/при stale-проводке (4107+1322) сортировки owner/assignee/creator бросают TWIN_CLASS_FIELD_SORTER_IS_INCOMPATIBLE на существующих эндпоинтах | TwinSorterTwinField.java:50 | `TwinFieldStorageTwin.class.isAssignableFrom(fieldTyper.getStorageType())` |
| 5 | 🔴 блокер (процесс) | Staged-изменение prepareSearch в findAllUnpaged не закоммичено — без него grouped search без DBU system-class гарда | EntitySearchService.java (staged) | Закоммитить до мержа |
| 6 | 🟡 major | «Empty key always last» (док:103) нарушается при COUNT DESC — nulls-last только в tie-break; тест :465 закрепляет неверное | TwinGroupedSearchService.java:216-227 | Empty-check до compareCount; обновить тест |
| 7 | 🟡 major | checkGroupable пропускает multi-user dynamic поля (countGroup != null), extractKeys кинет 400 ПОСЛЕ fetch | TwinFieldService.checkGroupable vs TwinGroupLevel.java:49-78 | Fail-fast reject multi-user в checkGroupable; поддержка — follow-up |
| 8 | 🟡 major | Flavor до миграции/bootstrap-sync: молчаливая группировка по head_twin_id (key TWIN вместо DATA_LIST_OPTION) | FieldTyperBaseHeadField (typer 1323) | Закрывается блокером №2; док Regression window переписать |
| 9 | 🟡 major | Unbounded fan-out дерева: k1×k2×k3 placements, twinIdList до сотен МБ payload | TwinGroupedSearchService.place:152-168 | Budget 100k placements → 400; log.info счётчики |
| 10 | 🟡 major | Нет integration-теста (всё mock-based); provider-crash и bootstrap-откат ловятся только им | core/src/test/java/org/twins/core/unit/** | Минимальный testcontainers-тест (4 сценария, см. Раунд 3) |
| 11 | 🟡 major | Swagger «exactly one class» против контракта «any class mix» | TwinGroupedSearchRqDTOv1.java:21, TwinGroupedSearchController.java:47 | Переформулировать |
| 12 | 🔵 minor | TAGS/MARKERS sort: silent no-op → 400 «not sortable» — тихое breaking nuance | TwinEntity.BasicField:682-683 | Отметить в handoff/доке |
| 13 | 🔵 minor | Locale через thread-local в сортерах 4109-4111 при параметре locale в createSortSpecification | TwinSorterBase{Status,TwinClass,Flavor}Field | Follow-up |
| 14 | 🔵 minor | memberSorts: null direction молча ASC; дубликаты fieldId не отклоняются | TwinGroupedSearchService.memberOrder:99-121 | Follow-up |
| 15 | 🔵 minor | keyTypeOf → IllegalStateException (500) для непредвиденных key-типов | TwinGroupedSearchGroupRestDTOMapper.java:200 | ServiceException — follow-up |
| 16 | 🔵 minor | TwinSorterBaseUserField: null basicField → молчаливый дефолт OWNER | TwinSorterBaseUserField.java:38 | Fail-fast — follow-up |
| 17 | 🔵 minor | Over-fetch: Mater.load без фильтра fieldId; link load без фильтра linkId (bounded, платформенная конвенция) | TwinFieldStorageMater.java:27-48, TwinLinkService.java:420-456 | Follow-up perf тикет |
| 18 | 🔵 minor | Нет метрик/таймера эндпоинта (только @Loggable) | TwinGroupedSearchController.java:54 | Follow-up (RED) |
| 19 | 🔵 minor | Backward-link empty key навсегда без маркера в ответе | TwinGroupLevel (комментарий) | ADR-долг |
| 20 | 🔵 minor | TwinFieldStorage.equals без hashCode (контракт HashSet); baseFieldValuesKit не инвалидируется при смене relation | TwinFieldStorage.java, TwinFieldService.java:61-80 | Follow-up |

---

## Синтез

### Ключевые выводы
1. **Архитектура и код — зрелые; мерж блокируют инфраструктурные проводки, а не дизайн.** N+1 исключён конструктивно, bulk-архитектура (~10-20 round-trips), limit+1 overflow вместо count, конвенции соблюдены, тесты сильные, компиляция OK. Вердикт: **NO-MERGE в текущем состоянии; MERGE после 5 блокеров + 6 условий**.
2. **Самый коварный баг — bootstrap откатывает миграцию на каждом рестарте** (ApplicationReadyEvent + merge-semantics). Он превращает «временное окно» в permanent regression и проявился бы только на первом рестарте контура. Трёхслойный фикс: bootstrap-sync (primary) + guarded backfill-миграция + isAssignableFrom safety net.
3. **Документ — образцовый ADR, но секция Regression window неверна** в трёх местах (user-сорты = exception, не порядок; flavor = молчаливая порча, не «works»; окно не закроется без bootstrap-sync). Проверенный код против задокументированного текста — код всегда побеждает.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|---|---|---|---|
| 1 | Синхронизировать SystemEntityBootstrapData (4108-4111, 1359) | Критический | Блокер №2; без него миграция откатывается рестартом | Тимур, Марина, Дмитрий, Игорь |
| 2 | Починить countGroup provider для tags/markers (join без ON-фильтра) + тест с применением | Критический | Блокер №3; 500 на публичном /group API | Тимур, Марина, Игорь |
| 3 | Error code 11203 → 11205 | Критический | Блокер №1; недетерминированный byCode | Игорь, Дмитрий |
| 4 | checkCompatibleSorter → isAssignableFrom | Критический | Блокер №4; safety net для любой stale-проводки | Марина, Игорь, Дмитрий |
| 5 | Закоммитить staged prepareSearch | Критический | Блокер №5; DBU-утечка без него | Марина, все |
| 6 | Empty-last в counts-компараторе + обновить тест :465 | Высокий | Major №6; контракт документа | Марина, Игорь, Дмитрий |
| 7 | Fail-fast reject multi-user в checkGroupable | Высокий | Major №7; 400 после дорогого fetch | Марина, Игорь, Дмитрий |
| 8 | Placements budget 100k + log.info счётчики | Высокий | Major №9; запрос-амуниция m:n×tags×markers | Марина, Виктор, Игорь |
| 9 | Integration-тест testcontainers (4 сценария) | Высокий | Major №10; ловит блокеры 2-3 класса | Марина, Дмитрий, Тимур |
| 10 | Swagger «one class» → any class mix | Высокий | Major №11; FE видит swagger | все |
| 11 | Переписать секцию Regression window в grouped-twin-search.md | Высокий | Major №8; три неточности | Игорь, Марина, Тимур |
| 12 | Follow-up тикеты (№12-20 таблицы проблем + k6 baseline) | Средний | Не блокеры; техдолг под наблюдением | все |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|---|---|---|---|---|
| Bootstrap/миграция drift на новых контурах | Средняя | Hard-fail сортировок, неверная flavor-группировка | Блокеры №2+№4; integration-тест; чеклист «bootstrap как source of truth» | Java+DBA |
| Запрос-амуниция fan-out | Средняя | GC/timeout, каскадное замедление | Budget 100k + счётчики; k6 baseline follow-up | Perf |
| /group count API crash по tags/markers | Высокая (без фикса) | 500 публичному API | Блокер №3 + тест с применением | DBA |
| Проводка отстала от кода (ручные правки, bootstrap-disabled) | Низкая | Hard-fail user-сортов | isAssignableFrom safety net | Java |
| Memory over-fetch на «широких» классах (>100 полей) | Низкая | Лишние десятки МБ transient | Follow-up: фильтр fieldId/linkId в loaders; bounded 5000 cap | Perf |
| Контрактный дрейф (empty key, multi-user, backward-link) | Средняя | FE-баги, инциденты поддержки | Фикс компаратора; fail-fast; ADR-долг backward-link | Аналитик |

### Инсайты
- **Проводка featurer'ов живёт в трёх местах** (SQL-миграция, SystemEntityBootstrapData, runtime-рестарт) — ветка меняла два из трёх. Правило «bootstrap как source of truth: любое изменение system twin_class_field идёт парой — backfill-миграция + bootstrap-sync» стоит записать в конвенции проекта.
- **Unit-тест, проверяющий только конструкцию объекта, гарантирует баг навсегда** (provider-crash). Применение к runtime-пути — единственный честный тест.
- **Три эксперта независимо нашли одну и ту же цепочку checkCompatibleSorter** — и лишь верификация по коду закрыла спор «hard vs soft»; «консенсус ≠ истина» подтверждено в обе стороны (Дмитрий ошибся, Марина/Игорь подтвердились; Виктор ошибся про индекс, Тимур подтвердился).
- **Граница 5000 защищает вход, но не выход** — placements budget закрывает асимметрию; «cap на twins есть, cap на fan-out отсутствует» — формулировка для будущих grouped API.

### Нерешённые разногласия
- **Perf baseline до sign-off** — Виктор настаивает на формальном «без чисел нет Acceptable»; панель приняла как документированный резерв с follow-up тикетом, не блокером.
- **Backward-link → empty key без маркера** — Марина считает ложным empty group для потребителей; панель записала в ADR-долг без обязательства фикса.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** No-merge в текущем виде; после пяти блокеров и условий 6-11 — мержить смело, код того стоит. Pre-mortem показал: худшие инциденты этой фичи прячутся не в алгоритме, а в проводке и контрактных неточностях.
- **Игорь «Телескоп»:** Архитектурно целостная фича с образцовым ADR-документом; blast radius рефакторинга после фиксов — паритетный. Условия мержа — это цена трёх слоёв проводки, которые ветка не учла.
- **Дмитрий «Бин»:** Код зрелый: N+1 исключён конструктивно, потокобезопасно, конвенции соблюдены. Моя ошибка в оценке окна миграции исправлена верификацией — фиксим три слоя и мержим.
- **Тимур «Индекс»:** Миграция SQL сама по себе безупречна — и бесполезна без bootstrap-sync. Tags/markers provider — runtime crash на публичном API. После двух фиксов по данным у меня замечаний нет.
- **Виктор «Секундомер»:** Бюджет запросов и алгоритмы здравые; fan-out cap + счётчики дают управляемость. Формальный sign-off — после baseline-чисел на стенде (follow-up), резерв зафиксирован.

---

## Источники
1. https://martinfowler.com/bliki/ParallelChange.html
2. https://blog.thepete.net/blog/2023/12/05/expand/contract-making-a-breaking-change-without-a-big-bang/
3. https://opentelemetry.io/docs/languages/dotnet/metrics/best-practices/
4. https://stackoverflow.com/questions/69127323/memory-overflow-error-when-using-aggregate-and-group-queries
5. https://clickhouse.com/resources/engineering/high-cardinality-slow-observability-challenge
6. https://www.baeldung.com/spring-hibernate-n1-problem
7. https://javanexus.com/blog/common-spring-data-jpa-mistakes
8. https://stackoverflow.com/questions/58068995/building-a-search-api-that-supports-facets-as-well-as-pagination
9. https://pganalyze.com/blog/5mins-postgres-performance-in-vs-any
10. https://andyatkinson.com/big-problems-big-in-clauses-postgresql-ruby-on-rails
11. https://stormatics.tech/blogs/performance-impact-of-using-order-by-with-limit-in-postgresql
12. https://tomosu.ai/blogs/api-slow-in-production-fast-locally.html

---

*Протокол сгенерирован навыком «Экспертная панель»*
