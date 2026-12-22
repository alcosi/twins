# Экспертная панель: code review ветки TWINS-956 (мерж в main)

**Дата:** 2026-12-01
**Задача:** code review текущей ветки TWINS-956 перед мержем в main
**Скоуп:** `git diff main..HEAD` — 363 файла, ~77 контроллеров group/count, базовые классы EntitySearchService / ConfiguredSearchService / GroupQueryExecutor, DTO, мапперы, docs, FE-handoff документ

## Состав панели

| Эксперт | Роль | Позиция |
|---|---|---|
| Марина «Скальпель» | Критик / Devil's Advocate (ядро) | Мержить при условиях |
| Игорь «Телескоп» | Системный аналитик (ядро) | Мержить при условиях |
| Дмитрий «Бин» | Java/Spring | Мержить при условиях |
| Даша «Компонент» | Frontend/API contract | Мержить при условиях |
| Виктор «Секундомер» | Performance | Мержить при условиях |
| Олег «Замок» | Security | Мержить при условиях |
| Алексей «Навигатор» | Модератор (в основном контексте) | — |

Вердикт панели единодушен: **мержить при условиях** (6/6).

---

## Контекст ветки

Таксономия endpoint'ов: `/search` (sorted) → `/count` (total scalar) → `/group` (grouped, sortable). 37 grouped endpoint'ов переименованы `/count` → `/group` (+3 антипаттерна `/search/count` → `/group`), 41 новый total `/count/v1`, 6 `/count/{searchId}`, 5 `/group/{searchId}`. Сортировка групп перенесена из Java в SQL: `GroupSort{VALUE,COUNT}` + `SortDirection`, per-service hook `createGroupSortFieldSpecification`, grouped helpers `toSortSpecificationGrouped` / `toSortSpecificationGroupedDirect`, ORDER BY + LIMIT/OFFSET в `GroupQueryExecutor`. Три semantic swap'а: `twin/count/v1`, `permission/count/v1`, `twin_factory/trigger/count/v1` — старый URL/OID переиспользован под total.

---

## Раунд 1 — Разведка: сводка позиций

### Марина «Скальпель» (критик)

- **HIGH-1:** `countGroups`/`countGroupsByProviders` грузит ВСЕ группы в JVM + `.size()` (GroupQueryExecutor.java:137,147) — регрессия vs main, где был `countDistinctSingle` (скалярный `COUNT(DISTINCT field)` O(1) памяти) для single-field пути.
- **HIGH-2:** twin dynamic fields без cardinality enforcement — `TwinFieldStorageSimple` (текст!), timestamp и пр. формально группируемы (`countGroup != null`), что противоречит собственному правилу low-cardinality. HIGH-1 × HIGH-2 = OOM/timeout риск.
- **MEDIUM-1:** VALUE sort через spec не имеет raw tie-break → нестабильная пагинация при дублях display-значений. Фикс: append raw group expression ASC финальным ключом в `applyOrder`.
- LOW: пустые groupFields + offset>0 возвращает строку; stale docs (ConfiguredSearchService.java:108, api_sorting_architecture.md:165, api_counting_architecture.md:82); `Set<GF>` ordering держится на Jackson LinkedHashSet.
- Условия мержа: (1) дешёвый countGroups fast-path, (2) id tie-breaker в applyOrder, (3) release-gate на FE-синхронизацию трёх semantic swap'ов.

### Игорь «Телескоп» (системный анализ)

- Dependency map: blast radius базовых классов максимальный (41 наследник EntitySearchService, 6 config-сервисов с новым GF generic); GroupQueryExecutor изолирован (1 consumer). Скрытых каскадов нет: operationId/URL не referenced в миграциях/face-конфигах, единственный consumer — FE.
- **Регрессия vs main подтверждена:** main `countDistinctSingle` (2 скалярных запроса + early-return total==0) заменён на load-all + size() для всех 37 не-twin доменов.
- **Семантический overshoot:** `FieldTyperCountChildrenByStatus.java:37` — `getCountResult` → `getGroupResult`, хотя возвращает скалярный Long total. Противоречит собственной таксономии ветки. (Верифицировано Навигатором по коду.)
- Doc-drift: api_counting_architecture.md — `emptySearch()` vs реальный `newSearch()`, устаревшие сигнатуры без Locale, пример groupByFields без sortDirection, Status: In Progress; configured_search_architecture.md чеклист — 5 generic-параметров вместо 6.
- История коммитов: весь переименование таксономии (360 файлов) закоммичен под TWINS-953, «TWINS-956» — только 8 файлов SQL-сортировки. Traceability сломана; разделять поздно — процессный урок.
- Тестовый долг оценён: ~24–36 часов минимальный контур (GroupQueryExecutor SQL-тесты testcontainers 8–16ч, groupByFields unit 4ч, ConfiguredSearchService paths 4ч, контрактный smoke 8ч).
- ATAM: in-place rename без deprecation — допустимо только для private API с одним consumer; два запроса на страницу оправданы только при low-cardinality → нужен guard.

### Дмитрий «Бин» (Java/Spring)

- Архитектура подтверждена по коду и web-источникам: SQL-семантика applyOrder корректна (interleave specs/raw, distinct consistency), two-query подход — стандартная практика (Criteria API не умеет grouped subquery в COUNT, подтверждено Hibernate Discourse).
- **MEDIUM-1 (новый дефект):** `@Valid` отсутствует на `@RequestBody` в 10 Group-контроллерах (Factory* ×9 + TwinPointer) — `@Size(max=2)` на groupFields не активируется, конвенция не enforced. Эталон (CommentGroupController.java:63) имеет @Valid.
- **MEDIUM-2:** countGroups perf (подтверждает Марину) + twin dynamic text fields без защиты.
- MINOR: устаревший javadoc ConfiguredSearchService:108 («in Java»), misleading error message TwinSearchService:234 («not groupable» в sort-контексте, copy-paste из :260), naming leftover «Grouping» (PermissionGrouping* — единственное семейство не переименовано), comment DTO без @Size(max=2), мёртвый код (неpaginated `groupByFields(S, Set)` overload + `loadGroupRows`), двойное вычисление distinct (:116 vs :210), нет валидации pagination в group pipeline (limit=0/offset<0 → неконсистентность/500), `.bak`-мусор, ноль тестов на SQL-логику.
- Web-источники: Hibernate Discourse (count over group by), SO (total count of groups), Spring Data JPA #812 (toPredicate дважды — side effects хрупки), Vlad Mihalcea (official: ordering вне спеки — проектный side-effecting стиль осознанное отклонение), learnsql.com (ORDER BY expression = grouping expression или aggregate).

### Даша «Компонент» (API contract)

- FE-док верифицирован по коду на ~95%: 37/41/6/5 таблицы сошлись, sweep по @Schema-ответам чистый.
- **MEDIUM-1:** `narrow` в TwinCountConfiguredRqDTOv1.java:15 + TwinGroupConfiguredRqDTOv1.java:21 типизирован `TwinSearchExtendedDTOv1` (extends TwinSearchDTOv1 + `List<TwinSortDTOv1> sorts`), тогда как free RQ использует `TwinSearchExtendedDTOv2` (без sorts). Swagger прокляет `narrow.sorts` — скалярный count/group игнорирует сортировку строк; прямое нарушение правила плана §2.5/§3.2. Фикс: narrow → TwinSearchExtendedDTOv2. (Верифицировано Навигатором: v2 не содержит sorts — рекомендация Даши точна.)
- **MEDIUM-2:** `@Size(max=2)` отсутствует на groupFields в CommentGroupRqDTOv1 + CommentGroupConfiguredRqDTOv1 (40 из 42 имеют).
- **MEDIUM-3:** UserGroupField.status существует + поддержан (UserSearchService.java:109-116), но UserGroupController нет — FE-док §4 justification фактически неверен. Забыли или осознанно?
- LOW: префикс-рассинхрон FactoryTrigger (schemas `TwinFactoryTriggerGroupRqV1/RsV1` vs `FactoryTriggerCountRqV1/RsV1`, OID `twinFactoryTriggerCountV1`); FE-док §3 base names (CountDTOv1→GroupDTOv1); @Size(max=2) не задокументирован в FE-доке §6; нет `@Schema(defaultValue)` на sort/sortDirection; `.bak` файл TwinGroupConfiguredRqDTOv1.java.bak.
- Условия мержа: narrow v1→v2, @Size на comment DTO, правки FE-дока.

### Виктор «Секундомер» (performance)

- **HIGH-1 (расчётом):** countGroups load-all-rows: 1M групп × Object[]{UUID, Long} ≈ 100–300MB transient heap + JDBC transfer + серверный HashAggregate (spill при >work_mem×hash_mem_multiplier) на КАЖДЫЙ page-запрос, плюс page-запрос повторяет ту же агрегацию. Twin /group технически открыт для высококардинальных полей: HEAD_TWIN_ID (до N twins), OWNER/ASSIGNEE/CREATOR (10k-100k), dynamic Timestamp/Decimal/Simple text (TwinFieldStorageTimestamp.java:40-41 и пр.) — прямое нарушение docs/architecture/api_counting_architecture.md:588.
- **MEDIUM-2:** регрессия vs main: потерян скалярный COUNT(DISTINCT) fast-path и short-circuit total==0 (теперь 2 запроса всегда).
- **MEDIUM-3 (новый инсайт):** COUNT-mode tie-break тянет display-aware join'ы без функциональной нужды — buildGroupValueOrderSpecs применяется в обоих режимах, дефолт sort=COUNT/DESC → дефолтный twin /group page-запрос ВСЕГДА содержит i18n/user LEFT JOIN цепочки ради tie-break, который детерминирован и по сырой колонке. Мешает index-only стратегии.
- Проверено: join'ы grouped sort to-one (@ManyToOne) — count не раздувается; i18n UNIQUE(i18n_id, locale) подтверждён; distinct vs count(root) консистентно; multi-select datalist корректно помечен distinct; детерминированный ORDER предотвращает дубли/пропуски между страницами.
- **Альтернатива:** native single-query `COUNT(*) OVER()` — строго доминирует текущую схему (один проход агрегации, total в каждой строке страницы, без Java-материализации). Criteria не выразит.
- LOW: guard «only to-one joins» без runtime enforcement; total/page без транзакции (рассинхрон при конкурентной записи); нет cap на limit (PaginationUtils:77-82 только limit≥1).
- INFO: backlog-индекс twin_created_at_id_index — заявлен untracked (**опровергнуто Навигатором: файл git-tracked**); .bak-файлы; ноль тестов на executor-логику.
- Web-источники: Makandra (COUNT(*) OVER() paginate+count), DBA StackExchange (window function нюансы), work_mem/HashAggregate tuning, Percona (PG15 window functions improvement).
- Условия: (1) БЛОКЕР — cardinality-guard для twin /group (reject high-cardinality storages или hard cap ~10k групп); (2) вернуть scalar fast-path + short-circuit; (3) raw tie-break в COUNT mode, integration-тест; (4) после мержа — pg_stat_statements + EXPLAIN baseline.

### Олег «Замок» (security)

- **Access control чисто:** @ProtectedBy на всех ~77 контроллерах идентичны соответствующим Search-контроллерам (grep по всем семействам, включая нетривиальные: FactoryTrigger=TWIN_TRIGGER, ProjectionTypeGroup=PROJECTION, DataListOptionProjection=DATA_LIST_OPTION). Semantic swap не эскалация прав: новый /count отдаёт МЕНЬШЕ данных под теми же правами.
- **Domain isolation держится:** domainId только из ApiUser, ни один search-DTO его не содержит; configured-пайплайн через findEntitySafe + checkDomainAccessDenied во всех 6 config-сервисах; narrow — сужение-онли. SQL injection исключён (Criteria API + enum whitelist convertToEntityField; twin dynamic ids через findEntitySafe).
- **MEDIUM-1:** нет верхнего cap на pagination limit (OWASP API4:2023, CWE-400) — limit=Integer.MAX_VALUE уходит прямо в SQL + полный countGroups = resource exhaustion; заодно bulk-выгрузка агрегатов. Pre-existing для search, но ветка расширяет поверхность на ~77 агрегирующих endpoint'ов. Рекомендация: централизованный MAX_LIMIT в SimplePaginationParamsHandlerMethodArgumentResolver (закроет старые и новые разом).
- LOW: @Valid на 10 Group-контроллерах (тот же список Дмитрия) — как security-риск: пополнение enum молча поднимает потолок GROUP BY измерений; comment DTO без @Size; group-пайплайн обходит валидацию пагинации (negative offset → PG 500 «OFFSET must not be negative», negative limit → Hibernate 500, limit=0 → молча пустой ответ).
- **INFO вне scope:** SchedulerSearch.domainIdSet мапится из клиентского DTO (SchedulerSearchRestDTOReverseMapper.java:24) — pre-existing потенциальный BOLA-кандидат, отдельный аудит.
- Условия: @Valid обязательно до мержа; limit-cap не дальше следующего релиза.
- Web-источники: OWASP API Security Top 10 2023 (API3 BOPLA, API4 Unrestricted Resource Consumption), Salt Security, Audit Buffet (pagination limits enforced).

---

## Раунд 2 — Столкновение

Навигатор раскладывает позиции на стол. Точки напряжения:

### T1. Cardinality-guard для twin /group — блокер или follow-up?

**Виктор:** «Это блокер, точка. Первый клиент с timestamp-полем или HEAD_TWIN_ID на миллионной базе — секунды latency + сотни MB heap на запрос, OOM под конкурентной нагрузкой. Мой red flag — 3 часа ночи через PagerDuty. Конвенция low-cardinality (docs/architecture/api_counting_architecture.md:588) нарушена кодом — чиним код, а не конвенцию.»

**Игорь:** «Возражаю по таймингу, не по сути. Blast radius ограничен: 37 доменов enum-whitelist'нуты и реально низкокардинальны; открыт только twin — через BasicField whitelist (HEAD_TWIN_ID) и dynamic storage countGroup != null. Клиентов, группирующих twin по текстовым полям, сейчас нет — API выкатывается с синхронным FE, который этих вызовов не делает. Это follow-up тикет, не блокер мержа.»

**Марина:** «Игорь, „клиентов нет" — это аргумент класса „мы не обязаны чинить дверь, пока её не вскрыли". HEAD_TWIN_ID открыт в whitelist уже сейчас — не гипотетический dynamic text, а валидный enum-путь. Кардинальность до N twins. При этом мой дефект HIGH-1 говорит, что каждый запрос страницы дважды материализует все группы. Guard дешёвый: reject-list в resolveGroupProviders — несколько строк кода. Блокер — но маленький блокер.»

**Дмитрий:** «Поддерживаю Марину и Виктора по блокеру. @Size(max=2) ограничивает комбинаторику, но не кардинальность одного измерения — HEAD_TWIN_ID одним полем даёт миллион групп. Добавлю: мой пункт рекомендаций 3 — cap MAX_GROUPS+1 с ServiceException — защищает и enum-пути (user fields 100k кардинальности). Это антипаттерн „long-running sync HTTP" из пакета Виктора.»

**Олег:** «Со стороны security это тот же примитив API4:2023: дорогая агрегация без квоты. Но мой условный слой — MAX_LIMIT пагинации, он перпендикулярен cardinality-guard'у. Два независимых капа: limit страницы и число групп. Оба нужны, оба дешёвые.»

**Виктор (уступка частичная):** «Принимаю градацию: reject-list в resolveGroupProviders (timestamp/decimal/simple → не группируемо) — малая правка до мержа; hard-cap 10k и window-function рефакторинг — follow-up. Но reject-list именно ДО мержа: он закрывает и HEAD_TWIN_ID-класс угроз, потому что... »

**Игорь:** «Стоп, HEAD_TWIN_ID — это BasicField, не storage. Reject-list на storage его не закроет.»

**Виктор:** «Верно, уточняю: два механизма. (а) resolveGroupProviders reject-list для storage-типов (dynamic); (б) для BasicField whitelist — HEAD_TWIN_ID убрать из groupable или принять риск с hard-cap. Hard-cap MAX_GROUPS+1 в countGroups — универсальный safety-valve и для enum-путей. Раз hard-cap дешёвый (setMaxResults(10001) + throw), предлагаю: reject-list + hard-cap до мержа, всё остальное после.»

**Консенсус T1:** reject-list для высококардинальных storage-типов + hard-cap на число групп (ServiceException при превышении) — **обязательно до мержа** (дешёвые правки). Решение по HEAD_TWIN_ID (оставить в whitelist под hard-cap или убрать) — к владельцу с приоритетом «убрать, если FE не использует». Полный рефакторинг (window function / скалярные fast-path'ы для multi-field) — follow-up тикет.

### T2. Восстановление total: window function vs скалярный fast-path

**Марина:** «Мой дефект HIGH-1 — вернуть то, что было в main: countDistinctSingle для single-field plain path + EXISTS null-группы + early-return total==0. Это дёшево, восстанавливает main-поведение, не требует native SQL.»

**Виктор:** «Мой источник (Makandra) показывает: native `COUNT(*) OVER()` строго доминирует — один проход агрегации вместо двух, total приезжает с каждой строкой страницы, Java-материализации нет вообще. Для twin с тяжёлым permission-WHERE два прогона удваивают стоимость фильтра.»

**Дмитрий:** «Техническое возражение: window function не выразима в Criteria API — значит, native query в GroupQueryExecutor. Сейчас компонент изолирован и чистый (Игорь подтвердил: 1 consumer). Native введёт зависимость от SQL-диалекта и сломает единообразие спек-пайплайна (filter-specs применяются к Criteria query — в native их нужно пересобирать строками, а это injection-поверхность, Олег не одобрит). Скалярный fast-path Марины остаётся в Criteria.»

**Олег:** «Подтверждаю: native + string-built WHERE из спек — это регрессия по модели угроз. Скалярный fast-path безопаснее.»

**Виктор:** «Принимаю: window — не до мержа. Но фиксирую как follow-up тикет с EXPLAIN ANALYZE baseline: если p95 /group на twin вырастет, window-function или per-page скалярные запросы станут обязательными. До мержа — fast-path Марины + short-circuit total==0.»

**Консенсус T2:** вернуть скалярный COUNT(DISTINCT) fast-path (single-field plain path) + short-circuit total==0 — **до мержа** (дешёвая реабилитация main-поведения). Window-function single query — follow-up тикет с perf-baseline.

### T3. Tie-break стратегия — синтез Марина ↔ Виктор

**Марина:** «Мой MEDIUM-1: VALUE sort через display-spec не имеет raw tie-break. Два twin-класса с одинаковым i18n-именем → нестабильная пагинация. Фикс: append raw group expression ASC финальным ключом.»

**Виктор:** «Мой MEDIUM-3 смотрит с другой стороны: в COUNT mode (дефолт!) display-aware спеки применяются ради tie-break и тянут i18n/user join'ы без нужды — raw-колонка даёт тот же детерминизм дешевле. Это не конфликт с Мариной, а дополнение: правильная матрица — COUNT mode: count DIR + raw group expr ASC (без display spec); VALUE mode: display spec DIR + raw group expr ASC (tie-break). Сейчас buildGroupValueOrderSpecs применяет display specs в обоих режимах — отсюда мой дефект; и не дополняет raw tie-break — отсюда дефект Марины. Один фикс закрывает оба.»

**Дмитрий:** «Подтверждаю совместимость: applyOrder уже строит count-aggregate первым и пер-полевые ключи после — матрица Виктора/Марины ложится на существующую структуру минимальной правкой: пропускать display spec при sort=COUNT и всегда append raw expression после спеки.»

**Консенсус T3:** единый фикс applyOrder — **до мержа**: COUNT mode = count DIR + raw tie-break (display specs не применять); VALUE mode = display spec DIR + raw tie-break ASC. Закрывает MEDIUM-1 Марины и MEDIUM-3 Виктора одновременно.

### T4. Тесты — до или после мержа?

**Игорь:** «Обязательный тикет СРАЗУ ПОСЛЕ мержа, ~24–36ч контур. Без него следующий домен семейства добавлять нельзя — будет копирование непроверенного кода. Но мерж не блокирую: поверхность выкатывается синхронно с FE, поведенческий риск ограничен enum-доменами.»

**Виктор:** «Возражаю мягко: integration-тест на /group (Testcontainers) с sort COUNT/VALUE + пагинация — именно ДО мержа. Новая ORDER/GROUP логика покрыта нулём тестов, а она — сердце ветки. Регрессию детерминизма страниц поймает прод.»

**Дмитрий:** «Компромисс: минимальный ядро-тест до мержа — applyOrder матрица T3 (COUNT/VALUE × tie-break, 4 кейса) + defaults COUNT/DESC + total vs фактические строки parity. Это ~8ч, не 36. Полный контур Игоря — тикетом после.»

**Марина:** «Поддерживаю ядро до мержа. И добавляю к контур Игоря негативные кейсы Олега: cross-domain searchId на /count/{searchId} и /group/{searchId}, groupFields сверх лимита, negative/huge limit, отсутствие VIEW permission.»

**Консенсус T4:** ядро-тест (~8ч: applyOrder матрица + defaults + parity) — **до мержа**; полный контур (~24–36ч, включая security-негативы) — обязательный тикет сразу после мержа, блокирующий добавление новых доменов в семейство.

### T5. Permission Grouping naming — сейчас или никогда?

**Дмитрий:** «Единственное семейство не переименованное в Group при ~37 переименованных — несогласованность таксономии, MINOR.»

**Даша:** «В FE-доке я уже зафиксировала PermissionGrouping* как exception. Переименование — ещё один sweep по контроллеру/DTO/мапперу/OID — сломает то, что только что выстроено, и расширит FE-миграцию. Кроме того, stem осознанный: коллизия с PermissionGroup entity.»

**Игорь:** «Согласен с Дашей: осознанное исключение, задокументированное, — это не долг, а решение. Фиксируем в docs/conventions/dto_code_convention.md rationale (коллизия со существующей сущностью PermissionGroup).»

**Консенсус T5:** не переименовывать; задокументировать rationale исключения (коллизия с entity PermissionGroup) — до мержа, правка одной строки в conventions.

### T6. UserGroupController — забыли или осознанно?

**Даша:** «UserGroupField.status поддержан кодом, endpoint не выставлен — FE-док §4 говорит „no low-cardinality group fields exposed", что фактически неверно.»

**Игорь:** «Не добавлять endpoint в этом релизе — scope creep на фоне 89 endpoint'ов. Либо убрать GroupField enum до следующего тикета, либо оставить код и поправить FE-док на „not exposed yet". Дешевле второе.»

**Марина:** «А FE-док — контракт, которым FE руководствуется. „Not exposed yet" честно.»

**Консенсус T6:** endpoint не добавлять (follow-up тикет на UserGroupController); FE-док §4 исправить на «supported in code, not exposed yet» — до мержа.

### T7. Коммит-дисциплина TWINS-953/956

**Игорь:** «360 файлов таксономии закоммичены под TWINS-953, SQL-сортировка (8 файлов) — под TWINS-956. Разделять поздно и дорого (rebase-хирургия); фиксируем как процессный урок: следующий sweep такого масштаба — отдельный тикет.»

**Все:** принято без возражений.

---

## Раунд 3 — Углубление: решения по открытым вопросам

### D1. Список обязательных правок до мержа (консолидированный)

| # | Правка | Источник | Трудоёмкость |
|---|---|---|---|
| 1 | FE-синхронизация трёх semantic swap'ов (twin, permission, twin_factory/trigger) — release-gate | Марина, Игорь, все | организационное |
| 2 | Cardinality-guard: reject-list storage-типов в resolveGroupProviders + hard-cap MAX_GROUPS (ServiceException) | Виктор, Марина, Дмитрий | ~2–4ч |
| 3 | Скалярный COUNT(DISTINCT) fast-path для single-field plain path + short-circuit total==0 | Марина, Виктор, Игорь | ~2–4ч |
| 4 | applyOrder матрица: COUNT = raw tie-break без display specs; VALUE = display spec + raw tie-break | Марина, Виктор, Дмитрий | ~2ч |
| 5 | `@Valid` на 10 Group-контроллерах (Factory* ×9 + TwinPointer) | Дмитрий, Олег | ~30мин |
| 6 | `@Size(max=2)` на CommentGroupRqDTOv1 + CommentGroupConfiguredRqDTOv1 | Даша, Дмитрий, Олег | ~10мин |
| 7 | narrow: TwinSearchExtendedDTOv1 → TwinSearchExtendedDTOv2 в TwinCountConfiguredRqDTOv1 + TwinGroupConfiguredRqDTOv1 | Даша (верифицировано) | ~30мин |
| 8 | `getGroupResult` → `getCountResult` обратно (FieldTyperCountChildrenByStatus:37, V2:36, тест-комментарий) | Игорь (верифицировано) | ~15мин |
| 9 | Javadoc/doc-drift: ConfiguredSearchService:105-109, EntitySearchService:311 («lightweight»), api_counting_architecture.md (emptySearch/newSearch, сигнатуры с Locale, пример с sortDirection, Status), configured_search_architecture.md (6 generic-параметров), api_sorting_architecture.md:165 | Игорь, Дмитрий, Марина | ~1–2ч |
| 10 | Error message TwinSearchService:234 «not groupable» → «not sortable» | Дмитрий | ~5мин |
| 11 | Pagination-guard в пагинированном groupByFields (offset≥0, limit≥1 → 400) | Дмитрий, Олег, Игорь | ~30мин |
| 12 | FE-док правки: §3 base names (CountDTOv1→GroupDTOv1), §4 «not exposed yet» (user et al.), §6 @Size(max=2) + @Schema defaultValue на sort/sortDirection | Даша | ~1ч |
| 13 | Ядро-тест: applyOrder матрица (COUNT/VALUE × tie-break) + defaults + parity total/rows | Виктор, Дмитрий, Марина | ~8ч |
| 14 | Документировать rationale PermissionGrouping* exception в dto_code_convention.md | Дмитрий, Даша, Игорь | ~10мин |
| 15 | Удалить .bak-файлы из рабочего дерева (hygiene; в мерж не попадают) | Дмитрий, Даша, Виктор | ~5мин |

Суммарно ~18–26ч работы до мержа (плюс организационный FE-gate).

### D2. Follow-up тикеты (сразу после мержа, не блокируют)

| # | Тикет | Источник |
|---|---|---|
| F1 | Полный тестовый контур ~24–36ч (GroupQueryExecutor SQL-тесты, groupByFields unit, ConfiguredSearchService paths, контрактный smoke, security-негативы: cross-domain searchId, лимиты, permissions). Блокирует добавление новых доменов в семейство | Игорь, Виктор, Олег |
| F2 | Window-function single-query total (`COUNT(*) OVER()`) + EXPLAIN ANALYZE baseline p50/p95/p99 для twin /group; pg_stat_statements review новых endpoint'ов | Виктор |
| F3 | Централизованный MAX_LIMIT пагинации в SimplePaginationParamsHandlerMethodArgumentResolver (OWASP API4, ориентир 100–1000) — закрывает старые и новые endpoint'ы | Олег |
| F4 | Рефакторинг countGroups multi-field (избавиться от load-all для общего случая) + решение по HEAD_TWIN_ID в whitelist | Виктор, Марина |
| F5 | UserGroupController (endpoint для поддержанного UserGroupField.status) | Даша, Марина |
| F6 | Удаление мёртвого кода: неpaginated groupByFields(S, Set) overload + loadGroupRows | Дмитрий, Игорь |
| F7 | Runtime-guard на to-one join в grouped sort specs (assert join attribute type) + типобезопасный маркер-интерфейс для query-mutating specs | Дмитрий, Виктор, Игорь |
| F8 | Короткий TTL-кэш для countConfigured/groupConfigured по searchId (30–60с) | Виктор |
| F9 | Отдельный security-аудит SchedulerSearch.domainIdSet (pre-existing BOLA-кандидат, вне ветки) | Олег |
| F10 | Процессный урок: sweep-изменения такого масштаба — отдельный JIRA-тикет (traceability) | Игорь |

### D3. Открытые вопросы (зафиксированы, не разрешены панелью)

1. **NULL-группа для dynamic twin полей:** twins без значения поля попадают в одну NULL-группу через LEFT join provider'а (TwinFieldStorage.java:69) — осознанное API-поведение, но не задокументировано в FE-доке. Вопрос владельцу: документировать или фильтровать?
2. **Total/page без транзакции:** возможна рассинхронизация при конкурентной записи. @Transactional(readOnly) на groupByPages — решение отложено до perf-baseline (Виктор: readOnly-транзакция дешёвая, но снимок MVCC и так стабилен внутри запроса; вопрос корректности скорее теоретический).
3. **Оценка «user fields 100k кардинальности»** для OWNER/ASSIGNEE/CREATOR: принят риск под hard-cap; при росте базы пользователей домена пересмотреть whitelist.

### D4. Опровергнутые/уточнённые утверждения (верификация Навигатора по коду)

- Виктор INFO: «backlog-индекс twin_created_at_id_index untracked» — **опровергнуто**: `git ls-files` подтверждает, что файл git-tracked. Пункт снят.
- Игорь проблема #1 (getGroupResult) — **подтверждено**: `FieldTyperCountChildrenByStatus.java:37` `default Long getGroupResult(...)` возвращает скалярный Long.
- Даша MEDIUM-1 (narrow) — **подтверждено**: оба DTO используют TwinSearchExtendedDTOv1 (с `List<TwinSortDTOv1> sorts` :22); free TwinCountRqDTOv1.search = TwinSearchExtendedDTOv2 (без sorts). Рекомендация narrow→v2 одновременно убирает утечку и выравнивает версии.

---

## Quality Gates

- [x] Все 6 выбранных экспертов высказались (ни один не «пропал»)
- [x] Марина «Скальпель» нашла контраргументы (HIGH-1/HIGH-2/MEDIUM-1 + возражение Игорю по T1) — дискуссия не поверхностная
- [x] Каждый эксперт применил свои antipatterns (Виктор: long-running sync HTTP, no baseline; Олег: API3/API4, input validation; Дмитрий: side-effecting Specification хрупкость; Игорь: deprecation best practices)
- [x] Рекомендации конкретные: file:line, имена классов/спек/enum'ов, трудоёмкость в часах
- [x] Риски имеют mitigation strategies (D1/D2)
- [x] ≥2 web-источника с URL: OWASP API Top 10, Hibernate Discourse, SO, Spring Data JPA #812, Vlad Mihalcea, learnsql.com, Zalando Guidelines, Mintlify, Makandra, DBA StackExchange, Percona, Salt Security, Audit Buffet
- [x] Разногласия документированы: T1 (Виктор+Марина+Дмитрий «блокер» vs Игорь «follow-up» — разрешено градацией), T2 (Виктор «window» vs Марина+Дмитрий+Олег «Criteria scalar» — разрешено по безопасности/изоляции), T4 (Виктор «до» vs Игорь «после» — компромисс ядро/полный контур)

---

## Синтез

### Финальные позиции экспертов

- **Марина:** «Ветка здоровая, но три моих условия (fast-path, tie-break, FE-gate) не сняты дискуссией — они в D1. Мерж после D1.»
- **Игорь:** «Архитектурно ветка чистая; мои дешёвые правки (getCountResult, javadoc, doc-drift) вошли в D1. Тестовый тикет F1 обязателен — иначе долг станет невозвратным по мере роста семейства.»
- **Дмитрий:** «SQL-семантика корректна, web-источники это подтверждают. @Valid-дефект и javadoc — обязательны; остальное моё — follow-up. Мерж после D1.»
- **Даша:** «Контракт консистентен, FE-док точен на ~95%. Мои три правки контракта (narrow, @Size, FE-док) в D1 — после них мерж.»
- **Виктор:** «Снимаю блокер по cardinality до уровня „дешёвый reject-list + hard-cap до мержа" — этого достаточно, чтобы не получить PagerDuty в 3 ночи. Fast-path и tie-break-матрица в D1. Baseline и window — F2.»
- **Олег:** «Критичных дыр нет: access-control матрица чистая, domain isolation держится. @Valid в D1; MAX_LIMIT — F3 не дальше следующего релиза. Мерж после D1.»

### Ключевые выводы (на чём сошлись)

1. **Вердикт: мержить при условиях (6/6).** Архитектура SQL-сортировки групп корректна и подтверждена по коду и внешним источникам; таксономия чистая; security-матрица безупречна.
2. **Главный технический долг — countGroups:** load-all-rows + .size() дважды на страницу + отсутствие cardinality enforcement для twin. Панель сошлась на дешёвом пре-мерж пакете (reject-list + hard-cap + scalar fast-path + short-circuit) вместо дорогого рефакторинга.
3. **FE-синхронизация — единственный организационный блокер:** три semantic swap'а ломают клиентов молча (scalar вместо rows без 404). Handoff-док полный и точный, миграция FE должна выкатываться синхронно.

### Топ-риски с mitigation

1. **FE silent breakage на 3 swapped endpoint'ах** (высокий, блокирующий) → release-gate: FE-миграция по ai/handoff/TWINS-956-handoff.md синхронно с бэком.
2. **Memory-bound /group на высококардинальных полях twin** (средний, растущий; HEAD_TWIN_ID уже в whitelist) → D1#2 reject-list + hard-cap до мержа; F4 полный рефакторинг.
3. **Тестовый долг на сердце ветки** (applyOrder/defaults/parity покрыты нулём) → D1#13 ядро-тест до мержа (~8ч), F1 полный контур (~24–36ч) — блокирует новые домены семейства.

### Инсайты (неожиданные находки)

- **@Valid отсутствует в 10 контроллерах** (Дмитрий, независимо подтверждён Олегом) — конвенция @Size(max=2) фактически не enforced нигде в factory-семействе; эталон comment имел @Valid, copy-paste пропуск.
- **COUNT-mode тянет display-aware join'ы** (Виктор) — дефолтный путь несёт лишние i18n/user join'ы ради tie-break; вместе с MEDIUM-1 Марины даёт один общий фикс (матрица T3).
- **Semantic overshoot `getGroupResult`** (Игорь) — ветка, учящая различать count/group, сама переименовала scalar-метод в Group.
- **Утверждение Виктора об untracked-индексе опровергнуто верификацией** (consensus ≠ truth — правило сработало).
- **Независимое пересечение экспертов:** countGroups отмечен 4 экспертами (Марина, Дмитрий, Игорь, Виктор), @Valid — 2 (Дмитрий, Олег), comment @Size — 3 (Даша, Дмитрий, Олег), doc-drift ConfiguredSearchService:108 — 3 (Марина, Дмитрий, Игорь) — независимые находки совпали, что повышает их надёжность.

### Источники (ключевые)

- OWASP API Security Top 10 2023: https://owasp.org/API-Security/editions/2023/en/0x11-t10/ (API3 BOPLA, API4 Unrestricted Resource Consumption)
- Hibernate Discourse — count over with group by: https://discourse.hibernate.org/t/hibernate-criteria-count-over-with-group-by/1397
- Makandra — paginate and count in one query (COUNT(*) OVER()): https://makandracards.com/makandra/513145-postgresql-paginate-count-one-query-window-functions
- Zalando RESTful API Guidelines — deprecation: https://github.com/zalando/restful-api-guidelines/blob/main/chapters/deprecation.adoc
- Spring Data JPA #812 (toPredicate дважды): https://github.com/spring-projects/spring-data-jpa/issues/812
- Vlad Mihalcea — Spring Data JPA Specification: https://vladmihalcea.com/spring-data-jpa-specification/
- learnsql.com — must appear in GROUP BY: https://learnsql.com/blog/must-appear-in-group-by-clause/
- Percona — window functions in PostgreSQL 15: https://www.percona.com/blog/introducing-performance-improvement-of-window-functions-in-postgresql-15/
- Salt Security — API4:2023: https://salt.security/blog/api4-2023-unrestricted-resource-consumption
- Mintlify — API deprecation guide: https://www.mintlify.com/library/api-deprecation
