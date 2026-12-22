# Протокол экспертной панели

**Дата:** 2026-11-25
**Задача:** Code review ветки TWINS-950 (1 коммит `69687eb35` «TWINS-950: gate domain-wide twin visibility by AdminArea header», 12 файлов, +270/-14) перед merge в main
**Тип:** Код-ревью

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор
- **Марина «Скальпель»** — Критик / Devil's Advocate
- **Игорь «Телескоп»** — Системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring — *Java 21 + Spring Boot 3.5 кодбейз, компиляция, тесты*
- **Олег «Замок»** — Security — *изменение затрагивает permission bypass (DOMAIN_TWINS_VIEW_ALL), trust boundary на client-controlled header*

---

## Объект ревью

Permission `DOMAIN_TWINS_VIEW_ALL` ранее открывал просмотр твинов всех БА домена и отключал проверки прав везде, где вызывался. Фича: bypass сохраняется только для запросов с header `AdminArea: true` (FE выставляет только из админ-зоны, токен общий); во всех остальных случаях — обычные проверки. Доступ к header протянут через resolver-паттерн `ApiUser` (по образцу `userId`/`businessAccountId`), без feature-flag'а (сознательное решение автора).

Ключевые изменения:
- `PermissionService.currentUserCanViewAllTwinsInDomain()` — единый choke point (early-return стиль): не указан user → false; system user (scheduler, нет HTTP) → true; иначе `apiUser.isAdminArea() && currentUserHasPermission(...)`.
- Все 4 call-site сведены на choke point: `TwinService:208`, `TwinSearchServiceV2:88`, `TwinAccessSpecificationFactory:44`, `PermissionService.canViewTwinsOwnedByBusinessAccounts:640`. V3 делегирует V2, faces идут через V3 — обходов нет (верифицировано).
- Новые: `AdminAreaResolver` (интерфейс), `AdminAreaResolverHeaders` (`@Component`, делегирует в `HttpRequestService.isAdminArea()`); `ApiUser.isAdminArea()` — lazy resolve + per-request кэш.
- `HttpRequestService.isAdminArea()`: `RequestContextHolder.getRequestAttributes() == null` → false (fail-closed вне request-потоков), иначе `Boolean.parseBoolean(header)`.
- Тесты: `PermissionServiceAdminAreaGateTest` (4 кейса), `ApiUserAdminAreaTest` (lazy + cache, explicit resolver), `HttpRequestServiceAdminAreaTest` (3 кейса).

---

## Исследовательская база

### Ключевые источники
1. CVE-2026-30956 (client-controlled admin header) — *Использовал: Марина, Олег*
2. OWASP Top 10 — A01 Broken Access Control, A09 Security Logging Failures — *Использовал: Олег*
3. CWE-290: Authentication Bypass by Spoofing — *Использовал: Олег, Марина*
4. Spring Framework docs: `RequestContextHolder` semantics — *Использовал: Дмитрий*

### Ключевые факты из исследования
- Client-controlled trust signal (header, выставляемый клиентом) — известный паттерн уязвимостей класса CWE-290; границей безопасности он быть не может, только сужением области действия реального механизма (здесь — permission).
- OWASP A09: изменение семантики permission bypass без audit trail — типовой провал логирования событий безопасности.

---

## Раунд 1 — Разведка (независимые позиции)

### Дмитрий «Бин»
**Позиция:** **NO-GO до фикса теста.** Production-код качественный: choke point, fail-closed guard, resolver-паттерн консистентен с существующими (`DomainResolver` и т.д.), per-request кэш корректен. Но в закоммиченной ветке `HttpRequestServiceAdminAreaTest` не компилируется: 3 вызова (строки 31/40/47) зовут удалённый двухаргументный конструктор `new HttpRequestService(new ActAsUserService(), mock(...))` — при коммите поле `ActAsUserService` удалено из класса, тест не поправлен. Подтверждено gradle-прогоном. Также: `log.info("resolved adminArea...")` в `ApiUser.isAdminArea()` — hot path (каждый поиск), перевести на debug; удалить мёртвый `getAdminAreaFromRequest()` (0 вызовов, без thread-guard'а — ловушка для будущего использования); рекомендует Micrometer counter на bypass.
**Найденные антипаттерны:** сломанный test-compile в ветке; мёртвый публичный метод без защиты; info-лог на горячем пути.
**Ключевой вопрос:** почему тест попал в коммит сломанным — запускался ли compileTestJava перед коммитом.

### Олег «Замок»
**Позиция:** **GO с условиями.** Архитектура trust boundary корректна: реальная граница — permission, header только сужает область; system-user carve-out обязан идти до header-гейта (у scheduler нет HTTP) — реализовано верно. Must: javadoc «not a security boundary» на `AdminAreaResolver`/`AdminAreaResolverHeaders`/`HttpRequestService.isAdminArea()` и audit-лог использования bypass (допустимо follow-up тикетом с датой, «потом сделаем» без тикета не принимается). Should: tripwire — WARN при системном юзере в HTTP-bound потоке; тест anonymous. Зафиксировал **pre-existing 🔴 (вне scope PR):** `IdentityProviderStub` ID_1901 позволяет имперсонацию `NOTIFICATION_SCHEDULER` → неаутентифицированный domain-wide read; данный PR её не ухудшает (carve-out лишь переносит существующий hardcoded grant), но делает заметнее.
**Найденные антипаттерны:** client-controlled trust signal (CWE-290) — смягчён тем, что не является границей; отсутствие audit trail на bypass (OWASP A09).
**Ключевой вопрос:** кто и как отличит легитимное использование bypass от злоупотребления без лога.

### Игорь «Телескоп»
**Позиция:** **GO с условиями.** Полнота гейта верифицирована: 4/4 call-site, V3→V2 делегация, faces через V3, gRPC/GraphQL каталоги контроллеров пусты (вероятно, закрыто). Условия: ADR (trust-boundary, запрет request-context propagation в async-потоки, список background flows, backout plan), синхронизация FE-rollout или property kill-switch; интеграционный тест seam'а — 🟡. Оценил вероятность реальной регрессии фоновых потоков как низкую: «цена документирования — один абзац».
**Найденные антипаттерны:** breaking change без плана rollout; поведенческий cliff для фоновых задач.
**Ключевой вопрос:** каков план, если FE выкатится позже BE — все админы потеряют domain-wide поиск.

### Марина «Скальпель»
**Позиция:** **GO с условиями.** 🔴-условие: **непроверенная регрессия фоновых задач от имени regular users** — 6 мест эмуляции ApiUser (`TwinChangeTask:55`, `TwinTriggerTask:54`, `DraftEraseScopeCollectTask:40`, `AttachmentDeleteTask:42`, `AttachmentService:152`, per-history `HistoryNotificationTask:179`): если эмулированный юзер держит `VIEW_ALL`, фоновый поток теряет bypass (header'а нет и быть не может). Требование: верифицировать owner-скоуп этих потоков или чинить. Плюс: метрика/лог bypass (strongly recommended), release notes (breaking change для существующих клиентов API с VIEW_ALL), ADR. Steel-man альтернатива: proxy-injected header (edge strip'ает client-supplied `AdminArea` и выставляет сам) — урок CVE-2026-30956, предлагает fast-follow.
**Найденные антипаттерны:** молчаливая смена поведения вне request-потоков; client-controlled trust signal.
**Ключевой вопрос:** кто проверил, что фоновые потоки не читают cross-BA твины под эмулированным админом.

### Точки напряжения (выявлены Навигатором)
1. **T1. Фоновые задачи от имени regular users** — Марина: 🔴, условие merge (верифицировать или чинить). Игорь: 🟡, достаточно задокументировать.
2. **T2. Audit-лог bypass** — Олег: must (можно тикетом с датой). Остальные: strongly recommended.
3. **T3. Proxy-injected header** — Марина: fast-follow (CVE-2026-30956). Олег: edge не отличит зоны (токен/фронт общие) — strip сломает функциональность.
4. **T4. Kill-switch** — Игорь: property-флаг на случай рассинхрона FE/BE. Автор фичи флаг ранее сознательно отклонил.
5. **T5. Tripwire на Stub-IdP имперсонацию** — Олег: should, WARN в этом PR. Остальные не высказались; риск scope creep.

---

## Ad-hoc фактура (Навигатор, между раундами)

Проверка всех 6 вызовов `AuthService.setThreadLocalApiUser` в main-коде:

| Место | Кем эмулируется | Читает cross-BA? |
|---|---|---|
| `HistoryNotificationTask:79` (chunk-level) | **SystemIds.User.NOTIFICATION_SCHEDULER** (system) | Да — но carve-out сохраняет bypass ✅ |
| `HistoryNotificationTask:179` (per-history) | `twin.getCreatedByUserId()` (regular) | Нет — twin уже загружен, контекст owner-scoped |
| `TwinTriggerTask:54` | `createdByUserId` + `businessAccountId` задачи (regular) | **Потенциально да** — trigger-пайплайны |
| `TwinChangeTask:55` | `createdByUserId` + `businessAccountId` задачи (regular) | **Потенциально да** — factory-пайплайны |
| `DraftEraseScopeCollectTask:40` | `draft.getCreatedByUserId()` (regular) | Нет — erase-скоуп draft'а принадлежит юзеру |
| `AttachmentDeleteTask:42` | `twinCreatedByUserId` (regular) | Нет — удаление файла по storage key |
| `AttachmentService:152` | юзер внешнего HTTP-запроса (fork) | Нет — проверки уже пройдены в request-потоке |

Дополнительно: grep по `featurer/` показал **~30 фичёров, использующих TwinSearchService** (factory multipliers/conditioners/fillers, twin finders, validators). Factory/trigger-пайплайны реально ищут твины; регрессия концентрируется в `TwinChangeTask`/`TwinTriggerTask` при эмуляции админа с `VIEW_ALL`. Аудит customer-конфигураций фабрик невозможен (это данные, не код). Побочный эффект: **асимметрия sync/async** — один и тот же пайплайн синхронно из админ-зоны (header есть) видит весь домен, асинхронно через TwinChangeTask — только свой BA.

---

## Раунд 2 — Столкновение

### Повестка (от Навигатора)
T1 (фактура выше), T2 (audit: must vs recommended), T3 (proxy-inject feasibility), T4 (kill-switch vs решение автора), T5 (scope tripwire'а).

### Дискуссия

**Марина:** 🔴 сужается фактами, но не снимается: 4 из 6 потоков owner-scoped по построению — регрессии нет. Но ~30 поисковых фичёров внутри factory-пайплайнов — подтверждённый вектор: эмулированный админ с `VIEW_ALL` post-change видит только свой BA. Асимметрия sync/async — самое неприятное: один пайплайн, два результата в зависимости от способа запуска. Аудит конфигураций заказчиков нереален → требование верификации снимаю **при условии** переноса детекции в observability: лог «permission есть, header'а нет → bypass suppressed» в choke point. Если чей-то пайплайн жил на bypass'е — увидим в логах за сутки, а не из инцидента через месяц.

**Олег:** Марина решила мой must дешевле моего же предложения: одна точка логирования закрывает granted (аудит использования) и suppressed (сигнал регрессии). Тогда отдельный тикет не нужен — делаем в этом PR. Уровни: granted → DEBUG (hot path, админский поиск заспамит), suppressed → INFO на время rollout (VIEW_ALL-холдеров мало), после релиза можно понизить. По T5: раз мы всё равно в этом методе — WARN при system user в HTTP-bound потоке, +3 строки, закрывает детекцию имперсонации через Stub-IdP (саму дыру ID_1901 — отдельным тикетом, она pre-existing).

**Дмитрий:** Против scope creep в принципе, но оба добавления — внутри одного метода, который и так меняется, и оба семантически про этот seam. Это доводка, не раздувание. Согласен. Моё требование debug-уровня для `ApiUser.isAdminArea()` остаётся — там реальный hot path.

**Игорь:** Принимаю синтез по T1/T2 — мой «задокументировать» поглощён более сильным решением. Требую: асимметрия sync/async дословно в ADR и release notes — единственный способ для поддержки понять «фабрика перестала находить твины» через полгода. По T4: решение автора — входное ограничение, не предмет спора; регистрирую несогласие формально, rollout-риск без kill-switch ложится на синхронность FE+BE релиза и должен быть записан с владельцем. По T3: возражение Олега корректно — пока зоны на одном фронте/токене, edge зону не отличит; перевожу в ADR как «будущее направление»: при выделении админ-зоны в отдельный хост/путь header переносится на proxy-injection, client-supplied начинает strip'аться.

**Марина:** Принимаю T3 в ADR с условием: там же фиксируется урок CVE-2026-30956 — client-controlled trust signal это дизайн-долг с известной ценой, не «временное решение без последствий».

### Статус разногласий (итог Навигатора)
- **Консенсус:** T1 — не блокер кода, а release-gate: suppressed-лог + ADR + release notes с async-семантикой. T2 — в этом PR (granted=DEBUG, suppressed=INFO), тикет не нужен. T3 — в ADR как направление, без кода. Все мелочи Раунда 1 — без возражений.
- **Раскол (зафиксирован):** T4 — Игорь против отказа от kill-switch; решение автора принято как ограничение, риск с владельцем.
- **В Раунд 3:** T5 (PR или тикет), состав «до merge»/«после merge», интеграционный тест.

---

## Раунд 3 — Углубление

### Фокус
1. T5: tripwire в PR или follow-up? 2. Точный состав «до merge». 3. Интеграционный тест seam'а — сейчас или потом.

### Дискуссия

**Дмитрий** (по T5): меняю позицию после аргумента «тот же метод» — 3 строки в ветке, добавленной этим же PR, это не раздувание. В этом PR.
**Олег:** формулировка: WARN «system identity resolved in HTTP-bound thread — possible IdP stub impersonation» + userId. Дыра `IdentityProviderStub` — отдельный 🔴-тикет вне PR.
**Навигатор** (состав «до merge»): (1) фикс `HttpRequestServiceAdminAreaTest` — блокер; (2) удалить `getAdminAreaFromRequest()`; (3) логи: `ApiUser` → debug, choke point granted/suppressed + tripwire WARN; (4) javadoc «not a security boundary» ×4; (5) тесты anonymous и garbage-header (`AdminArea: yes` → false). После merge: ADR, release notes, тикет Stub-IdP, тикет downgrade suppressed-лога.
**Марина:** согласна; anonymous-тест критичен: порядок проверок (`isUserSpecified()` первым) — это и есть fail-closed гарантия, её надо прибить тестом против будущих рефакторингов.
**Игорь** (интеграционный тест): не держать merge — юнит-матрица 4+2 кейса покрывает логику решения; интеграционный покрывает лишь wiring, который делает Spring. Follow-up, средний приоритет.
**Дмитрий:** поддерживаю; сломанный тест чинится удалением первого аргумента в 3 вызовах + импорта — 5 минут.

### Статус
Консенсус по всем вопросам. Открытых расколов нет, кроме зафиксированного T4.

---

## Quality Gates ✓

- [x] Все эксперты высказались (4/4 в обоих раундах)
- [x] Марина нашла контраргументы: 🔴 регрессия фоновых потоков (подтверждена фактурой, превращена в release-gate), steel-man proxy-inject
- [x] Антипаттерны проверены: CWE-290 (Олег), мёртвый код + hot-path logging (Дмитрий), молчаливая смена поведения (Марина), breaking change без rollout-плана (Игорь)
- [x] Рекомендации конкретные: файлы, строки, уровни логов, формулировки javadoc
- [x] Риски с mitigation strategies (таблица ниже)
- [x] Источники с URL: 4 (CVE-2026-30956, OWASP A01/A09, CWE-290, Spring docs)
- [x] Разногласия документированы (T1–T5 + несогласие Игоря по T4)

---

## Найденные проблемы в коде

| # | Файл:строка | Проблема | Критичность | Статус |
|---|---|---|---|---|
| 1 | `core/src/test/java/org/twins/core/unit/service/HttpRequestServiceAdminAreaTest.java:31,40,47` | Не компилируется: вызовы удалённого двухаргументного конструктора `HttpRequestService(ActAsUserService, HttpServletRequest)` + лишний импорт | 🔴 Блокер merge | К исправлению |
| 2 | `core/src/main/java/org/twins/core/service/HttpRequestService.java:60-62` | Мёртвый `getAdminAreaFromRequest()`: 0 вызовов, нет thread-guard'а — ловушка при будущем использовании | 🟡 | К исправлению (удалить) |
| 3 | `core/src/main/java/org/twins/core/domain/ApiUser.java` (`isAdminArea`) | `log.info` на hot path (вызывается при каждом поиске) | 🟡 | К исправлению (→ debug) |
| 4 | `PermissionService.currentUserCanViewAllTwinsInDomain()` | Нет audit trail: ни granted, ни suppressed случаи bypass не наблюдаемы | 🟡 (must у Олега) | К исправлению (DEBUG/INFO + tripwire WARN) |
| 5 | `AdminAreaResolver`, `AdminAreaResolverHeaders`, `HttpRequestService.isAdminArea()`, choke point | Нет javadoc-дисклеймера «not a security boundary» | 🟡 | К исправлению |
| 6 | Тесты | Нет кейсов: anonymous (user не specified → false при любом header), garbage-header (`AdminArea: yes` → false) | 🟢 | К исправлению |
| 7 | `IdentityProviderStub` (ID_1901) | **Pre-existing, вне scope PR:** имперсонация `NOTIFICATION_SCHEDULER` → неаутентифицированный domain-wide read | 🔴 (pre-existing) | Отдельный тикет |

---

## Синтез

### Ключевые выводы
1. **Архитектура фичи верна:** единый choke point, сведение всех 4 call-site, fail-closed во всех классах потоков (request / scheduler / async-fork), resolver-паттерн консистентен с кодбейзом. Полнота гейта верифицирована независимо всеми четырьмя экспертами.
2. **Merge-блокер ровно один:** сломанный test-compile (`HttpRequestServiceAdminAreaTest`). Фикс — удаление первого аргумента в 3 вызовах конструктора + импорта.
3. **Регрессия фоновых потоков реальна, но узка и непроверяема статически:** сконцентрирована в factory/trigger-пайплайнах (~30 поисковых фичёров) при эмуляции админа с `VIEW_ALL`; конфигурации фабрик — данные заказчиков, аудит невозможен. Решение: observability (suppressed-лог) + ADR + release notes, а не блокировка.
4. **Header — client-controlled trust signal (CWE-290):** приемлем как сужение области permission, не как граница; обязателен явный дисклеймер в javadoc и ADR.

### Рекомендации (по приоритету)

**До merge:**

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|---|---|---|---|
| 1 | Починить `HttpRequestServiceAdminAreaTest` (3 вызова + импорт) | 🔴 Блокер | Ветка не компилируется (`compileTestJava`) | Все |
| 2 | Удалить `getAdminAreaFromRequest()` | Высокий | Мёртвый код без thread-guard'а | Все |
| 3 | Choke point: логи granted (DEBUG) / suppressed (INFO) + tripwire WARN (system user в HTTP-потоке) | Высокий | Audit trail (OWASP A09) + детекция регрессии фоновых потоков + детекция Stub-IdP имперсонации | Все |
| 4 | `ApiUser.isAdminArea()`: log.info → log.debug | Высокий | Hot path | Все |
| 5 | Javadoc «not a security boundary» на resolver'ы, `isAdminArea()`, choke point | Средний | Защита от будущего misuse (CWE-290) | Все |
| 6 | Тесты: anonymous (false при любом header), garbage-header (`yes` → false) | Средний | Прибить fail-closed порядок проверок и parse-семантику | Все |

**После merge (follow-up):**

| # | Рекомендация | Приоритет | Обоснование |
|---|---|---|---|
| 7 | ADR: trust-boundary, async-семантика (sync/async асимметрия дословно), запрет request-context propagation, proxy-inject как будущее направление (CVE-2026-30956), backout plan | Высокий | Требование Игоря/Марины/Олега |
| 8 | Release notes: breaking change для API-клиентов с VIEW_ALL + async-семантика фабрик | Высокий | Breaking change |
| 9 | Тикет на `IdentityProviderStub` ID_1901 (🔴 pre-existing) | Высокий | Неаутентифицированный domain-wide read |
| 10 | Интеграционный тест seam'а (header → ApiUser → PermissionService → Specification) | Средний | Wiring покрывается Spring'ом, не держит merge |
| 11 | Тикет: понизить suppressed-лог INFO → DEBUG после rollout | Низкий | Гигиена логов |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|------|------------|---------|------------|----------|
| Factory/trigger-пайплайн заказчика полагался на VIEW_ALL bypass под админом в фоне → пустой поиск, молчаливая деградация | Низкая-Средняя | Среднее | suppressed-лог (INFO на rollout), release notes, ADR | Команда поддержки |
| FE выкатится позже BE → админы временно теряют domain-wide поиск | Средняя | Среднее | Синхронизация релиза FE+BE; **принятый риск** (kill-switch отклонён автором — несогласие Игоря зафиксировано) | Релиз-менеджер |
| Client-controlled header подделывается любым API-клиентом с VIEW_ALL | Высокая (тривиально) | Низкое (граница — permission, не header) | javadoc-дисклеймеры, ADR, proxy-inject в будущем | Security |
| Stub-IdP имперсонация NOTIFICATION_SCHEDULER (pre-existing) | Зависит от окружения | Высокое | Tripwire WARN в этом PR + отдельный 🔴-тикет | Security |

### Инсайты
1. **Асимметрия sync/async** — главная находка панели: один factory-пайплайн даёт разный результат поиска в зависимости от способа запуска (синхронно из админ-зоны vs TwinChangeTask). Без дословной фиксации в ADR/release notes это гарантированный будущий инцидент поддержки.
2. Два «дорогих» требования (audit-лог Олега, детекция регрессии Марины) схлопнулись в **одну строку лога** в choke point — suppressed-лог обслуживает обе цели.
3. Комментарий в `HistoryNotificationTask:73-77` уже документирует роль system-user carve-out — код автора фичи сам подтверждает архитектурную правильность порядка проверок.
4. Блокер (сломанный тест) — артефакт ручной правки при коммите (удаление `ActAsUserService` из конструктора без прогона compileTestJava), а не дефект дизайна.

### Нерешённые разногласия
- **T4 (kill-switch):** Игорь настаивал на property-флаге для страховки рассинхрона FE/BE. Автор фичи ранее сознательно отклонил флаг («adminAreaHeaderEnforced не нужен»). Панель приняла решение автора как входное ограничение; несогласие Игоря зафиксировано, риск записан с владельцем (релиз-менеджер) и mitigation (синхронный релиз).

---

## Финальные позиции экспертов

- **Дмитрий «Бин»:** NO-GO в текущем виде ровно по одной причине — сломанный test-compile. После 5-минутного фикса и микроправок (мёртвый метод, уровни логов) — GO. Production-код качественный, претензий к дизайну нет.
- **Олег «Замок»:** GO с условиями. Trust boundary спроектирован правильно: header сужает permission, а не заменяет его; carve-out для system user на своём месте. Обязательны audit-логи (granted/suppressed/tripwire) и дисклеймеры — всё дешёвое и в этом же PR. Дыра в Stub-IdP — отдельным 🔴-тикетом.
- **Игорь «Телескоп»:** GO с условиями. Полнота гейта подтверждена. Требую ADR с дословной async-семантикой и release notes. Остаюсь в меньшинстве по kill-switch — риск рассинхрона релизов принят без страховки, пусть это будет осознанное решение с владельцем.
- **Марина «Скальпель»:** GO с условиями. Мой 🔴 по фоновым потокам снят не верификацией (она невозможна — конфигурации фабрик это данные), а переносом детекции в observability. Настаиваю: sync/async асимметрия и урок CVE-2026-30956 — в ADR дословно.

**Вердикт панели: GO после фикса блокера №1 и применения рекомендаций 2–6 (все — микроправки в уже тронутых файлах).**

---

## Источники
1. CVE-2026-30956 — client-controlled admin header (поиск Марины/Олега, Раунд 1)
2. OWASP Top 10 — A01:2021 Broken Access Control — https://owasp.org/Top10/A01_2021-Broken_Access_Control/
3. OWASP Top 10 — A09:2021 Security Logging and Monitoring Failures — https://owasp.org/Top10/A09_2021-Security_Logging_and_Monitoring_Failures/
4. CWE-290: Authentication Bypass by Spoofing — https://cwe.mitre.org/data/definitions/290.html
5. Spring Framework Reference: RequestContextHolder — https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/context/request/RequestContextHolder.html

---

*Протокол сгенерирован навыком «Экспертная панель»*
