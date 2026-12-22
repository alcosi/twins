# Протокол экспертной панели — code review TWINS-965 (work log APIs)

**Дата:** 2026-12-10
**Задача:** Code review ветки TWINS-965 перед мержем в main (work log APIs: переименование twin_work→worklog, 10 эндпоинтов /private/worklog/*, deny-by-default WORKLOG_ADD_ALIEN, comment-style action machinery, configured search 64/65, twin.worklog_total триггеры)
**Тип:** Код-ревью
**Вердикт:** **MERGE с must-fixes** (единственный блокирующий пункт — doc-level; детали ниже)

> Примечание о формате: инфраструктура сабагентов недоступна (ошибка модели), панель проведена в основном контексте с дисциплиной роли — каждый проход строго по своему чек-листу до сведения позиций. Все находки верифицированы чтением кода/миграций и точечными grep/git show против main.

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор
- **Марина «Скальпель»** — критик / Devil's Advocate
- **Игорь «Телескоп»** — системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring — *подключён: ядро изменений — сервисы/mappers/DTO*
- **Тимур «Индекс»** — DBA — *подключён: 6 миграций, триггеры-счётчики, слоты i18n/featurer*
- **Олег «Замок»** — Security — *подключён: новая permission-модель, deny-by-default action, alien-логирование*
- **Виктор «Секундомер»** — Performance — *подключён: батч-паттерны, триггер contention, N+1*

## Исследовательская база

- `Temp/twins965_review_diff.txt` — полный diff main...HEAD (5479 строк, прочитан целиком)
- `ai/archive/plans/TWINS-965-plan.md` — план фичи (intent-vs-implementation расхождений не найдено)
- Точечные верификации против main и released-миграций (перечислены в раундах)
- Веб-источники не использовались; оценки вне кода помечены «⚠️ экспертное мнение»

---

## Раунд 1 — Разведка (независимые позиции)

### Дмитрий «Бин» (Java)
**Позиция:** Качественная реализация по канонам платформы; найден один doc-дрейф и два унаследованных нита.

**Найденное:**
- ✅ `WorklogService` — эталонная форма: `EntitySecureFindServiceImpl`, `@Transactional(rollbackFor = Throwable.class)` на всех write, `validateEntity`, `loadTwin`/`loadUsers` через базовый `load(...)` (один `findEntitiesSafe` на обе user-связи — `WorklogService.java:204-208`), `deleteWorklogs` не делает двойной загрузки (`WorklogService.java:141-144`).
- ✅ Перезапись `TwinActionService.loadActions` (модель restriction-map → allow-by-default + CUT): инверсия чистая, `isActionConfigured` = permission-kit OR validator-kit; молчаливый deny для несконфигурированного deny-by-default (без утечки reason) — покрыто тестами.
- **MINOR m1 — doc-дрейф:** `WorklogCreateDTOv1.java:35` и `WorklogUpdateDTOv1.java:34` — Swagger: «requires WORKLOG_MANAGE permission», но код (`WorklogService.checkAlienLoggingAllowed`, 153–160) принимает ЛИБО `WORKLOG_MANAGE`, ЛИБО twin action `WORKLOG_ADD_ALIEN`. Документация врёт про второй путь — клиент не узнает о нем из OpenAPI.
- **MINOR m2:** `WorklogActionService.java:74` — raw `Collections.EMPTY_SET` (унаследовано из `CommentActionService.java:66`). Лечится при ближайшем касании.
- **Проверено — НЕ баг:** классификация self/alien в `loadWorklogActions(Collection)` (`WorklogActionService.java:204-207`, else-if) корректна для смешанных батчей: ветки ключуются по разным null-полям китов, во время классификации киты не мутируются, self- и alien-наборы заполняются независимо.
- ✅ Тесты: 3 новых класса (716 строк: `TwinActionServiceDefaultAllowTest` — 6 сценариев deny-by-default, `WorklogActionServiceTest` — 8, `WorklogServiceTest` — 14) + расширение `ConfiguredSearchServiceNarrowingTest` + актуализированы 2 `LoadActions*Test` (`removeIf(!isDefaultAllow)`).

**Ключевой вопрос:** кому и когда поднимать comment-style action machinery в базу (третий потребитель)?

### Тимур «Индекс» (DBA)
**Позиция:** Миграции аккуратны и проверяемы; все рискованные места верифицированы — чисто.

**Верификации (grep/git show против released):**
- ✅ **DROP twin_work (.01) безопасен:** таблица создана в released `V1.3.98.01__TWINS_init.sql:2990-2996`, секция данных пуста; на main существуют только `TwinWorkEntity`/`TwinWorkRepository` с **нулевыми** потребителями — приложению нечем писать в таблицу.
- ✅ **Триггеры (.02):** `UPDATE OF minutes_spent, twin_id` корректно пропускает правки description/logged_at; переезд между твинами пересчитывает ОБА (`OLD`+`NEW`, .02:42-44); каскадное удаление twина → per-row recount по уже удалённой строке = no-op без ошибки.
- ✅ **Rename TIME_TRACK→WORKLOG_ADD (.03):** все 5 FK на `twin_action` имеют `ON UPDATE CASCADE` (init:7645, init:7661, `V1.3.401.03:30`, `V1.4.316.01:73-75`, `V1.4.343.01:104-106`); `init:4036` засеивает TIME_TRACK → UPDATE всегда находит строку и на свежих, и на старых БД; i18n-слот 044 переименован in-place.
- ✅ **i18n слот 055 (.05)** — свободен; известная мина 047 не затронута; комментарий в миграции явно документирует shared-block дисциплину.
- ✅ **Configured search (.06)** — структурный клон `V1.4.394.03` (comment): те же FK-стили, те же индексы по каждому FK; takeover featurer 1401 с полным сбросом колонок (`featurer_type_id` включительно) — по конвенции.
- **MINOR m3:** строки 1402-1404 остаются dangling уже под типом 14 «WorklogSorter» (бывш. WidgetAccessor) — видны в админке как пустые сортеры. Принято осознанно, отложено на widget-cleanup тикет (задокументировано в комментарии миграции).
- **MAJOR-low M2 (перф, см. Виктор):** recount вместо delta — осознанный self-healing tradeoff, совпадает с `twin_class_direct_children_counters_update`.
- ✅ Backlog-позиция миграций — установленный процесс релиза, НЕ блокер ревью.

### Олег «Замок» (Security)
**Позиция:** Модель доступа когерентна и протестирована; одна платформенная (не новая) дыра зафиксирована.

- ✅ **Deny-by-default WORKLOG_ADD_ALIEN:** без конфигурации на классе — действие молчаливово отсутствует (нет reason → нет information disclosure о чужой конфигурации); с конфигурацией — стандартные permission/validator проверки с reason. Тест `notConfigured_silentlyDenied...` покрывает.
- ✅ **WORKLOG_MANAGE не обходит** worklog EDIT/DELETE (locked decision, тест `managePermission_doesNotBypass_alienDeniedOnEmptyConfig`); MANAGE обходит только alien-logging на create/reassign — задокументированная админ-конвенция.
- ✅ Целевые пользователи валидируются на существование даже при MANAGE (`userService.findEntitiesSafe` до permission-байпаса) — нет логирования на призрачных юзеров.
- **MAJOR-low M1 — view-by-id без twin-access:** `/private/worklog/{id}/v1` (`WorklogViewController.java:57`) → `findEntitySafe` → `isEntityReadDenied → false` (`WorklogService.java:221-224`): прямой чтение по ID не проверяет доступ к тину/домену, тогда как search-путь защищён (`checkTwinAccess` через `twinSpecOnly`-join в `WorklogSearchService`). **НО:** идентично существующему `CommentViewController.java:55` + `CommentService.java:222-224` — платформенный pre-existing паттерн, НЕ регрессия этого PR. Требует платформенного тикета на оба домена сразу.
- ✅ Логирование без PII, `logShort/logNormal` конвенция соблюдена.

### Виктор «Секундомер» (Performance)
**Позиция:** Батч-дисциплина образцовая; один масштабный follow-up по триггеру.

- ✅ N+1 отсутствует: `findEntitiesSafe`-батчи везде, `Kit`-группировки, `beforeCollectionConversion` в mapper, групповой mapper с батченными загрузками, `loadUsers` — один вызов на обе user-связи.
- **MAJOR-low M2 — hot-row recount:** `twin_worklog_total_update` делает `SUM(...)` + `UPDATE twin` **на каждую изменённую строку**: батч из K записей в один твин = K recount'ов одной и той же строки ти­на; параллельные транзакции по одному тину сериализуются на hot row. На текущей шкале приемлемо (self-healing выбран сознательно), но при массовых импортах станет узким местом. Follow-up: statement-level trigger или delta-update (`SET worklog_total = worklog_total ± delta`) с периодическим self-heal.
- ✅ `UPDATE OF`-лист триггера — правильная микрооптимизация (правки описания не триггерят пересчёт).
- ✅ Сортировки по twinName/userName идут через SpecOnly-join'ы; FK-индексы на месте.

### Марина «Скальпель» (критик)
**Позиция:** Контраргументы к «слишком гладкому» ревью:
1. «Почему recount, а не delta?» — ответ принят: self-healing, конвенция платформы; но зафиксировать долг по масштабированию (M2).
2. «Почему копия `CommentActionService`, а не подъём в базу?» — у работы семантическая дельта (владелец = `authorUserId`, а не создатель комментария; MANAGE-семантика другая). Немедленное обобщение рискованно; вторая инстанция паттерна допустима, **третья — обязана идти в базу** (иначе получим семейство копий).
3. «Перезапись `loadActions` трогает общий горячий путь» — риск_contained: 3 тестовых класса актуализированы, поведение allow-by-default действий не изменилось (проверено ожиданиями в старых тестах).
4. m1 (doc-дрейф) — именно та «ложь в документации», которая стоит часа дебага клиенту: чинить до мержа.

### Игорь «Телескоп» (аналитик)
**Позиция:** Фича симметрична comment-домену end-to-end (API + счётчик + action machinery + configured search) — архитектурная когерентность высокая.

- `TwinAction.defaultAllow` — минимальное расширение модели действий; семантика задокументирована в комментарии миграции .05.
- Configured search: 7-й домен на фреймворке; `DateRange`-narrowing добавлен в базу (правильно — не в worklog-специфику).
- Скопированная связка migration+entity+service для worklog_search повторяет прецедент дословно — повторяемость фреймворка работает.
- Open question (не блокер): у worklog нет структурного scoping по тину в search (twinId — просто фильтр) — консистентно с comment.

### Точки напряжения (Навигатор)
1. **M1 view-by-id доступ:** Олег — «чинить сейчас»; Марина/Дмитрий — «платформенная конвенция, comment идентичен». 
2. **M2 recount vs delta:** Виктор — «follow-up оптимизация»; Тимур — «защищаю конвенцию self-healing».
3. **Копия vs базовый подъём action machinery:** Марина подняла; Дмитрий — «вторая инстанция допустима».

---

## Раунд 2 — Столкновение

**1. View-by-id (M1).**
**Олег:** Прямой read по ID через домены — это OWASP Broken Access Control; то, что comment делает так же, делает дыру шире, а не легитимнее.
**Дмитрий:** Согласен с диагнозом, не с лечением: чинить только worklog = расхождение с comment в ту же секунду; правильный фикс — общий механизм в `EntitySecureFindServiceImpl`/сервисном слое для twin-child сущностей, одним тикетом на оба домена.
**Марина:** Плюс: UUID non-guessable (uuid v4) частично смягчает перебор, но не авторизованный перехват ID.
**Итог (консенсус):** платформенный follow-up тикет «twin-access check on child-entity view-by-id: worklog + comment»; PR не блокирует. *(⚠️ экспертное мнение: смягчение через non-guessable UUID не является защитой.)*

**2. Recount vs delta (M2).**
**Виктор:** K recount'ов на батч — это O(K × кардинальность worklog тина) работы в транзакции; при импорте 1000 строк в один твин — 1000 SUM-проходов.
**Тимур:** SUM идёт по индексу `worklog_twin_id_index` — быстрый; сериализация на одной строке — ожидаемая цена консистентного счётчика; отказ от self-healing = риск дрейфа, который дороже.
**Итог (консенсус):** оставить как есть (конвенция), оформить follow-up: delta-update для INSERT/DELETE + recount только для UPDATE-аномалий, либо statement-level trigger. Критерий запуска: массовые логирования/импорты.

**3. Копия vs база.**
**Марина:** Правило пользователя: фиксить в базе, а не локально.
**Дмитрий:** Различия: владелец (authorUserId vs creator), MANAGE-семантика, набор действий. Преждевременная генерализация сейчас даст неверную абстракцию. 
**Итог (консенсус):** вторая инстанция допустима; фикс-правило активируется на третьем потребителе — записать в follow-ups.

---

## Раунд 3 — Углубление (риск общего пути TwinActionService)

Единственный оставшийся системный риск — перезапись `loadActions`, на которой висят все пользователи `twin.getActions()`.
Верифицировано по тестам и коду: (а) для allow-by-default действий поведение идентично старому (ожидания старых тестов прошли с заменой `EnumSet.allOf().size()` → set с `removeIf(!isDefaultAllow)`); (б) deny-by-default отсутствующий в конфиге → тихое отсутствие действия, `actionsRestricted` не трогается — потребители reason-механики не видят фантомных причин; (в) конфигурация «на другое действие» не открывает WORKLOG_ADD_ALIEN (тест `configuredForOtherAction_only_denied`). Риск принят: **низкий**.

---

## Quality Gates ✓

- [x] Все эксперты высказались (7/7)
- [x] Марина предъявила контраргументы: recount-vs-delta, копия-вместо-базы, риск общего пути
- [x] Антипаттерны проверены по чек-листам профилей: найдено 0 BLOCKER, 2 MAJOR-low (оба follow-up), 3 MINOR
- [x] Рекомендации конкретны (файл:строка, механика фикса)
- [x] Риски с mitigation
- [x] Разногласия документированы (3 точки, все разрешены)
- [~] Веб-источники: 0 URL — ревью полностью опирается на кодовую базу и git-историю; внешних утверждений без верификации нет

---

## Найденные проблемы в коде

| # | Severity | Файл:строка | Проблема | Действие |
|---|----------|-------------|----------|----------|
| m1 | **MINOR (must-fix до мержа)** | `WorklogCreateDTOv1.java:35`, `WorklogUpdateDTOv1.java:34` | Swagger-описание userId упоминает только WORKLOG_MANAGE, опуская путь через WORKLOG_ADD_ALIEN | Поправить текст двух аннотаций |
| M1 | MAJOR-low (follow-up, не блокер) | `WorklogViewController.java:57` + `WorklogService.java:221-224` | View-by-id без twin-access проверки; идентично существующему comment-паттерну — платформенная дыра, не регрессия PR | Отдельный тикет на оба домена |
| M2 | MAJOR-low (follow-up) | `V1.4.xxx.965.02` (триггеры) | Per-row recount счётчика: K строк в один твин = K SUM+UPDATE одной строки; hot-row сериализация | Delta/statement-level trigger при появлении массовых записей |
| m2 | MINOR | `WorklogActionService.java:74` | Raw `Collections.EMPTY_SET` (унаследовано из comment) | При ближайшем касании |
| m3 | MINOR | `.06` / featurer 1402-1404 | Dangling WidgetAccessor-строки под новым типом 14 | Widget-cleanup тикет (уже запланирован) |

## Синтез

### Ключевые выводы
1. Реализация конвенционна и симметрична comment-домену; все рискованные миграционные места (DROP, rename по каскадам, слоты) верифицированы фактами из git/миграций.
2. Deny-by-default модель безопасности WORKLOG_ADD_ALIEN корректна и покрыта тестами; MANAGE-семантика задокументирована и протестирована.
3. Найден один must-fix (doc-дрейф в Swagger) и четыре follow-up; блокирующих проблем кода нет.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Поддержка |
|---|-------------|-----------|-------------|-----------|
| 1 | Исправить Swagger userId в Create/Update DTO (упомянуть WORKLOG_ADD_ALIEN) | **Must-fix до мержа** | Документация скрывает легальный путь API | Дмитрий, Марина, Олег |
| 2 | Платформенный тикет: twin-access check на view-by-id для child-сущностей (worklog + comment) | Высокий | Pre-existing OWASP-дыра, PR её реплицирует | Олег, Дмитрий |
| 3 | Follow-up: delta-update счётчика worklog_total при массовом логировании | Средний | Hot-row contention на импортах | Виктор, Тимур |
| 4 | Поднять comment-style action machinery в базу при третьем потребителе | Средний | Правило fix-at-base | Марина, Дмитрий |
| 5 | Widget-cleanup: featurer 1402-1404 | Низкий | Админ-гигиена | Тимур |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|------|------------|---------|------------|----------|
| View-by-id кросс-доменное чтение (M1) | Средняя | Утечка трудозаписей между доменами при знании ID | Платформенный тикет; UUID non-guessable частично смягчает | BE-команда |
| Hot-row на массовых логированиях (M2) | Низкая (текущая шкала) | Деградация батчей/импортов | Delta-trigger follow-up | DBA |
| Дрейф копии action machinery от comment-оригинала | Средняя (время) | Двойное сопровождение | Базовый подъём на 3-м потребителе | Java-команда |

### Инсайты
- `twin_work` существовал в released-схеме 4 года как мёртвая таблица (ноль потребителей на main) — DROP без backfill обоснован и задокументирован в миграции.
- Слот 047 i18n-блока (двойное назначение, известная мина) обойдён; 055 занят этим PR — следующий свободный 056.

### Нерешённые разногласия
Нет — все три точки напряжения закрыты консенсусом (follow-up, не блокеры).

---

## Финальные позиции экспертов

- **Дмитрий «Бин»:** MERGE после правки двух Swagger-строк; код канонический, тесты существенные.
- **Тимур «Индекс»:** MERGE; миграции проверены до последнего FK, рискованных остатков нет.
- **Олег «Замок»:** MERGE с must-fix m1; M1 — платформенный долг, требую тикет.
- **Виктор «Секундомер»:** MERGE; M2 беру на контроль как масштабный follow-up.
- **Марина «Скальпель»:** MERGE с must-fix; панель не прошла бы вхолостую — doc-дрейф пойман именно критикой.
- **Игорь «Телескоп»:** MERGE; архитектурная симметрия с comment сохранена, фреймворк configured search масштабируется чисто.

## Итог

**MERGE с must-fixes:** до мержа — правка Swagger-описаний `userId` в `WorklogCreateDTOv1`/`WorklogUpdateDTOv1` (2 строки). Остальное — follow-up тикеты, перечисленные выше.

---

## Post-scriptum: применение находок (2026-12-10, по запросу автора «давай и M1 M2»)

Все три пункта применены в рабочем дереве (нестейджено на момент записи, см. git):

**m1 — Swagger doc-дрейф (must-fix):** `WorklogCreateDTOv1.userId` и `WorklogUpdateDTOv1.userId` теперь описывают оба пути: WORKLOG_MANAGE **или** WORKLOG_ADD_ALIEN twin action (granted on the twin's class), у Create добавлено «defaults to the current user».

**M1 — twin-access на view-by-id (оба домена):**
- База (cambium, zero-change для остальных потребителей): `EntitySecureFindServiceImpl.findEntities` вызывает новый пустой хук `beforeReadPermissionCheck(kit)` перед per-entity циклом проверки — батч-шов для предзагрузки связей.
- `WorklogService`/`CommentService`: `isEntityReadDenied` = `loadTwin(entity); return false;` — делегирование каноническому twin-чеку: `loadTwin` идёт через `TwinService.findEntitiesSafe` (ifDeniedThrows), который выполняет `TwinService.isEntityReadDenied` (домен / DOMAIN_TWINS_VIEW_ALL / business-account / user ownership — тот же стандарт, что у twin view-by-id) и бросает исключение при отказе. Плюс override `beforeReadPermissionCheck` → батч-загрузка твинов (1 запрос на коллекцию вместо N+1).
- Затрагивает view/update/delete обоих доменов (defense in depth); search-пути не менялись (спеки). Прецедент платформы: `HistoryService.isEntityReadDenied` (loadTwin + проверка домена твина).
- Тесты: `WorklogServiceTest.ReadAccess` — 3 новых (denied twin → throw; readable → возврат с загруженным твином; батч-преварительная загрузка одним вызовом). Полный unit-сьют: падающие классы идентичны HEAD (10 базовых, 0 новых регрессий).

**M2 — statement-level триггеры счётчика:** `V1.4.xxx.965.02` переписана: row-level → `FOR EACH STATEMENT` с `REFERENCING NEW/OLD TABLE`. Один statement, K строк, T твинов → **один** recount на каждый distinct twin вместо K. Ограничение PG (transition tables несовместимы с `UPDATE OF col-list`) обойдено: гарда «существенных» изменений (`minutes_spent IS DISTINCT FROM o.minutes_spent OR twin_id IS DISTINCT FROM o.twin_id`, join по id) перенесена в тело update-wrapper'а — правки description/logged_at и no-op записи не пересчитывают. Оговорка семантики: no-op-ремонт счётчика через `SET minutes_spent = minutes_spent` больше не работает — ручной ремонт: `SELECT twin_worklog_total_update(twin_id)`. Верифицировано на локальном PG (PG 17) в откатываемой транзакции, 8/8 сценариев: multi-insert, description-skip, minutes-update, twin-move (обе стороны), delete, self-heal на реальном изменении, счётчики срабатываний на statement (insert 1×2 / move 1×2 / no-op 1×0 / descr 1×0), консистентность тоталов, каскадное удаление твина без ошибок. Локальная БД миграцию не применяла (history до 1.3.79.x) — конфликтов чексумм нет.

---
*Протокол сгенерирован навыком «Экспертная панель»*
