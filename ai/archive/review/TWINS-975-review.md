# Протокол экспертной панели — код-ревью TWINS-975

**Дата:** 2026-12-18
**Задача:** Код-ревью ветки TWINS-975 (WT001 create forms — настраиваемые формы создания твина в таблицном виджете) перед мержем в main
**Тип:** Код-ревью (merge-review)
**Диф:** 4 коммита (fef72b0dc, 1c702b219, 52e43b82d, 26c7c5cd5) поверх merge-base 513d21699 (origin/main): 18 файлов, +1206/−24; план `ai/archive/plans/TWINS-975-plan.md` — staged, не закоммичен

---

## Вердикт

**НЕ МЕРДЖИТЬ В ТЕКУЩЕМ ВИДЕ — МЕРДЖИТЬ ПОСЛЕ ОБЯЗАТЕЛЬНЫХ ПРАВОК.** (Марина и Дмитрий — «не мержить сейчас»; Виктор, Тимур, Олег — «мержить после исправлений»; Игорь — «мержить после X». После верификации стартового цикла блокировку до фикса поддерживают все.)

- **До мержа в main:** 4 пункта (раздел «Merge-гейт»), ~1–2 часа: разорвать конструкторный цикл и стартовать приложение; явно решить D9; переименовать миграцию в backlog; решение по `showCreateButton`.
- **До релиза (не до мержа):** перенос миграции с реальным номером синхронно со сборкой версии, FE-handoff, smoke-прогон по §9 плана, порядок деплоя.
- **Тикетами:** 10 follow-up.

### Что в ветке НЕ работает (проверено по коду)

**1. Приложение не стартует: конструкторный цикл двух новых сервисов.** `FaceWT001CreateFormService:46` инжектит `FaceWT001CreateFormFieldService` (поле в классе не используется), а `FaceWT001CreateFormFieldService:42` (с `52e43b82d`) инжектит `FaceWT001CreateFormService`; оба — `@RequiredArgsConstructor`. `@Lazy` стоит только на классах (`:36`, `:37`): в Spring 7.0.10 lazy-прокси создаёт `@Lazy` на точке инъекции (поле / параметр конструктора), а не на классе; в байткоде параметров конструкторов аннотаций нет; единственный `lombok.config` с `copyableAnnotations += Lazy` — `core/src/main/java/org/twins/core/lombok.config`, на `org/twins/face/**` не действует. `spring.main.allow-circular-references=true` (application.properties:15) не разрешает конструкторные циклы, `lazy-initialization=true` (:16) не спасает: при старте `WebConfig` → `MapperModesResolveService` (`@PostConstruct`, `getBeansWithAnnotation(RestController.class)`, :190–193) → `FaceWT001Controller:36` → WT001-мапперы → оба сервиса. Дмитрий воспроизвёл `BeanCurrentlyInCreationException` на минимальном контексте с теми же jar Spring 7.0.10. Само приложение в этой среде не запускалось — ветка ни разу не поднималась.

**2. D9 («поля, недоступные пользователю по правам, не попадают в `fields`») не реализован ни в одном слое.** В `fef72b0dc`/`1c702b219` фильтр был в сервисе формы (:211–225), в `52e43b82d` — в сервисе поля, в `26c7c5cd5` удалён («это в маппере решается») — но маппер решения не принимает: `FaceWT001CreateFormFieldRestDTOMapper:51` ставит `editable` только по конфиг-флагу (`visible && !FALSE.equals(src.getEditable())`); `twinService.loadFieldEditability(...)` (`FaceWT001CreateFormFieldService:125`) выполняется на каждый запрос и никем не читается; `isEditable` (:163–169) не имеет вызовов в репозитории; override `convertCollection` у поле-маппера нет. `@Schema` `FaceWT001CreateFormDTOv1.fields` (:39–40), план D9/§9 и docs обещают фильтрацию. Следствие: недоступное поле приходит как `editable=true` с пресетом, а create отклоняет присланное значение (`FieldTyper.updateRestricted` :243–260 → `TWIN_FIELD_IMMUTABLE`) — форма с таким полем для этого пользователя неотправляема.

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор (основной контекст, верификация спорных фактов по исходникам)
- **Марина «Скальпель»** — критик / Devil's Advocate
- **Игорь «Телескоп»** — системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring — *подключён: конструкторские циклы, `@Lazy`, Lombok, тесты*
- **Олег «Замок»** — безопасность — *подключён: BOPLA / mass assignment, fail-open vs fail-closed*
- **Виктор «Секундомер»** — performance — *подключён: число SQL на виджет, повторные вычисления пресетов*
- **Тимур «Индекс»** — DBA / PostgreSQL — *подключён: миграция 118 строк, Flyway, ограничения*

Верификация среды: `git diff 513d21699 HEAD` — 18 файлов; `:twins-core:compileJava` — SUCCESS (JDK 21); тестов на фичу нет; приложение не стартовало; миграция не применялась ни в одной БД. Shared dev DB (read-only): `face_wt001` — 54 строки, `show_create_button = true` у 10, `modal_face_id` задан у 1, под UPDATE миграции попадает 0 строк; таблиц `face_wt001_create_form*` нет; применено до `V1.4.409.03`.

---

## Исследовательская база

### Ключевые источники
1. Spring Framework Reference «Circular dependencies» (docs.spring.io, factory-collaborators) + Javadoc `@Lazy` — *Дмитрий* («predominantly constructor injection → unresolvable circular dependency → `BeanCurrentlyInCreationException`»; прокси — только `@Lazy` на точке инъекции)
2. Spring Boot #27652 «Prohibit circular references by default» — github.com/spring-projects/spring-boot/issues/27652 — *Дмитрий* (`allow-circular-references` возвращает ранние ссылки лишь для setter/field-инъекции)
3. Baeldung / HowToDoInJava / GeeksforGeeks — circular dependencies, `@Lazy` на параметре конструктора — *Дмитрий, Игорь*
4. Expand/contract: Fowler ParallelChange + Evolutionary DB Design, ByteByteGo, backendroadmap, techprep — *Марина, Игорь* (удаление поля ответа — breaking change; drop — отдельным релизом)
5. Octopus «Modern rollback strategies» — *Марина* (breaking schema change блокирует откат)
6. Flyway в production: perun.au, flyway #1024 — *Марина, Тимур* (миграция с версией ниже уже применённой при `outOfOrder=false` роняет validate)
7. PostgreSQL: dbgorilla (какие ALTER берут ACCESS EXCLUSIVE), seedfa.st (migration testing), the-main-thread / temps.sh (zero-downtime migrations), chat2db (cached plans после ALTER), Citus (hstore vs jsonb) — *Тимур*
8. OWASP API3:2023 BOPLA, API6:2023, Input Validation Cheat Sheet, mass assignment (CWE-915), parameter tampering — *Олег, Марина* (серверная проверка обязательна, UI-подсказки — не защита)
9. Fail-open vs fail-closed: Realms Labs, KiroCrew security deep-dive — *Марина*
10. Server-driven UI: microservicepatterns.com, nativeblocks pitfalls — *Игорь*
11. Pre-mortem (Klein) — *Марина*

Оговорка по исследованию: `WebFetch` в этой сессии заблокирован политикой для части доменов, поисковый MCP отдавал rate limit (-429) — часть источников взята из выдачи без выгрузки страницы. Выводы, определяющие вердикт, опираются не на них, а на исходники репозитория и байткод Spring 7.0.10 (`javap` `ContextAnnotationAutowireCandidateResolver.isLazy`, `DefaultListableBeanFactory.doResolveDependency`).

### Ключевые факты (проверены)
- Цикл появился в `52e43b82d`: до этого поле-сервис инжектил только `TwinClassFieldService`; инъекция поле-сервиса в сервис формы (`:46`) существует с `fef72b0dc` и в HEAD не используется.
- `FeaturerService.getFeaturer` — in-memory (`featurerMap.get`, :183–195), `extractProperties` кэшируется по sha256(featurerId|params) — N+1 в пресетах нет (гипотеза Виктора/Игоря опровергнута).
- Flyway: `outOfOrder` нигде не задан (default false); на main лежат `V1.4.408.01`, `V1.4.409.01` — выше, чем `V1.4.406.01`. Прецедент переноса: `513d21699` (rename `V1.4.xxx.974.01 → V1.4.409.01`), PR-TWINS-949:76,154 (merge только с синхронным move-migrations коммитом).
- `show_create_button`: на merge-base — `public boolean showCreateButton = true;` (FaceWT001DTOv1.java:39); Java-потребителей после мержа не остаётся (только исторические миграции V1.3.240.01/297.02/346.01). Код FE не проверялся — «текущий FE читает поле» принято по плану D4.
- Сущности ↔ миграция: имена, типы (hstore ↔ `@Type(PostgreSQLHStoreType)`), NOT NULL совпадают; каждый FK проиндексирован; самый длинный идентификатор — 63 символа (ровно лимит PG).
- Прецедент `UNIQUE NULLS NOT DISTINCT` в проекте — `V1.4.179.00` / `V1.4.179.01` (TWINS-735), не `V1.3.98.01:5265`, как указал Тимур. На sibling-таблицах `face_wt001_*` уникальных ключей нет ни у одной.
- Проект на Spring Boot 4.0.9 / Spring Framework 7.0.10 (`core/build.gradle:13, 87`), не 3.5, как в CLAUDE.md.

---

## Раунд 1 — независимые позиции (сводка)

| Эксперт | Вердикт | Ключевая находка |
|---|---|---|
| **Виктор** | Мержить после исправлений | bulk-путь WT001 ≈ 19–20 SQL на виджет (1 конфиг × 3 формы × 10 полей, 1 пресет) — приемлемо; 3–5 SQL на форму — рост линейный по числу форм; поля без пресета остаются «pending» → инициализатор выполняется дважды за запрос (коллекционный путь + `map()`), падающий — дважды пишет `log.error` со stack trace; D9: либо использовать `isEditable`, либо убрать мёртвый `loadFieldEditability` |
| **Тимур** | Мержить после исправлений | Миграция грамотная (стиль 1-в-1 с `V1.4.399.02`), но номер ниже main; `DROP COLUMN` в одном файле с expand; нет unique-ключей и tie-breaker для одинаковых `order`; нужны pre-flight, down-скрипт, порядок деплоя |
| **Марина** | Не мержить сейчас | Удаление `showCreateButton` + необратимая миграция без подтверждения FE; D9 обещан, но не реализован; fail-open пресеты для скрытых полей; «план ≠ код»; 4 идентификатора одной фичи; изменение поведения `FieldInitializer` без теста |
| **Игорь** | Мержить после X | Конструкторский цикл сервисов (потенциальный блокер); координация деплоя — FE-handoff не написан; ручной прогон по §9 плана обязателен; `getPointer` вне try/catch; конфигурация head не валидируется |
| **Олег** | Мержить после исправлений | Эскалации привилегий нет (create fail-closed), но дисплей fail-open: недоступное поле приходит `editable=true` с пресетом; MANAGED отдаёт сырые параметры инициализатора без `filterEncryptedParams`; низкие: `headTwinId` и пресет от head без проверки VIEW, `visible=false` — не конфиденциальность |
| **Дмитрий** | Не мержить в текущем виде | **Конструкторный цикл** — `BeanCurrentlyInCreationException` воспроизведён на Spring 7.0.10; class-level `@Lazy` не помогает, `lombok.config` не покрывает `org/twins/face`; D9 требует явного решения; далее: сузить catch, тест `FieldInitializer`, чистка |

### Точки напряжения → разрешение
1. **Конструкторский цикл — блокер?** Дмитрий да (воспроизвёл), Игорь «потенциальный», остальные не заметили → **блокер, подтверждён Навигатором** (байткод конструкторов, `javap` Spring, область действия `lombok.config`, цепочка создания бинов при старте).
2. **D9: реализовывать или снимать?** Олег/Марина — обязательно (иначе fail-open на дисплее и неотправляемые формы); Виктор — «либо использовать, либо убрать мёртвый код»; Дмитрий — нужно явное решение → **за владельцем; рекомендация — реализовать в маппере** (Раунд 2).
3. **Удаление `showCreateButton` — блокер или принятое решение?** Марина — блокер без подтверждения FE; Игорь/Тимур — координация релиза и разбиение миграции; контраргумент (steel man): UPDATE миграции на shared dev не трогает ни одной строки, решение D4/D5 записано в плане → **гейт = явное решение владельца; FE-handoff — в релизный гейт**.
4. **N+1 в пресетах?** Виктор/Игорь — гипотеза → **опровергнуто для `getFeaturer`** (in-memory); подтвердились fan-out 3–5 SQL на форму и повторная оценка пресетов.
5. **«Мина» в `isEditable` (editability == null)?** Марина → **опровергнуто**: `loadFieldEditability` (:125) всегда выполняется до записи пресета, ранний выход (:118) — только когда у всех полей вызова пресет уже есть, т.е. editability этого драфт-туина загружена ранее; в HEAD метод вообще без вызывов.
6. **«Пресет читается до создания драфта»?** Дмитрий → **опровергнуто**: `loadDraftTwin` (:113) идёт до проверки пресетов (:114–117).

---

## Раунд 2 — Столкновение (итоги)

- Консенсус: ТП-1 (цикл — блокер; фикс — удаление неиспользуемой инъекции, `@Lazy` на поле в face-модуле не сработает), ТП-4 и ТП-5/ТП-6 (сняты фактами), ТП-2 («как есть» недопустимо: контракт врёт, форма неотправляема), рамка «до мержа» vs «до релиза» (мерж в main ≠ релиз, миграция из backlog переносится вручную при сборке версии).
- Родилось в споре:
  - `loadFieldEditability` — «мёртвый код с живой ценой»: 3–5 SQL на форму на каждый WT001-запрос в DETAILED/MANAGED, результат выбрасывается.
  - Решение D9 в маппере возможно только как override `convertCollection` поле-маппера: форма-маппер обращается к нему исключительно через `convertCollection` (`FaceWT001CreateFormRestDTOMapper:56-57`), одиночный `map()` не вызывается.
  - D9 в любом варианте теряет пресет поля для пользователя без прав на него — это принято планом (D9), но должно быть явно записано в FE-контракте.
  - Асимметрия «fail-open на дисплее, fail-closed на create»: уязвимости нет, но форма выглядит отправляемой и не отправляется.
  - Миграция объединяет expand (две таблицы) и contract (`UPDATE` + `DROP COLUMN`): старый код без колонки не стартует (`ddl-auto=validate`), новый без таблиц — тоже → rolling deploy невозможен ни в одну сторону. Разбиение возвращает совместимость на один релиз.
  - Поля без пресета оцениваются дважды за запрос, падающий инициализатор дважды пишет `log.error`.
- Расколы калибровки (зафиксированы): `showCreateButton` — блокер (Марина) vs «решение владельца» (остальные); D9 — «реализовать» (Олег/Марина) vs «реализовать или снять» (Виктор/Дмитрий).

## Раунд 3 — Углубление (итоги)

Собран merge-checklist (раздел «Найденные проблемы»). Вопросы, которые панель не вправе решить за владельца ветки:
1. D9 — вариант A (фильтрация в маппере, рекомендация) или B' (честный флаг `editable` = конфиг ∧ права, без фильтрации; тогда правятся `@Schema`, план D9/§9, docs).
2. Жив ли потребитель `showCreateButton` в текущем FE там, куда деплоится main.
3. Оставить миграцию одним файлом или разбить на expand (таблицы) и contract (`UPDATE` + `DROP COLUMN` следующим релизом).
4. Политика выдачи `headTwinId` и пресетов, вычисленных от head, пользователю без VIEW на head-твин.

Контраргумент Марины к «мержить после фиксов» принят частично: трассируемость (4 идентификатора фичи, план не закоммичен, §14 note 12 описывает override, которого нет) не блокирует мерж, но должна быть закрыта до мержа план-коммитом.

---

## Найденные проблемы в коде (консолидировано, дедуплицировано)

### Merge-гейт — исправить ДО мержа (~1–2 часа суммарно)

| # | Серьёзность | Проблема | Локация | Фикс |
|---|---|---|---|---|
| 1 | BLOCKER (Дмитрий; верифицировано Навигатором) | Конструкторный цикл → `BeanCurrentlyInCreationException` на старте (см. «Что НЕ работает», п.1) | FaceWT001CreateFormService.java:46; FaceWT001CreateFormFieldService.java:42 | Удалить неиспользуемое поле `faceWT001CreateFormFieldService` (:46) — цикл разорван без прокси. Не лечить `@Lazy` на поле: Lombok не скопирует его на параметр конструктора в `org/twins/face`. **Стартовать приложение один раз** (с применённой backlog-миграцией) и открыть WT001 в DETAILED/MANAGED |
| 2 | MAJOR (Олег, Марина, Виктор, Дмитрий, Игорь) | D9 не реализован; editability считается и выбрасывается; `isEditable` мёртвый; `@Schema`/план обещают фильтрацию | FaceWT001CreateFormFieldRestDTOMapper.java:51; FaceWT001CreateFormFieldService.java:125, 163–169; FaceWT001CreateFormDTOv1.java:39–40 | **A (рекомендация):** override `convertCollection` в поле-маппере — `loadDraftTwinFields(srcCollection)` → оставить поля с `isEditable(field)` → `super.convertCollection(…)` (образец AttachmentRestDTOMapper.java:135-149). **B':** не фильтровать, а ставить `editable = конфиг ∧ isEditable`; тогда правятся `@Schema` `fields`, план D9/§9, docs. Оставить как есть — нельзя |
| 3 | MAJOR (Тимур, Марина) | Миграция `V1.4.406.01` ниже лежащих на main `V1.4.408.01`/`V1.4.409.01`; на shared dev применено до `V1.4.409.03`; `outOfOrder` не настроен → перенос «как есть» роняет validate при старте | db/migration_backlog/V1.4.406.01__TWINS-972_wt001_create_form.sql | Переименовать в заглушку `V1.4.xxx.975.01__TWINS-975_wt001_create_form.sql` (как для 974), чтобы файл нельзя было перенести с текущим номером. Реальный номер (≥ `V1.4.410.01`, сверить максимум в момент переноса) — при переносе, синхронно со сборкой версии |
| 4 | MAJOR (Марина, Игорь, Тимур) | Удалён `showCreateButton` (merge-base FaceWT001DTOv1.java:39, default `true`) — текущий FE получает `undefined` и, вероятно, теряет кнопку создания на всех таблицах до выхода обновления; FE-handoff не написан; `DROP COLUMN` необратим | FaceWT001DTOv1.java; миграция :106–118; ai/archive/plans/TWINS-975-plan.md §10 | Явное решение владельца. (a) Потребитель жив → expand-шаг: оставить колонку и поле DTO на один релиз (`@Deprecated`, семантику оговорить с FE, напр. `modalFaceId != null`), а `UPDATE` + `DROP COLUMN` вынести в отдельную contract-миграцию следующим релизом. (b) Не жив → зафиксировать в плане; FE-handoff до релиза |

### Релизный гейт — ДО накатки на среду с текущим FE (мерж не блокирует при выполнении п. 3–4)

| # | Риск | Действие |
|---|---|---|
| 5 | **Порядок деплоя.** Если миграция остаётся одним файлом — новый код без таблиц не стартует, старый код без колонки `show_create_button` тоже (обе стороны `ddl-auto=validate`) | Погасить старые узлы → миграция → деплой. При разбиении expand-часть катится rolling на один релиз |
| 6 | Contract-часть необратима: гасит `modal_face_id` и удаляет колонку | Pre-flight на целевой БД: `select count(*) from face_wt001 where show_create_button = false and modal_face_id is not null` (на shared dev — 0); снапшот `select id, show_create_button, modal_face_id from face_wt001`; down-заметка: `ALTER TABLE face_wt001 ADD COLUMN show_create_button boolean default true` + восстановление значений из снапшота |
| 7 | FE-handoff (план §10) отсутствует: `createForms`, режимы `showFaceWT001CreateFormCollectionMode` / `FaceWT001CreateFormCollectionMode`, related object `headTwin`, семантика `presetValue`/`editable`/`visible`/`required`, правило «create UI ⇔ `createForms` непусто» | Написать в `ai/handoff/` до релиза; обновить Confluence-страницу WT001 (2419359932) |
| 8 | **Ни одного прогона.** Поведение проверено только компиляцией | Smoke по §9 плана (форма, вставленная SQL: дефолт, HIDE-режим, сломанный инициализатор, пользователь без прав на поле, create с пресетами incl. hidden); сравнить набор упавших тестов с merge-base (на main ~50 постоянных падений) |
| 9 | `FieldInitializer` меняет существующий путь создания (FieldInitializer.java:55–64): неверный тип значения инициализатора теперь `ServiceException(CONFIGURATION_IS_INVALID)` вместо `ClassCastException` — без теста | Unit-тест 3-арг перегрузки на неверный тип; отметить изменение в плане |

### Follow-up — тикетами

| # | Тема | Суть | Локация | Оценка |
|---|---|---|---|---|
| 10 | MANAGED: сырые параметры инициализатора | `fieldInitializerParams` отдаются без `featurerService.filterEncryptedParams` (конвенция TwinClassFieldRestDTOMapper.java:71–75). Латентно — ни один инициализатор пока не объявляет encrypted-параметры | FaceWT001CreateFormFieldRestDTOMapper.java:65 | одна строка, попутно с п.1 |
| 11 | `catch (Exception)` в пресетах | Глотает и инфраструктурные/permission-исключения как «нет пресета»; в логе нет formId/featurerId | FaceWT001CreateFormFieldService.java:151–155 | 0.5 часа |
| 12 | Повторная оценка пресетов | Поля без пресета остаются «pending»: инициализатор выполняется дважды за запрос, падающий дважды пишет `log.error` со stack trace | FaceWT001CreateFormFieldService.java:104–137; маппер :41, :77 | 0.5 часа: мемоизировать «оценен» на поле за запрос или логировать один раз |
| 13 | Нет unique-ограничений | Два валидных варианта формы на один твин → недетерминированный выбор; две строки form_field на одно поле класса → общий слот `fieldValuesKit` (первый побеждает), второй пресет молча теряется | миграция :22–47, :64–90; FaceWT001CreateFormFieldService.java:132–134 | Пока миграция в backlog: `unique nulls not distinct (face_wt001_id, twin_pointer_validator_rule_id, twin_class_id)` и `(face_wt001_create_form_id, twin_pointer_validator_rule_id, twin_class_field_id)` (прецедент V1.4.179.00/.01) — или задокументировать отказ, как на sibling-таблицах |
| 14 | Конфигурация head не валидируется | `TwinHeadService.setHead` без `checkValidHeadsForClass` (ср. TwinService.setHeadSafe :710–735): неверный head всплывёт только на create (`HEAD_TWIN_NOT_SPECIFIED`); `faceTwinPointerService.getPointer` вне try/catch — сломанный указатель роняет весь ответ виджета (гипотеза) | FaceWT001CreateFormService.java:160–175 | Валидация при CRUD конфигурации (когда появятся admin-API); решить fail-fast vs «форма без head» |
| 15 | VIEW на head-твин | `headTwinId` и пресеты, вычисленные от head, отдаются без проверки права просмотра head (BOPLA, низкий риск) | FaceWT001CreateFormRestDTOMapper.java:55; FaceWT001CreateFormService.java:198–200 | Решить политику |
| 16 | Скрытое поле без пресета | `visible=false` обязывает FE прислать `presetValue`, которого может не быть; `visible=false` — не конфиденциальность | FaceWT001CreateFormFieldDTOv1.java:43–44 | Контракт для FE: показывать поле, когда `visible=false && presetValue == null`, либо BE выставляет `visible=true` в этом случае |
| 17 | Fan-out на форму | 3–5 SQL на форму (editability + пресеты): приемлемо при 1–3 формах, растёт линейно | FaceWT001CreateFormFieldService.java:104–137 | По факту роста числа форм — bulk по формам |
| 18 | Мусор | `@Slf4j` без `log` (:34), неиспользуемые `twinService` (:50) и `featurerService` (:51) в сервисе формы; нет tie-breaker для одинаковых `order` | FaceWT001CreateFormService.java; FaceMultiVariantsService.java:23–27 | Попутно с п.1; tie-breaker — NIT |
| 19 | Трассируемость | 4 идентификатора одной фичи: тикет 972, ветка/коммиты 975, заголовок `fef72b0dc` — «TWINS-974», файл миграции — 972; план staged, не закоммичен; §14 note 12 описывает override `convertCollection`, которого в HEAD нет | git log; ai/archive/plans/TWINS-975-plan.md | Закоммитить план, поправить note 12; CLAUDE.md — Boot 4.0.9 |

---

## Quality Gates ✓

- [x] Все 6 экспертов высказались
- [x] Марина нашла контраргументы: contract break без подтверждения FE, fail-open пресеты, «план ≠ код»; её гипотеза о «мине» в `isEditable` опровергнута (steel man)
- [x] Антипаттерны проверены по чеклистам каждым экспертом (найдено: план ≠ код; мёртвый код с живой ценой; contract без expand; «компилируется — готово»; fail-open; catch-all)
- [x] Рекомендации конкретны (файл:строка + фикс)
- [x] Риски с mitigation (таблицы выше и ниже)
- [x] Источники с URL: 10+ (веб-поиск ограничен политикой/rate limit — отмечено)
- [x] Разногласия документированы и разрешены по исходникам (цикл, история D9, N+1, порядок `loadDraftTwin`, файл-прецедент)

---

## Синтез

### Ключевые выводы
1. Фича спроектирована аккуратно — изоляция слоёв мапперов/сервисов, драфт-твин на форму в request cache, идемпотентные load-методы, миграция в стиле соседних. Но в текущем HEAD она **не стартует** и **не делает того, что обещает контракт** (цикл конструкторов, нереализованный D9). Ветка ни разу не запускалась: «компилируется» ≠ «работает».
2. Ветка ломает контракт текущего FE (`showCreateButton`) и делает это необратимо в той же миграции — нужен expand-шаг либо явное подтверждение, что потребитель мёртв.
3. Миграцию нельзя переносить с текущим номером `V1.4.406.01`.

### Инсайты
- Фильтр удалён из сервиса со словами «это в маппере решается», но в маппер решение не перенесено. Право решения, переданное другому слою, нужно донести до этого слоя в том же изменении — иначе «ровнее» превращается в «не работает».
- Class-level `@Lazy` в face-модуле — декорация: `lombok.config` с `copyableAnnotations += Lazy` лежит только в `org/twins/core`. Лечить циклы надо структурой зависимостей, а не аннотацией.
- Fail-open на дисплее против fail-closed на create: эскалации привилегий нет, но UX ломается. «Безопасно» ≠ «работает».
- Отсутствие unique-ключей на variant-таблицах — семейная конвенция, но здесь дубль варианта бьёт по данным (общий слот пресета), а не только по детерминизму выбора.

### Риски

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|---|---|---|---|---|
| Старт приложения падает на любой среде | Определённо (по коду) | Блокирующее | П.1 + реальный старт | Nikita |
| FE теряет кнопку создания после релиза | Высокая, если потребитель `showCreateButton` жив | Из таблицы нельзя создать твин до выхода FE | Expand-шаг (п.4a) или синхронный релиз BE+FE; handoff (п.7) | Nikita + FE |
| Flyway validate падает при переносе миграции с номером 406.01 | Высокая при переносе «как есть» | Среда не стартует | Заглушка `xxx` + реальный номер при переносе (п.3) | Nikita |
| Форма неотправляема для пользователей без прав на часть полей | Средняя | Функция недоступна части пользователей, ошибка `TWIN_FIELD_IMMUTABLE` | П.2 | Nikita |
| Пресет молча не применяется (падающий инициализатор) | Средняя | Скрытое поле остаётся без значения | Узкий catch + лог один раз + метрика (п.11–12); smoke по §9 (п.8) | Follow-up |

### Нерешённые вопросы (вне полномочий панели)
- D9: вариант A или B'.
- Жив ли потребитель `showCreateButton` в текущем FE.
- Одним файлом миграция или expand/contract.
- Политика VIEW на head-твин для `headTwinId` и пресетов.

---

## Финальные позиции экспертов

- **Виктор «Секундомер»:** мержить после исправлений — по нагрузке всё дёшево (≈20 SQL на виджет, N+1 нет); до мержа использовать `isEditable` или убрать мёртвый `loadFieldEditability`; повторную оценку пресетов и двойной `log.error` — тикетом.
- **Дмитрий «Бин»:** не мержить в текущем виде — конструкторный цикл воспроизведён; после удаления инъекции и старта — мержить; D9 решить явно; `@Lazy` на поле в `org/twins/face` не сработает.
- **Тимур «Индекс»:** мержить после исправлений — миграция грамотная, но переименовать/перенумеровать (≥ 410.01), contract-часть отделить, pre-flight + down-заметка, unique-ограничения — пока файл в backlog.
- **Марина «Скальпель»:** не мержить сейчас — contract break с FE без подтверждения и необратимая миграция; после D9, решения по `showCreateButton` и план-коммита — мержить.
- **Игорь «Телескоп»:** мержить после X — цикл, D9 и FE-handoff; без ручного прогона по §9 релиз не выпускать.
- **Олег «Замок»:** мержить после исправлений — уязвимости нет (create fail-closed), но D9 обязателен; `filterEncryptedParams` — одна строка; остальное низким приоритетом.

---

## Источники

- Spring Framework Reference — Circular dependencies: https://docs.spring.io/spring-framework/reference/core/beans/dependencies/factory-collaborators.html
- Spring Framework Javadoc `@Lazy`: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/context/annotation/Lazy.html
- Spring Boot #27652 — Prohibit circular references by default: https://github.com/spring-projects/spring-boot/issues/27652
- Baeldung — Circular Dependencies in Spring: https://www.baeldung.com/circular-dependencies-in-spring
- HowToDoInJava — Spring Autowiring: https://howtodoinjava.com/spring-core/spring-beans-autowiring-concepts
- GeeksforGeeks — Circular Dependencies in Spring: https://www.geeksforgeeks.org/java/circular-dependencies-in-spring
- M. Fowler — ParallelChange: https://martinfowler.com/bliki/ParallelChange.html
- M. Fowler — Evolutionary Database Design: https://martinfowler.com/articles/evodb.html
- ByteByteGo — Schema Evolution: https://blog.bytebytego.com/p/schema-evolution-changing-the-contract
- Backend Roadmap — API Backward Compatibility: https://backendroadmap.com/system-design/03-api-design/23-api-backward-compatibility
- TechPrep — Expand and Contract: https://www.techprep.app/problems/rest-api-what-is-the-expand-and-contract-pattern-for-introducing-breaking-chang
- Medium — Expand and Contract for database changes: https://medium.com/@jasminfluri/expand-and-contract-method-for-database-changes-414d236f236f
- Octopus — Modern rollback strategies: https://octopus.com/blog/modern-rollback-strategies
- Perun — Flyway in production: https://perun.au/insights/flyway-production
- Flyway issue #1024: https://github.com/flyway/flyway/issues/1024
- DB Gorilla — Which ALTER TABLE statements lock a Postgres table: https://www.dbgorilla.com/learn/postgres/which-alter-table-statements-lock-a-postgres-table
- SeedFast — Migration testing: https://seedfa.st/blog/migration-testing
- The Main Thread — Zero-downtime migrations (Flyway): https://www.the-main-thread.com/p/quarkus-flyway-zero-downtime-migrations
- Temps.sh — Automatic database migrations: https://temps.sh/blog/how-to-set-up-automatic-database-migrations
- Chat2DB — cached plans after ALTER: https://chat2db.ai/resources/blog
- CSDN — Flyway «Detected resolved migration not applied»: https://blog.csdn.net/u01003282837/article/details/107232837
- Citus — hstore vs json vs jsonb: https://www.citusdata.com/blog/2016/07/14/choosing-nosql-hstore-json-jsonb
- OWASP API Security 2023 — API3 BOPLA: https://owasp.org/API-Security/editions/2023/en/0xa3-broken-object-property-level-authorization/
- OWASP API Security 2023 — API6 Unrestricted Access to Sensitive Business Flows: https://owasp.org/API-Security/editions/2023/en/0xa6-unrestricted-access-to-sensitive-business-flows/
- OWASP Cheat Sheet — Input Validation: https://cheatsheetseries.owasp.org/cheatsheets/Input_Validation_Cheat_Sheet.html
- HackTricks — Mass Assignment (CWE-915): https://hacktricks.wiki/en/pentesting-web/mass-assignment-cwe-915.html
- SecPortal — Parameter tampering: https://secportal.io/vulnerabilities/parameter-tampering
- Realms Labs — Runtime guardrails: https://www.realmlabs.ai/articles/runtime-guardrails-tool-permission-gating
- KiroCrew — Security deep dive: https://github.com/kirodotdev/KiroCrew/blob/main/docs/architecture/security-deep-dive.md
- Microservice Patterns — Server-Driven UI: https://microservicepatterns.com/patterns/server-driven-ui
- NativeBlocks — Best practices and common pitfalls (SDUI): https://nativeblocks.io/blog/best-practices-and-common-pitfalls
- Pre-mortem technique (Klein): https://www.rochester.edu/college/learningcenter/studying/blog/2026-02-25-the-premortem-technique.html
- Внутренние: `ai/archive/plans/TWINS-975-plan.md` (D4, D5, D8, D9, D11, D13, §9, §10, §14), `ai/archive/review/TWINS-974-review.md`, `ai/review/PR-TWINS-949.md` (:76, :154), коммит `513d21699`

---

*Протокол сгенерирован навыком «Экспертная панель»; спорные факты верифицированы по исходникам (FaceWT001CreateFormService.java:46, FaceWT001CreateFormFieldService.java:42/125/163, FaceWT001CreateFormFieldRestDTOMapper.java:51, FaceWT001CreateFormDTOv1.java:39-40, MapperModesResolveService.java:190-193, core/lombok.config, application.properties:15-16, git show fef72b0dc/1c702b219/52e43b82d/26c7c5cd5, javap spring-context/spring-beans 7.0.10).*

---

## Контроль merge-гейта — повторная проверка 2026-12-19 (после фиксов)

Вердикт повторной проверки: **кодовые правки внесены, но мержить пока рано** — пункты 1, 2 и 4 закрыты, при первом
же прогоне найден и исправлен новый блокер (строка «нов.»), который подтверждён только компиляцией. До мержа нужен
один перезапуск приложения и повторение двух запросов (см. «Что осталось проверить»). Пункт 3 не запрашивался и
остаётся на момент переноса миграции.

| # | Статус | Чем подтверждено |
|---|---|---|
| 1 | ✓ | Неиспользуемая инъекция `faceWT001CreateFormFieldService` удалена из `FaceWT001CreateFormService`, зависимость стала односторонней: поле-сервис → форма-сервис (`FaceWT001CreateFormFieldService.java:42`). Два реальных старта 2026-12-18 (`:twins-core:bootRun -Pprofile=localhost`, Jetty 12.1.14, `Started oejs.ServerConnector … {0.0.0.0:18080}`): на scratch-БД (`ddl-auto=none`) и на локальной копии shared dev `twins_dev_copy_20261218` с `ddl-auto=validate` — схема ветки с backlog-миграцией совпала с копией dev (flyway head dev — `1.4.409.03`) |
| 2 | ✓ (вариант A) → заменён на B' 2026-12-19 — см. раздел «Контроль merge-гейта — 2026-12-19, D9 → вариант B'» ниже | `FaceWT001CreateFormFieldRestDTOMapper.convertCollection` (override): `loadDraftTwinFields(srcCollection)` → в `super.convertCollection` уходят только поля с `isEditable(field) == true`. Прогон на копии dev, DETAILED, «Владелец Компании» (есть глобальное право на поля TASK): HTTP 200 / status 0, одна форма; `price` — `required=true`, `editable=true`; `reportRequired` — `presetValue="true"`, `editable=false`; `progress` — `visible=false` ⇒ `editable=false`; immutable `childCount` **отсутствует**; `relatedObjects` пуст (режим полей по умолчанию HIDE) |
| 3 | ⏭ не запрашивалось | Файл остаётся `V1.4.406.01__TWINS-972_wt001_create_form.sql`; на main лежат `V1.4.408.01`/`V1.4.409.01` — при переносе из backlog переименовать (номер ≥ максимума main на момент переноса) |
| 4 | ✓ (решение (b) владельца) | Nikita, 2026-12-18: текущий FE флагом `showCreateButton` не пользуется → expand-шаг не нужен, миграция остаётся одним файлом. Зафиксировано в плане (D4, §9). FE-handoff (п. 7) до релиза по-прежнему нужен |
| нов. | исправлено, подтверждено только компиляцией | **HTTP 500 в DETAILED для пользователя без глобального права на поля класса.** Драфт-твин формы без head-указателя берёт `permissionSchemaId` из `user.getDetectedPermissionSchemaId()` (тот же источник, что `TwinService.setHeadSafe:723` на create), но это значение ставит только `PermissionService.loadUserPermissions` (`:631`), а на пути чтения виджета права до создания драфта никто не грузил → драфт получал `null`, первый же уходящий в БД `hasPermission` падал: `function permission_check_mater(bytea, uuid, unknown, uuid, uuid, uuid, boolean, boolean) does not exist` (Hibernate связывает untyped-null как `VARBINARY`; воспроизведено чистым JDBC — `setNull(1, VARBINARY)` даёт ровно эту ошибку, `setObject(UUID)` работает). MANAGED не затрагивался только потому, что проверка `FACE_MANAGE` грузит права раньше. Фикс: `FaceWT001CreateFormService.loadDraftTwin` вызывает `permissionService.loadCurrentUserPermissions()` (идемпотентно) до создания драфтов; `PermissionService` добавлен инъекцией — статический обход полей-зависимостей (143 класса) не достигает ни одного класса `org.twins.face`, цикла не добавляет. `:twins-core:compileJava` — BUILD SUCCESSFUL |

### Как выполнялась проверка

- Приложение стартует только с `-Pprofile=localhost` (Gradle-профиль подменяет `application.properties`; без этого запекаются креды stage и `--spring.profiles.active` не помогает) + `--spring.datasource.url=jdbc:postgresql://localhost:5432/twins_dev_copy_20261218`. Готовность — по строке `Started oejs.ServerConnector`; «Started Application» проектный `logback.xml` не пишет. Логи `org.twins.*` идут в `core/logs/twins-core.log`, не в консоль.
- Данные: read-only `pg_dump` shared dev (192.168.7.209) → локальная `twins_dev_copy_20261218` (счётчики ключевых таблиц совпали с dev), применена backlog-миграция 406.01 (exit 0), домен «wnr dev» переключён на Stub IdP, форма-фикстура вставлена SQL: форма класса TASK без правил и head-указателя + 4 поля (`childCount` immutable, `price` force_required, `reportRequired` инициализатор 5304 `"value"=>"true"`, `progress` visible=false). Все 15 полей класса TASK имеют `edit_permission_id 9b54e34f-…`.
- Запросы (`GET /private/face/wt001/040bdc99-…/v1?twinId=…`): DETAILED / `CreateFormCollectionMode=HIDE` / SHORT / MANAGED за «Владелец Компании»; MANAGED и DETAILED за «Owner Aleksey» (DOMAIN_ADMIN, есть `FACE_MANAGE`, глобального права `9b54e34f-…` нет — иначе проверка не уходила бы в БД). 20–70 мс на запрос.
- **Не делалось:** сравнение набора упавших тестов с merge-base (полный прогон `test`), create с возвращёнными пресетами, сломанный инициализатор, варианты по правилам.

### Найдено прогоном (кроме строки «нов.»)

1. **Форма без единого редактируемого поля остаётся в `createForms` с `fields: []`.** «Owner Aleksey», MANAGED: форма «Task» приходит, все поля отфильтрованы D9. Правило FE «create UI ⇔ `createForms` непусто» всё равно предложит создание — нужна фильтрация форм по праву создания класса (план § 11, «Out of scope») или правило «форма с пустым `fields` не показывается» в FE-контракте. Требует решения Nikita; после фикса «нов.» в DETAILED будет то же самое.
2. **Падающий инициализатор оценивается до 3 раз за запрос** (было 2): поля без пресета повторно проходят `loadDraftTwinFields` в override, в `beforeCollectionConversion` и в `map()` (follow-up 12). Рабочий инициализатор по-прежнему оценивается один раз.
3. Параметр инициализатора хранится под ключом в нижнем регистре (`value`): `"Value"=>"true"` молча даёт `false`. Не дефект фичи, но стоит попасть в FE-handoff / docs по инициализаторам.

### Что осталось проверить (нужен перезапуск приложения)

- Последний прогон приложения был **остановлен Claude Code из-за нехватки памяти на машине** — самостоятельно не перезапускалось. Фикс «нов.» внесён после этого.
- Повторить за «Owner Aleksey»: DETAILED → ожидается HTTP 200, форма с `fields: []` (все 15 полей TASK под правом `9b54e34f-…`, которого у него нет); MANAGED → без изменений. За «Владелец Компании»: DETAILED → как в строке 2 таблицы (регресса нет).
- Остаток smoke по § 9 плана: сломанный инициализатор (`presetValue = null`, HTTP 200, одна запись в логе), create с пресетами, варианты по правилам.
- Тесты: сравнить набор упавших с merge-base `513d21699`.

### Релизный гейт — напоминание (мерж не блокирует)

- 5 — порядок «погасить старые узлы → миграция → деплой» (миграция одним файлом, решение по п. 4).
- 6 — pre-flight на целевой БД + снапшот `face_wt001 (id, show_create_button, modal_face_id)` перед накаткой.
- 7 — FE-handoff не написан (`createForms`, режимы, `headTwin`, семантика `presetValue`/`mode` (заменил `editable`/`visible` 2026-12-19 — см. последний раздел)/`required`, форма с пустым `fields`, ключ параметра `value`).
- 8 — закрыт частично: виджет прогонён на копии dev в четырёх режимах и двумя пользователями; см. «Не делалось».
- 9 — unit-тест 3-аргументной перегрузки `FieldInitializer` не написан.

### Follow-up 10–19

- Без изменений: 10, 11, 13–17, 19 (план и протокол обновлены, но не закоммичены — коммит за Nikita).
- 12 — оценка выросла с 2 до 3 раз за запрос.
- 18 — `@Slf4j`, `twinService`, `featurerService` в `FaceWT001CreateFormService` не тронуты (ждут OK); ссылки `:50`/`:51` в исходной таблице после правок сместились.

---

## Контроль merge-гейта — 2026-12-19, D9 → вариант B' (по решению владельца)

Nikita, 2026-12-19: нередактируемые по правам поля **не отфильтровывать** — в `FaceWT001CreateFormFieldDTOv1` есть признак `editable`, он должен корректно заполняться и уходить на FE. Пункт 2 таблицы выше (вариант A — фильтр в `convertCollection`) реализовывал рекомендацию панели без явного решения владельца по вопросу «A или B'» из раздела «Нерешённые вопросы»; вариант A откатан.

**Изменено (незакоммичено; `:twins-core:compileJava` — BUILD SUCCESSFUL):**

| Файл | Правка |
|---|---|
| `FaceWT001CreateFormFieldRestDTOMapper` | Override `convertCollection` удалён (вместе с импортами `ArrayList`/`List`). `map()`: `editable = visible && !FALSE.equals(formField.editable) && isEditable(field)` — конфиг ∧ видимость ∧ create-flow проверка прав текущего пользователя на драфт-твине. Javadoc класса переписан |
| `FaceWT001CreateFormFieldDTOv1.editable` | `@Schema`: false также когда у пользователя нет права редактировать поле класса (create отклонит значение); сам флаг на create не навязывается |
| `FaceWT001CreateFormDTOv1.fields` | `@Schema`: варианты, допустимые для твина, отдаются независимо от прав пользователя на поля — см. `editable` поля (было: «editable by the current user … empty list when the user can edit no field») |
| `ai/archive/plans/TWINS-975-plan.md` | D9, §5 (`editable`), §6, §7 (правило 3 → `… && f.editable …`, новое правило 8), §9, §14 (notes 12–13, новая note 14) |

**Что меняется в ответе.** Раньше (A): пользователь без права на поле не получал поле вовсе. Теперь (B'): получает все варианты полей, допустимые правилами, с честным `editable`:

- `visible=false` ⇒ `editable=false` (как и раньше);
- `editable=false` в конфиге ⇒ `editable=false`;
- immutable / нет `edit_permission` / не пройдены action-правила CREATE ⇒ `editable=false` (новое);
- пресет (`presetValue`) уходит вместе с полем в любом случае.

**Следствия, требующие решения Nikita**

1. **Один флаг — две причины.** FE по `editable=false` не отличит «заблокировано конфигом» (пресет нужно отправить на create, иначе он потеряется) от «нет права» (отправлять нельзя — `FieldTyper.updateRestricted` → `TWIN_FIELD_IMMUTABLE`). Записано как открытое в плане (§7, правило 8). Варианты: правило в FE-контракте либо второй флаг в DTO. Сейчас ничего не добавлял.
2. **Форма, где у пользователя нет прав ни на одно поле**, приходит теперь не с `fields: []`, а со всеми полями `editable=false` — правило FE «create UI ⇔ `createForms` непусто» всё равно предложит создание, которое нельзя завершить (нет прав на required-поля). По-прежнему нужен фильтр форм по праву создания класса (план §11) либо правило FE.
3. Follow-up 12: падающий инициализатор снова оценивается 2 раза за запрос (не 3) — override убран.

**Не проверено:** прогон на копии dev после смены варианта (только компиляция). Ожидания после перезапуска: «Owner Aleksey», DETAILED → HTTP 200, форма со всеми 4 полями фикс-формы, у каждого `editable=false` (в т.ч. `childCount`, которого раньше не было в ответе), у `reportRequired` `presetValue="true"`; «Владелец Компании» → как в строке 2 таблицы, но с `childCount` (`editable=false`).

**Вопрос Nikita: зачем `permissionService.loadCurrentUserPermissions()` в `loadDraftTwin`, если private-контроллер уже проверил права.** Проверено по исходникам: для **create** это так, для **чтения виджета** — нет.

| Шаг пути `GET /private/face/wt001/{faceId}/v1` | Где | Грузит ли права |
|---|---|---|
| `FaceWT001Controller` | класс без `@ProtectedBy`; базовый `ApiController` — только `@Slf4j` | нет |
| Чтение face | `FaceService.isEntityReadDenied:57-64` — сравнение domain | нет |
| Чтение current twin (`setCurrentTwinId` → `findEntitySafe`) | `TwinService.isEntityReadDenied:211` → `PermissionService.currentUserCanViewAllTwinsInDomain:604-605`: `apiUser.isAdminArea() && currentUserHasPermission(…)` | только с заголовком `AdminArea` (admin zone); в user-zone — нет |
| MANAGED | `@ProtectedBy(FACE_MANAGE)` на `FaceMode.MANAGED` → `MapperContextHandlerMethodArgumentResolver:95` | да — поэтому MANAGED и не падал |
| DETAILED | — | **ни одной проверки до создания драфта** (2026-12-18: HTTP 500 у пользователя без глобального права на поле; fix после этого не прогонялся) |

`detectedPermissionSchemaId` ставит только `PermissionService.loadUserPermissions:631`. Драфт копирует его при создании (`FaceWT001CreateFormService.newDraftTwin`) — на этом пути он ещё `null`. Первая ленивая загрузка прав происходит внутри `loadFieldEditability` → `hasPermission(twin, perm)` (`PermissionService:156-171`): `currentUserHasPermission` грузит права, но `PermissionDetectKey` уже собран с `null`-схемой драфта (`:160-165`) → для пользователя **без** глобального права на поле уходит SQL с `null` в позиции bytea → HTTP 500 (воспроизведено 2026-12-18: «Owner Aleksey», DETAILED). На create тот же источник (`TwinService.setHeadSafe:723`) работает потому, что `TwinCreateController:53` — `@ProtectedBy(TWIN_CREATE)` → `ProtectedByAspect:53` грузит права до `setHeadSafe`. Вызов идемпотентен (`loadUserPermissions:619` — выход, если права уже загружены): когда права действительно были проверены раньше, он — no-op. Альтернатива (резолвить схему драфта напрямую по логике `detectPermissionSchemaId`) дублировала бы приватную логику `PermissionService` — не делал. Комментарий в коде дописан (create: гейт `TWIN_CREATE`; widget read: гейта нет). *(Дополнение 2026-12-19: на widget read гейт появился — см. следующий раздел.)*

---

## Контроль merge-гейта — 2026-12-19, enum `mode` вместо флагов + гейт `FACE_VIEW` на face-контроллерах (по решению владельца)

Nikita, 2026-12-19: (1) добавить `@ProtectedBy` на все Face view-контроллеры — можно через общее право `FACE_VIEW`; (2) в backfill-миграции дать это право всем существующим группам пользователей; (3) отказаться от отдельных флагов редактируемости и видимости в пользу enum, чтобы не было конфликтов: `HIDDEN` — поле спрятано от пользователя на форме, но в нём есть preset, который надо отправить при создании; `EDITABLE` — поле доступно для редактирования, его тоже отправить при создании; `TRANSIENT` — поле с пресетом, не редактируется и не отправляется. Уточнение Nikita по ходу работы: **TRANSIENT рендерится** (read-only, с пресетом), но не отправляется — моя первая формулировка «не рендерится и не отправляется» была неверной, исправлена везде.

**Изменено (незакоммичено; `:twins-core:compileJava` — BUILD SUCCESSFUL после всех правок):**

| Файл | Правка |
|---|---|
| 15 face view-контроллеров (`FaceNB001Controller`, `FacePG001Controller`, `FacePG002Controller`, `FaceTC001Controller`, `FaceWT001Controller` … `FaceWT011Controller`) | Аннотация класса `@ProtectedBy({Permissions.FACE_MANAGE, Permissions.FACE_VIEW})` + импорты `ProtectedBy` / `Permissions` (тот же паттерн уровня класса, что у остальных ≈400 контроллеров проекта; `ProtectedByAspect` берёт аннотацию класса, когда её нет на методе) |
| `V1.4.406.02__TWINS-975_face_view_permission.sql` (новый, backlog) | Backfill `FACE_VIEW` (`00000000-0000-0004-0042-000000000003`) во все группы, существующие на момент миграции: домен / бизнес-аккаунт → `permission_grant_user_group` со схемой группы (схема бизнес-аккаунта, иначе схема домена) — та же строка, что пишет админ-API «edit group permissions», грант виден и отзываем оттуда; системная группа → `permission_grant_global`. Идемпотентно (`not exists` + `on conflict do nothing`), материализация — триггерами |
| `FaceWT001CreateFormService` | Удалён `permissionService.loadCurrentUserPermissions()` из `loadDraftTwin` и инъекция `PermissionService` (строка «нов.» таблицы выше): гейт каждого face-контроллера теперь сам грузит права (`ProtectedByAspect` → `PermissionService.loadUserPermissions`, идемпотентно) до маппинга — тот же механизм, что `@ProtectedBy(TWIN_CREATE)` на create. Javadoc `newDraftTwin` переписан |
| `FaceWT001CreateFormFieldMode` (новый enum) | `HIDDEN` / `EDITABLE` / `TRANSIENT` — javadoc по уточнённой семантике |
| `FaceWT001CreateFormFieldEntity` | `editable`, `visible` → `@Enumerated(STRING) mode` (колонка `mode`) |
| `FaceWT001CreateFormFieldDTOv1` | `editable`, `visible` → `mode` (`@Schema` описывает три значения и эффективный результат) |
| `FaceWT001CreateFormDTOv1` | `@Schema` поля `fields`: «…see mode of a field» |
| `FaceWT001CreateFormFieldService` | Новый `getCreateFormFieldMode(field)`: сконфигурированный `mode`, либо `TRANSIENT`, если `!isEditable(field)` (и для `EDITABLE`, и для `HIDDEN`). `isEditable` остался |
| `FaceWT001CreateFormFieldRestDTOMapper` | `map()`: `setMode(faceWT001CreateFormFieldService.getCreateFormFieldMode(src))`; javadoc класса |
| `V1.4.406.01__TWINS-972_wt001_create_form.sql` (backlog, правка на месте) | Колонки `editable` / `visible` → `mode varchar(255) default 'EDITABLE' not null`; комментарий |
| `ai/archive/plans/TWINS-975-plan.md` | D8 / D9 переписаны, новая D17, §4, §5, §6, §7 (правила 3, 5, 6, 8), §8, §9, §14 (notes 12–14 помечены, новая note 15) |
| `docs/architecture/twinfaces_core_architecture.md` | §6: предложение о гейте; §7, строка WT001: `editable`/`visible` → `mode` |

**Семантика `mode` (как в DTO):** `HIDDEN` — не рендерится, `presetValue` отправляется как есть; `EDITABLE` — инпут, отправляется значение (с префиллом пресетом); `TRANSIENT` — рендерится read-only с пресетом, не отправляется. В ответе `mode` **эффективный**: поле, которое текущий пользователь не имеет права редактировать (immutable, нет `edit_permission`, не пройдены action-правила CREATE — create-flow проверка `isEditable` на драфт-твине), приходит `TRANSIENT`, что бы ни было сконфигурировано. BE сам `mode` на create не навязывает (D11).

**Проверено:**

- Миграции 406.01 + 406.02 на scratch-копии локальной БД (`createdb -T twins twins_mig_check975`, `psql -v ON_ERROR_STOP=1 --single-transaction`, реальный exit code): обе — exit 0; колонка `mode varchar(255) default 'EDITABLE' NOT NULL`; 5 бизнес-групп получили schema-level гранты со схемой домена, `DOMAIN_ADMIN_VIEWER` — глобальный, `DOMAIN_ADMIN` уже имел `FACE_VIEW`; повторный прогон идемпотентен (7 строк грантов); `permissions_get` возвращает `FACE_VIEW` участнику бизнес-группы. Scratch-БД удалена. Комментарий миграции про bootstrap-группы уточнён после прогона (только текст).
- `:twins-core:compileJava` — BUILD SUCCESSFUL.
- Класс-уровень `@ProtectedBy` — преобладающий паттерн проекта, отдельный прогон для аспекта не делался.

**Что изменилось относительно раздела «D9 → вариант B'»:** следствие 1 («один флаг — две причины») закрыто enum'ом: поле без права теперь отличимо — оно `TRANSIENT`. Следствие 2 переформулировано: форма, где у пользователя нет прав ни на одно поле, приходит со всеми полями `mode = TRANSIENT`; правило FE «create UI ⇔ `createForms` непусто» всё равно предложит создание, которое нельзя завершить (по-прежнему нужен фильтр форм по праву создания класса — план §11).

**Варианты, выбранные мной (подтвердить):**

1. **Пара `{FACE_MANAGE, FACE_VIEW}`, а не `FACE_VIEW` alone, как было сформулировано.** `docs/conventions/permission_convention.md`: read-endpoint — `{X_MANAGE, X_VIEW}`, никогда один `VIEW`; так же на generic `FaceViewController`. Иначе администраторы, которые до сих пор проходили в face'ы по `FACE_MANAGE` (гейт `FaceMode.MANAGED`), без отдельного гранта `FACE_VIEW` потеряли бы их в user-zone. OR-семантика (`anyOf = true` по умолчанию).
2. **Таблица гранта — по scope группы** (schema-level для домен/БА, глобальный для системных), см. таблицу выше. Альтернатива — всем в `permission_grant_global`: проще, но грант не виден в админке прав группы и обходит схемы.
3. **Нет права ⇒ `TRANSIENT` также для `HIDDEN`.** Скрытый пресет поля, которое пользователь не может редактировать, create отклонил бы (`TWIN_FIELD_IMMUTABLE`); в `TRANSIENT` поле хотя бы видно read-only, и FE не отправляет. Альтернатива — для `HIDDEN` без права оставлять `HIDDEN` (поле невидимо, create падает на нём).

**Следствия гейта (требуют решения Nikita):**

1. **Пользователи без единой группы теряют все face'ы** (403 `NO_REQUIRED_PERMISSION` на всех 15 контроллерах) — backfill идёт по группам и их не покрывает. Локальная БД: 156 из 282 (110 `ACTIVE`, 46 `EMAIL_VERIFICATION_REQUIRED`); shared dev: 327 из 665 (313 `ACTIVE`, 14 `EMAIL_VERIFICATION_REQUIRED`); группы dev: 3 системные, 6 доменных, 0 групп бизнес-аккаунта. Варианты: персональные гранты (`permission_grant_user`), вступление в группу по умолчанию, либо принять (пользователи без группы — не полноценные пользователи системы).
2. **Состояние «видимо, заблокировано, пресет отправляется»** (`editable = false, visible = true`) больше не выражается: ближайшие — `TRANSIENT` (видимо, не отправляется) и `HIDDEN` (не видимо, отправляется). Если такое состояние реально нужно — нужен четвёртый элемент enum.
3. **Required-поле `TRANSIENT`** (по конфигу или по правам): значение не отправляется, сервер его не имеет → create падает с `TWIN_CLASS_FIELD_VALUE_REQUIRED` (STRICT) либо создаёт sketch (AUTO); форма для пользователя незавершаема. Нужно правило конфигурации / фильтр форм по правам.

**Не проверено:** прогон на копии dev после всех правок 2026-12-19 — её схема всё ещё содержит `editable` / `visible` в `face_wt001_create_form_field`, `ddl-auto=validate` упадёт до правки копии (`alter table … drop column editable, drop column visible, add column mode varchar(255) default 'EDITABLE' not null` — либо пересоздать копию); 403 у пользователя без группы; create с пресетами по новому контракту. Приложение не перезапускалось (последний прогон остановлен 2026-12-18).

---

## Решения владельца по трём вопросам — 2026-12-19, четвёртый режим `IMMUTABLE`

Nikita, 2026-12-19: (1) «пользователи без группы пусть теряют»; (2) «нужен еще четвертый элемент IMMUTABLE»; (3) required `TRANSIENT` — «нет, такое поле может быть автоматом заполнено через field initializer».

| # | Решение | Что сделано |
|---|---|---|
| 1 | Пользователи без единой группы теряют все face'ы — принято | Ничего; для них не делается ни персональных грантов, ни группы по умолчанию. План §14, note 15 |
| 2 | Четвёртый элемент enum — `IMMUTABLE`: рендерится read-only (заблокировано) с пресетом, **пресет отправляется** на create как есть | `FaceWT001CreateFormFieldMode.IMMUTABLE` (+ javadoc: отличие от флага `immutable` поля класса — тот делает поле нередактируемым для всех, такое поле приходит `TRANSIENT`); `@Schema` DTO; комментарий миграции 406.01; план (D8, D9, §4 правило «`mode` ∈ {HIDDEN, TRANSIENT, IMMUTABLE} ⇒ инициализатор задан», §5, §7 правила 5/6/8, note 15); докс §7. Код эффективного режима не менялся: условие `mode != TRANSIENT && !isEditable(field)` ⇒ `TRANSIENT` покрывает и `IMMUTABLE` |
| 3 | Required `TRANSIENT` — не проблема: на create **class-level** инициализатор заполняет каждое поле класса без значения | Ничего в коде; фильтр форм / правило конфигурации для этого случая не нужны. План §7, правило 8: required `TRANSIENT` без class-level инициализатора — ошибка конфигурации (STRICT → `TWIN_CLASS_FIELD_VALUE_REQUIRED`, AUTO → sketch) |

**FE-контракт для `IMMUTABLE`:** рендерить read-only с `presetValue`, отправлять `presetValue` на create (как `HIDDEN`, но видимо); в grouped mode значение группы подменяет пресет (правило 5). Нет права у пользователя → приходит `TRANSIENT`.

**Проверено:** `:twins-core:compileJava` — BUILD SUCCESSFUL. На копии dev не прогнано (см. предыдущий раздел). По трём вариантам, выбранным мной (пара `{FACE_MANAGE, FACE_VIEW}`, таблица гранта по scope группы, нет права ⇒ `TRANSIENT` для `HIDDEN`), возражений не было — считаю принятыми.

---

## Ревью каскадного создания (children cascade) — 2026-12-20, панель №2

**Скоуп:** два новых коммита поверх прошлого ревью — `abaa7c7cf` (каскадное создание: `parent_face_wt001_create_form_id` + children-вложение, зеркало NB001) и `32c47dfb0` (R100-переименование трёх backlog-миграций `V1.4.406.0X` → `V1.4.xxx.975.0X`). Дифф: 9 файлов, +160/−3.

**Состав панели:** ядро (Навигатор — модерация и верификация; Марина «Скальпель»; Игорь «Телескоп») + Дмитрий «Бин» (Java/Spring), Тимур «Индекс» (DBA), Даша «Компонент» (FE-контракт). Раунд 1 — пять независимых субагентов (параллельно); раунды 2–3 — общий контекст. Примечание инфраструктуры: первый запуск субагентов умер на API-ошибке модели (дефолт «main»), перезапуск с явной моделью успешен; веб-поиск у части экспертов был rate-limited (помечено в их позициях).

**Верификация среды:** `:twins-core:compileJava` SUCCESS; миграция scratch-проверена (цепочка/цикл/self-parent/идемпотентность); приложение с этими коммитами не запускалось; живого рендера каскада не было ни разу.

### Раунд 1 — сводка позиций

| Эксперт | Вердикт | Ядро позиции |
|---|---|---|
| Тимур | после правок | Миграция корректна/идемпотентна/single-tx; rename соответствует конвенции backlog и безопасен; race-окно в walk-триггере (то же у эталона NB001); walk без cap зависает на испорченных данных; именование триггера отклоняется от конвенции `{table}_{before\|after}_{op}_wrapper` |
| Игорь | после правок | Дерево-инвариант силами схемы (кэш конвертации отключён — и не нужен: один родитель, roots-запрос); loadKit идемпотентен (двойные load* = no-op); мёртвый `findByFaceWT001IdIn`; наш маппер передаёт mapperContext детям, а NB001 — НЕТ (баг эталона); walk-vs-ltree — оправданный YAGNI |
| Даша | после правок | **Главная находка:** FE-правило 9 (матчинг поле→child по классу) нереализуемо на данных ответа — twinClassField в дефолте HIDE, fieldTyper только в MANAGED за правом, DETAILED даёт linkId без резолва класса; `[]` vs null; createForms «все→корни» НЕ breaking (FE не потребитель); plain id — паритет NB001 |
| Дмитрий | после правок | SQL = 1+3I+H (батч по ветке, не N+1; худший случай ~3N); derived-запрос с `OrderByOrderAsc` проверен продом NB001; `Kit.emptyKit()` → `children: []`, не null — @Schema врёт; zero тестов; getVariants-мина (все формы — детям быть дважды в будущих админ-поисках); TOCTOU-гонка и DISABLE TRIGGER → SOE |
| Марина | после правок | Steel-man: 4 кандидата обвинений опровергнуты (склейка DTO, N+1, регресс нагрузки, тихая деградация без миграции). Предъявлено: race — единственный эшелон обороны с дырой, у NB001 цикл ловится ltree-инвариантом, у нас — не обнаружим ничем; «зеркало без гарантий эталона»; @Schema null обещан ложно; нет инварианта same-widget; validateEntity всегда true; children без show-режима |

### Раунд 2 — точки напряжения → разрешение

1. **Фикс гонки: advisory lock vs `select for update`.** Разрешено анализом Навигатора: наивный FOR UPDATE в walk НЕ закрывает сценарий A↔B (T1 лочит цепочку B, T2 — цепочку A, множества не пересекаются); рабочий row-lock вариант требует лочить обе строки в детерминированном порядке — больше кода. **Конвергенция: `pg_advisory_xact_lock(hashtext('face_wt001_create_form:parent'))`** в начале функции (одна строка, сериализация записей parent, contention на конфиг-таблице нулевой). У NB001 то же окно — общий follow-up.
2. **Depth guard: паритет vs страховка.** Игорь: унаследованная (задокументированная) failure-модель NB001, приемлемо. Тимур/Дмитрий/Марина: дешёвый второй эшелон. **Конвергенция:** счётчик итераций в walk-триггере (защита от зависания триггера на уже-цикличных данных) — сейчас, тем же backlog-файлом; depth guard в маппере — решение владельца (реальный сценарий его срабатывания — только среда без триггера: локальные копии применяют схему руками, `ddl-auto=validate` проверяет колонку, но не триггеры).
3. **Мёртвый `findByFaceWT001IdIn`: удалить vs строить оптимизацию.** **Конвергенция: удалить** (YAGNI; батчинг веток = паритет NB001, достаточен на конфиг-масштабе); загрузку поддерева одним SELECT + сборка в памяти — follow-up, если появятся глубокие каскады (ирония Дмитрия: оптимум требует ровно этого метода).
4. **`[]` vs null.** Факт подтверждён тремя экспертами независимо по коду (`loadKit` → `Kit.emptyKit()` у листа; `RestListDTOMapper` → `Collections.emptyList()`), живым прогоном не подтверждён. Направление правки — владелец; рекомендация панели: править @Schema (минимальный дифф, FE ещё не написан, единообразно с `fields`).

### Раунд 3 — решения владельца (спросить, не выбирать)

| # | Вопрос | Варианты | Рекомендация панели |
|---|---|---|---|
| D-A | **Контракт-дыра правила 9** (матчинг поле→child по классу): данных нет ни в одном доступном обычному пользователю режиме | (a) зафиксировать в §5/§7 обязательный `showFaceWT001CreateFormField2TwinClassFieldMode=DETAILED` + lookup linkId→класс на FE; (b) BE отдаёт готовую связку (поле→child form, или postpone link в descriptor-флоу) | (b): BE обязан знать связку для валидации §4; (a) — хрупкий round-trip и логика направлений линка на FE. Не блокер мержа; блокер FE-handoff |
| D-B | `children` у листа: `[]` (факт) vs обещанный null | править @Schema \| маппер отдаёт null для пустого кита | править @Schema |
| D-C | Advisory lock + cap итераций в walk-триггере | внести сейчас в backlog-файл \| follow-up | сейчас — файл ещё не выпущен, правка в одну строку каждая |
| D-D | Инвариант same-widget у parent | составной FK `(parent_id, face_wt001_id)` (+unique `(id, face_wt001_id)`) \| документированный паритет с NB001 | паритет + документация (валидация — в будущем admin CRUD, план §4); FK — если хочет жёстче |
| D-E | Children show-режим (`FaceWT001CreateForm2ChildrenMode.HIDE`) | ввести \| паритет NB001 (всегда рендерится) | паритет; режим — при реальной потребности (конвенция show-режимов здесь сознательно зеркалит эталон) |
| D-F | Depth guard в маппере (defense-in-depth против среды без триггера) | добавить (счётчик через MapperContext, ~5 строк) \| принять паритет | добавить как follow-up вместе с тестами; не блокер |

### Консолидированные находки

**Merge-гейт (до мержа, ~10 минут):**
1. Stale-ссылки «V1.4.406.03» → «V1.4.xxx.975.03» или имя триггера/тикет (рекомендация Игоря: не хардкодить версию — комментарий NB001 уже «сгнил» дважды): `FaceWT001CreateFormRestDTOMapper.java:54`, `FaceWT001CreateFormService.java:103`; план `ai/archive/plans/TWINS-975-plan.md` (шапка, D18).
2. @Schema `children`: убрать обещание «Null when the form opens no cascade forms» — фактически `[]` (направление — D-B).
3. Удалить мёртвый `findByFaceWT001IdIn` (`FaceWT001CreateFormRepository.java:13`).

**Релизный гейт (до переноса миграций из backlog / FE-handoff):**
4. Advisory lock + счётчик итераций в walk-триггере (D-C); заодно решение по именованию функции под конвенцию `{table}_{before}_{op}_wrapper` (Тимур; docs/conventions/db_trigger_functions_convention.md).
5. Живой прогон: `GET /private/face/wt001/{id}/v1` DETAILED с каскадом ≥2 уровней — рекурсия, `children: []` у листа, MANAGED-ветка детей. Ни один рендер каскада пока не исполнялся.
6. Решение D-A + фиксация в плане §5/§7/@Schema; FE-handoff: правило матчинга, «форма-ребёнок не видна корнем» (отдельная кнопка = вторая форма класса без родителя), семантика `[]`, формат значения (id твина строкой, §7 правило 7).
7. Решение D-D (same-widget).

**Follow-up (тикетами, продолжение нумерации):**
20. NB001: `FaceNB001MenuItemRestDTOMapper.java:43` — конвертация детей без mapperContext (потеря мод, дубли related objects); наш код корректнее эталона.
21. Cycle-safety NB001: то же race-окно в V1.4.400.03 — advisory lock по образцу 975.03.
22. Depth guard маппера (D-F) + children show-режим (D-E) — одним тикетом «каскадные конфиги: defensa-in-depth».
23. Тесты каскада: рекурсия/фильтрация детей по вариантам/roots-only — сейчас ноль (grep по core/src/test пуст).
24. `getVariants(faceWT001Id)` возвращает все формы: задокументировать или фильтровать корни в будущих админ-поисках (мина двойного появления детей).
25. Валидация parent в validateEntity (same-widget + link-field семантика D18) при появлении admin CRUD — не потерять (план §4).
26. Загрузка поддерева одним SELECT + сборка в памяти (если появятся виджеты с десятками каскадных форм).

### Quality Gates ✓

Все 5 экспертов высказались; Марина дала контраргументы (4 steel-man опровержения + 8 предъявлений); antipatterns пройдены каждым; рекомендации конкретны (файл:строка); риски имеют mitigation; ≥2 URL у каждого эксперта (часть поисков rate-limited — помечено); разногласия документированы и разрешены (Раунд 2, п.1–4) либо вынесены владельцу (D-A…D-F).

### Синтез

**Вердикт: МЕРДИТЬ ПОСЛЕ МЕЛКИХ ПРАВОК** (merge-гейт 1–3, ~10 минут) — единогласно. Архитектура здравая: паттерн NB001 1:1, дерево-инвариант силами схемы, осознанный YAGNI на ltree, идемпотентная миграция, соответствующая конвенции rename-схема. Код в одном месте корректнее эталона (mapperContext детям). Реальные проблемы — не в коде каскада, а вокруг него: (1) контракт правила 9 нереализуем на данных ответа (D-A — решение владельца, до FE-handoff); (2) единственный эшелон защиты от циклов имеет race-окно и не защищает среду без триггера (D-C/D-F); (3) ни одного живого прогона рендера.

**Топ-риски:** race → тихий цикл → SOE всего виджета (низкая вероятность, растёт с admin-API); FE строит логику на «children null ⇔ лист» (средняя — ломается на первом листе); первый runtime-запуск каскада (неизвестные сюрпризы — прецедент конструкторного цикла в этом же PR).

**Инсайты:** «зеркало эталона» без его гарантий — групповое мышление (Марина); кэш DTO отключён и не нужен (структурная невозможность дубля — Igor); мёртвый метод = упущенная оптимизация (Дмитрий); семантика ответа сузилась без ведома потребителей — но потребителей ещё нет (Даша/Марина).

---

## Решение владельца — 2026-12-20, каскад привязан к полю (redesign D18)

Nikita, 2026-12-20: «надо привязать к филду… не надо поле parent_face_wt001_create_form_id, а надо cascade_face_wt001_create_form_id в face_wt001_create_form_field… тут вообще не похоже на face_nb001_menu_item, я неправильный дал референс».

Полностью переработано (3-я ревизия D18): колонка `face_wt001_create_form_field.cascade_face_wt001_create_form_id` (FK NO ACTION), единственный вложенный `cascadeForm` (`@RenderedConfig`) в **FaceWT001CreateFormFieldDTOv1** — цепочка, не дерево (Nikita: «там ведь в каскаде только одна форма должна быть (или цепочка, но не дерево)»), plain id — в MANAGED-блоке поля; миграция `V1.4.xxx.975.03` переписана и переименована (`…_wt001_create_form_field_cascade.sql`), form-level объекты удаляются guarded-блоком.

| Пункт панели | Статус после redesign |
|---|---|
| **D-A** (контракт-дыра матчинга поле→форма) | **Закрыта решением владельца**: связка явная, FE не матчит ничего — вариант (b) панели через прямую привязку |
| Merge-гейт 1 (stale `V1.4.406.03`) | Закрыт: комментарии ссылаются на `V1.4.xxx.975.03` / имя триггера |
| Merge-гейт 2 (`[]` vs null) | Закрыт конструктивно: `cascadeForm` у поля, не привязанного к каскаду, = `null` (вложение ставится только при наличии валидной каскадной формы) — @Schema говорит правду |
| Merge-гейт 3 (мёртвый `findByFaceWT001IdIn`) | Закрыт: удалён (top-level = `findTopLevelByFaceWT001IdIn`, NOT EXISTS по ссылкам полей) |
| **D-C** (advisory lock + защита от зависания) | **Включено в новую миграцию** (рекомендация панели принята; снять — скажи): `pg_advisory_xact_lock` + recursive CTE с UNION (терминирует даже на уже-цикличных данных — сильнее прежнего walk) |
| Триггер-нейминг (конвенция `{table}_{before}_{op}_wrapper`) | Закрыт: `face_wt001_create_form_field_before_insert_wrapper` / `…_before_update_wrapper` |
| **D-F** (depth guard маппера) | Остался открытым (follow-up): рекурсия в `nestCascadeForms` завершается только инвариантом БД |
| **D-B/D-D/D-E** | Открыты; D-B потерял остроту (null теперь честный), D-D (same-widget) и D-E (children show-режим) — как было |

**Архитектурное следствие redesign:** вложение каскадной формы требует конвертации формы из field-маппера → конструкторский цикл двух мапперов (запускающий баг этого же PR, note 13a). Решение: вся рекурсия дерева осталась в `FaceWT001CreateFormRestDTOMapper.nestCascadeForms` (конвертит поля field-маппером, затем вкладывает каскадные формы в готовые field-DTO по id) — взаимная рекурсия в runtime, без цикла бинов.

**Проверено 2026-12-20:** `:twins-core:compileJava` SUCCESS; миграция на scratch (схема dev-копии + данные): цепь полей A→B→C ок, цикл C→A отвергнут (`cycle detected`), self-cascade отвергнут, top-level = только A, повторный прогон идемпотентен; leftover-ссылок на form-level каскад в коде нет. **Не проверено:** живой рендер (релизный гейт 5 остаётся), `children` в ответе реальным запросом.

---

## Ревью финального состояния перед мержем — 2026-12-20, панель №3

**Скоуп:** два новых коммита поверх панели №2 — `c96545253` (v4: цепочечная форма привязана к полю ЧЕРЕЗ форму, `face_wt001_create_form.chain_face_wt001_create_form_field_id`; все формы виджета одним запросом; `rootCreateForms`/`collectChainCreateForms` структурные виды; вложение `chainCreateForm` — рекурсивный `convert` форма-маппера через самого себя) + `d75b3f662` (вливание цепочечной миграции в `V1.4.xxx.975.01`, отдельный файл 975.03 удалён; правка `FaceWT001FilterService` — только переименование `loadRootFilters`→`collectRootFilters`). Дельта vs main = `8f0c25f46..HEAD`. Задача владельца: «досмотри правки, хочу забрать в main».

**Состав панели:** ядро (Навигатор — модерация и верификация; Марина «Скальпель»; Игорь «Телескоп») + Дмитрий «Бин» (Java/Spring), Тимур «Индекс» (DBA), Даша «Компонент» (FE-контракт). Раунд 1 — пять независимых субагентов; раунды 2–3 и синтез — общий контекст.

### Верификация среды (Навигатор, до панели)

- `:twins-core:compileJava` — SUCCESS (JDK 21).
- Stale-ссылок на старые ревизии (cascadeForm/nestCascadeForms/parent_face_wt001_create_form/V1.4.406/975.03/loadRootCreateForms/getTopLevelCreateForms) в Java-коде — нет.
- Scratch-прогон финальной коммитнутой миграции (клон локальной `twins`, PG17, ON_ERROR_STOP, single-tx): применение чисто; функциональные тесты триггера PASS — цепь A→B→C, top-level=только A, цикл/самозамыкание/cross-widget/дубль привязки отвергаются, unchain/re-chain ок; `mode varchar(255) default 'EDITABLE' NOT NULL` корректна; 975.02 идемпотентна.
- Повторный прогон 975.01 целиком падал на голом `ALTER … ADD CONSTRAINT` (:147) при обещании комментария «re-run as a whole» — см. правку ниже.

### Раунд 1 — позиции

| Эксперт | Вердикт | Ядро |
|---|---|---|
| Марина | после мелких правок (~40 мин) | Ложный комментарий миграции; docs drift втроём (план=v3, handoff=v4-с-фантомами, код=истина); единственный эшелон обороны рекурсии; Pre-Mortem 5 сценариев; настоятельно — живой запуск («это рационализирует усталость от четырёх ревью»); steel-man: 4 старых претензии сняты |
| Игорь | после правок (~полдня) | Bean-граф ацикличен (проверено); «молчаливая потеря цепочки» в `collectChainCreateForms` при конвертации формы вне виджетного пути (сегодня недостижимо, мина admin CRUD — идемпотентность делает пустую карту необратимой); кэш конвертации DTO пишется post-map → не терминирует циклы; межзапросный кэш сущностей = NONE (инвариант «cacheable» — форвардный); техдолг ~1.5–2 дня, в основном пронумерован |
| Дмитрий | после правок | Циклов бинов нет (архитектурное решение, не @Lazy-костыль); convert()-асимметрия компенсирована singleton-обёртками; N+1-shape ~2–4 SQL на цепочечную форму при готовом прецеденте батчинга (filters, FaceWT001RestDTOMapper:105-109) — follow-up; **щель триггера**: UPDATE `face_wt001_create_form_field.face_wt001_create_form_id` (перенос поля между формами) не под guard — цикл замыкается прямым SQL; живой старт в гейт «без обсуждений»; 2 unit-теста в гейт |
| Тимур | после одной правки (5 мин) | Миграция функционально безупречна (все сценарии подтверждены), стиль 1:1 с эталонами; 975.02 образцова (NOT EXISTS согласован с реальной уникальностью `permission_grant_user_group`); единственный реальный дефект — голый ALTER без гварда при обещании re-runnability; advisory-lock ключи/коллизии/дедлок — приемлемо |
| Даша | мерж НЕ блокирует | FE не потребитель; прошлая главная дыра (матчинг поле→форма) закрыта явной привязкой; `[]` vs null корректен; три уточнения @Schema (null-семантика chainCreateForm — «или вариант-правило не прошла»; «carries it» у fields; «would reject» vs «not enforced» у mode); Jackson NON_NULL (проверен во ВСЕХ профилях, вкл. базовый application.properties:67) — «null»-поля отсутствуют в JSON, для TS это undefined; полный FE-handoff = 12 разделов — до релиза |

### Раунд 2 — точки напряжения → разрешение

1. **Живой старт — merge-гейт или релизный?** Дмитрий/Игорь — гейт; Марина — «не блокер формально, но именно это рационализируется»; Даша/Тимур — не поднимали. Разрешение: runtime-путь вложения v4 не исполнялся ни разу, прецедент «компилируется ≠ стартует» в этом же PR, гейт-контроль 2026-12-19 тоже требовал перезапуск → **вопрос владельцу с рекомендацией «в merge-гейт»** (пересмотр решения 2026-12-20 — решать владельцу).
2. **Unit-тесты — гейт или follow-up?** Дмитрий — гейт (2 теста); Игорь — follow-up 23. → follow-up по умолчанию (паритет всех прошлых раундов; live-прогон покрывает класс интеграционных ошибок дешевле) — вопрос владельцу.
3. **Голый ALTER vs комментарий** — консенсус: DO-обёртка по `pg_constraint` (PG не имеет `ADD CONSTRAINT IF NOT EXISTS`), merge-гейт.
4. **N+1 цепочечных форм** — follow-up 26 (конфиг-масштаб, паритет NB001, фикс 2–3 строки по образцу фильтров).
5. **Щель триггера (перенос поля между формами)** — residual risk до follow-up: приложения-пути нет, admin CRUD нет, прямой SQL может и DISABLE TRIGGER. В follow-up 22.
6. **Docs sync** — единодушно до мержа: миграция-гвард, 3×@Schema, handoff-актуализация, план-header «superseded».

Опровергнуто в споре (steel-man): «старт упадёт на цикле бинов» (циклов нет — 2 независимых проверки); «кэшируемые сущности понесут request-данные» (кэш NONE, инвариант выдержан); «`[]` vs null врёт» (в v4 честный null); «975.02 не идемпотентна».

### Раунд 3 — решения владельца (2026-12-20, спросили — не выбирали за него)

| # | Вопрос | Решение Nikita |
|---|---|---|
| 1 | Живой прогон (старт + DETAILED с цепочкой) | **Да, до мержа** (merge-гейт) |
| 2 | Внести 4 merge-гейт правки | **Да, все четыре** |
| 3 | Unit-тесты collectChain/nestChain | **Follow-up №23** |

### Внесённые правки (2026-12-20, до прогона; `compileJava` SUCCESS после)

| Файл | Правка |
|---|---|
| `V1.4.xxx.975.01__…create_form.sql` | `ALTER … ADD CONSTRAINT` обёрнут в DO-блок с проверкой `pg_constraint` — файл снова честно re-runnable целиком (подтверждено scratch: свежее применение exit 0, полный повтор exit 0, констрейнт ровно один) |
| `FaceWT001CreateFormFieldDTOv1` | `mode`: «a value sent for such a field would be rejected…» / «the server does not enforce the mode on create»; `chainCreateForm`: «Null when the field has no chain form bound **or the bound form's variant rule is not valid for the twin**» |
| `FaceWT001CreateFormDTOv1` | `fields`: «…carries it as its chainCreateForm, **except when the bound form's variant rule is not valid for the twin (then chainCreateForm is null)**» |
| `ai/archive/handoff/TWINS-975-handoff.md` | «uncommitted working tree» → коммиты c96545253+d75b3f662; `loadRootCreateForms`→`collectRootCreateForms`; `getTopLevelCreateForms(config)`→`config.getRootCreateForms()` |
| `ai/archive/plans/TWINS-975-plan.md` | Header «PARTIALLY SUPERSEDED»: цепочечная часть описывает v3, текущая правда — handoff + код |

### Живой прогон (merge-гейт владельца) — 2026-12-20, ПРОЙДЕН

Подготовка: клон `twins_dev_copy_20261218` → `twins_dev_copy_20261220`; догон схемой main (потребовались `V1.4.412.01` TWINS-976 из migration/ и backlog `V1.4.xxx.977.01` TWINS-977 — копия от 2026-12-18 старше main; первый старт упал на `missing column counter_aggregate`); drop старых таблиц форм → консолидированные `975.01`+`975.02` (обе exit 0; FACE_VIEW у 9 групп). Фикстура (SQL): виджет face `040bdc99-…` (конфиг-строка `e215b136-…`, класс TASK `7c027b60-…`), формы `10000000-…-000a/b/c`: A top-level с 5 полями (price EDITABLE; reportRequired TRANSIENT + инициализатор 5304 `"value"=>"true"`; progress HIDDEN; childCount IMMUTABLE→эффективный TRANSIENT; team EDITABLE — якорь цепи), B chained на A.team, C chained на B.team. Аутентификация: заголовок `AuthToken: <userId>[,<businessAccountId>]` + `DomainId` (Stub IdP; **заголовок `UserId` без `AuthToken` падает** — `@Cacheable(key='#authToken')` на `IdentityProviderService.resolveAuthTokenMetaData` не переживает null-ключ); режимы — параметры `showFaceMode=DETAILED|MANAGED`, `showFaceWT001CreateFormCollectionMode=SHOW`.

Результаты:
- **Старт**: готовность ~80 с (Jetty 8080). «Компилируется ≠ стартует» — снято: v4 стартует.
- **DETAILED** (wizzard_owner, есть права на поля; 200, 7.3 КБ, ~0.6 с cold): `createForms` = 1 (только корень A); A.fields = 5; `team.chainCreateForm` = B; `B.team.chainCreateForm` = C; C — leaf (`chainCreateForm` отсутствует). Эффективные mode верны: price/team EDITABLE, reportRequired TRANSIENT с `presetValue "true"`, progress HIDDEN, childCount TRANSIENT (класс-immutable бьёт конфиг-IMMUTABLE — ровно как в javadoc enum). `relatedObjects` пуст (режим полей HIDE по умолчанию). Рекурсия глубины 3 терминирует на leaf.
- **MANAGED** (infra.admin.faces+owner1, FACE_MANAGE глобально, прав на поля нет; 200, 9.9 КБ, ~0.11 с): `faceWT001Id` и `chainFaceWT001CreateFormFieldId` замаплены (у B → `…a5`, у C → `…b1`), `fieldInitializerFeaturerId` 5304 виден; все mode TRANSIENT (нет прав на поля — честная эффективная семантика; тот же класс пользователя, что «Owner Aleksey» в гейт-контроле 2026-12-19).
- Приложение остановлено после прогона.

### Merge-гейт — финальный статус

| # | Пункт | Статус |
|---|---|---|
| 1 | Stale-ссылки (панель №2, гейт 1) | ✓ закрыт (grep чист; подтверждено панелью №3) |
| 2 | @Schema null-семантика (гейт 2 + находки Даши) | ✓ закрыт (правки внесены) |
| 3 | Мёртвый `findByFaceWT001IdIn` (гейт 3) | ✓ закрыт (метод реюзается как all-forms запрос) |
| 4 | Миграция re-runnability (Тимур/Марина) | ✓ закрыт (DO-гвард; scratch: повтор exit 0) |
| 5 | Docs sync (handoff/план/@Schema) | ✓ закрыт минимально (header superseded + актуализация; полный перепис плана — follow-up 19) |
| 6 | Живой старт + рендер цепочки (решение владельца) | ✓ ПРОЙДЕН (см. выше) |

**Вердикт панели №3: МЕРДИТЬ.** Все merge-гейты закрыты с подтверждением; живой рендер цепочки глубины 3 исполнен и соответствует контракту. Единогласно (5/5 «после правок» → правки внесены и проверены).

### Релизный гейт (до переноса миграций из backlog / FE-handoff) — обновлённый

1. Порядок деплоя: погасить старые узлы → миграции (нумерация ≥ max(main) на момент переноса) → деплой. Pre-flight + снапшот `face_wt001 (id, show_create_button, modal_face_id)` — как раньше.
2. Полный FE-handoff (12 разделов по списку Даши): режимы/параметры (`showFaceMode`, `showFaceWT001CreateFormCollectionMode` — DETAILED/MANAGED only), словарь show*-режимов, related objects, семантика mode (эффективный TRANSIENT; IMMUTABLE vs класс-immutable), справочник форматов presetValue (CSV мультизначений, `""` для attachment), цепочка (конец = отсутствие `chainCreateForm`; вариант-зависимость от twin-контекста; FE depth-cap ~10 как страховка), create-вызов, **null vs undefined при NON_NULL**, MANAGED-поля, известные дыры (required+TRANSIENT незавершаемость; «почему поле серое» неразрешима на FE), i18n fallback, регенерация TS-DTO.
3. Migration note для владельца/поддержки: после применения 975.01 create UI исчезает у ВСЕХ WT001, пока не настроены формы (createForms пуст ⇒ нет кнопки); конфиги со скрытой кнопкой теряют `modal_face_id` — решение D4/D5, зафиксировать в релизных заметках.
4. Dev-копии: локальные копии старше main требуют догоняющих миграций (V1.4.412.01 + backlog 977.01 + консолидированная 975.01 с drop старых таблиц форм) — рецепт в этом протоколе.

### Follow-up (тикетами; обновление нумерации)

- 22 (расширен): depth guard маппера (D-F) + **guard на UPDATE `face_wt001_create_form_field.face_wt001_create_form_id`** (перенос поля между формами замыкает цикл в обход walk — щель найдена Дмитрием) + log.warn в `collectChainCreateForms` при форме вне виджетного пути (сегодня молчаливая пустая карта).
- 23 (расширен): unit-тесты `collectChainCreateForms` (сиблинги/идемпотентность/пустой-виджет) и `nestChainCreateForms` (null-in→null-out, рекурсия, вариант-фильтр цепочки) — решение владельца: follow-up.
- 26: батчинг loadFields цепочечных форм в `beforeCollectionConversion` виджет-маппера по образцу фильтров (2–3 строки).
- 19 (расширен): полный перепис плана wt001-create-forms.md под v4 (сейчас header-superseded).
- Прежние 10–21, 24–25 без изменений.

### Quality Gates ✓

Все 5 экспертов высказались; Марина дала контраргументы (Pre-Mortem 5 сценариев + снятие 4 опровергнутых); antipatterns пройдены каждым; рекомендации конкретны (файл:строка); риски с mitigation; ≥2 URL у каждого (часть поисков rate-limited — помечено в позициях); разногласия разрешены (Раунд 2, п.1–6) либо вынесены владельцу (Раунд 3) и решены им.

### Синтез

**Вердикт: МЕРДИТЬ В MAIN** — после внесённых правок и пройденного живого прогона все возражения панели исчерпаны. v4 — лучшая из четырёх ревизий: ацикличные бины, один запрос на все формы виджета, зеркалирование filters-паттерна TWINS-977, БД-инвариант сильнее эталона NB001 (advisory lock + UNION-CTE + same-widget + partial unique), живой рендер цепочки глубины 3 соответствует контракту (моды, пресеты, MANAGED-поля, терминация).

**Топ-риски после мержа (все — релизного эшелона):** (1) race-окно и щель переноса поля в триггере — тихий цикл → SOE (низкая, растёт с admin-API; follow-up 21/22); (2) FE построен по неполному handoff — часы на «дока врёт» (высокая до написания полного FE-handoff); (3) миграционное поведение пользователей (кнопка Create исчезает до настройки форм) не зафиксировано в релизных заметках (высокая, дёшево закрывается).

**Инсайты:** «зеркало эталона» без его гарантий лечится превышением эталона (same-widget + advisory lock у нас есть, у NB001 нет); четвёртый раунд ревью — правильное место для проверки того, что предыдущие три раунда не «замылили» (docs drift нашли только на четвёртом); «компилируется ≠ стартует» снято живым прогоном, но прогон сам вскрыл три инфраструктурных факта (копии старее main, AuthToken-формат, show-префикс параметров) — все задокументированы здесь.
