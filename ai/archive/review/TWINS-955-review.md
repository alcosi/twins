# Протокол экспертной панели

**Дата:** 2026-11-27
**Задача:** Code review ветки TWINS-955 («add declarative permission checks for mapper modes», коммит cc4989afd) перед мержем в main
**Тип:** Код-ревью

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор
- **Марина «Скальпель»** — Критик / Devil's Advocate
- **Игорь «Телескоп»** — Системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot — *профильный стек изменения*
- **Олег «Замок»** — Security — *изменение границы авторизации*
- **Виктор «Секундомер»** — Performance — *enforce на горячем пути каждого запроса*

---

## Описание изменения

Перенос проверок прав на show-режимы мапперов из тел DTO-мапперов в декларативную модель:
- `@ProtectedBy` расширен на `ElementType.FIELD` (enum-константы)
- Защищённые константы: `LinkMode.MANAGED` (LINK_MANAGE), `TransitionMode.MANAGED` (TRANSITION_MANAGE), `TwinClassMode.MANAGED` (TWIN_CLASS_MANAGE), `TwinClassFieldMode.MANAGED` (TWIN_CLASS_MANAGE), `TwinClassFieldRuleMode.MANAGED` (TWIN_CLASS_FIELD_MANAGE), `FactoryUsagesMode.SHORT/DETAILED` (anyOf FACTORY_MANAGE/FACTORY_UPDATE)
- Enforce — единая точка `MapperContextHandlerMethodArgumentResolver.checkModePermissions` при парсинге запроса, ошибка SHOW_MODE_ACCESS_DENIED (11701/403)
- `MapperModesResolveService`: реестр защит (`MODE_PROTECTIONS`/`PROTECTIONS_REGISTERED`, ConcurrentHashMap), транзитивное наследование через `MapperModePointer.point()` и `MapperModeCollection`, fail-fast `IllegalStateException` при защищённой первой (default) константе, стартап-лог матрицы защиты
- Удалены 9 ручных проверок из 8 мапперов и хелпер `RestSimpleDTOMapper.showWithPermissionCheck`

Diff: 20 файлов, +142/-96 (`Temp/twins955_diff.txt`).

---

## Исследовательская база

### Ключевые источники
1. OWASP Authorization Cheat Sheet — https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html — *Олег* (deny by default, single enforcement point, логирование отказов, негативные тесты)
2. OWASP Top 10 A01 Broken Access Control — https://laprovittera.com/owasp-top-10-a01-2025-broken-access-control/ — *Олег*
3. Centralized vs Distributed Authorization — https://www.aserto.com/blog/centralized-vs-distributed-authorization — *Игорь*
4. Centralized authorization governance — https://www.cerbos.dev/blog/centralized-authorization-governance-reduces-incident-response-time — *Игорь* (hybrid: централизованное объявление + локальный enforcement)
5. Fail-open vs fail-closed — https://dev.to/khuepm/fail-open-vs-fail-closed-the-security-decision-you-make-without-realizing-it-15kl — *Игорь*
6. API versioning: authz changes as breaking change — https://api7.ai/learning-center/api-101/api-versioning-managing-changes-over-time — *Марина*
7. API change management for tighten-auth — https://api7.ai/learning-center/api-gateway-guide/api-gateway-change-management-rollback — *Марина* (consumer inventory, staged enforcement)
8. Spring UserCache (per-request authz без БД — индустриальный стандарт) — https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/core/userdetails/UserCache.html — *Виктор*
9. Exceptions from custom HandlerMethodArgumentResolver — https://stackoverflow.com/questions/34762991/how-to-handle-exceptions-thrown-from-customized-handlermethodargumentresolver — *Дмитрий*
10. Spring MVC Exception Handling — https://spring.io/blog/2013/11/01/exception-handling-in-spring-mvc/ — *Дмитрий*
11. Lombok copyableAnnotations + @Lazy — https://dev.to/composite/are-you-using-lombok-your-classes-don-t-need-constructor-with-annotation-5480 — *Дмитрий*

### Ключевые факты (верифицированы по коду)
- Цепочка deny-ответа: resolver → `ServiceException` → rethrow из DispatcherServlet → `UncaughtExceptionFilter` (`@Order(2)`, `ApplicationConfig.java:135-139`, `UncaughtExceptionFilter.java:28-45`) → `ApiController.createErrorRs(ServiceException)` (`ApiController.java:65-66`, статус из `ex.getHttpStatus()`) → **HTTP 403 + envelope {status: 11701}**. Контракт сохранён.
- Обходных путей нет: `new MapperContext(` вне resolver'а — только пустые контексты в базовых мапперах; программных `setMode/forkOnPoint` с MANAGED-константами в коде нет (grep по main — 0); gRPC-контроллеров нет, GraphQL MapperContext не использует; face-контроллеры идут через тот же `@MapperContextBinding`/resolver.
- Pointer-наследование работает: ~20 pointer-enum'ов (TwinClassMode, LinkMode, face WT001/002/004/005/006/007/011, TC001) получают защиту транзитивно через `collectProtections`.
- Permission-кэш: `currentUserHasPermission` warm-вызов ≈ 0.2–1 мкс (request-cache на UserEntity + Caffeine `userPermissionsCache` TTL 1m, `CacheConfig.java:72-79`) — SQL максимум 1 раз/мин на пользователя.
- Анонимный пользователь → deny (fail-closed, `PermissionService.java:558-560`).

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель»
**Позиция:** Мержить с правками. Механизм корректен, покрытие полное, но необъявленные изменения публичного контракта и нулевая доказательная база.
**Ключевое:** 3 MAJOR (degrade→403 на нагруженных эндпоинтах; ремап линков в обе стороны; ноль тестов), 4 pre-mortem сценария (массовые 403 у операторов; необъяснённая эскалация LINK_MANAGE; face-страницы падают целиком; новый MANAGED без аннотации — тихая дыра). Steel man: учебниковый пример гашения долга.
**Верифицированный вклад:** цепочка UncaughtExceptionFilter → 403/11701; `lombok.config:1` подтверждает корректность @Lazy; `block =` не используется нигде; ProjectionRestDTOMapper использует MANAGED как дефолт.

### Игорь «Телескоп»
**Позиция:** Мержить с правками. Hybrid-паттерн «централизованное объявление + локальный enforcement» по Cerbos/Aserto; гасит долг, создаёт минимальный новый.
**Ключевое:** карта зависимостей (регистрация гарантирована порядком вызовов в scanMapper — непросканированный класс в резолвере появиться не может); NFR-таблица (Maintainability ++, Security + с оговорками); 8 failure modes; tech-debt реестр.
**Верифицированный вклад:** полнота миграции (все 9 чеков); потокобезопасность новых структур; fail-fast гвард; pre-existing race MAPPER_MODES_CACHE.

### Дмитрий «Бин»
**Позиция (Раунд 1):** Не мержить — блокер: ServiceException не покрыт @ExceptionHandler → 500 вместо 403. **(Раунд 2: блокер снят верификацией фильтра → «мержить с правками»)**
**Ключевое:** трассировка HandlerExceptionResolver chain; DI-анализ (два инстанса resolver'а — @Component + new, бин мёртв); @Lazy корректен через lombok.config; HashMap race; дубликаты в collectProtections; Enum.valueOf → 500 вместо 400 (pre-existing).
**Верифицированный вклад:** поведенческая таблица до/после по каждому мапперу; ProtectedByAspect имеет тот же путь исключения (закрыт тем же фильтром).

### Олег «Замок»
**Позиция:** Мержить с правками. Блокеров по безопасности нет; путей обхода не найдено; закрыта реальная дыра.
**Ключевое:** модель угроз по каждому режиму (TransitionMode.MANAGED отдаёт permissionId — карта для эскалации; FieldRule/Field отдают featurer-конфиги — высокий impact); исчерпывающий анализ обхода (8 пунктов, обхода нет); fail-open «забытого @MapperModeBinding» опровергнут (недостижимость = fail-closed); multi-tenancy сохранён (ApiUser @RequestScope, аноним → deny).
**Верифицированный вклад:** DataListMode.MANAGED и ProjectionMode.MANAGED незащищены (pre-existing); deny-лог без userId; doc-gap class-level @ProtectedBy на enum.

### Виктор «Секундомер»
**Позиция:** Мержить. Perf-блокеров нет; изменение нейтрально-положительное.
**Ключевое:** O(размер страницы) permission-вызовов → O(1-2 на protected-параметр) на коллекциях; denied-запрос раньше выполнял весь сервисный путь + поисковый SQL, теперь 403 стоит ~10 мкс до БД (DoS-устойчивость); горячий путь без новых аллокаций (~2-8 мкс CHM-lookups на запрос); стартап +~5 мс; статика bounded (<10 КБ).
**Верифицированный вклад:** трассировка стоимости currentUserHasPermission (Caffeine TTL 1m); план baseline-замеров (стартап Δ, k6 3 сценария, pg_stat_statements на denied-запросах).

### Точки напряжения (выявлены Навигатором)
1. **HTTP-статус deny: 500 vs 403** — Дмитрий (500, нет @ExceptionHandler) против Марины (403 через UncaughtExceptionFilter)
2. **LinkMode.MANAGED: оставить LINK_MANAGE или вернуть оба пермишена** — все флагают MAJOR, решения разные
3. **TwinClassMode degrade→403: принять или смягчить** — все согласны, что правильно, но риск массовых 403 (Марина pre-mortem №1)
4. **Вердикт:** 4× «мержить с правками» против 1× «не мержить» (Дмитрий, из-за блокера)

---

## Раунд 2 — Столкновение

### ТН-1: HTTP-статус deny — разрешено верификацией
Навигатор трассировал цепочку по коду: `UncaughtExceptionFilter` (`OncePerRequestFilter`, `@Order(2)`, безпрофильный `@Bean`) ловит перевыброшенный из DispatcherServlet `ServiceException`, разворачивает обёртки (`resolveRootException`) и вызывает `ApiController.createErrorRs(ServiceException)` → `ex.getHttpStatus()` → 403 + envelope {status:11701}. **Марина права; Дмитрий снял блокер и изменил вердикт на «мержить с правками».** Следствие: контракт держится на фильтре без теста — веб-слайс тест на envelope становится обязательным.

### ТН-2: Ремап LinkMode.MANAGED → консенсус
- Марина: ремап работает в обе стороны (регрессия для TWIN_CLASS_MANAGE-only, тихая эскалация для LINK_MANAGE-only); старый разнобой — дрейф, но исправлять без инвентаризации грантов опасно.
- Олег: унификация на LINK_MANAGE доменно правильна (линки — отдельная сущность); привязка к TWIN_CLASS_MANAGE — артефакт копипасты. Требуется sign-off владельца ролевой модели + запись в release notes; проверить, выдаются ли гранты парой в продуктивных доменах.
- Игорь: против `@ProtectedBy({LINK_MANAGE, TWIN_CLASS_MANAGE})` — это консервация дрейфа как спецификации.
- **Консенсус: оставить LINK_MANAGE; must-fix — sign-off владельца ролевой модели + явная запись в PR/release notes о двустороннем эффекте.**

### ТН-3: TwinClassMode degrade→403 → консенсус
- Марина: риск массовых 403 (фронт шлёт MANAGED безусловно из общих хелперов; face-страница падает целиком от одного параметра).
- Олег: degrade — fail-open по данным, ужесточение правильное; но нужна инвентаризация клиентов до выкатки.
- Игорь/Дмитрий: комментарий «contract is unchanged» неверен — must-fix.
- Дмитрий: per-request over-enforcement (пустая коллекция → 403) семантически правилен, документировать.
- **Консенсус: ужесточение принимаем; must-fix — инвентаризация фронта/клиентов + release notes + исправление комментария в резолвере.**

### ТН-4: Deny-лог без userId → консенсус
- Олег: OWASP требует идентификации субъекта в access-control-failure логах; одна строка `apiUser.logShort()`.
- **Консенсус: must-fix — добавить userId/domainId в deny-лог.**

### ТН-5: Тесты → консенсус
- Игорь: deny-путь, pointer-наследование, ISE на protected default.
- Марина: + позитивные 200 с грантом на каждый защищённый режим.
- Дмитрий: + веб-слайс на envelope-контракт (страхует фильтр и resolver); MockMvc + мок PermissionService достаточно.
- **Консенсус: must-fix — 4 категории тестов.**

---

## Раунд 3 — Углубление (should-fix / follow-up)

- **Игорь:** переставить `visited.add(mode)` до добавления declared в `collectProtections` (устраняет дубликаты в ромбовидных графах, одна строка) — в эту ветку. Гейт «MANAGED без @ProtectedBy» — warn при старте (не ISE: DataList/Projection — возможно осознанные исключения).
- **Олег:** follow-up задача «разобраться с DataListMode.MANAGED / ProjectionMode.MANAGED / DataListSubsetMode.MANAGED» (аннотировать или явный allowlist); статический гейт/чеклист на запрет программных `setMode`/`forkOnPoint` с MANAGED вне resolver'а.
- **Марина:** задокументировать инвариант «MANAGED защищается только через @ProtectedBy на периметре; программная установка режимов обходит проверку» (docs/ или javadoc MapperMode).
- **Дмитрий:** снять `@Component` с resolver'а (бин мёртв); `MAPPER_MODES_CACHE` → ConcurrentHashMap.computeIfAbsent; невалидные enum-значения → 400 (pre-existing, follow-up, не расширять ветку).
- **Виктор:** Micrometer counter `twins.mapper.mode.access.denied{mode,param}` (follow-up); baseline-замеры перед stage (стартап Δ ≤ +10 мс, k6 3 сценария, pg_stat_statements на denied).
- **Игорь:** javadoc `@ProtectedBy` про семантику class-level на enum — одна строка, в эту ветку.

---

## Quality Gates ✓

- [x] Все эксперты высказались (5/5)
- [x] Марина нашла контраргументы: 3 MAJOR + 4 MINOR + 4 pre-mortem сценария
- [x] Антипаттерны проверены каждым экспертом (Олег — 2 MAJOR/3 MINOR, Дмитрий — 2 блокера→сняты/2 MAJOR/4 MINOR, Виктор — 4 MINOR)
- [x] Рекомендации конкретные (file:line, имена классов/паттернов/конфигураций)
- [x] Риски с mitigation strategies (таблица ниже)
- [x] Источники с URL: 11
- [x] Разногласия документированы и разрешены (ТН-1 — верификацией кода; ТН-2/3/4/5 — консенсусом)

---

## Синтез

### Ключевые выводы
1. **Архитектура правильная.** Single enforcement point на границе запроса, декларативные `@ProtectedBy` с транзитивным наследованием через point()-граф, fail-fast при мисконфигурации. Гасит реальный долг: размазанные проверки с разнобоем пермишенов, мёртвый чек в TransitionBaseV1, отсутствующий чек в TransitionBaseV2 (утечка permissionId/twinflowId).
2. **Обходных путей нет, deny-контракт сохранён** (403/11701 через UncaughtExceptionFilter — верифицировано). Аноним → deny; multi-tenancy сохранена.
3. **Три изменения клиентского контракта требуют явной фиксации:** degrade→403 для TwinClassMode.MANAGED; ремап TWIN_CLASS_MANAGE→LINK_MANAGE для backward/forward/V2 link-мапперов (двусторонний эффект); новое enforcement TRANSITION_MANAGE (security-fix).
4. **Нулевая доказательная база:** ни одного теста на новый enforcement — для изменения security-границы это must-fix.
5. **Performance — нейтрально-положительный эффект:** O(page size) → O(1-2) permission-вызовов на коллекциях; deny стал fail-fast до БД.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|-------------|-----------|-------------|------------------|
| 1 | Задокументировать в PR/release notes 3 контрактных изменения: (а) TwinClassMode.MANAGED degrade→403; (б) ремап TWIN_CLASS_MANAGE→LINK_MANAGE на link backward/forward/V2 (двусторонний эффект!); (в) закрытие дыры TransitionMode.MANAGED как security-fix | Критический | Необъявленное изменение матрицы доступа = инцидент на проде | Все 5 |
| 2 | Sign-off владельца ролевой модели: проверить, выдаётся ли LINK_MANAGE независимо от TWIN_CLASS_MANAGE в продуктивных доменах; оценить, какие роли теряют/получают доступ | Критический | Тихая эскалация + регрессия доступа одновременно | Марина, Олег, Игорь, Дмитрий |
| 3 | Инвентаризация клиентов/фронта: кто шлёт show*Mode=MANAGED безусловно (особенно showTwin2TwinClassMode, showTwinClassMode, face-параметры); при наличии — раздача пермишенов или фронт-фикс ДО выкатки | Критический | Pre-mortem №1 Марины: массовые 403 у операторов на главном поисковом эндпоинте; face-страницы падают целиком | Марина, Олег, Дмитрий |
| 4 | Тестовый контур: (а) deny 403/11701 + envelope для каждого защищённого режима (MockMvc + мок PermissionService); (б) позитивные 200 с грантом; (в) pointer-наследование (showLinkDst2TwinClassMode=MANAGED → TWIN_CLASS_MANAGE); (г) unit на registerModeProtections (ISE на protected default) | Критический | Регрессия будет молчаливым fail-open; OWASP: негативные authz-тесты — release blocker | Все 5 |
| 5 | Исправить комментарий в `MapperContextHandlerMethodArgumentResolver.java:88-92` («client-visible error contract is unchanged» неверен для TwinClassMode) | Высокий | Комментарий маскирует риск для будущего читателя | Игорь, Марина, Дмитрий |
| 6 | Добавить userId/domainId (`apiUser.logShort()`) в deny-лог (`MapperContextHandlerMethodArgumentResolver.java:97`) | Высокий | OWASP: access-control failures с идентификацией субъекта; иначе «кто пытался» не восстановить | Олег, Марина, Дмитрий |
| 7 | `collectProtections`: переставить `visited.add(mode)` до добавления declared (`MapperModesResolveService.java:151-155`) | Средний | Устраняет дубликаты в ромбовидных pointer-графах одной строкой | Игорь, Дмитрий |
| 8 | Снять `@Component` с `MapperContextHandlerMethodArgumentResolver` (бин мёртв, используется ручной инстанс из WebConfig) | Средний | Мина для будущего редактора: два инстанса с разными жизненными циклами | Дмитрий, Марина, Игорь |
| 9 | `MAPPER_MODES_CACHE` → ConcurrentHashMap + computeIfAbsent (`MapperModesResolveService.java:34,43-46`) | Средний | Pre-existing race при cache-miss из request threads; рядом уже CHM | Дмитрий, Игорь, Виктор |
| 10 | Javadoc `@ProtectedBy`: семантика class-level на enum (fallback в `findDeclaredProtection`) + инвариант «MANAGED защищается только на периметре; программный setMode обходит проверку» | Средний | Doc-gap: семантика неочевидна, инвариант держится на дисциплине | Олег, Игорь, Марина |

### Follow-up (не блокеры мержа)

| # | Задача | Владелец-инициатор |
|---|--------|-------------------|
| F1 | Разобраться с незащищёнными MANAGED: DataListMode, ProjectionMode (дефолт MANAGED в ProjectionRestDTOMapper!), DataListSubsetMode — аннотировать или явный allowlist + startup-warn «MANAGED без @ProtectedBy» | Олег, Марина, Игорь |
| F2 | Micrometer counter `twins.mapper.mode.access.denied{mode,param}` + алерт по rate | Виктор, Олег |
| F3 | Baseline-замеры до/после (стартап Δ, k6: search с MANAGED page=100, deny-латентность, pg_stat_statements на denied-запросах) — перед stage | Виктор |
| F4 | Невалидные enum-значения show-параметров → 400 вместо 500 (pre-existing) | Дмитрий |
| F5 | Статический гейт/review-чеклист: запрет программных setMode/forkOnPoint с MANAGED вне resolver'а | Олег, Марина |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|------|------------|---------|------------|----------|
| Массовые 403 у не-админов после выкатки (фронт шлёт MANAGED безусловно) | Средняя | Падение ключевых экранов (twin search, face-страницы) | Инвентаризация клиентов (Рек. 3), staged rollout, раздача пермишенов заранее | Владелец фронта + бэкенд |
| Тихая эскалация LINK_MANAGE-only ролей + регрессия TWIN_CLASS_MANAGE-only | Низкая–Средняя (зависит от грант-матрицы доменов) | Аудит безопасности фиксирует необъяснённое изменение доступа | Sign-off (Рек. 2), запись в release notes | Владелец ролевой модели |
| Будущий MANAGED-режим без аннотации — тихая дыра | Средняя (прецеденты есть: DataList, Projection) | Утечка служебных данных | F1 (warn при старте), F5 (чеклист), тесты (Рек. 4г) | Бэкенд-команда |
| Внутренний код (экспорт, scheduler, face-конфиг из БД) сделает setMode(MANAGED) — обход периметра | Низкая (сейчас 0 таких мест) | Обход авторизации | F5 + документированный инвариант (Рек. 10) | Бэкенд-команда |
| Потеря регистрации защит при рефакторинге scanMapper | Низкая | Молчаливый fail-open | Unit-тест на registerModeProtections (Рек. 4г) | Бэкенд-команда |

### Инсайты
1. **Изменение закрывает две реальные дыры, а не только рефакторит:** TransitionBaseV1 проверял чужой режим (`hasMode(LinkMode.MANAGED)` — мёртвый код на transition-эндпоинтах), TransitionBaseV2 не имел проверки вообще — `permissionId`/`twinflowId`/`createdByUserId` отдавались любому с showTransitionMode=MANAGED.
2. **Старый код был внутренне противоречив:** один и тот же request-параметр `showLinkMode=MANAGED` требовал LINK_MANAGE в одном маппере и TWIN_CLASS_MANAGE в трёх других — дрейф, который новая модель делает невозможным структурно.
3. **Deny-контракт держится на servlet-фильтре, а не на MVC-инфраструктуре** — блокер Дмитрия снят верификацией, но это подчёркивает: фильтр — критичная часть security-контракта и должен быть покрыт тестом.
4. **Fail-fast гвард на protected default** превращает класс мисконфигураций в падение старта — редкий пример, где одна проверка в @PostConstruct дешевле целого класса прод-инцидентов.
5. **Performance улучшается от централизации** (O(page) → O(1) вызовов + deny до БД) — редкий случай, когда security-изменение не стоит latency, а экономит её.

### Нерешённые разногласия
Нет. Единственное расколотое мнение (ТН-1) разрешено верификацией кода.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** Механизм корректен, покрытие полное — но контрактные изменения не объявлены, а доказательной базы ноль. Мержить после фиксации трёх контрактных изменений в PR, инвентаризации клиентов и появления негативных тестов. Комментарий «contract is unchanged» — поправить немедленно, он маскирует риск.
- **Игорь «Телескоп»:** Учебниковый пример гашения архитектурного долга: hybrid-паттерн централизованного объявления с локальным enforcement. Мержить с правками: семантика LinkMode, комментарий, тестовый контур. Should-fix — collectProtections, гейт-warn, техдолг мелочью.
- **Дмитрий «Бин»:** (после снятия блокера верификацией фильтра) Мержить с правками. Мой вывод про 500 был неверен — не учёл servlet-фильтр уровня; фиксирую: envelope-контракт держится на UncaughtExceptionFilter и требует веб-слайс теста. Обязательны: фиксация поведенческих изменений, тесты; рекомендованы: снять @Component, CHM-кэш, дедуп в collectProtections.
- **Олег «Замок»:** Мержить с правками. Путей обхода нет, одна старая дыра закрыта, fail-closed для анонимов, multi-tenancy сохранена. Must-fix: sign-off грант-матрицы, userId в deny-лог, javadoc; follow-up — DataList/Projection MANAGED и startup-валидация «MANAGED без защиты».
- **Виктор «Секундомер»:** Мержить. По числам — улучшение: permission-вызовы O(page)→O(1-2), deny до БД ~10 мкс вместо полного бизнес-вызова, стартап +~5 мс, статика bounded. Блокеров нет; рекомендую counter для deny-событий и baseline-замеры перед stage.

---

## Источники
1. https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html
2. https://laprovittera.com/owasp-top-10-a01-2025-broken-access-control/
3. https://www.aserto.com/blog/centralized-vs-distributed-authorization
4. https://www.cerbos.dev/blog/centralized-authorization-governance-reduces-incident-response-time
5. https://dev.to/khuepm/fail-open-vs-fail-closed-the-security-decision-you-make-without-realizing-it-15kl
6. https://api7.ai/learning-center/api-101/api-versioning-managing-changes-over-time
7. https://api7.ai/learning-center/api-gateway-guide/api-gateway-change-management-rollback
8. https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/core/userdetails/UserCache.html
9. https://stackoverflow.com/questions/34762991/how-to-handle-exceptions-thrown-from-customized-handlermethodargumentresolver
10. https://spring.io/blog/2013/11/01/exception-handling-in-spring-mvc/
11. https://dev.to/composite/are-you-using-lombok-your-classes-don-t-need-constructor-with-annotation-5480

---

*Протокол сгенерирован навыком «Экспертная панель»*
