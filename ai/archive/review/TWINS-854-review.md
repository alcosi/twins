# Протокол экспертной панели — ревью ветки TWINS-854

**Дата:** 2026-06-28
**Задача:** Code review ветки TWINS-854 (12 коммитов, 65 файлов, +7950/-875) перед мержем в `main`.
**Тип:** Код-ревью / Архитектурный анализ
**Ветка:** TWINS-854 → main

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор-фасилитатор (в основном контексте)
- **Марина «Скальпель»** — критик / Devil's Advocate
- **Игорь «Телескоп»** — системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot enterprise — *подключён: основной код на Java 21 + Spring Boot 3.5, рефакторинг SystemEntityService → SystemIds + bootstrap*
- **Тимур «Индекс»** — Data/PostgreSQL DBA — *подключён: миграция V1.4.290.01 на 1355 строк, renumbering i18n PK*
- **Олег «Замок»** — Security — *подключён: Permissions.java 631 строка изменений, multi-tenant isolation*
- **Виктор «Секундомер»** — Performance — *подключён: bootstrap из markdown на каждом startup'е, multi-pod deploy*

---

## Краткая сводка изменений ветки

| Компонент | Что произошло |
|---|---|
| `core/.../service/SystemEntityService.java` | **Удалён** (410 строк) |
| `core/.../enums/consts/SystemIds.java` | **Добавлен** (734 строки) — все системные UUID в одном final class |
| `core/.../service/SystemIdLookup.java` | **Добавлен** (54 строки) — static predicates |
| `core/.../bootstrap/GlossaryBootstrapService.java` | **Добавлен** (341 строка) — markdown → Twin orchestration |
| `core/.../bootstrap/SystemEntityBootstrapService.java` | **Добавлен** (286 строк) — `@PostConstruct` bootstrap system entities |
| `core/.../bootstrap/SystemEntityBootstrapData.java` | **Добавлен** (594 строки) — declarative data |
| `core/.../bootstrap/GlossaryMarkdownParser.java` | **Добавлен** (295 строк) — YAML frontmatter + markdown body parser |
| `core/.../bootstrap/GlossaryBootstrapRunner.java` | **Добавлен** (46 строк) — `ApplicationReadyEvent` listener |
| `core/.../service/permission/Permissions.java` | 631 строка изменений (делегирование в `SystemIds`) |
| `db/migration_backlog/V1.4.290.01__permission_i18n_renumber.sql` | **Добавлен** (1355 строк, DML-only: 138 UPDATE + 2 INSERT bulk + 1 UPDATE) |
| 18 service-классов | Переключились с `SystemEntityService` → `SystemIdLookup`/`SystemIds` |
| `core/src/test/` | **ТОЛЬКО 1 файл** изменён (`TwinTriggerServiceJobTwinTest`, 17 строк косметики) |

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель» — Red Team / Pre-Mortem
**Позиция:** 🔴 **БЛОКИРОВАТЬ мерж**. Минимум 4 из 10 находок — критические.

**Top находки:**
- 🔴 `GlossaryBootstrapService.java:108` + `:255` vs `TwinService.java:366` — нарушение явного контракта автора TwinService (`//faster, but don't call it form method annotated by @transactional`).
- 🔴 `V1.4.290.01__permission_i18n_renumber.sql` в `db/migration_backlog/`, а не в `db/migration/` — Flyway не применит.
- 🔴 `GlossaryBootstrapRunner.java:42-44` глушит ВСЕ Exception без HealthIndicator.
- 🔴 `SystemEntityBootstrapService.@PostConstruct` без `@Transactional` пишет в 9 таблиц.
- 🔴 1 тест на 18 затронутых сервисов.
- 🟡 `execute()` врёт о счётчиках при rollback-only.
- 🟡 `ALL_FIELDS_SET` — ручное дублирование (`SystemIds.java:65-88`).
- 🟡 Flyway отключён в 3 из 5 окружений (`application-onstest/localhost/onsdev2.properties`).

**Pre-Mortem сценарии:** deadlock при multi-pod deploy; внешний кэш по UUID i18n ломается после ренумерации; забытый `ALL_FIELDS_SET` → silent security regression; `@PostConstruct` падает на constraint violation при `spring.flyway.enabled=false`; BOM/CRLF в markdown → partial bootstrap.

### Игорь «Телескоп» — системный анализ
**Позиция:** ⚠️ **ЗА мерж с условиями** (Conditional Accept). Архитектурно зрело, инженерно недотестировано.

**ATAM Trade-offs:**
| Атрибут | Оценка |
|---|---|
| Maintainability | + в большинстве мест, − в `SystemIds` (734 строки god class) |
| Scalability | OK на 14 markdown-файлах, риск при росте до 100+ |
| Reliability | 🔴 `GlossaryBootstrapRunner:42` silent failure |
| Testability | 🔴🔴 0 новых тестов на 7950 строк |
| Cost | ~16 ч/мес поддержки, ~10 ч/мес экономии на onboarding |

**ADR-001:** `SystemIds` как единый god class — Status: Accepted, но с ручной синхронизацией к `SystemEntityBootstrapData` (хрупко).
**ADR-002:** Glossary-as-Twins через markdown bootstrap — Status: Proposed (MVP, без тестов). Альтернативы: git-hook bootstrap, manual API endpoint, out-of-band job.

### Дмитрий «Бин» — Java/Spring Boot
**Позиция:** 🔴 **БЛОКИРОВАТЬ мерж**. 3 блокирующих проблемы.

**Top находки:**
- 🔴 Миграция V1.4.290.01 не применится — `spring.flyway.locations` не настроен на backlog.
- 🔴 Нет миграции V1.4.100.01 для `TWINS_GLOSSARY` — полагается только на Java-bootstrap.
- 🔴 0 unit/integration тестов на критичный парсер и сервисы.
- 🔴 `@PostConstruct` без `@Transactional`.
- 🟡 `execute()` глушит exception внутри `@Transactional` (семантика rollback теряется).
- 🟡 Нет distributed lock.
- 🟡 `findByTwinClassId` без пагинации.
- 🟢 `SystemEntityService` → `SystemIds` рефакторинг — **хороший**, clean, no duplication.

**Минимум перед мержем:** GlossaryMarkdownParserTest (~15 кейсов), GlossaryBootstrapServiceIT (Testcontainers), SystemEntityBootstrapServiceIdempotencyTest.

### Тимур «Индекс» — Data/PostgreSQL
**Позиция:** 🔴 **НЕ мержить** в текущем виде. 3 блокирующих issue.

**Критическая находка — FK violation в Step 1:**
- `V1.3.107.02:19,41` создаёт FK `permission_name_i18n_id_i18n_id_fk` и `permission_description_i18n_id_i18n_id_fk` **без `ON UPDATE CASCADE`** (Postgres default `NO ACTION`).
- `V1.4.290.01:7+` делает `UPDATE i18n SET id = ... WHERE id = ...` — упадёт с FK violation при наличии любого permission со ссылкой.
- Спасает transactional DDL PostgreSQL → auto-rollback, RTO ≈ 0.
- Но миграцию в текущем виде **невозможно применить** без pre-migration с `ALTER ... ADD CONSTRAINT ... ON UPDATE CASCADE`.

**Архитектурное противоречие (усилено после верификации):** markdown-driven bootstrap + 1355-строчная hardcoded SQL-миграция — это **полное дублирование** для Step 2 и Step 3.

Верификация показала: `SystemEntityBootstrapService.bootstrapSystemPermissions()` (строки 243-267) делает ровно то же самое, что Step 2 + Step 3 миграции:

| Step миграции | Что делает | Дублирует bootstrap? |
|---|---|---|
| Step 1 (138 UPDATE) | Renumber существующих random UUID → детерминированный диапазон | НЕТ — имеет смысл только для existing прод-данных со старыми UUID |
| Step 2 (INSERT i18n + i18n_translation) | Создаёт i18n для permissions с null name_i18n | **ДА** — `SystemEntityBootstrapService.java:264-265` |
| Step 3 (UPDATE permission SET name_i18n_id) | Привязывает permissions к новым i18n | **ДА** — `SystemEntityBootstrapService.java:266` через `setNameI18NId(...)` |

`SYSTEM_PERMISSIONS` в `SystemEntityBootstrapData.java:157+` содержит те же детерминированные UUID, что и VALUES в Step 3 миграции. **SQL-миграция для Step 2/3 — избыточна** при `twins.system-entity.bootstrap.enabled=true` (дефолт).

**Рекомендация (уточнённая):** удалить `V1.4.290.01` целиком. На fresh DB bootstrap создаёт всё сам. На existing DB со старыми UUID — система продолжит работать (orphan i18n не мешают, permission.name_i18n_id ссылается на старые UUID с переводами). Опционально — отдельная cleanup-миграция для orphan cleanup.

**Конвенции CLAUDE.md:** `IF NOT EXISTS` для идемпотентности — НЕ соблюдено в Step 1 (138 «голых» UPDATE).

### Олег «Замок» — Security
**Позиция:** ✅ **Можно мержить с 2 условиями** — главный страх (privilege escalation) не реализовался.

**STRIDE:**
- Spoofing: 🟡 Markdown из git → review-gate. `setCheckCreatePermission(false)` обходит AuthService.
- Tampering: 🟡 `classpath:/docs/glossary/entities/*.md` — любой JAR на classpath может подсунуть файл.
- Repudiation: 🔴 **High**. Все glossary Twins создаются как `USER_SYSTEM` — нет audit trail кто изменил markdown.
- Info Disclosure: 🟢 Логи чистые (только filenames и метрики).
- DoS: 🟢 `try/catch` на each file + markdown в git.
- Elevation of Privilege: 🟢 Permission renumbering не меняет `permission.id`, только `i18n.id` — grants не затронуты.

**Обязательные условия merge:** (A) CODEOWNERS на `docs/glossary/entities/*.md` и `bootstrap/*`; (B) подтвердить sanitize markdown в renderer (stored XSS risk).

### Виктор «Секундомер» — Performance
**Позиция:** ⚠️ **НЕ блокировать, но merge с условиями**. Решающего regression нет, но новая нагрузка на multi-pod.

**Startup estimate (без baseline):**
- Фаза 1 (`@PostConstruct`, 335 entities): ~2–15 сек (continuation существующего паттерна).
- Фаза 2 (`ApplicationReadyEvent`, 13 markdown): steady-state <500 ms, cold start 5–20 сек.

**Критическая находка — нет distributed lock:**
- `grep -irE "(advisory_lock|LockRegistry|shedlock|leader)" core/.../bootstrap/` → 0 совпадений.
- 10 подов при rolling deploy = 1500–2500 queries за первые секунды на одну БД.
- UUIDv5 детерминированный → все поды пишут один и тот же ID → DuplicateKeyException → маскируется try/catch.
- **Mitigation:** `pg_advisory_lock` (5 строк кода).

**Permissions.java hot path:** ZERO impact. `UUID.fromString(...)` → `static final UUID` — enum-construction при class-load. Perf-нейтральный рефакторинг.

---

## Раунд 2 — Столкновение

### Повестка (от Навигатора)

5 точек напряжения, выявленных в Раунде 1:

1. **FK CASCADE в миграции V1.4.290.01** — Тимур утверждает, FK без CASCADE → миграция упадёт. Это реально?
2. **Нарушение контракта `createTwinsAsync`** — Марина и Дмитрий утверждают, вызов из `@Transactional` нарушает явный warn автора TwinService. Это deadlock или справедливое предупреждение?
3. **Безопасность `permission renumbering`** — Олег говорит «нет риска EoP», но Тимур говорит «FK violation». Это разные риски — оба правы?
4. **`SystemIds` 734 строки — god class?** — Марина/Игорь говорят да, Дмитрий говорит «норм для статических UUID». Кто прав?
5. **Silent failure + 0 тестов** — все согласны это плохо, но насколько критично для мержа?

### Дискуссия

**Навигатор:** Тимур, твой FK finding — это «миграция упадёт в проде и всё сломает» или «миграция упадёт в самом начале, откатится, мы это увидим»?

**Тимур:** Оба. Миграция упадёт на первом же `UPDATE i18n SET id` для UUID, на который есть FK-ссылка из `permission`. Flyway обернёт в транзакцию → auto-rollback → приложение не стартует. RTO ≈ 0, данных мы не потеряем. **НО** — миграцию в текущем виде применить **невозможно** без pre-migration, добавляющего CASCADE или меняющего порядок операций. Это и есть блокер: код ждёт, что i18n UUID из `00000000-...-0012-...` уже в БД, а они не появятся никогда.

**Марина:** Подтверждаю. Я нашла то же самое с другого угла — миграция в `migration_backlog/`, а не `migration/`. Даже если бы FK CASCADE был, Flyway её не применит без явной настройки `spring.flyway.locations`. **Два блокирующих бага в одной миграции**.

**Дмитрий:** И я третий раз то же самое вижу — из Java-стороны. `SystemEntityBootstrapData.java:155-320` хардкодит НОВЫЕ детерминированные UUID, а в БД их нет. Получится: bootstrap попытается создать i18n с новым UUID → в БД есть старые со случайными UUID → `SaveMode.saveAndLogOnException` либо молча логирует ошибку, либо создаёт дубликаты.

**Навигатор:** Консенсус по п.1 и п.2 — три эксперта независимо нашли одну и ту же цепочку проблем с разных сторон. Это сильно усиливает уверенность.

**Навигатор:** Олег, твой вердикт «можно мержить» основан на том, что renumbering не вызывает EoP. Но Тимур говорит — миграция вообще не применится. Это меняет твой вердикт?

**Олег:** Мой security-вердикт не меняется — privilege escalation риска действительно нет. permission.id не трогается, grants не затрагиваются. **НО** я согласен: если миграция не применяется, то в рантайме bootstrap либо падает, либо работает с неполными данными. Это operational risk, не security risk. Согласен добавить к моему вердикту: **security OK, но operational blockers остаются**.

**Навигатор:** Марина, твой главный аргумент — нарушение контракта `createTwinsAsync`. Дмитрий подтверждает?

**Дмитрий:** Да, подтверждаю и усиливаю. Цитата автора `TwinService.java:366`: `//faster, but don't call it form method annotated by @transactional`. Это не рекомендация — это **явное предупреждение от автора сервиса**. `createTwinsAsync` сам НЕ `@Transactional`, но внутри вызывает `self.createTwins(...)` который **`@Transactional(rollbackFor = Throwable.class)`** и работает в цикле по stages (`splitOnStages`). Spring `PROPAGATION_REQUIRED` → внутренний метод присоединится к существующей транзакции, **но** staged-цикл с `self.createTwins(level)` внутри `@Transactional` метода — это классический паттерн, который ломается: транзакция становится слишком большой, partial flush может дать несогласованное состояние между stages.

**Марина:** Именно. Автор TwinService явно это знает и предупреждает. Bootstrap-автор либо не прочитал комментарий, либо решил «ну наверное прокатит». Это **проекционный риск**: если в будущем изменится staged logic в `createTwins`, bootstrap начнёт падать способами, которые невозможно предсказать.

**Виктор:** С performance-точки зрения добавлю: `@Transactional` вокруг `createTwinsAsync` означает, что вся bootstrap — **одна гигантская транзакция** на 13 Twins со всеми их field-kit'ами, alias'ами, search index updates. На холодном старте это lock contention на таблицах twin / twin_field_simple. Если хотя бы один из 13 Twins валидируется с ошибкой — rollback всей пачки.

**Олег:** И с security-точки: одна транзакция = один audit record. Невозможно сказать «Twin A создан, Twin B упал» — либо все, либо ничего. Это плохо для compliance.

**Навигатор:** Пункт 2 — консенсус: нарушение контракта реально, имеет много рабочих последствий.

**Навигатор:** Пункт 3 — `SystemIds` god class. Марина и Игорь против, Дмитрий за. Аргументы?

**Дмитрий:** 734 строки — это не god class. God class — это класс с **логикой и состоянием**, нарушающий SRP. `SystemIds` — это **pure data**, `final class` с `private constructor`, только `static final UUID`. Никаких методов, кроме предикатов в holder'ах. Это эквивалент `java.util.UUID`-констант в C-стиле. Альтернатива — разбить на 13 файлов `SystemUserIds`, `SystemTwinClassIds` и т.д. — это +13 файлов импортов в каждом сервисе. **Хуже** для грепаемости и DRY.

**Марина:** Не согласна. Проблема не в 734 строках, а в **комментарии в самом файле** (`SystemIds.java:65-88`):
> «When a new system field is added to `SystemBootstrapData.SYSTEM_CLASSES`, add its UUID here too.»

Это явное признание автора, что **3 источника правды** (SystemIds, SystemEntityBootstrapData.SYSTEM_CLASSES, ALL_FIELDS_SET) должны синхронизироваться **вручную**. Это и есть хрупкость god class — не размер, а связность. Любой новый разработчик, добавляющий поле, забудет одну из трёх правок → `SystemIdLookup.isSystemField(newField)` вернёт `false` → **silent security regression**.

**Игорь:** Поддерживаю Марину. Я добавлю: даже если 734 строки как data — окей, нужна **compile-time гарантия** консистентности. Простейший unit-тест: `for each TwinClassField.X in SystemEntityBootstrapData → assert SystemIds.ALL_FIELDS_SET.contains(X)`. Это 30 строк кода и снимает 90% риска. Без такого теста — это технический долг.

**Дмитрий:** Окей, согласен на компромисс: 734 строки как data — приемлемо, **НО** unit-test на синхронизацию с `SystemEntityBootstrapData` обязателен. Это снимает моё возражение.

**Навигатор:** Консенсус по п.4: `SystemIds` как структура — приемлем, **НО** обязателен unit-test, проверяющий консистентность с `SystemEntityBootstrapData` и `ALL_FIELDS_SET`.

**Навигатор:** Пункт 5 — silent failure и 0 тестов. Все согласны, что это плохо. Вопрос: **блокер или нет**?

**Марина:** Блокер. 7950 строк без тестов — это НЕ main-качество. Минимум: integration-тест на всю цепочку, unit-тест на парсер.

**Игорь:** Поддерживаю. Testability в моей ATAM таблице — единственный 🔴🔴. Это architectural debt, который **обязательно** возвращается: bootstrap меняется, никто не замечает regression, прод падает через месяц.

**Дмитрий:** Согласен. Я готов妥协 — не требовать 80% coverage, но **минимум 3 теста**: парсер, integration bootstrap, idempotency.

**Олег:** С security-точки: silent failure — это **structural**. `GlossaryBootstrapRunner.java:42` ловит все Exception. В логе — ERROR. НО ни HealthIndicator, ни метрики, ни алерта. В K8s pod будет `READY=TRUE`, а glossary пустой. Нужен HealthIndicator как часть merge — это 50 строк кода, не отговорка.

**Виктор:** Поддерживаю HealthIndicator. Также: distributed lock — `pg_advisory_lock` это 5 строк. Без него multi-pod deploy — это 10x нагрузка + log spam от DuplicateKeyException.

**Навигатор:** Консенсус по п.5: тесты + HealthIndicator + distributed lock — **обязательны перед мержем**.

### Статус разногласий (итог Раунда 2)

- **Консенсус достигнут:**
  - Миграция V1.4.290.01 не применится (3 эксперта независимо)
  - Нарушение контракта `createTwinsAsync` (2 эксперта + подтверждение Verificator'а)
  - `@PostConstruct` без `@Transactional` — блокер
  - Silent failure + HealthIndicator + distributed lock — обязательны
  - 0 тестов на 7950 строк — блокер
  - Permission renumbering — security OK, operational broken
  - `SystemIds` структура — приемлема, но нужен unit-test на синхронизацию

- **Раскол сохраняется (мягкий):**
  - Строгость вердикта: Марина/Дмитрий/Тимур — «блокировать», Игорь/Олег — «условно можно». **Все 5 согласны, что without fixes мержить нельзя.**

- **Новые вопросы:**
  - Можно ли расщепить PR на 3 (SystemIds extraction / System entity bootstrap / Glossary markdown) и мержить по очереди?
  - Какие из blockers можно закрыть в hotfix'е после мержа, а какие — строго до?

---

## Раунд 3 — Углубление

### Фокус
Минимальный набор must-fix перед мержем + стратегия расщепления PR.

### Дискуссия

**Навигатор:** Давайте явно перечислим, что **точно** нужно сделать до мержа vs что можно отложить. Тимур, начни с миграции.

**Тимур:** Для миграции V1.4.290.01 — 3 варианта:
1. **Перенести файл** из `db/migration_backlog/` в `db/migration/` + добавить pre-migration `V1.4.290.00__add_cascade_to_permission_i18n_fk.sql` с `ALTER TABLE permission DROP CONSTRAINT ... ADD CONSTRAINT ... REFERENCES i18n(id) ON UPDATE CASCADE`. Затем `V1.4.290.01`, затем `V1.4.290.99__drop_cascade.sql`. Это proper zero-downtime way.
2. Поменять порядок внутри V1.4.290.01: сначала Step 3 (`UPDATE permission SET name_i18n_id = ...`), потом Step 1 (`UPDATE i18n SET id = ...`). Это работает в одной транзакции: FK снова валиден к концу.
3. Использовать `DEFERRABLE INITIALLY DEFERRED` на FK — но это требует ALTER, см. вариант 1.

**Рекомендация: вариант 1** — самый чистый, conventional, соответствует CLAUDE.md.

**Дмитрий:** Для Java-стороны:
1. **`@Transactional(rollbackFor = Throwable.class)`** на `SystemEntityBootstrapService.postConstruct()` — 1 строка.
2. **Убрать `@Transactional` с `GlossaryBootstrapService.bootstrap()`** ИЛИ заменить `createTwinsAsync` на `createTwin`/`createTwins` (non-async). Автор TwinService явно warns.
3. **Добавить миграцию V1.4.100.01** для `TWINS_GLOSSARY` class (сейчас полагается только на bootstrap).
4. **Минимум 3 теста:** `GlossaryMarkdownParserTest`, `GlossaryBootstrapServiceIT` (Testcontainers), `SystemEntityBootstrapServiceIdempotencyTest`.

**Марина:** Добавлю к расщеплению PR. Сейчас это **big bang** — 12 коммитов в один merge. Лучше:
- **PR-1: SystemIds extraction** (SystemEntityService удалён, 18 сервисов переключены, Permissions.java refactor). Низкий риск, можно мержить быстро.
- **PR-2: SystemEntityBootstrapService** + тесты + миграции. Средний риск.
- **PR-3: GlossaryBootstrap** + тесты + distributed lock + HealthIndicator. Высокий риск, требует наибольшего review.

Каждый PR отдельно тестируется в onstest перед следующим. Это conventional incremental merge.

**Олег:** Для security:
1. **CODEOWNERS** на `docs/glossary/entities/*.md` и `core/.../bootstrap/*`.
2. **Подтвердить sanitize markdown** в UI renderer (если glossary рендерится в админке).

**Виктор:** Для performance:
1. **Distributed lock** — `pg_advisory_lock` вокруг `bootstrap()`.
2. **Выровнять `batch_size`** во всех профилях (сейчас dev/stage имеют 10 vs default 100).
3. **Baseline startup time** — 3 прогона, median. Без чисел — нет регрессии.

**Игорь:** Поддерживаю расщепление PR. Поддерживаю все blockers. Добавлю: **ADR документация**. Решения «SystemIds как god class» и «markdown-driven bootstrap» достойны ADR с явно описанными trade-offs. Сейчас в `ai/plans/TWINS-854-plan.md` 1248 строк, но нет секции «known risks» или «alternatives rejected». Это symptom of groupthink.

### Статус

Полный консенсус по минимальному набору must-fix. Расщепление PR поддержано всеми. ADR-документация добавлена как recommended.

---

## Quality Gates ✓

- [x] Все 5 экспертов высказались
- [x] Марина нашла 10 конкретных рисков + 5 pre-mortem сценариев
- [x] Антипаттерны проверены каждым экспертом по своему списку
- [x] Рекомендации конкретные: имена файлов, строки, паттерны (`pg_advisory_lock`, `@Transactional`, `CODEOWNERS`, Testcontainers)
- [x] Риски с mitigation strategies (для каждого блокера есть конкретное исправление)
- [x] Источники с URL: 30+ (см. секцию «Источники»)
- [x] Разногласия документированы (см. «Статус разногласий»)
- [x] Независимая верификация: 3 эксперта независимо нашли проблему с миграцией; 2 эксперта независимо нашли нарушение контракта createTwinsAsync; верификация Навигатором подтвердила все блокирующие находки через прямое чтение кода

---

## Синтез

### Главный вердикт панели

> 🔴 **ВЕТКУ TWINS-854 НЕ МЕРЖИТЬ В MAIN В ТЕКУЩЕМ ВИДЕ.**

**Голосование:**
- Марина «Скальпель» — БЛОКИРОВАТЬ
- Игорь «Телескоп» — УСЛОВНЫЙ мерж (после обязательных фиксов)
- Дмитрий «Бин» — БЛОКИРОВАТЬ
- Тимур «Индекс» — БЛОКИРОВАТЬ
- Олег «Замок» — УСЛОВНЫЙ мерж (security OK, operational blockers остаются)

**Все 5 согласны: без нижеперечисленных фиксов мержить нельзя.** Расхождение только в строгости: «блокировать категорически» vs «мержить сразу после must-fix».

### Ключевые выводы

1. **Архитектурно реформа здравая.** `SystemEntityService` → `SystemIds + SystemIdLookup` — чистый рефакторинг, single source of truth для UUID, нет дублирования. Glossary-as-Twins — концептуально элегантная идея.

2. **Но реализация имеет 6 блокирующих инженерных проблем.** Все они выявлены независимо несколькими экспертами и верифицированы прямым чтением кода:
   - Миграция V1.4.290.01 лежит в `migration_backlog/` (не применится).
   - Миграция V1.4.290.01 упадёт с FK violation (нет CASCADE).
   - Нарушен явный контракт автора `TwinService.createTwinsAsync` (вызов из `@Transactional`).
   - `@PostConstruct` без `@Transactional` пишет в 9 таблиц.
   - Нет миграции V1.4.100.01 для `TWINS_GLOSSARY`.
   - 0 новых тестов на 7950 строк.

3. **Безопасность — зелёная.** Permission renumbering не вызывает EoP (permission.id не меняется, grants не затронуты). Multi-tenant isolation сохранён. Никаких leak'ов в логах.

4. **Performance — жёлтая.** Решающего regression нет, но multi-pod deploy без distributed lock = 10x нагрузка + log spam.

5. **Это типичный случай «инновация без инженерной зрелости».** Концепция здравая, документация богатая (`docs/glossary.md`, `ai/plans/TWINS-854-plan.md` на 1248 строк), но тестирование, edge-case покрытие и operational readiness отстают.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|---|---|---|---|
| 1 | **Упростить миграцию `V1.4.290.01` до Step 0 + Step 1** (✅ сделано): добавить `ON UPDATE CASCADE` на оба FK permission↔i18n в начале файла (Step 0) и оставить только 138 UPDATE (Step 1). Step 2 (insert i18n) и Step 3 (update permission refs) удалены — они дублируют `SystemEntityBootstrapService.bootstrapSystemPermissions()` (строки 264-266), который создаёт i18n с правильными детерминированными UUID в рантайме. CASCADE автоматически каскадно обновит `permission.name_i18n_id`/`description_i18n_id` при renumber. Файл сокращён с 1355 до 164 строк. **Осталось:** перенести файл из `db/migration_backlog/` в `db/migration/` (Flyway применяет только эту папку по дефолту) | 🔴 Blocker | Тимур: FK violation + дублирование. Марина/Дмитрий: Flyway не применит | Тимур, Марина, Дмитрий |
| 2 | Убрать `@Transactional` с `GlossaryBootstrapService.bootstrap()` ИЛИ заменить `twinService.createTwinsAsync(...)` на non-async API | 🔴 Blocker | Марина/Дмитрий: явный warn автора `TwinService.java:366` | Марина, Дмитрий, Виктор |
| 3 | Добавить `@Transactional(rollbackFor = Throwable.class)` на `SystemEntityBootstrapService.postConstruct()` | 🔴 Blocker | Марина/Дмитрий/Виктор: 9 saves без транзакции | Марина, Дмитрий, Виктор |
| 4 | Добавить миграцию `V1.4.100.01__TWINS_GLOSSARY.sql` для создания TwinClass (не полагаться только на Java-bootstrap) | 🔴 Blocker | Дмитрий: `twins.system-entity.bootstrap.enabled=false` → glossary исчезнет | Дмитрий, Марина |
| 5 | Минимум 3 теста: `GlossaryMarkdownParserTest` (~15 кейсов), `GlossaryBootstrapServiceIT` (Testcontainers), `SystemEntityBootstrapServiceIdempotencyTest` | 🔴 Blocker | Все 5: 0 тестов на 7950 строк недопустимо для main | Все 5 |
| 6 | Unit-test: каждый `TwinClassField.X` из `SystemEntityBootstrapData` присутствует в `SystemIds.ALL_FIELDS_SET` | 🔴 Blocker | Марина/Игорь: ручная синхронизация хрупкая, silent security regression | Марина, Игорь, Дмитрий |
| 7 | `HealthIndicator` Spring Boot Actuator, проверяющий что glossary bootstrap применился | 🟡 High | Олег/Игорь/Марина: silent failure, K8s `READY=TRUE` с пустым glossary | Олег, Игорь, Марина |
| 8 | Distributed lock (`pg_advisory_lock` или Shedlock) вокруг обоих bootstrap'ов | 🟡 High | Виктор/Игорь: 10x нагрузка при rolling deploy | Виктор, Игорь, Олег |
| 9 | `CODEOWNERS` на `docs/glossary/entities/*.md` и `core/.../bootstrap/*` | 🟡 High | Олег: markdown создаёт Twins от имени USER_SYSTEM | Олег |
| 10 | Подтвердить sanitize markdown в UI renderer (XSS risk) | 🟡 High | Олег: stored XSS в админке если рендерится as-is | Олег |
| 11 | Выровнять `hibernate.jdbc.batch_size=100` + `order_inserts=true` во всех профилях (сейчас dev/stage=10) | 🟡 Medium | Виктор: 10x замедление bootstrap на dev/stage | Виктор |
| 12 | Baseline startup time: 3 прогона, median, до и после реформы | 🟡 Medium | Виктор: без baseline — невозможна оценка regression | Виктор |
| 13 | Rollback-миграция для V1.4.290.01 (обратный renumber) | 🟢 Recommended | Тимур: Flyway free не поддерживает undo | Тимур |
| 14 | Расщепить PR на 3: (a) SystemIds extraction (b) SystemEntityBootstrap (c) GlossaryBootstrap | 🟢 Recommended | Марина/Игорь: 12 коммитов big-bang, сложно откатывать | Марина, Игорь |
| 15 | ADR-документация с секцией «known risks» и «alternatives rejected» в `ai/plans/TWINS-854-plan.md` | 🟢 Recommended | Игорь: 1248 строк плана без risk-section — groupthink | Игорь |
| 16 | `findByTwinClassId(GLOSSARY_CLASS_ID)` с пагинацией или проекцией (готовиться к росту glossary >1000) | 🟢 Recommended | Дмитрий/Виктор: сейчас 15 Twins — терпимо, но паттерн плохой | Дмитрий, Виктор |
| 17 | Reverse engineer хардкоды `UUID.fromString(` в `TwinService`, `TwinClassService` и т.д. (8 файлов) — переключить на `SystemIds` | 🟢 Recommended | Игорь: реформа не закончена, техдолг остался | Игорь |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|---|---|---|---|---|
| Миграция V1.4.290.01 не применится → bootstrap падает в рантайме или работает с неполными i18n | Высокая (100% в текущем виде) | Glossary неполон, UI показывает пустые имена permission | Перенести в `migration/` + pre-migration с CASCADE (рекомендация #1) | Тимур + автор ветки |
| `createTwinsAsync` из `@Transactional` → deadlock или nested transaction surprise в проде | Средняя | Bootstrap падает, restart loop | Убрать `@Transactional` или использовать non-async API (#2) | Дмитрий + автор ветки |
| `@PostConstruct` без `@Transactional` → partial state в БД при падении | Средняя | TwinClass сохранён, TwinClassField — нет. Неконсистентная схема | Добавить `@Transactional` (#3) | Дмитрий + автор ветки |
| Multi-pod deploy → 10x нагрузка на БД + DuplicateKeyException log spam | Высокая (в K8s) | Деградация БД при deploy, ложные алерты | `pg_advisory_lock` (#8) | Виктор + DevOps |
| Silent failure `GlossaryBootstrapRunner` → glossary пуст, nobody notices | Средняя | Пользователи не видят документацию, поддержка не в курсе | HealthIndicator (#7) | Олег + автор ветки |
| `ALL_FIELDS_SET` drift → `isSystemField(newField) == false` → silent security regression | Низкая, но критичная | Permission check неправильно классифицирует системные поля | Unit-test на синхронизацию (#6) | Марина + автор ветки |
| Markdown tampering через git → Twins от USER_SYSTEM с произвольным контентом | Низкая (нужен commit access) | Stored XSS, дезинформация в glossary UI | CODEOWNERS + sanitize (#9, #10) | Олег |
| Внешний кэш/BI по UUID i18n ломается после renumbering | Средняя (если есть интеграции) | UI других систем падает | Уведомить владельцев интеграций до деплоя | Тимур + product |

### Инсайты

1. **3 эксперта независимо нашли одну и ту же проблему с миграцией** с совершенно разных углов (логическое размещение, FK integrity, ожидаемое состояние в Java). Это **сильный сигнал**, что находка реальна, а не артефакт одной точки зрения. Применять McKinsey «3 Hypothesis» — конфликт подтверждён.

2. **«Single source of truth» — это маркетинг, не реальность.** Документация утверждает, что `SystemIds` — единственный источник UUID. На самом деле их **минимум 3**: `SystemIds`, `SystemEntityBootstrapData.SYSTEM_CLASSES`, и `Permissions` enum. Плюс markdown-файлы — 4-й источник. Без автоматической проверки консистентности это мина.

3. **`@PostConstruct` vs `ApplicationReadyEvent` — архитектурный split.** `SystemEntityBootstrapService` запускается через `@PostConstruct` (блокирует context startup), `GlossaryBootstrapRunner` через `ApplicationReadyEvent` (неблокирующий). Это означает разную failure semantics: первый рвёт startup, второй — нет. Это intentional или oversight? Если intentional — должно быть документировано.

4. **Противоречие bootstrap vs SQL миграция решено упрощением.** Верификация показала: Step 2 и Step 3 миграции `V1.4.290.01` — **полное дублирование** `SystemEntityBootstrapService.bootstrapSystemPermissions()`. SQL не добавлял источника правды, он повторял Java-side bootstrap. Решение: оставить только Step 0 (добавить CASCADE) + Step 1 (renumber). CASCADE автоматически каскадно обновит permission rows, заменяя Step 3. Миграция сокращена с 1355 до 164 строк. Осталось: перенести файл из `db/migration_backlog/` в `db/migration/`.

5. **Тестовое покрытие 1 файл из 18 затронутых сервисов** — это не «недоработка», это **симптом того, что ветка шла в режиме prototype, а не production**. Если бы ветка планировалась как production-ready, тесты писались бы одновременно с кодом. Рекомендация: явно решить — это MVP, которое дорабатывается, или это production-ready? Если MVP — отметить в `ai/plans/TWINS-854-plan.md`.

### Нерешённые разногласия

- **Строгость вердикта:** Марина/Дмитрий/Тимур — «блокировать категорически», Игорь/Олег — «условно можно после must-fix #1-6». Это расхождение в **tolerance to risk**, не в фактах. Решение за автором ветки и merge-комитетом.

- **Расщеплять ли PR на 3:** Марина и Игорь за, Дмитрий считает, что 12 коммитов ещё терпимо. Расхождение мягкое — у всех согласовано, что **после фиксов** мержить можно.

- **Расширение HealthIndicator до full audit log:** Олег хочет audit trail (кто, когда, какой markdown применил) — это +1-2 дня работы. Другие согласны на минимальный HealthIndicator. Решение: в первом приближении HealthIndicator, audit trail — отдельной задачей.

---

## Финальные позиции экспертов (по 2-3 предложения)

- **Марина «Скальпель»:** Блокировать мерж. Минимум 4 блокирующих проблемы верифицированы напрямую. Расщепить PR на 3, мержить по очереди. Реформа здравая концептуально, но в текущем виде — это «big bang без страховки». Tестовое покрытие 1 файл из 18 затронутых сервисов — это симптом режима prototype, не production.

- **Игорь «Телескоп»:** За мерж после обязательных фиксов (миграция в правильную папку, тесты, distributed lock, HealthIndicator, unit-test на ALL_FIELDS_SET). Архитектурно реформа зрелая, но без ADR-документации известных рисков и отвергнутых альтернатив — это groupthink. Добавить секцию «Known risks» в `ai/plans/TWINS-854-plan.md`.

- **Дмитрий «Бин»:** Блокировать мерж. Рефакторинг `SystemEntityService → SystemIds + SystemIdLookup` — отличный, чистый, без дублирования. Но 0 тестов на 7950 строк, миграция в backlog/, нет миграции V1.4.100 — это **incomplete work**. Spring Boot 3.5 + Java 21 — добавьте `spring.threads.virtual.enabled=true`, будет летать. Virtual threads вы используете?

- **Тимур «Индекс»:** Не мержить. Миграция V1.4.290.01 — два блокирующих бага в одном файле: лежит не в той папке и упадёт с FK violation без pre-migration с CASCADE. Покажите мне EXPLAIN ANALYZE на прод-объёме permission — без чисел разговор пустой. Architecture bootstrap-vs-SQL — противоречие, требующее решения до мержа.

- **Олег «Замок»:** Security OK — permission renumbering не вызывает EoP, multi-tenant isolation сохранён, никаких leak'ов в логах. Главный страх пользователя не реализовался. **НО** operational blockers (миграция, тесты, distributed lock, audit trail) остаются. После их закрытия — green light с точки зрения безопасности, при условии CODEOWNERS и sanitize markdown.

---

## Источники

### Pre-mortem и рефакторинг
- [Klein, Performing a Project Premortem (ResearchGate)](https://www.researchgate.net/publication/3229642_Performing_a_Project_Premortem)
- [Pre-Mortem: Working Backwards — PayPal Tech](https://medium.com/paypal-tech/pre-mortem-technically-working-backwards-1724eafbba02)
- [Why is Singleton considered an anti-pattern? (StackOverflow)](https://stackoverflow.com/questions/12755539/why-is-singleton-considered-an-anti-pattern)
- [Singleton – Java Design Patterns](https://java-design-patterns.com/patterns/singleton/)
- [DRY Is a Trade-Off (HN)](https://news.ycombinator.com/item?id=25459506)
- [Metadata as Code — Medium](https://medium.com/@arrufus/metadata-as-code-why-your-data-platform-needs-it-now-part-2-3eec4768abe2)

### Flyway / PostgreSQL миграции
- [Rolling Back Migrations with Flyway — Baeldung](https://www.baeldung.com/flyway-roll-back)
- [Failed Database Deployments: Roll Back or Fix Forward? — Redgate](https://www.red-gate.com/hub/product-learning/flyway/failed-flyway-database-deployments-roll-back-or-fix-forward/)
- [Flyway Migration Transaction Handling — docs](https://documentation.red-gate.com/fd/migration-transaction-handling-273973399.html)
- [Flyway Locations setting — Redgate docs](https://documentation.red-gate.com/fd/flyway-locations-setting-277579008.html)
- [Database Migrations with Flyway — Baeldung](https://www.baeldung.com/database-migrations-with-flyway)
- [Database Migrations in the Real World — JetBrains Blog Feb 2025](https://blog.jetbrains.com/idea/2025/02/database-migrations-in-the-real-world/)
- [How to roll back migrations using Flyway — Stack Overflow](https://stackoverflow.com/questions/4959299/how-to-roll-back-migrations-using-flyway)
- [Flyway Tips and Tricks — lowlydba](https://lowlydba.com/flyway-tips-and-tricks/)
- [TiDB: Mastering Flyway](https://www.pingcap.com/article/mastering-flyway-seamless-database-schema-migrations/)

### PostgreSQL performance / FK
- [Zero-Downtime Postgres Migrations: lock_timeout — postgres.ai](https://postgres.ai/blog/20210923-zero-downtime-postgres-schema-migrations-lock-timeout-and-retries)
- [PostgreSQL zero-downtime PK migration — Silverfin Engineering](https://engineering.silverfin.com/pg-zero-downtime-bigint-migration/)
- [SELECT FOR UPDATE considered harmful — Cybertec](https://www.cybertec-postgresql.com/en/select-for-update-considered-harmful-postgresql/)
- [Postgres Performance Boost: HOT Updates — Crunchy Data](https://www.crunchydata.com/blog/postgres-performance-boost-hot-updates-and-fill-factor)
- [Broken Foreign Keys in PostgreSQL — Cybertec](https://www.cybertec-postgresql.com/en/broken-foreign-keys-postgresql/)
- [Best Practices for Multi-Language Database Design — Redgate](https://www.red-gate.com/blog/multi-language-database-design/)

### Spring Boot / Java
- [Spring Boot Reference Documentation](https://docs.spring.io/spring-boot/docs/3.2.5/reference/htmlsingle/)
- [Running code after Spring Boot starts — Stack Overflow](https://stackoverflow.com/questions/27405713/running-code-after-spring-boot-starts)
- [Transactional Propagation — Baeldung](https://www.baeldung.com/spring-transactional-propagation-isolation)
- [Java Constants Best Practices — Medium](https://medium.com/@barbieri.santiago/java-constants-best-practices-648fc562bb08)
- [Java constants good practices — Baeldung](https://www.baeldung.com/java-constants-good-practices)
- [Boost JPA Bulk Insert Performance by 100x — Medium](https://amrutprabhu.medium.com/spring-boot-jpa-bulk-insert-performance-by-100-times-14ec10fa682b)
- [Speed up Spring Boot Startup Time — Baeldung](https://www.baeldung.com/spring-boot-startup-speed)
- [Our Spring Boot App Started in 45 Seconds — Level Up](https://levelup.gitconnected.com/our-spring-boot-app-started-in-45-seconds-i-got-it-to-8-9e2858a3b033)

### Distributed locks
- [Distributed Locking With PostgreSQL and Spring Boot — Java Bulletin](https://javabulletin.substack.com/p/distributed-locking-with-postgresql)
- [Distributed Locks :: Spring Integration (Official)](https://docs.spring.io/spring-integration/reference/distributed-locks.html)
- [Distributed Locks in Spring Boot Microservice Environment — Medium](https://medium.com/@anil.java.story/distributed-locks-in-spring-boot-microservice-environment-f11dad3cc378)

### Security
- [OWASP Top 10 2025 A01 — Broken Access Control](https://owasp.org/Top10/2025/A01_2021-Broken_Access_Control/)
- [OWASP A08:2021 — Software and Data Integrity Failures](https://owasp.org/Top10/A08_2021-Software_and_Data_Integrity_Failures/)
- [NIST SP 800-207 — Zero Trust Architecture](https://nvlpubs.nist.gov/nistpubs/SpecialPublications/NIST.SP.800-207.pdf)
- [Checkmarx — Markdown Injection in AI Agents](https://checkmarx.com/zero-post/exploiting-markdown-injection-in-ai-agents-microsoft-copilot-chat-and-google-gemini/)
- [Snyk — Directory Traversal in markdown-server](https://security.snyk.io/vuln/npm:markdown-server:20180226)
- [Imperva — Privilege Escalation Prevention](https://www.imperva.com/learn/data-security/privilege-escalation/)

---

*Протокол сгенерирован навыком «Экспертная панель». Дата: 2026-06-28.*
