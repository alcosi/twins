# Протокол экспертной панели — Code Review TWINS-961

**Дата:** 2026-12-08
**Задача:** Code review ветки TWINS-961 (refactor breadcrumbs into NB001 navbar config) перед мержем в main. 102 файла, +1701/−853, merge-base b2c2bf9ca87f6256f73c7bda1e9d45fe9c08d6b1.
**Тип:** Код-ревью

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор (работал в основном контексте, верифицировал claims по коду)
- **Марина «Скальпель»** — Критик / Devil's Advocate
- **Игорь «Телескоп»** — Системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot — *основной стек проекта*
- **Тимур «Индекс»** — Data/PostgreSQL — *две backlog-миграции, основная 671 строка*
- **Олег «Замок»** — Security — *новые priv-эндпоинты, доменная изоляция*
- **Виктор «Секундомер»** — Performance — *hot path резолва navbar на каждый запрос страницы*

---

## Исследовательская база

### Ключевые источники
1. Mintlify — API deprecation guide — https://www.mintlify.com/library/api-deprecation — *Игорь*
2. RapidAPI — REST API versioning best practices — https://rapidapi.com/guides/practices-versioning-rest-api — *Игорь*
3. OWASP API Security Top 10 2023, API1 BOLA — https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/ — *Олег*
4. Multi-tenant SaaS data isolation — https://safeguard.sh/resources/blog/multi-tenant-saas-data-isolation , https://redis.io/blog/data-isolation-multi-tenant-saas/ — *Олег*
5. N+1 in Spring Data JPA — https://leetjourney.com/blog/spring-data-jpa-n-plus-one , https://blogs.pavanrangani.com/spring-data-jpa-performance-tuning/ — *Дмитрий*
6. Zero-downtime migrations — https://encore.dev/articles/zero-downtime-migration , https://www.harness.io/blog/zero-downtime-database-migrations-safe-schema-changes — *Марина*
7. Redgate — Idempotent DDL / Rollbacks (fix-forward) — https://www.red-gate.com/hub/product-learning/flyway/creating-idempotent-ddl-scripts-for-database-migrations/ , https://www.red-gate.com/hub/product-learning/flyway/rollbacks-undos-and-undonts/ — *Тимур*
8. PostgreSQL FK indexes не создаются автоматически — https://dba.stackexchange.com/questions/75894 , https://dev.to/jbranchaud/beware-the-missing-foreign-key-index-a-postgres-performance-gotcha-3d5i — *Виктор*
9. Hibernate N+1 — https://www.baeldung.com/spring-hibernate-n1-problem — *Виктор*
10. Expand-contract migrations — https://datainter.co/blog/database-migrations-without-downtime/ — *Тимур*

### Эмпирические проверки (выполнены экспертами)
- **Тимур:** полный scratch-прогон на `twins_mig_check`: 541 миграция + обе backlog, single-transaction + ON_ERROR_STOP, повторный прогон (идемпотентность, exit 0), pg_catalog-верификация схемы, функциональный тест каскадного удаления варианта с RESTRICT-FK. Scratch-БД удалена после.
- **Дмитрий:** `compileJava` на JDK 21 — сборка зелёная.
- **Виктор:** EXPLAIN 4 горячих запросов на синтетической схеме (1000 variants / 20k menu items / 1000 breadcrumbs / 8k items) — все через новые FK-индексы, seq scan нет.
- **Навигатор:** верификация взаимных claims по коду (все ключевые — подтверждены, см. Раунд 2).

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель»
**Позиция:** НЕ мержить до исправления 🔴-1 (drop face_bc001* без guard на пустоту, rollback-плана нет) и 🔴-2 (breaking API без FE-handoff; search silent filter loss — FAIL_ON_UNKNOWN_PROPERTIES выключен, старый FE со старым полем получит молча неотфильтрованные результаты).
**Ключевые находки:** полнота вывода BC001 чистая; twin/twinclass-ренеймы — органическая часть TWINS-961 (не чужой код); миграция masterfully idempotent, но самое разрушительное место без guard — внутренняя несогласованность; plpgsql snapshot drift риск; 7 одинаковых коммитов; pre-mortem: потеря данных на stage + молчаливая деградация search + откат чужого wrapper'а.
**Вопрос:** подтверждение пустоты face_bc001* на stage/prod; FE handoff тикет?

### Игорь «Телескоп»
**Позиция:** Мержить при двух условиях: (а) подтверждённый синхронный FE-деплой; (б) scratch-прогон миграции + проверка пустоты face_bc001*.
**Ключевые находки:** dependency map чист (остаточных ссылок на BC001 нет); миграция выравнивает legacy-аномалию face_nb001 (PK face_id → стандартный variant-шаблон); симметрия menu/breadcrumbs, сортировка централизована в FaceMultiVariantsService; @RenderedConfig — RUNTIME-аннотация, нигде не читается рефлексией = контракт на бумаге; activeMenuItemId без маркера; javadoc findSingleVariantOrNull требует guard, маппер его не делает; устаревший комментарий FaceNB001Entity:101-106; мёртвый задел loadBreadcrumbs; docs-рассинхрон (2 строки); DB-integrity gap RESTRICT на active_menu_item.
**Техдолг:** нетто уменьшен (погашена аномалия nb001, дубли сортировки, smallint PG002).

### Дмитрий «Бин»
**Позиция:** Доработать перед мержем — 🔴 NPE: findSingleVariantOrNull без гарды twin-контекста (цепочка до Pointer.java:29 `srcTwinEntity.hasPointer` верифицирована), 500 на валидной комбинации API-параметров.
**Ключевые находки:** entities/репозитории/сервисы по конвенциям (SpecOnly, loadKit, validateEntity backfill); D+1 запросов дерева меню — допустимый batching; контроллер тонкий; 🟡 loadFaces стал строгим (findEntitiesSafe → 404 на dangling face id, регрессионный риск на legacy-данных); 🟡 menu items read-check всегда false; 🟡 латентный N+1 breadcrumbs в map(); тестов на новые сервисы НЕТ; ⚪ easyLog(Level.NORMAL) вместо logNormal() — массовая практика.

### Тимур «Индекс»
**Позиция:** МЕРЖИТЬ — блокеров нет (эмпирически проверено). Deploy-гейты: pre-deploy check пустоты face_bc001*/registry + backup face_bc001*, face_nb001_menu_item.
**Ключевые находки:** все DDL-конвенции соблюдены (inline FK, IF NOT EXISTS, индексы на каждом FK, без public., variant-layout); schema↔entity сведена по pg_catalog; тела 6 пересозданных функций построчно ≡ последним миграционным версиям; живые триггеры не ссылаются на дропаемые функции; i18n-UUID конвенция не задействована (вставок i18n нет); миграция атомарна (DDL транзакционен); 🟡 guarded registry cleanup маскирует дрейф; 🟡 RESTRICT UX; 🟡 нет составного индекса (parent, order); 🔴 не найдено.
**Инцидентная находка:** историческая V1.4.358.16 (TWINS-930) падает при чистом прогоне цепочки с нуля — fresh-clone deploy невоспроизводим. НЕ относится к TWINS-961.

### Олег «Замок»
**Позиция:** Мержить, блокеров нет. Attack surface СОКРАЩЕНА: удалённый BC001 имел isEntityReadDenied=false всегда; новые сервисы — лучший образец fail-closed цепочки в face-подсистеме.
**Ключевые находки:** twinId проходит полный read-check (findEntitySafe) — BOLA-вектор закрыт; двухступенчатая изоляция face/domain; DTO-раскрытие не выросло; логирование чистое; 🟡 унаследованный BOLA-долг menu items (false всегда); 🟡 twinId=null + rules → вероятный 500; 🟡 MANAGED без permission-gate; 🟡 резольвнутый twin без read-check; 🟡 temp face с domain_id=NULL в plpgsql. Стратегическая рекомендация: PostgreSQL RLS как DB-backstop для tenancy (roadmap).

### Виктор «Секундомер»
**Позиция:** МЕРЖИТЬ — блокеров по performance нет. Query-budget страницы не вырос (≈13-15 SQL), HTTP-вызовов −1.
**Ключевые находки:** query-count модель до/после; N+1 в новом коде отсутствует (bulk loadKit симметрично MenuItems); request-scope мемоизация validators/pointers/counters; индексы на всех FK верифицированы EXPLAIN; 🟡 латентный N+1 (loadBreadcrumbs(Collection) написан, но не вызывается — мёртвый код); 🟡 pre-existing рекурсивное дерево menu items (N_nonleaf запросов); 🟡 counters COUNT per searchId; 🟡 нет кэша face-конфигов; 🟡 нет performance validation/baseline.

### Точки напряжения (выявлены Навигатором)
1. **NPE/500 на null twinId** — все 5 нашли независимо, но severity разная: Дмитрий 🔴, остальные 🟡/⚠️; форма фикса спорна (маппер-гвард Дмитрия vs сервис-уровень).
2. **Drop без guard (Марина 🔴-1)** vs **deploy-gate, не блокер (Тимур)**.
3. **Breaking API** — Игорь 🔴-условие, Марина 🔴-блокер, Олег ⚠️ sign-off, Виктор условие своего вывода «−1 HTTP».
4. **loadFaces строгость/семантика** — Дмитрий 🟡 (404 dangling) + Марина (null→всегда navbar контракт-шифт).
5. **Мёртвый код loadBreadcrumbs** — wire (Виктор) vs delete (Марина склоняется) vs задел под search API (Игорь).

---

## Раунд 2 — Столкновение

### Верификация Навигатора (проведена до раунда, по памятке «consensus ≠ truth»)
Все ключевые claims подтверждены по коду:
- `FaceNB001RestDTOMapper.java:76` — вызов findSingleVariantOrNull без гарды ✅; javadoc `FaceVariantsService.java:53-54` требует guard ✅; `Pointer.point()` дереференсит srcTwinEntity сразу ✅.
- **УГЛУБЛЕНИЕ:** `FaceTwinPointerValidatorRuleService.isValid:28` передаёт `getCurrentTwin()` (nullable) в `TwinPointerValidatorRuleService.isValid(null,…)` → `getPointer(null,…)` → NPE. Дефект срабатывает НЕ только в breadcrumbs-маппере: основной путь контроллера `findSingleVariant(faceId, twinId=null)` резолвит navbar-вариант тем же filterVariants — любой rule-based вариант (navbar / menu item / breadcrumbs) без twinId → 500. Окно дефекта шире, чем «HIDE по умолчанию» Марины и «маппер-фикс» Дмитрия.
- `FaceNB001Controller.java:51` twinId required=false ✅; `FaceNB001MenuItemService.java:59` isEntityReadDenied=false ✅; `loadBreadcrumbs(Collection)` + `breadcrumbsVariants` мёртвы ✅; `SortDTOv1.java:14` — FAIL_ON_UNKNOWN_PROPERTIES не включён (silent filter loss Марины) ✅; миграция строки 23-24 drop без guard ✅; гвард-паттерн уже есть в `FaceNB001BreadcrumbsItemRestDTOMapper.java:38-40` ✅.

### Дискуссия

**Навигатор:** Раскладываю верификацию. Первый вопрос столкновения: Дмитрий ставит 🔴, все остальные 🟡. Дмитрий, окно защищаешь?

**Дмитрий:** Ставил 🔴 исходя из breadcrumbs-ветки. После верификации Навигатора усиливаю: дефект в основном пути контроллера — navbar-вариант с rule + twinId absent = 500 на дефолтном вызове. Это не edge-case, это основной путь для любого мульти-вариантного navbar. Мой маппер-фикс недостаточен: нужен null-safe на уровне filterVariants/isValid (нет twin → rule-варианты не подходят — это и есть задокументированное ожидание «null-rule variant expected»), плюс маппер-гвард breadcrumbs для контракта «breadcrumbs только когда twinId given».

**Марина:** Признаю: моя оценка «узкое окно» была ошибкой — я судила только по breadcrumbs-мапперу. Стальной аргумент против 🔴 мог быть «rule-вариантов сейчас не существует в конфигах», но мы не проверяли prod-конфиги, и миграция добавляет rule-колонку menu items — то есть сама ветка расширяет поверхность дефекта. Снимаю возражение: 🔴 консенсус.

**Олег:** С security-стороны это availability-гигиена, не disclosure. Поддерживаю null-safe в isValid — он же закрывает мой 🟡 про неконтролируемое исключение в featurer. Рекомендую формулировку: «no twin context → rule-based variants unsuitable» — fail-closed семантика, в духе Zero Trust.

**Виктор:** Подтверждаю покрытие моего ⚠️ тем же фиксом. Perf-сторона нейтральна: ветка null-twin раньше выходила из filterVariants быстрее, теперь просто корректно.

**Игорь:** Заметка по контракту: javadoc findSingleVariantOrNull после фикса надо переписать — «requires twin context, callers guard» превращается в «no twin → rule variants excluded». Это меняет полиморфный контракт ownerKey в более честный. Поддерживаю.

**Навигатор:** Консенсус по T1: 🔴 must-fix, форма = двухчастная (null-safe в isValid/filterVariants + маппер-гвард breadcrumbs). Фиксирую.

Вторая точка: Марина 🔴-1 (drop без guard) против Тимура (deploy-gate).

**Тимур:** Мой вердикт «не блокер» опирался на эмпирическую пустоту локальной БД и заявление автора. Но Марина права по форме: я рекомендую ручной pre-deploy check, а её guard делает миграцию самопроверяющейся — строго лучше моего ручного шага и дешёвый (10 строк). Снимаю возражение, поддерживаю guard. Мои backup-рекомендации остаются rollout-нотой.

**Марина:** Принимаю Тимуровы эмпирические доказательства идемпотентности — это снимает мою 🟡-4 частично (drift-риск остаётся дисциплиной переноса из backlog). Главное несогласие снято: guard в миграцию, и мой 🔴-1 закрыт.

**Навигатор:** Консенсус по T2: guard в миграцию (P1), backup в rollout-ноту.

Третья точка: breaking API. Марина 🔴-2, Игорь условие, Олег sign-off, Виктор условие своего вывода.

**Игорь:** По индустрийному консенсусу rename без alias = major-breaking. Но API внутренний, FE/BE одной командой — синхронный деплой приемлем, если подтверждён. Это не может разрешить панель — внешний факт. Выносим пользователю как условие мержа.

**Марина:** Добавляю зуб моему 🔴-2 (верифицирован Навигатором): silent filter loss в search. Если FE не перегенерирован — это не 404 (видимый отказ), а молчаливая бизнес-коррупция (менеджеры фильтруют классы и получают нефильтрованные данные). Худший сорт breaking change. Поэтому условие не формальное, а критическое. Плюс требую FE-handoff документ по образцу ai/handoff/TWINS-956-handoff.md со списком всех ренеймов и паттерном вызовов.

**Виктор:** Мой вывод «−1 HTTP при равном DB» верен только если FE дёргает nb001 один раз с twinId. Если FE вызовет nb001 дважды (с twinId и без) — DB-нагрузка +~40%. Паттерн вызовов должен быть в handoff.

**Олег:** Sign-off на удаление bc001 без депрекации — тот же внешний факт. Условие.

**Навигатор:** Консенсус по T3: не код-дефект, а merge-CONDITION: (1) подтверждённый FE sync deploy; (2) FE-handoff документ с ренеймами + паттерном вызовов (один nb001 с twinId). Выносится пользователю.

Четвёртая точка: loadFaces — строгость (Дмитрий) и семантика (Марина).

**Дмитрий:** findEntitiesSafe(ifMissedThrows+ifDeniedThrows) в loadFaces — twin с битым navbar_face_id/page_face_id роняет весь list/search endpoint. Вопрос к Тимуру был: есть ли dangling rows на prod?

**Тимур:** Локально не проверить — prod-данные недоступны. Дам запрос для deploy-checklist: count twin/twin_class с dangling face id. Если 0 — мерж чист; если >0 — либо data fix, либо tolerant load mode.

**Марина:** Семантический сдвиг: FE раньше видел null breadcrumbs face, теперь всегда navbar (domain fallback). Контракт-шифт помимо ренейма поля — должен быть в FE-handoff.

**Игорь:** Комментарий в коде (FaceService.java:139-152, hoisting domainNavbarFaceId) хороший, но поведенческое изменение не зафиксировано в docs как контракт-шифт. Добавить в handoff.

**Навигатор:** Консенсус по T4: deploy-gate (prod data check) + документирование в handoff. Не код-блокер.

Остальные точки — быстрые консенсусы:
- **T5 menu items read-check=false:** Олег/Дмитрий/Марина → P3 follow-up тикет (прямого API нет, окно закрыто UUID); зафиксировать accepted risk. Марина: «задокументированный accepted risk лучше, чем тихая дыра».
- **T6 мёртвый код loadBreadcrumbs + stale javadoc:** Виктор предложил wire в beforeCollectionConversion по его рецепту (оживляет код + закрывает латентный N+1 под будущий search API); Марина: «код без потребителя — обязательство, которое легко потерять», склоняется к delete. Игорь/Дмитрий: wire, т.к. search API заявлен в docs и комментарии маппера. Консенсус (4:1): wire + починить javadoc FaceNB001Entity:101-106. P2. Марина фиксирует minority position: если search API не запланирован в ближайший релиз — delete, не задел.
- **T7 тесты:** Дмитрий/Марина настаивают. Консенсус: P2 — smoke на variant resolution (rule-less / rule-based / no-twin) + read-denial chain. Марина minority: интеграционный тест на триггер recalculate_inherited_faces_for_subtree до мержа (самая сложная новая логика ветки); большинство (Тимур: функции построчно ≡ старым; Виктор: триггер — pre-existing механика) — follow-up. Фиксируем раскол.
- **T8 RESTRICT UX:** Тимур/Игорь → P3 (service-level валидация или on delete set null решение).
- **T9 drift plpgsql snapshot:** rollout-нота: при переносе из backlog сверить тела функций с latest main. P3.
- **T10 7 одинаковых коммитов:** squash-merge. Консенсус.
- **T11 activeMenuItemId без @RenderedConfig:** P3 косметика.
- **T12 unique(breadcrumbs_id, order):** Тимур vs Марина → не добавлять сейчас (консистентно с остальными face-таблицами); optional follow-up. Марина уступает: «мелочь, но порядок — единственное, что имеет значение для breadcrumbs trail».
- **T13 составной индекс (parent, order):** не нужен при текущей кардинальности (Виктор EXPLAIN), optional follow-up.
- **T14 историческая V1.4.358.16 ломает fresh deploy:** вне скоупа ветки → доклад пользователю, отдельный тикет.
- **T15 MANAGED без gate / T16 резольвнутый twin без read-check:** архитектурные accepted risk → задокументировать (Олег).
- **T17 setCurrentTwinId не идемпотентен:** известный контракт проекта, без изменений (Дмитрий согласился).

---

## Раунд 3 — Углубление

### Фокус: финальная форма фикса T1 и merge-gate

**Навигатор:** Осталось два нерешённых: точная форма null-safe фикса и финальный список гейтов.

**Дмитрий (предлагает форму):**
1. `FaceTwinPointerValidatorRuleService.isValid` (или `FaceVariantsService.filterVariants`): early-exit `getCurrentTwin() == null` → rule-вариант не подходит. Один центральный фикс покрывает navbar-резолв, menu items, breadcrumbs.
2. Маппер-гвард в FaceNB001RestDTOMapper.map: блок breadcrumbs целиком под `getCurrentTwin() != null` (клон паттерна из FaceNB001BreadcrumbsItemRestDTOMapper:38-40) — реализует контракт «breadcrumbs mapped when twinId given» из FaceNB001DTOv1:36-37.
3. Javadoc findSingleVariantOrNull переписать под новую семантику.

**Игорь:** Проверяю на системную совместимость: filterVariants используется всеми face-типами (WT001/WT011/PG002…), их flow всегда в twin-контексте — null-safe изменение для них no-op. Совместимо.

**Олег:** Проверяю на fail-closed: «no twin → unsuitable» = отказоустойчивое умолчание, лучше чем 500. Поддерживаю. Прошу тест: GET nb001 без twinId на navbar с rule != null → ожидаем 200 с rule-less вариантом (или FACE_NO_CONFIG_IS_SUITABLE), не 500.

**Марина (финальный devil's advocate):** Steel man против мержа: «два самых дешёвых гейта (FE-confirm + prod data check) пропускаются, потому что кажутся формальностью». Если их не выполнить, P1-фиксы кода не спасут от инцидента: silent filter loss (коррупция решений менеджеров) + потенциальный endpoint-wide 404 на dangling face ids. Моя цена мержа: гейты ВЫПОЛНЕНЫ, не «проставлены в чеклисте».

**Навигатор:** Принимаю формулировку Марины: условия мержа — это выполняемые гейты, а не рекомендации. Merge-gate финальный:
- **P1 код (до мержа):** (1) null-safe twin-context фикс + маппер-гвард + javadoc; (2) emptiness guard в миграцию.
- **Условия (до мержа):** (3) подтверждённый FE sync deploy; (4) prod data check: face_bc001*/registry пусты + dangling face ids = 0.
- **P2 (с мержем или сразу после):** wire/delete loadBreadcrumbs + javadoc FaceNB001Entity; smoke-тесты variant resolution + read-denial chain; FE-handoff документ (ренеймы, контракт-шифт navbarFaceId non-null, паттерн одного вызова nb001 с twinId).
- **P3 (follow-up тикеты):** menu items read-check; RESTRICT UX; @RenderedConfig на activeMenuItemId; составной индекс / unique order (optional); drift rollout-нота; MANAGED gate + pointer read-check (accepted risk документирование); BFS дерево; query-count тест; face-config cache; триггер-тест (по Марине — до мержа, minority); squash-merge; тикет на историческую V1.4.358.16.

### Статус
- Консенсус: merge-gate принят единогласно (Марина с оговоркой по триггер-тесту и minority по delete-варианту задела).
- Раскол задокументирован: (а) триггер-тест до/после мержа; (б) wire vs delete loadBreadcrumbs.

---

## Quality Gates ✓

- [x] Все 6 экспертов высказались (ни один не «пропал»)
- [x] Марина нашла контраргументы: 🔴-1 (drop без guard) и 🔴-2 (silent filter loss) против общего «мержить»; стальной аргумент и pre-mortem; в Раунде 2 честно сняла ошибочную оценку «узкое окно»
- [x] Антипаттерны проверены всеми (Дмитрий — N+1/JPA; Тимур — rollback/индексы; Олег — BOLA/Zero Trust; Виктор — N+1/индексы/кэш)
- [x] Рекомендации конкретные: file:line, имена классов/методов, SQL-сниппеты
- [x] Риски с mitigation strategies (таблица ниже)
- [x] Источники с URL: 10+ (см. Исследовательская база)
- [x] Разногласия документированы: 2 нерешённых (триггер-тест тайминг; wire vs delete задел)
- [x] Взаимные claims верифицированы Навигатором по коду (7 проверок, все подтверждены; одно углубление — расширение окна дефекта T1)

---

## Синтез

### Ключевые выводы
1. **Ветка архитектурно качественная:** полнота вывода BC001 чистая (grep verified), миграция эталонно идемпотентна и эмпирически применима, новая variant-архитектура выравнивает legacy-аномалию face_nb001, security улучшена (удалён полностью открытый BC001-сервис, новые fail-closed цепочки — образцовые), perf-нейтральна (−1 HTTP при равном query budget). Техдолг нетто уменьшен.
2. **Два P1 код-дефекта до мержа:** (а) NPE/500 на null twinId для любого rule-based варианта — окно шире breadcrumbs-маппера, охватывает основной путь контроллера (найдено 5 экспертами независимо, верифицировано и углублено Навигатором); (б) drop face_bc001* без самопроверяющегося guard на пустоту.
3. **Два внешних условия мержа (не код):** подтверждённый FE sync deploy (breaking renames + удалённый bc001 endpoint + контракт-шифт navbarFaceId non-null; особенно критичен silent filter loss search из-за выключенного FAIL_ON_UNKNOWN_PROPERTIES) и prod data check (пустота face_bc001*/registry + dangling face ids).

### Найденные проблемы в коде (сводная таблица)

| # | Проблема | Файл:строка | Severity | Статус |
|---|----------|-------------|----------|--------|
| 1 | NPE/500: null twinId + rule-based variant → Pointer.point(null) дереференсит; основной путь контроллера тоже затронут | FaceNB001RestDTOMapper.java:76; FaceVariantsService.java:56-62; FaceTwinPointerValidatorRuleService.java:28; Pointer.java:29 | 🔴 P1 | Fix: null-safe в isValid/filterVariants + маппер-гвард + javadoc |
| 2 | DROP face_bc001* без guard на пустоту; rollback только restore | V1.4.xxx.961.01:23-24 | 🔴 P1 | Fix: DO $$ guard raise exception |
| 3 | Breaking API без deprecation: удалён /private/face/bc001/v1; ренеймы полей DTO/enum; silent filter loss search (FAIL_ON_UNKNOWN_PROPERTIES off) | TwinBaseDTOv1:76, TwinClassDTOv1:124-134, TwinClassSearchDTOv1:137-141, SortDTOv1:14, enums | 🔴 условие | FE sync deploy + handoff док |
| 4 | loadFaces строгий: dangling face id → 404 всего list/search endpoint; семантика null→всегда navbar | FaceService.java:139-153 | 🟡 условие | prod data check + handoff |
| 5 | Мёртвый код loadBreadcrumbs(Collection) + breadcrumbsVariants + stale javadoc; латентный N+1 при collection API | FaceNB001Service.java:96-109; FaceNB001Entity.java:101-110; FaceNB001RestDTOMapper.java:75-84 | 🟡 P2 | wire в beforeCollectionConversion + javadoc |
| 6 | Menu items isEntityReadDenied=false (асимметрия с breadcrumbs fail-closed) | FaceNB001MenuItemService.java:58-61 | 🟡 P3 | follow-up тикет / accepted risk |
| 7 | Нет тестов на новые сервисы/мапперы/триггер | core/src/test (только rename в TwinClassServiceDuplicateTest) | 🟡 P2 | smoke-тесты variant resolution + read-denial chain |
| 8 | RESTRICT на active_face_nb001_menu_item_id: удаление ссылаемого menu item → FK-ошибка без graceful UX | V1.4.xxx.961.01:72; FaceNB001BreadcrumbsService.java:71-76 | 🔵 P3 | follow-up решение |
| 9 | activeMenuItemId без маркера @RenderedConfig | FaceNB001DTOv1.java:42-43 | 🔵 P3 | косметика |
| 10 | Docs-рассинхрон: пример loadIconResources указывает неверный сервис; «breadcrumbs faces» устарело | docs/conventions/mapper_code_convention.md:81; docs/architecture/twinfaces_core_architecture.md:88 | 🔵 P2 | с P2-фиксами |
| 11 | Нет составного индекса (parent, order); нет unique (breadcrumbs_id, order) | V1.4.xxx.961.01:85-131 | 🔵 P3 optional | при росте кардинальности |
| 12 | 7 коммитов с одинаковым сообщением | git log main..TWINS-961 | 🔵 | squash-merge |
| 13 | Историческая V1.4.358.16 (TWINS-930) ломает fresh-clone deploy | db/migration/V1.4.358.16 | 🟡 вне скоупа | отдельный тикет |
| 14 | MANAGED mode без permission-gate; резольвнутый twin без read-check (унаследовано) | FaceNB001BreadcrumbsRestDTOMapper.java:31-37; FaceTwinPointerService.java:24-30 | 🟡 accepted risk | задокументировать |

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|-------------|-----------|-------------|------------------|
| 1 | Null-safe twin-context: early-exit в isValid/filterVariants (no twin → rule-варианты unsuitable) + маппер-гвард breadcrumbs + javadoc | Критический (P1) | 500 на дефолтном API-пути для rule-based navbar; 5 независимых находок, верифицировано | Все (консенсус) |
| 2 | Emptiness guard в миграцию перед drop (DO $$ … raise exception) + backup rollout-нота | Критический (P1) | Необратимая потеря данных; самопроверяемость лучше ручного check | Марина, Тимур, Игорь |
| 3 | Подтвердить FE sync deploy; создать FE-handoff док (ренеймы, контракт-шифт, паттерн одного вызова nb001?twinId) | Критический (условие) | Silent filter loss = бизнес-коррупция; худший сорт breaking change | Все |
| 4 | Prod data check: count face_bc001*/registry + dangling face ids в twin/twin_class | Критический (условие) | Endpoint-wide 404 регрессия; drop необратим | Тимур, Марина, Дмитрий |
| 5 | Wire loadBreadcrumbs в beforeCollectionConversion + починить javadoc | Высокий (P2) | Мёртвый код + латентный N+1; search API заявлен в docs | Виктор, Игорь, Дмитрий (Марина — minority delete) |
| 6 | Smoke-тесты: variant resolution (rule-less/rule-based/no-twin) + read-denial chain; GET nb001 без twinId | Высокий (P2) | Новая бизнес-логика без покрытия | Дмитрий, Марина, Олег |
| 7 | Squash-merge в main | Средний | 7 одинаковых коммитов = нулевая traceability | Марина, Игорь |
| 8 | Follow-up пакет (P3): menu items read-check, RESTRICT UX, маркеры, docs-рассинхрон, индексы optional, accepted-risk документирование MANAGED/pointer, BFS дерево, query-count тест, face-config cache, drift rollout-нота | Средний | Техдолг-менеджмент | Консенсус |
| 9 | Отдельный тикет: историческая V1.4.358.16 ломает fresh deploy | Средний | Воспроизводимость деплоя | Тимур |
| 10 | Roadmap: PostgreSQL RLS как DB-backstop tenancy; триггер-тест recalculate_inherited_faces_for_subtree | Низкий | Стратегические (Марина minority: триггер-тест до мержа) | Олег, Марина |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|------|------------|---------|------------|----------|
| FE не перегенерирован → silent filter loss + 404 на bc001 | Средняя | Высокое (бизнес-коррупция молча) | Условие мержа №3: подтверждённый sync deploy + handoff | FE-lead + автор ветки |
| Prod/stage face_bc001 непусты → молчаливая потеря конфига | Низкая | Высокое (необратимо без backup) | P1 guard + backup + pre-deploy count check | DBA/автор |
| Dangling face ids на prod → endpoint-wide 404 после loadFaces | Неизвестна | Высокое | Prod data check до деплоя; tolerant mode если >0 | Автор/DBA |
| Drift plpgsql snapshot при переносе backlog | Низкая | Среднее (откат чужих функций) | Rollout-нота: сверка тел с latest main при переносе | Релиз-менеджер |
| Мёртвый задел loadBreadcrumbs забыт | Средняя | Низкое | P2 wire/delete | Автор |

### Инсайты
1. **Пять экспертов независимо нашли один и тот же дефект (null twinId)**, но все пятеро недооценили его окно: верификация показала, что дефект в основном пути контроллера, а не только в breadcrumbs-маппере. Урок: severity-споры («🔴 vs 🟡») иногда маскируют неполное понимание scope дефекта.
2. **Миграция эталонная там, где деструктивности нет, и незащищённая именно там, где она максимальна** (Марина: «внутренняя несогласованность собственной миграции»). Guard-единообразие — критерий качества миграций.
3. **FAIL_ON_UNKNOWN_PROPERTIES=off превращает breaking change из видимого отказа в молчаливую коррупцию** — худший сорт несовместимости; кандидат на архитектурное обсуждение (включить fail для search DTO?).
4. **Удалённый BC001 был security-дырой (read-check=false всегда)** — рефакторинг, мотивированный архитектурой, заодно закрыл уязвимость. Рефакторинги стоит оценивать и по security-дельте.
5. **Техдолг нетто уменьшен** — редкий случай, когда рефакторинг реально погашает долг (аномалия nb001 PK, дубли сортировки, отдельный face-тип ради одного кейса), а не перемещает его.

### Нерешённые разногласия
1. **Триггер-тест recalculate_inherited_faces_for_subtree:** Марина — до мержа («самая сложная новая логика ветки без единого теста»); большинство (Тимур: тела построчно ≡ старым, эмпирически проверено; Виктор: pre-existing механика) — follow-up. Решение пользователя.
2. **loadBreadcrumbs(Collection):** wire (Виктор, Игорь, Дмитрий — под заявленный search API) vs delete (Марина minority — «код без потребителя»). Консенсус 4:1 за wire; если search API не в ближайшем релизе — пересмотреть.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** «Хорошая работа с двумя незакрытыми дырами в самых дорогих местах — необратимость данных и молчаливая несовместимость API. После P1-фиксов и выполненных гейтов — мержить; гейты должны быть ВЫПОЛНЕНЫ, а не проставлены в чеклисте. Мой pre-mortem остаётся предупреждением: самые дешёвые проверки становятся самыми дорогими инцидентами, когда их пропускают как формальность.»
- **Игорь «Телескоп»:** «Архитектурно ветка выравнивает систему: единый variant-шаблон, централизованная сортировка, чистый dependency map, техдолг нетто уменьшен. Мержить при выполненном merge-gate; контрактные сдвиги (non-null navbarFaceId, @RenderedConfig-дисциплина) зафиксировать в handoff и javadoc.»
- **Дмитрий «Бин»:** «Один реальный блокер — NPE на null twinId, и после углубления он шире моего первоначального фикса: null-safe должен жить на сервис-уровне. После фикса и smoke-теста — мержить. Код по конвенциям, сборка зелёная, N+1 в новом коде нет.»
- **Тимур «Индекс»:** «Обе миграции эмпирически применимы, идемпотентны и соответствуют всем DDL-конвенциям; schema↔entity сведено по pg_catalog, каскады проверены тестом. Мержить; deploy-гейты (count-check, backup) — в rollout. Пустота face_bc001 на prod — единственное, что я не могу подтвердить, значит это гейт, а не предположение.»
- **Олег «Замок»:** «Security-дельта положительная: удалён полностью открытый сервис, новые fail-closed цепочки — образец для face-подсистемы. Мержить после P1. Унаследованный BOLA-долг menu items и MANAGED-gate — задокументировать как accepted risk и закрыть отдельными тикетами.»
- **Виктор «Секундомер»:** «Query budget страницы не вырос, HTTP-вызовов на один меньше, индексы верифицированы EXPLAIN. Мержить. Без baseline/query-count теста следующий же рефакторинг hot path будет вслепую — завести бюджет запросов сразу после мержа.»

---

## Источники
1. https://www.mintlify.com/library/api-deprecation
2. https://rapidapi.com/guides/practices-versioning-rest-api
3. https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/
4. https://safeguard.sh/resources/blog/multi-tenant-saas-data-isolation
5. https://redis.io/blog/data-isolation-multi-tenant-saas/
6. https://leetjourney.com/blog/spring-data-jpa-n-plus-one
7. https://blogs.pavanrangani.com/spring-data-jpa-performance-tuning/
8. https://encore.dev/articles/zero-downtime-migration
9. https://www.harness.io/blog/zero-downtime-database-migrations-safe-schema-changes
10. https://www.red-gate.com/hub/product-learning/flyway/creating-idempotent-ddl-scripts-for-database-migrations/
11. https://www.red-gate.com/hub/product-learning/flyway/rollbacks-undos-and-undonts/
12. https://datainter.co/blog/database-migrations-without-downtime/
13. https://www.baeldung.com/spring-hibernate-n1-problem
14. https://dba.stackexchange.com/questions/75894/postgresql-do-foreign-key-constraints-automatically-create-indexes
15. https://dev.to/jbranchaud/beware-the-missing-foreign-key-index-a-postgres-performance-gotcha-3d5i
16. https://katyella.com/blog/spring-data-jpa-best-practices/

---

## Post-review: применённые фиксы (2026-12-08, по решению пользователя «P1 + P2»)

Решения пользователя: FE sync deploy **подтверждён** (условие №3 выполнено). Фиксы применены в ветке TWINS-961, `compileJava` зелёный.

**P1-1 — null-safe twin-context (дефект T1):**
- `FaceTwinPointerValidatorRuleService.isValid` — early-exit `false` при отсутствующем twin-контексте (fail-closed «no twin → rule-варианты unsuitable»), закрывает NPE на ВСЕХ путях (navbar-резолв контроллера, menu items, breadcrumbs). Комментарий задокументирован.
- `FaceNB001RestDTOMapper.map` — breadcrumbs-блок целиком под гардой `getCurrentTwin() != null` (контракт «breadcrumbs mapped when twinId given» из FaceNB001DTOv1).
- `FaceVariantsService.findSingleVariantOrNull` — javadoc переписан под новую семантику; добавлен overload `findSingleVariantOrNull(Collection<T>)` для резолва поверх pre-loaded набора.

**P1-2 — migration emptiness guard (дефект T2):** `V1.4.xxx.961.01`, секция 1 — `DO $$` guard с `to_regclass`-проверками перед `drop table face_bc001*`: миграция падает с осмысленной ошибкой, если таблицы непусты. Идемпотентность сохранена.

**P2 (по выбранному скоупу):**
- Wire мёртвого кода: `FaceNB001RestDTOMapper.beforeCollectionConversion` — bulk `loadBreadcrumbs(srcCollection)` + bulk `loadBreadcrumbsItems` по всем вариантам (латентный N+1 закрыт); `map()` использует pre-loaded `breadcrumbsVariants` через новый overload (singleton `loadBreadcrumbs(src)` — no-op после bulk).
- Javadoc `FaceNB001Entity.breadcrumbsVariants` — убрана ссылка на несуществующий `getBreadcrumbs`/EntityRequestCacheHolder, описан реальный поток.
- Docs-рассинхрон: `docs/conventions/mapper_code_convention.md` — пример loadIconResources указывает на верный `FaceNB001BreadcrumbsItemService`; `docs/architecture/twinfaces_core_architecture.md` — «page/navbar faces» вместо устаревшего «page/breadcrumbs faces».

**Условие №4 (prod data check) — частично выполнено:** локальная БД twins — `face_bc001`=0, `face_bc001_item`=0, `face` с BC001=0, dangling `page_face_id`/`bread_crumbs_face_id` в twin и twin_class = 0. **На prod/stage запросы те же — остаются deploy-гейтом** (см. таблицу рисков).

**Осталось follow-up тикетами (P2 тесты + P3 пакет):** smoke-тесты variant resolution + read-denial chain; триггер-тест recalculate (по Марине — спорный тайминг); menu items read-check; RESTRICT UX; @RenderedConfig на activeMenuItemId; accepted-risk документирование MANAGED/pointer; BFS дерево; query-count бюджет; face-config cache; drift rollout-нота; тикет на историческую V1.4.358.16; squash-merge при мерже.

**Итоговый статус ветки:** P1 закрыты кодом, условие №3 подтверждено, условие №4 — deploy-гейт для prod. Рекомендация панели: мержить (squash) после выполнения prod data check и backup `face_bc001*`, `face_nb001_menu_item`.

---

*Протокол сгенерирован навыком «Экспертная панель»*
