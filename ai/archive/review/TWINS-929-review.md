# Протокол экспертной панели — ревью ветки TWINS-929

**Дата:** 2026-10-06
**Задача:** Code review ветки TWINS-929 («[filler] migrate to batch item processing») перед мержем в main. Ветка также включает TWINS-924 (batch field value lookupers), TWINS-931 (lookup-методы → TwinClassFieldEntity), TWINS-937 (batch field lookupers + TwinClassFieldService).
**Тип:** Код-ревью
**Объём:** 167 файлов, +3431/−3022 (filler — 68, lookuper — 25, тесты — 52, миграции backlog — 5, conditioner — 5, прочее — 17)

---

## Вердикт панели

**НЕ merge в текущем виде — merge после 6 точечных фиксов (суммарно ~1–2 часа).**

Архитектура признана правильной всеми пятью экспертами: N+1 в factory-pipeline устранён архитектурно (O(S×N) → O(S) запросов), контракт batch-first с `final`-шаблонами, 13 классов-клонов схлопнуты в параметризованные, тесты не ослаблены. Но data-миграции содержат **два гарантированных бага** (один ломает существующие конфиги, второй роняет саму миграцию), плюс конфигурационная дыра → ClassCastException в проде.

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор (основной контекст, разрешал фактические разногласия аудитом кода)
- **Марина «Скальпель»** — критик / Devil's Advocate
- **Игорь «Телескоп»** — системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring — *подключён: ядро изменений — Java-контракты featurer-платформы*
- **Виктор «Секундомер»** — performance — *подключён: заявленная цель тикета — устранение N+1*
- **Тимур «Индекс»** — DBA/миграции — *подключён: 5 data-миграций, ремап 13 удалённых featurer-классов*

Раунд 1 — 5 независимых субагентов параллельно (изоляция мнений обеспечена). Раунды 2–3 — в общем контексте.

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель» — критик
**Вердикт: merge с условиями (1 блокер).**
- 🔴 Миграция 04 ломает ремап 2343 → 2322: целевой 2322 требует non-optional `linkField`, миграция переносит только `fieldLookuper`, ключ `twinClassFieldId` не переименовывает → «Incorrect non-optional param[linkField]» при первом выполнении каждого мигрированного шага
- 🔴 Сужение изоляции ошибок до `ServiceException` в `FieldLookuperNearest.java:33`, `FieldLookuperNavigated.java:76,92,107` — «утонувший» MAJOR из TWINS-924
- 🟡 мёртвые featurer-строки; null-assignee у 2343-шагов теперь abort вместо тихого null (замолчанное изменение семантики); docs и javadoc ссылаются на удалённые классы; нет процессорных тестов step-major
- ✅ Тесты проверила попарно с main — **не ослаблены** (один усилен); покрытие миграций 12/13 корректно; defaults выверены по коду main

### Игорь «Телескоп» — системный аналитик
**Вердикт: merge с условиями.**
- 🔴 `FeaturerTwins.java:220` — `ID_2335` помечен `//free id`, но занят (`FillerFieldFromItemOutputLinked.java:26`) → риск молчаливой коллизии в `featurerMap.put`
- 🔴 CCE-дыра (независимо от Дмитрия)
- 🔴 13 мёртвых featurer-строк: `syncFeaturers()` только upsert, удаления нет → UI показывает удалённые филлеры → runtime «Can not load featurer»
- 🟡 миграция 02 перезаписывает существующий `fieldLookuper`, 03 — нет (несимметрично); regexp из 15 альтернатив дублирует enum; docs — паттерн-док, но не ADR (нет «почему схлопнули», migration map только в SQL-комментариях)
- Положительное: слоистость чиста (`FactoryItemsBatch` — домен без сервисных зависимостей; `TwinService.loadTwinFields` — переиспользуемый bulk-примитив); транзакционность двухфазная — частично заполненных сущностей в БД быть не может

### Дмитрий «Бин» — Java/Spring
**Вердикт: merge с условиями.**
- 🔴 Config-validation gap → CCE: `TWIN_FACTORY_LOOKUPPER_REGEXP` допускает все 17 значений для всех филлеров, потребители кастят в семейство (`FillerFieldFromItemOutputLinked.java:58`, `FillerFieldFromContext.java:50` и ~15 мест) — «легальный» конфиг роняет фабрику; хук `extraParamsValidation` (`Featurer.java:37`) существует, но не используется никем
- 🟡 `handleItemError` (`Filler.java:45-47`) теряет stack trace — `log.warn` без `ex`; `LookupResult` на field-based mutable equals при identity-дисциплине `FactoryItemsBatch`; stale «2370» в комментарии миграции 03; `beforeFill` без `Properties` не задокументирован как ограничение
- **Семантический сдвиг item-major → step-major**: `getFreshestValue` теперь видит незакоммиченные значения чужих items того же шага — детерминированнее старого (которое зависело от позиции в HashSet), но меняет наблюдаемое поведение конфигов с кросс-читками
- ✅ FillerAtomic — не escape-hatch (20 из ~55 филлеров, пер-item тело = «in-memory only»); миграции идемпотентны; обязательность параметров после миграций безопасна (`FeaturerParam.optional()` default false + INCORRECT_CONFIGURATION на extract)

### Виктор «Секундомер» — performance
**Вердикт: merge с условиями.**
- Ядро тикета выполнено честно: **O(S×N) → O(S)** (пример: 500 items × 8 steps ≈ 8000 → ~25 запросов; при 0.5–1 мс RTT — ~4–8 с → ~15–25 мс на filler/lookuper-фазу)
- Механика preload корректна: дедупликация на 3 уровнях (`Kit` по id, `isLoaded` short-circuit, `LinkedHashSet` + один `findEntitiesSafe`), identity-сеты (правильно для mutable `FactoryItem`), O(n) маппинг, кэши (`TwinClassFieldService` — `CacheSupportType.REQUEST`, `@Cacheable`)
- 🔴 N+1 остался в 2 филлерах: `FillerForwardLinkFromOutputTwinByTwoLinkedTwin` (:84, :105, :118) и `FillerForwardLinkFromOutputTwinByLinkDstTwinAndHead` (:58, :83) — не регрессия, но цель тикета выполнена не полностью; готовый инструмент `NavigationStage.forwardLink()/head()` уже есть
- 🟡 нет чанкинга IN-списков — при >32 767 bind-параметров pgjdbc даёт жёсткий отказ (масс-операции × multiplier); нет baseline (ни бенчмарка, ни query-count теста); per-item `logDetailed()` в цикле шагов (`FactoryProcessorImpl.java:261`)

### Тимур «Индекс» — DBA
**Вердикт: НЕ merge в текущем виде (2 однострочных блокера в SQL + отсутствие deprecated-миграции).**
- 🔴 bare `-` на hstore в `V1.4.xx.05:6` (`filler_params - 'linksIds'`) — оператор перегружен (hstore-hstore), в этом же репо задокументирован эмпирический фейл: применённая `V1.4.372.01` и backlog `V1.4.xx.01` обе используют `delete(hstore, text)` и объясняют почему; файл 05 — единственный с bare `-` → высокая вероятность падения Flyway в релизе
- 🔴 (снят после аудита Навигатора) ссылка на «2370» — оказалась только в комментарии шапки миграции 03, UPDATE корректно пишут 2335; остаётся стейл-комментарий
- 🟡 orphan-строки `featurer` (12 id) без `deprecated=true` — доступны в пикерах → runtime-ошибки; категорически НЕ DELETE (FK CASCADE снесёт pipeline steps)
- 🟡 rollback-асимметрия: 6 семейств (2311/2365/2363→2323, 2314/2352→2324, 2328/2343→2322, 2336→2335) при откате кода без отката БД молча меняют источник данных; нейминг `TWIN-929` vs конвенция `TWINS-XXX` всех 416 миграций; backlog-миграции не исполняются ни в одном автотесте (Flyway locations не переопределены) — оба блокера CI не поймает
- ✅ Механика ремапа 12/13 пар верифицирована построчно против кода main/ветки; миграция 02 — образцовая (взять шаблоном); идемпотентность всех 5 файлов выдержана

### Точки напряжения (выявлены Навигатором)
1. **Факты по миграции 03** — Тимур: FK violation на 2370; Марина: ремап корректен → конфликт разрешён аудитом (права Марина)
2. **Факты по миграции 04** — Марина: сломан; Тимур: корректен → конфликт разрешён аудитом (права Марина)
3. **Срочность CCE-фикса** — Дмитрий: можно fast-follow; Игорь/Марина: до мержа
4. **Catch ServiceException vs Exception** — Марина: код-фикс; Дмитрий: достаточно javadoc
5. **Query-count тест как условие мержа** — Виктор: да; остальные: условие релиза

---

## Раунд 2 — Столкновение

Навигатор разложил позиции и разрешил фактические конфликты прямым аудитом кода (SQL 03/04/05, `FillerBasicsAssigneeFromContextFieldTwinAssignee` (2322), старый 2343 из main, `FeaturerTwins.java`, прецедент `V1.4.372.01`):

- **Т1 (миграция 03):** UPDATE пишут 2335, «2370» — только в шапке. Блокер Тимура снят; стейл-комментарий остаётся обязательным фиксом. *Тимур принял поправку, отметив, что вводящий в заблуждение комментарий сам стал причиной ложного блокера — аргумент за его исправление.*
- **Т2 (миграция 04):** подтверждён блокер Марины. Старый 2343: required `twinClassFieldId`; новый 2322: required `linkField` (`FillerBasicsAssigneeFromContextFieldTwinAssignee.java:38`) + optional `fieldLookuper`; миграция добавляет только `fieldLookuper`. *Тимур принял: сверил семантику значений, но не имена required-ключей — добавил в чеклист.*
- **Т3 (CCE):** консенсус «до мержа» — хук валидации существует (`FeaturerService.checkValid:351` → `extraParamsValidation`), фикс локализован.
- **Т4 (catch):** компромисс: в per-item изоляторах lookupеров — `catch Exception` (паритет с `FillerFieldLookup.fill:35-42` и с main), в bulk-фазах — `ServiceException` + javadoc «bulk-фаза = batch-level failure». Это точно воспроизводит гранулярность skip'а из main.
- **Т5 (мёртвые строки):** консенсус — миграция 06 с `UPDATE featurer SET deprecated = true WHERE id IN (2303,2311,2312,2314,2315,2328,2336,2337,2343,2352,2363,2365)` (перед написанием сверить точное имя колонки по `FeaturerEntity`/cambium).
- **Т6 (query-count тест):** компромисс — тикет до мержа, реализация до первого прод-релиза ветки.

## Раунд 3 — Углубление (финальный merge-чеклист)

Спорных пунктов не осталось; панель сошлась на分级: блокеры → условия мержа → strongly recommended → follow-up. Дополнительно Тимур поднял операционный риск rolling-деплоя (окно «старый код / перемапленная БД») — mitigation: обратный SQL в комментариях миграций + уведомление владельцев окружений.

---

## Найденные проблемы в коде (сводный список, по приоритету)

### 🔴 Блокеры мержа

| # | Проблема | Место | Фикс |
|---|---|---|---|
| 1 | Ремап 2343→2322 не переносит required-ключ `twinClassFieldId` → `linkField` — все мигрированные шаги падают при первом выполнении | `V1.4.xx.04` строка 3 | `filler_params = delete(filler_params,'twinClassFieldId') \|\| hstore('linkField', filler_params->'twinClassFieldId') \|\| hstore('fieldLookuper','fromItemOutputUncommitedFields')` |
| 2 | Bare `-` на hstore — задокументированный в этом же репо фейл (V1.4.372.01), миграция упадёт при применении | `V1.4.xx.05:6` | `delete(filler_params, 'linksIds')` |
| 3 | `ID_2335` помечен `//free id`, но занят — риск молчаливой коллизии `featurerMap.put` | `FeaturerTwins.java:220` | убрать `//free id` (2336/2337 — корректно free) |
| 4 | CCE: regexp параметра допускает все значения, потребители кастят в семейство → raw ClassCastException в проде на «легальном» конфиге | `FillerFieldFromItemOutputLinked.java:58`, `FillerFieldFromContext.java:50`, 2322 `fill()` и ~15 мест | family-scoped `extraParamsValidation` (хук `Featurer.java:37`) в FillerFieldLookup / FillerFieldLookupLinked / 2322, либо два regexp-типа параметра |
| 5 | Асимметрия изоляции: lookup-изоляторы ловят только `ServiceException`, циклы филлеров — `Exception`; RTE одного item валит весь optional-шаг для всех items (в main падал один item) | `FieldLookuperNearest.java:33`, `FieldLookuperNavigated.java:76,92,107` | per-item: `catch Exception`; bulk-фазы: javadoc «batch-level» |
| 6 | Стейл-комментарий «merged param-driven filler 2370» — id не существует, цель 2335 (уже стоил одному ревьюеру ложного блокера) | `V1.4.xx.03` шапка | 2370 → 2335 |

### 🟡 Strongly recommended (в этой же ветке)

7. Миграция 06: `deprecated = true` для 12 мёртвых featurer-строк (НЕ DELETE — CASCADE)
8. `handleItemError`: передавать `ex` в `log.warn` + cause в обёртку (`Filler.java:45-55`)
9. docs: убрать ссылки на удалённые `FieldLookuperLinkedTwinByField/ByLink` (`docs/architecture/featurer_architecture.md`, javadoc `FieldLookuperLinked.java:9-10`); добавить абзац о step-major видимости незакоммиченных значений; migration map «старый филлер → новый + param» в доку
10. Переименовать 5 файлов `TWIN-929_*` → `TWINS-929_*` (конвенция всех 416 миграций) до переноса из backlog

### Follow-up тикеты (не блокируют мерж)

- Query-count integration-тест: «число запросов на шаг не зависит от N» (datasource-proxy + Testcontainers) — до первого прод-релиза ветки
- Чанкинг IN-списков (или `= ANY(array)`) в `EntitySecureFindServiceImpl.load/findEntities` — до первого массового запуска фабрик (лимит pgjdbc 32 767 bind-параметров)
- Перемигрировать `FillerForwardLinkFromOutputTwinByTwoLinkedTwin`, `FillerForwardLinkFromOutputTwinByLinkDstTwinAndHead` на `NavigationStage` (остаточный N+1)
- Процессорные тесты: step-major порядок, optional-шаг с частичными падениями, rollback-эквивалентность, cross-item видимость
- Smoke-прогон реальных factory-конфигов (кросс-читки; шаги на 2343/2337-семействах)
- CI: smoke-применение `db/migration_backlog/` поверх `db/migration/` в Testcontainers (оба блокера CI не ловит)
- Обратный SQL в комментариях миграций (дешёвая страховка отката; 6 семейств при откате кода молча меняют источник данных)
- `LookupResult` → `IdentityHashMap` (паритет с дисциплиной `FactoryItemsBatch`); `inject/findField` helper в `BaseUnitTest`
- Замер памяти на массовой фабрике (решение о chunking по heap)
- Уведомить владельцев dev/stage-окружений: деплой main между мержем и релизом с живыми конфигами на старых id → runtime-падения пайплайнов
- Продуктовый вопрос: null-assignee у мигрированных 2343-шагов теперь abort вместо тихого null — подтвердить желательность

---

## Quality Gates ✓

- [x] Все 5 экспертов высказались (ни один не «пропал»)
- [x] Марина нашла контраргументы: блокер в миграции 04, оспорила вердикт Тимура по 04, вскрыла «утонувший» MAJOR из TWINS-924
- [x] Антипаттерны проверены по чеклистам каждым экспертом (найдено: N+1 ×2, CCE-дыра, catch-сужение, отсутствие baseline/чанкинга, orphan-строки, hstore-оператор, два источника истины regexp/enum)
- [x] Рекомендации конкретные: файлы, строки, SQL-выражения
- [x] Риски с mitigation strategies
- [x] Источники с URL: 20+ (см. ниже)
- [x] Разногласия документированы: Т1–Т6, из них 2 разрешены аудитом кода, 4 — компромиссом в Раундах 2–3

---

## Синтез

### Ключевые выводы

1. **Архитектурная цель достигнута**: O(S×N) → O(S) запросов, preload-механика каноническая (DataLoader-паттерн), контракт batch-first с `final`-шаблонами воспроизводит семантику ошибок main (кроме пойманных исключений — блокер №5). Долг 15 классов-клонов выплачен: 73 → 63 класса, новый вариант = значение параметра, а не класс.
2. **Слабое место ветки — data-миграции**: механика ремапа продумана (12/13 пар верифицированы построчно, идемпотентность, guard'ы, миграция 02 — образцовая), но два гарантированных бага (ключ 2343, bare `-`) и системный пробел (нет deprecated-миграции для orphan-строк). Ни один из них не ловится текущим CI.
3. **Панельная кросс-валидация сработала в обе стороны**: CCE-дыру независимо нашли двое; но двое также ошиблись в разных местах аудита миграций (Тимур — 03 по комментарию, Марина — пропустила bare `-`, найденный Тимуром). Вывод: миграции этого класса требуют как минимум парной сверки и smoke-прогона в CI.

### Рекомендации (по приоритету)

| # | Действие | Приоритет | Обоснование | Поддерживают |
|---|---|---|---|---|
| 1 | Фиксы блокеров 1–6 (SQL ×2, `//free id`, CCE-валидация, catch-паритет, комментарий 03) | Критический — до мержа | Гарантированный брик конфигов (2343), падение миграции (05), runtime-CCE | вся панель |
| 2 | Миграция 06 `deprecated=true` + docs-чистка + переименование TWINS-929 | Высокий — в этой же ветке | Orphan-строки в UI → runtime-ошибки; greppability | Игорь, Марина, Тимур |
| 3 | Query-count тест + smoke backlog-миграций в CI | Высокий — до первого прод-релиза | Защита оптимизации от регрессии; класс SQL-ошибок, невидимый для CI | Виктор, Тимур |
| 4 | Чанкинг IN + перемиграция 2 филлеров + процессорные тесты | Средний — follow-up тикеты | Риск масс-операций; полнота цели тикета | Виктор, Марина |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|---|---|---|---|---|
| 2343-конфиги ломаются после релиза (без фикса 1) | Высокая (гарантированно при наличии шагов) | Аборт фабрик у клиентов | Фикс миграции 04 до мержа | Автор ветки |
| Массовые операции упираются в 32 767 параметров | Средняя | Жёсткий отказ прогона фабрики | Чанкинг/ANY-array в EntitySecureFindServiceImpl | Backend |
| Окно rolling-деплоя «старый код / новая БД» | Низкая (зависит от числа реплик) | Молчаливая смена источника у 6 семейств | Обратный SQL в комментариях; вопрос DevOps о числе реплик | DevOps |
| Поведение кросс-читок изменилось (step-major) | Низкая | Отличие результата фабрики от старого | Smoke на реальных конфигах + абзац в доке | QA |

### Инсайты

- **Комментарий-как-документация окупается**: правило про `delete(hstore, text)`, записанное в V1.4.372.01, мгновенно подтвердило блокер №2; правило, записанное только в голове автора, — нарушилось в файле 05 той же ветки.
- **Стейл-комментарий стоил ложного блокера**: «2370» в шапке миграции 03 отправил DBA-ревьюера по ложному следу — комментарии в data-миграциях должны верифицироваться так же, как код.
- **`V1.4.372.01` (TWINS-920) уже чистила `linkId` у того же 2343** — история филлера 2343 состоит из последовательных заплаток; его коллапс в 2322 — правильное закрытие этой истории (при условии фикса ключа).
- **Конвенция «bulk вместо циклов» из CLAUDE.md получила контрактное воплощение** — `FillerAtomic` с `final`-батч-методом делает N+1 структурно невозможным для новых филлеров.

### Нерешённые разногласия

- Срочность query-count теста: Виктор — условие мержа, остальные — условие релиза. Компромисс зафиксирован (тикет до мержа, код до релиза).
- `beforeFill(Properties)` как следующий шаг контракта (Дмитрий) vs фиксация текущей формы (не обсуждалось детально) — оставлено автору ветки как ADR-вопрос.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** «Merge с условиями — блокер локализован одной строкой SQL. Семантику skip обязательна к выравниванию с main — это не вкус, а совместимость поведения.»
- **Игорь «Телескоп»:** «Правильная выплата долга, но big-bang contract без deprecation-фазы обязан компенсироваться пост-контрактной гигиеной — deprecated-миграция и migration map в доке.»
- **Дмитрий «Бин»:** «Дизайн добротный, CCE-дыра — единственное, что действительно злит: хук валидации существовал, осталось было его вызвать.»
- **Виктор «Секундомер»:** «O(S×N) → O(S) — честно и проверяемо статически; но до релиза нужны числа — хотя бы один query-count тест и пара замеров на dev-стенде.»
- **Тимур «Индекс»:** «Два однострочных блокера в SQL и отсутствие deprecated-миграции; после фиксов — merge: остальная механика верифицирована построчно. И добавьте CI-прогон backlog-миграций — этот класс ошибок невидим для текущего пайплайна.»

---

## Источники

1. https://www.tothenew.com/blog/hibernate-n-1-query-problem-causes-solutions-and-production-best-practices — Hibernate N+1 (Виктор)
2. https://edge-case.hashnode.dev/the-n-1-problem-in-spring-data-jpa-a-practical-guide — Spring Data JPA N+1 (Виктор)
3. https://netflix.github.io — DataLoader pattern (Виктор)
4. https://docs.spring.io/spring-batch/reference/step/chunk-oriented-processing.html — chunk-контракты (Дмитрий)
5. https://www.baeldung.com/spring-batch-tasklet-chunk — Tasklets vs Chunks (Дмитрий)
6. https://refactoring.guru/design-patterns/strategy — Strategy (Дмитрий)
7. https://ieftimov.com/posts/pattern-to-pattern-template-method-strategy/ — Template Method & Strategy (Дмитрий)
8. https://www.javathinking.com/blog/what-is-the-solution-for-the-n-1-issue-in-jpa-and-hibernate/ — JPA N+1 (Дмитрий)
9. https://martinfowler.com/bliki/ParallelChange.html — Parallel Change (Игорь)
10. https://blog.thepete.net/blog/2023/12/05/expand/contract-making-a-breaking-change-without-a-big-bang — Expand/Contract (Игорь)
11. https://adidas.gitbook.io/api-design-guidelines/ — Batch operations, all-or-nothing (Игорь)
12. https://oneuptime.com/blog/blog/how-to-handle-partial-success-in-bulk-api-operations/ — Partial success (Игорь, Марина)
13. https://handbook.eng.kempnerinstitute.harvard.edu/ — Design principles (Игорь)
14. https://softwareengineering.stackexchange.com/questions/333439/should-a-single-failure-fail-a-bulk-operation — fail-vs-skip (Марина)
15. https://docs.spring.io/spring-batch/reference/common-patterns.html — skip policies (Марина)
16. https://docs.temporal.io/design-patterns/batch-processing-patterns — batch failure models (Марина)
17. https://community.dynamics.com/g/forums/thread/375890/plugin-registration-error — plugin registration after class delete (Марина)
18. https://stackoverflow.com/questions/43850593/idempotent-migrations-when-using-flyway — идемпотентность Flyway (Тимур)
19. https://www.deployhq.com/blog/master-your-database-migrations-with-flyway-a-comprehensive-guide-for-all-projects — phased migrations (Тимур)
20. https://dba.stackexchange.com/questions/333410/postgresql-15-error-operator-is-not-unique-unknown-double-precision — резолюция перегруженных операторов (Тимур)
21. Прецеденты репозитория: `db/migration/V1.4.372.01__TWINS-920_*.sql`, `V1.4.xx.01` (правило `delete(hstore, text)`) — аудит Навигатора

---

*Протокол сгенерирован навыком «Экспертная панель». Аудит фактов Раунда 2 выполнен Навигатором по: V1.4.xx.03/04/05.sql, FillerBasicsAssigneeFromContextFieldTwinAssignee.java (2322), main:FillerBasicsAssigneeFromOutputTwinFieldLink.java (2343), FeaturerTwins.java, FillerFieldFromItemOutputLinked.java (2335), V1.4.372.01.*
