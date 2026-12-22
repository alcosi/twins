# Протокол экспертной панели — TWINS-886

**Дата:** 2026-07-20
**Задача:** Code review ветки `TWINS-886` перед мержем в `main`. Коммит `0a5384935` «add support for increment/decrement values handling in FieldTyperDecimal and refactor numeric value processing logic». 3 файла (+102/−58). Тестов нет.
**Тип:** Код-ревью (Java/Spring Boot, concurrency, числовая семантика)
**Вердикт панели:** 🔴 **НЕ МЕРЖИТЬ в текущем виде** (консенсус 5/5)

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор-фасилитатор
- **Марина «Скальпель»** — критик / Devil's Advocate
- **Игорь «Телескоп»** — системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot архитектор — *increment path, JPA concurrency, validate/process контракт*
- **Виктор «Секундомер»** — Performance/concurrency инженер — *lost update, atomic SQL vs RMW, GC/throughput*
- **Тимур «Индекс»** — Data engineer / DBA — *BigDecimal semantics, scale, double precision, DDL*

---

## Суть изменения (кратко)

`FieldTyperDecimal` (id=1317, хранит **финальное** значение в `twin_field_decimal`) получает новый параметр `allowIncrementValue` (`defaultValue="true"`) и ветку в `processValue`: если rawValue матчит `FieldTyperDecimalIncrement.INCREMENT_PATTERN` (`^(0|[+-]\d+(\.\d+)?)$`) — значение интерпретируется как **дельта** и складывается с `currentValue` в приложении (`processIncrementedValue`), после чего persist'ится через JPA dirty-checking.

Параллельно рефакторится `FieldTyperNumeric.processAndFormatValue`: числовой хвост (decimalPlaces scaling + min/max) выделен в новый `default`-метод `scaleAndCheckRange(BigDecimal)`.

**Ключевой контекст:** в кодовой базе **уже есть** `FieldTyperDecimalIncrement` (id=1350), который делает инкремент **атомарно** — persist'ит только delta, а `AdvancedEntityManager.incrementDecimalFields` применяет её одним native JDBC `INSERT … ON CONFLICT … DO UPDATE SET value = COALESCE(value,0) + EXCLUDED.value` (batch, row-lock, инвалидация Kit). TWINS-886 копирует UX 1350, но **другим, неатомарным механизмом**.

---

## Исследовательская база (ключевые источники)

1. [Baeldung — Lost Update Problem](https://www.baeldung.com/cs/concurrency-control-lost-update-problem) — *Марина, Виктор*
2. [Vlad Mihalcea — A Beginner's Guide to DB Locking and the Lost Update Phenomena](https://vladmihalcea.com/a-beginners-guide-to-database-locking-and-the-lost-update-phenomena/) — *Виктор, Дмитрий*
3. [PostgreSQL docs — Transaction Isolation §13.2](https://www.postgresql.org/docs/current/transaction-iso.html) — *Виктор (ad-hoc Round 2)*
4. [SO — Can Lost Update happen in READ COMMITTED in PostgreSQL?](https://stackoverflow.com/questions/14515543/can-lost-update-happen-in-read-committed-isolation-level-in-postgresql) — *Виктор*
5. [Baeldung — Optimistic Locking in JPA](https://www.baeldung.com/jpa-optimistic-locking) — *Игорь, Дмитрий*
6. [Martin Fowler — Feature Toggles](https://martinfowler.com/articles/feature-toggles.html) + [Carbon/AWS CDK — Feature Flags default-false](https://react.carbondesignsystem.com/?path=/docs/getting-started-feature-flags--overview) — *Марина, Игорь*
7. [Oracle JDK 21 — BigDecimal](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/math/BigDecimal.html) — *Тимур, Дмитрий*
8. [PostgreSQL — Numeric Types (values stored without trailing zeros)](https://www.postgresql.org/docs/current/datatype-numeric.html) — *Тимур*
9. [SO — Atomic increment of counter column](https://stackoverflow.com/questions/29943772/atomic-increment-of-counter-column-using-simple-update) — *Дмитрий*

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель» — критик
**Позиция:** Не мержить. Pre-mortem дал 5 сценариев (A-E). Подтвердила чтением репозитория: `@Version` на `TwinFieldDecimalEntity` **отсутствует**, тестов в коммите нет, `validate()` не изменён.
**Ключевые антипаттерны:** 🔴 `defaultValue="true"` (behavioral break); 🔴 RMW без защиты от lost update; 🔴 `validate()`↔`processValue()` расходятся; 🔴 `"0"` попадает в increment-path; 🔴 нет тестов.
**Таблица corner-cases** (значения → ожидание → реальность): `"0"`/`5` → поле осталось 5 вместо 0; `"-5"`/`10` → 5 вместо -5; параллельные `+1`/`+1`/`10` → 11 вместо 12.
**Steel-man:** сильнейшая защита («increment удобнее в одном featurer») разбивается о (а) потерю атомарности = смысл 1350 и (б) silent break существующих клиентов.

### Игорь «Телескоп» — системный аналитик
**Позиция:** Не мержить. Нашёл в репо `AdvancedEntityManager.incrementDecimalFields:109-128` — **готовую атомарную реализацию**, которую PR дублирует с худшими свойствами («illusion of equivalence»). Построил карту зависимостей: новый coupling `FieldTyperDecimal → FieldTyperDecimalIncrement.INCREMENT_PATTERN` ломает изоляцию featurer-системы. Каскадный риск: баг в `scaleAndCheckRange` = регресс для **всех** numeric-полей продукта. Quantified tech debt: ~80-200 ч/год на поддержание. Предложил ADR-шаблон.

### Дмитрий «Бин» — Java/Spring
**Позиция:** Мерж блокирую. Воспроизвёл lost update пошагово (T1/T2 оба читают 100, оба пишут 105 → ожидание 110). Нашёл public entry `FieldTyper.serializeValue:121` (validate-then-serialize) → доказал критичность validate/process расхождения. Предложил 4 варианта фикса, рекомендовал `@Modifying` atomic JPQL. Снял блок при выполнении 5 условий. **Зафиксировал:** рабочее дерево на `f836b302c` (TWINS-879), а не на `0a5384935` — уточнить у автора.

### Виктор «Секундомер» — Performance/concurrency
**Позиция:** Блокирую без baseline + устранения lost update. Дал k6-сценарий load-теста (100 параллельных `+1` → assertion `final==100`). Сравнительная таблица atomic UPSERT vs application RMW: lock duration короче в 10-100×, throughput выше, нет retry-storm. Оценил потерю инкрементов: ~10-25% при 20мс TX, до 40-60% при 100мс. GC pressure на bulk: ~3000 аллокаций на 1000 полей. Рекомендация P1: делегировать на `incrementDecimalFields`.

### Тимур «Индекс» — Data/BigDecimal
**Позиция:** Не мержить. Нашёл DDL `V1.4.157.01__TWINS-688`: `value DECIMAL NOT NULL` **без precision/scale** → PostgreSQL хранит без trailing zeros → `BigDecimal.scale()` из БД непредсказуем (алгоритм на этом держится — хрупко). Матрица из 16 кейсов (A-P): числовая механика корректна в большинстве (A-E, H-K), но 🔴 regression для `"0"` (F) и 🔴 lost update для счётчиков (P). Двойное округление (DOWN vs HALF_UP) = систематическая потеря центов в финансах. `min`/`max` через `doubleValue()` теряет точность после ~15 значащих цифр.

### Точки напряжения (Nавигатор)
1. **Способ фикса lost update** — Дмитрий (`@Modifying` JPQL) vs Виктор/Игорь (delegate на `incrementDecimalFields`) vs Тимур (`RETURNING`/pessimistic) vs Марина (закрыть через 1350).
2. **Архитектурный выбор** — чинить 1317 vs направить на 1350 vs третий featurer.
3. Быстрые расхождения: семантика `"0"`, `defaultValue`, `validate`, rounding.

---

## Раунд 2 — Столкновение

### Повестка (Навигатор)
Точка 1 (способ фикса) + точка 2 (архитектурный выбор). Точки 3-4 вынесены как быстрые консенсусы.

### Разрешение точки 1 данными (ad-hoc веб-поиск)
Обе альтернативы — `@Modifying` JPQL **и** native UPSERT — **атомарны** и защищают от lost update: single SQL statement берёт row-level lock, заблокированная TX перечитывает committed value и применяет delta поверх ([PostgreSQL §13.2](https://www.postgresql.org/docs/current/transaction-iso.html), [Mihalcea](https://vladmihalcea.com/a-beginners-guide-to-database-locking-and-the-lost-update-phenomena/)). Разница **не в атомарности, а в operational caveats**.

> **Виктор:** «`@Modifying` обходит persistence context — нужны `flushAutomatically`/`clearAutomatically`, история не пишется автоматически, `detectValueChange` видит stale oldValue. А `incrementDecimalFields` уже решает всё: batch, COALESCE, инвалидация Kit.»
> **Дмитрий:** «Снимаю — при наличии готовой инфраструктуры мой вариант A избыточен. Но остаётся проблема интеграции: `FieldTyperDecimal` построен на `FieldTyperSingleValue` (in-memory detectValueChange). Встроить atomic SQL — обход history/collector.»
> **Игорь:** «Корень не "как сделать atomic", а "FieldTyperDecimal архитектурно не заточен под atomic". Отсюда честные пути: (1) RMW + `@Version`+retry как shim + ADR; (2) отдельный featurer / 1350.»

### Разрешение точки 2
> **Марина/Игорь/Тимур:** «Зачем increment в 1317, если 1350 уже делает это атомарно? Похоже на незнание о 1350 — или осознанный, но недокументированный выбор.»
> **Дмитрий:** «Даже если бизнесу принципиально иметь increment в 1317 (dedicated-table + история final-value) — нужно явное решение PO + ADR.»

→ **Открытый вопрос к автору/PO:** зачем increment в `FieldTyperDecimal`, если есть 1350?

### Быстрые консенсусы (точки 3-4)
- **`"0"`/`"+0"`/`"-0"`:** исключить из increment-matching для 1317. Матчить только `^[+-]\d+(\.\d+)?$` (без bare `0`); `delta.signum()==0` → absolute set.
- **`defaultValue`:** `"false"` (opt-in) — консенсус 5/5.
- **`validate()`:** тот же branch, что `processValue`; проверять диапазон **результата** `current+delta`.
- **Rounding:** `scaleAndCheckRange` использует `roundingMode.extract(...)`, не hardcoded `DOWN`.

### Статус разногласий
- **Консенсус:** lost update нужно устранить; `defaultValue=false`; `"0"`-fix; `validate`-fix; rounding unify; нужны тесты.
- **Перенесено в Раунд 3:** механика устранения lost update (зависит от готовности платить за рефакторинг flow).

---

## Раунд 3 — Углубление

### Фокус
Архитектурное препятствие к «атомарному фиксу» внутри `FieldTyperSingleValue`-flow; финальный remediative path.

> **Игорь (Pre-Mortem):** «`@Version` → Flyway `ALTER TABLE twin_field_decimal ADD COLUMN version` для **всей** таблицы. Blast radius — все апдейты, не только increment. Без `@Retryable(ObjectOptimisticLockingFailureException)` пользователь получит 500 на любом конфликте. Это отдельный большой PR, не "минимальный фикс".»
> **Виктор:** «Делим на два PR: (1) безопасный — `defaultValue=false` + `"0"`-fix + `validate`-fix + тесты + ADR ("не для hot-counters, используйте 1350"); (2) отдельный тикет — atomic increment через `incrementDecimalFields`, если бизнесу нужно именно в 1317.»
> **Марина:** «Сильнейшая защита PR разбивается о (а) потерю атомарности = смысл 1350 и (б) silent break. Готова снять блок при выполнении минимального набора.»

**Навигатор — решение C (интеграция):** учесть готовую atomic-инфраструктуру (Игорь/Виктор) + прагматизм «не раздувать PR» (Марина/Дмитрий). Минимальный remediative path + явное архитектурное решение по lost update (ADR или migrate-to-1350).

---

## Найденные проблемы в коде (с приоритетами)

### 🔴 Блокирующие (блокируют мерж)
| # | Проблема | Где | Воспроизведение |
|---|----------|-----|-----------------|
| B1 | **Lost update** на параллельных `+N`/`-N` к одному twin+field | `FieldTyperDecimal.processIncrementedValue` + `FieldTyperSingleValue.serializeValue` | 2 параллельные TX, обе читают 100, обе пишут 105 → ожидание 110. Нет `@Version`, нет `SELECT FOR UPDATE`, нет atomic SQL. |
| B2 | **`defaultValue="true"` = silent breaking change** для всех существующих полей | `@FeaturerParam allowIncrementValue` | Любой клиент, шлющий `"+5"`/`"0"`/`"-5"` как абсолют → другая бизнес-семантика без ошибки. |
| B3 | **`"0"` = regression** (no-op вместо обнуления) | `INCREMENT_PATTERN` матчит bare `0` | Ввод `"0"` на поле=5 → поле осталось 5 (detectValueChange no-op), ожидалось 0. |
| B4 | **`validate()` ↔ `processValue()` рассогласованы** | `FieldTyperDecimal.validate:98` идёт через `processAndFormatValue`, минуя increment-branch | `validate("+5")` при max=10 → VALID, но `processValue` → 8+5=13 → ServiceException. Pre-flight лжёт. |

### 🟡 Высокий/средний (до или в follow-up)
| # | Проблема | Где |
|---|----------|-----|
| H1 | Нет тестов на increment-path (unit + concurrency) | коммит `0a5384935` — только 3 main/java файла |
| H2 | Coupling `FieldTyperDecimal → FieldTyperDecimalIncrement.INCREMENT_PATTERN` (public static) | `FieldTyperDecimalIncrement.java:37` |
| H3 | Двойная семантика округления: `scaleAndCheckRange`=`DOWN`, `scaleAndRound`=`HALF_UP` | `FieldTyperNumeric` vs `FieldTyperScalable` |
| H4 | `min`/`max` через `doubleValue()` — теряет точность после ~15 значащих цифр (финансы) | `scaleAndCheckRange` (унаследовано) |
| H5 | Нет observability (метрики/log на increment-path) — lost update обнаружат пользователи | — |

### 🟢 Низкий (follow-up)
| # | Проблема |
|---|----------|
| L1 | `deserializeValueBase` (`setScale(UNNECESSARY)`) бросит `ArithmeticException` при смене `decimalPlaces` задним числом — read-path упадёт на данных, которые записал round=true path |
| L2 | NPE на `value.getValue()==null` при прямом вызове `processValue` (в public entry защищено `isNotEmpty()`) |
| L3 | `"+0"` на пустом поле материализует row со значением 0 (побочный эффект) |
| L4 | `new BigDecimal(rawValue)` в increment-path обходит нормализацию локализованных разделителей (`,5`) |
| L5 | History пишет final-value, не delta — аудит не реконструирует «что просил клиент» |
| L6 | Потеря диагностики в сообщении об ошибке (`step/separators` пропали из `scaleAndCheckRange`) |

---

## Синтез

### Ключевые выводы
1. **Lost update — гарантированный прод-дефект** при любой конкуренции записи в одно поле; правильная atomic-инфраструктура (`AdvancedEntityManager.incrementDecimalFields`) **уже существует** и не переиспользована — это главный архитектурный red flag.
2. **`defaultValue="true"`** молча меняет семантику всех существующих decimal-полей (включая `"0"`/`"+N"`/`"-N"`) — silent breaking change под маской «опциональный параметр».
3. Числовая механика `scaleAndCheckRange` корректна в большинстве кейсов, но опирается на хрупкое допущение о `BigDecimal.scale()` (PostgreSQL хранит без trailing zeros) и содержит двойную семантику округления.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Поддержали |
|---|--------------|-----------|-------------|------------|
| 1 | **Не мержить в текущем виде** | Блокирующий | B1-B4 | Все 5 |
| 2 | `allowIncrementValue` → `defaultValue="false"` (opt-in) | Блокирующий | Снимает B2, B3 для существующих полей | Все 5 |
| 3 | Исключить `"0"`/`"+0"`/`"-0"` из increment-matching; `delta.signum()==0` → absolute set | Блокирующий | Снимает B3 | Марина, Тимур, Дмитрий |
| 4 | `validate()` → тот же branch, что `processValue` (диапазон **результата**) | Блокирующий | Снимает B4 | Дмитрий, Марина, Игорь |
| 5 | **Устранить lost update** — предпочтительно делегировать на `AdvancedEntityManager.incrementDecimalFields` (готовая atomic UPSERT + batch + Kit invalidation). Альтернатива: осознанное принятие с ADR + документирование «не для hot-counters, используйте 1350». `@Version` — только как отдельный инфра-PR (blast radius на всю таблицу) | Блокирующий | Снимает B1 | Игорь, Виктор, Дмитрий, Марина |
| 6 | Тесты: unit на regex-края + параметризованные (матрица Тимура A-P) + Testcontainers concurrency (`CountDownLatch`, N потоков × `+1`, assert `final==N`) | Блокирующий | Regression gate | Все 5 |
| 7 | Вынести `INCREMENT_PATTERN` → `FieldTyperNumeric.DELTA_PATTERN` (или utility) — разорвать sibling-coupling | Высокий | H2 | Игорь, Дмитрий |
| 8 | `scaleAndCheckRange` использует `roundingMode.extract(...)` (как `scaleAndRound`) | Высокий | H3 | Дмитрий, Игорь, Тимур |
| 9 | ADR: зафиксировать «почему increment в 1317, а не 1350» + revisit-trigger (первый репорт о потере данных / RPS>1 по инкрементам) | Высокий | Задаёт вопрос 2 | Игорь |
| 10 | Ответить на вопрос к PO: зачем increment в `FieldTyperDecimal`, если есть 1350? (определяет путь: чинить vs migrate-to-1350) | Высокий | Архитектурный выбор | Марина, Игорь, Тимур |
| 11 | Observability: Micrometer counter `twins.field.decimal.increment.path{atomic,app}` + k6 load-test в CI | Средний | H5, regression detection | Виктор |
| 12 | `min`/`max` через `BigDecimal.compareTo` вместо `doubleValue()` | Средний | H4 | Тимур |
| 13 | Follow-up: L1 (`deserializeValueBase` `UNNECESSARY`), L4 (locale-нормализация), L5 (history delta), L6 (диагностика ошибок) | Низкий | L1-L6 | Тимур, Марина |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation |
|------|-------------|---------|------------|
| Тихая потеря данных в полях-балансах/счётчиках | Высокая (любая конкуренция) | Финансовая/SLA-потеря; расследование без observability — 2-5 дней | Рекомендация 5 + 11 |
| Silent regression у клиентов, шлющих `+N`/`0` | Гарантированная (default=true) | Нарушение бизнес-семантики без ошибки | Рекомендация 2 |
| Pre-flight валидация лжёт о persistability | Гарантированное | UX-баг, доверие к API | Рекомендация 4 |
| Lost update, если FieldTyperDecimal реально используется для счётчиков | Домен-зависимая | Критическая для finance/inventory | Вопрос к PO (рекомендация 10) |
| Каскад: баг в `scaleAndCheckRange` = регресс всех numeric-полей | Средняя при будущем рефакторинге | Широкий blast radius | Рекомендация 6 (тесты) |

### Инсайты
- **«Illusion of equivalence» (Игорь):** PR копирует UX 1350, но не механизм. Два featurer'а теперь принимают один формат ввода с **разной** concurrency-семантикой — операционный капкан.
- **Корневая причина lost update — архитектурная, не кодовая (Игорь/Дмитрий):** `FieldTyperDecimal` построен на `FieldTyperSingleValue` (in-memory detectValueChange), который не заточен под atomic operations. Поэтому автор пошёл по RMW — вероятно, не от незнания об atomic SQL, а из-за friction встраивания atomic в SingleValue-flow. Это смягчает обвинение «дублирование из незнания», но не оправдывает silent break.
- **DDL-инсайт (Тимур):** `value DECIMAL NOT NULL` без precision/scale → `BigDecimal.scale()` из БД непредсказуем; весь `scaleAndCheckRange` держится на этом — хрупко.
- **Operational находка (Дмитрий):** рабочее дерево сессии на `f836b302c` (TWINS-879/main), не на `0a5384935` — ревью корректно (по `git show`), но автору стоит проверить состояние чекаута перед мержем.

### Нерешённые разногласия
- **Механика устранения lost update** зависит от ответа PO (рек. 10): если increment принципиально нужен в 1317 — делегировать на `incrementDecimalFields` (Игорь/Виктор); если нет — migrate-to-1350 (Марина). `@Version` как generic-решение отвергнуто панелью из-за blast radius (Игорь), кроме случая отдельного инфра-PR.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** «Не мержить. Два red flag: silent break через `defaultValue=true` и lost update без защиты. Минимум — `defaultValue=false`, `"0"`-fix, `validate`-fix, тесты, осознанное решение по lost update. В пределе — закрыть и направить на 1350.»
- **Игорь «Телескоп»:** «Не мержить. Инфраструктура atomic increment уже есть (`incrementDecimalFields`) и не переиспользована — это архитектурный regression. Нужен ADR и явный ответ PO. Минимум — `defaultValue=false` + `validate` + тесты + ADR.»
- **Дмитрий «Бин»:** «Мерж блокирую. Lost update воспроизводится на двух параллельных запросах. Минимальный remediative: atomic через существующий path (не `@Modifying` — снимаю в пользу `incrementDecimalFields`), `defaultValue=false`, `validate` по тому же branch, concurrency-тест.»
- **Виктор «Секундомер»:** «Блокирую без baseline + устранения lost update. Делить на два PR: безопасный (default=false + `"0"` + validate + тесты + ADR) и отдельный atomic-increment. k6-тест + Micrometer-метрики как regression gate.»
- **Тимур «Индекс»:** «Не мержить. Числовая механика в основном корректна, но три блокирующих: regression `"0"`, lost update для счётчиков, нет flag/rollback plan. После фиксов — мержить; округление и `double` min/max — отдельными тикетами.»

---

## Quality Gates ✓

- [x] Все 5 экспертов высказались
- [x] Марина нашла контраргументы (сценарии A-E, steel-man + разворот)
- [x] Антипаттерны проверены каждым через свой список
- [x] Рекомендации конкретные (`incrementDecimalFields`, `@Modifying`, `FeaturerParamRoundingMode`, `CountDownLatch`, k6, Micrometer)
- [x] Риски с mitigation
- [x] Источники с URL: 9+ уникальных
- [x] Разногласия (способ фикса lost update) документированы и разрешены данными (Round 2 ad-hoc)

---

## Источники
1. https://www.baeldung.com/cs/concurrency-control-lost-update-problem
2. https://vladmihalcea.com/a-beginners-guide-to-database-locking-and-the-lost-update-phenomena/
3. https://www.postgresql.org/docs/current/transaction-iso.html
4. https://stackoverflow.com/questions/14515543/can-lost-update-happen-in-read-committed-isolation-level-in-postgresql
5. https://www.baeldung.com/jpa-optimistic-locking
6. https://martinfowler.com/articles/feature-toggles.html
7. https://react.carbondesignsystem.com/?path=/docs/getting-started-feature-flags--overview
8. https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/math/BigDecimal.html
9. https://www.postgresql.org/docs/current/datatype-numeric.html
10. https://stackoverflow.com/questions/29943772/atomic-increment-of-counter-column-using-simple-update
11. https://stackoverflow.com/questions/40162952/atomic-update-to-increment-integer-in-postgresql
12. https://dba.stackexchange.com/questions/40092/postgresql-concurrent-increment-of-counter

---

*Протокол сгенерирован навыком «Экспертная панель» (skill: expert-panel).*
