# PR-TWINS-957 — Экспертная панель: code review ветки TWINS-957

- **Дата:** 2026-12-01
- **Задача:** code review ветки TWINS-957 на предмет merge в main
- **Материал:** `git diff main...HEAD` — 26 файлов, +923/−2, 4 коммита (74bc015a4, 79fe252d2, cffd6c06a, 3b16c1ec1). Экспорт: `Temp/twins957_review_diff.txt`
- **Состав панели:** Алексей «Навигатор» (модератор), Марина «Скальпель» (критик), Игорь «Телескоп» (системный аналитик), Дмитрий «Бин» (Java/Spring), Тимур «Индекс» (DBA/PostgreSQL), Виктор «Секундомер» (performance)
- **Предмет:** виджет таблицы WT001 — новые дочерние таблицы конфигурации `face_wt001_grouping` (поля группировки строк, `by_default`) и `face_wt001_filter` (поля фильтр-панели, абстрактный `search_id` без FK) по образцу `face_wt001_column`; плюс search-config related-objects plumbing (первая related-object цепочка для `twin_class_field_search`, ноль потребителей — осознанное решение владельца)

---

## ВЕРДИКТ ПАНЕЛИ: MERGE с must-fix (4 дешёвые правки до merge)

Голоса: Тимур — MERGE, Виктор — MERGE, Игорь — MERGE, Марина — MERGE с must-fix, Дмитрий — MERGE с must-fix.
Блокеров нет. Базовая фича (grouping/filter) признана всеми чистой: дисциплинированное зеркалирование column-паттерна, N+1 отсутствует, DDL соответствует конвенциям.

### Must-fix (до merge)

| # | Правка | Источник | Трудоёмкость |
|---|---|---|---|
| 1 | **`TwinClassFieldSearchEntity implements Identifiable<UUID>`** — без этого вся search-config related-object цепочка (коммит 79fe252d2) мертва при рождении: `MapperContext.addRelatedObject` отклоняет не-Identifiable (`MapperContext.java:236`), а `RestSimpleDTOMapper.postpone()` игнорирует результат (`RestSimpleDTOMapper.java:71-76`) → **silent drop** без исключений. Ни один `*SearchEntity` в проекте не Identifiable — цепочка не может работать ни для одного. Прецедент ковариантного override: `FeaturerParams implements Identifiable<String>` | Дмитрий MAJOR-1, верифицировано Навигатором построчно | 1 строка |
| 2 | **FE-контракт на dead `search_id`** в schema description `FaceWT001FilterDTOv1.searchId`: при удалении/смене типа преднастроенного поиска FE обязан деградировать (unlimited/игнор), а не падать. Серверной защиты у абстрактной ссылки нет и не будет — документированная деградация является единственной защитой | Марина MAJOR-1, Тимур согласен | 2 строки |
| 3 | **Stale javadoc** `EntityRestMapperRegistry.java:243-246`: «TwinClassFieldSearchEntity has no DTO/mapper yet» — после ветки неправда | Марина MINOR-4, Дмитрий MINOR-2 | 1 строка |
| 4 | **Javadoc-заметка о dead plumbing** (у `twinClassFieldSearchMap` в RelatedObjectsDTOv1 или в TwinClassFieldSearchConfigDTOv1): почему цепочка существует без потребителей, ссылка на TWINS-957 и историю 74bc015a4 → cffd6c06a | Игорь MINOR-4 | 3 строки |

### Follow-ups (не блокируют merge)

1. **Семантика multiple `by_default=true`** (grouping): зафиксировать в schema description — несколько предустановленных группировок применяются как многоуровневые в порядке `order` (Марина MINOR-1 → Игорь; консенсус Раунда 2).
2. **Комментарий о недостижимых featurer-pointer модах** `TwinClassFieldSearch2FeaturerMode` / `TwinClassFieldSearchPredicate2FeaturerMode` (FeaturerMode.java:397-437): маппер зарегистрирован только в EntityRestMapperRegistry, scan идёт от controller roots → request-параметры show*2FeaturerMode не регистрируются, featurer-postpone недостижим (Дмитрий MINOR-1).
3. **MANAGED: `TwinPointerValidatorRuleService` без кеша** — одинаковый rule id в columns+groupings+filters тянется до 3 раз (Виктор MINOR-2). Фикс: REQUEST-кеш или объединение коллекций перед load.
4. **Bulk-загрузка предикатов** (`findByTwinClassFieldSearchIdIn`) + `beforeCollectionConversion` в TwinClassFieldSearchConfigRestDTOMapper — при появлении первого consumer'а (Дмитрий MAJOR-2, latent; Игорь MINOR-3).
5. **Unit-test на drain TwinClassFieldSearchEntity** через RelatedObjectsRestDTOConverter (по образцу `postponedI18nDrainsIntoI18nMap`) — после Identifiable-фикса (Марина must-fix #3, понижен панелью до follow-up: после правки №1 цепочка становится стандартной машинерией, используемой 20+ сущностями).
6. **`getVariants(UUID)` семантическая двойственность** (faceId в `findSingleVariant` vs faceWT001Id в row-level сервисах) — системное, pre-existing, унаследовано от column; javadoc/переименование параметра в FaceVariantsService отдельной микрозадачей (Игорь MINOR-1).
7. **Валидация `twinClassFieldId ∈ faceWT001.twinClassId`** для всей тройки (column тоже страдает) — при появлении CRUD API конфигов (Марина MINOR-2; сейчас строки пишутся SQL, валидировать некому).
8. Опционально (Тимур, не настаивает): переименование `search_id` → `configured_search_id`, пока таблица в backlog; partial index `WHERE search_id IS NOT NULL` — только если появится запрос «где используется поиск».

---

## Раунд 1 — независимые позиции (сводка)

### Марина «Скальпель» (критик) — MERGE с must-fix
Провела стресс-тест и построчно **сняла** 12 потенциальных проблем (NPE в label fallback, Kit null-safety, postpone(null), register(null) NPE, nullable name_i18n_id, N+1 и др.). Найденное: MAJOR-1 (search_id беззащитен — мёртвая ссылка уронит dropdown у всех пользователей виджета, диагностика только по FE-логам; асимметрия: у `face_wt001.search_id` FK есть), MAJOR-2 (мёртвый plumbing с глобальными побочными эффектами: всегда-пустая `twinClassFieldSearchMap` в публичной API-схеме и TS DTO, глобальная регистрация в RELATED_CLASSES). Pre-mortem: «мёртвый search_id на проде» (вероятность средняя, ущерб высокий, обнаружимость низкая), «моргающая группировка» (duplicate order + multiple by_default), «случайная активация plumbing» (чужой postpone потащит +1 SQL на сущность в каждый ответ).

### Игорь «Телескоп» (аналитик) — MERGE
Карта зависимостей: потребитель ровно один (FaceWT001Controller), генерация DTO/TS подхватывает новые типы без правок, OpenAPI-коллизий нет, замена group-by-подхода хирургически чистая (ни одного следа в HEAD). MINOR: двойственность getVariants (pre-existing, ветка добавляет 2 экземпляра), дрейф `by_default` vs `show_by_default`, per-element getPredicates (документирован), dead plumbing без ADR. Техдолг: три клона column-паттерна — точка окупаемости абстракции = 4-я таблица или первое изменение общего поведения; сейчас выделять рано (filter уже отклонился: +searchId).

### Дмитрий «Бин» (Java/Spring) — MERGE с must-fix
MAJOR-1 (Identifiable — см. must-fix №1), MAJOR-2 latent (per-config предикаты в drain-фазе, dormant при нуле потребителей). Построчно доказал отсутствие N+1: `loadKit` идемпотентен (EntitySecureFindServiceImpl.java:696-709), `load()` singleton-shortcut (:533), TwinClassFieldService — REQUEST-кеш (:142-144). MapperMode-магия корректна (binding совпадает с forkOnPoint, защита MANAGED наследуется через point()-цепочку). Java-ошибок не найдено.

### Тимур «Индекс» (DBA) — MERGE
Обе миграции применены и **прогнаны повторно** на локальной PG 17 (идемпотентность подтверждена эмпирически). Сверка с живой information_schema: ни у одной из ~190 face_* таблиц нет created_at/updated_at/domain_id/unique — новые таблицы соответствуют семейству. Имена индексов `idx_*` — правильный современный стиль (TWINS-665), имена FK лучше образца (явные vs автоген). search_id без FK признан приемлемым: FK на 3 таблицы физически невозможен, тип ссылки детерминирован twin_class_field_id (не «потерянный тип», а «тип снаружи»). Единственный реальный риск — молчаливая висячая ссылка при удалении поиска (закрывается must-fix №2). Composite-индексы не нужны (запросы только findByFaceWT001Id(In), сортировка в памяти).

### Виктор «Секундомер» (performance) — MERGE
Бюджет запросов (источники cambium прочитаны, допущений нет): гарантированная дельта **+2 indexed sub-ms запроса** на виджет в DETAILED (worst case +6), +2 rules-запроса в MANAGED; экран из 5 виджетов ≈ +10-20 RTT. N+1 НЕТ — проверены все три потенциальных места (kit-load, per-item load, postpone-дедуп через smartPut: одно поле-колонка-группировка-фильтр = 1 entry в related objects). Payload +5-8KB на виджет. Ключевой факт: контроллер вызывает `convert()`, не `convertCollection()` — widget-level beforeCollectionConversion на текущем пути не выполняется, но корректен и включится сам при появлении batch face API (pre-existing структура). Требует профилирования: стоимость isValid cache-miss с реальными валидаторами, p99 до/после на staging.

---

## Раунд 2 — Столкновение (основной контекст)

**Точка напряжения 1: Дмитрий MAJOR-1 vs Марина «register(null) проверен и снят».**
Марина проверяла NPE-безопасность регистрации и EntityRef-пути; Дмитрий — пригодность сущности к postpone. Верификация Навигатора (TwinClassFieldSearchEntity.java:23, ConfiguredSearch.java, MapperContext.java:230-247, RestSimpleDTOMapper.java:71-76): **оба правы, Дмитрий нашёл глубже**. ConfiguredSearch не extends Identifiable; ни один из 5 *SearchEntity не Identifiable; postpone() молча дропает. Марина (Раунд 2): «Снимаю возражение, мой чек-лист покрывал NPE, но не семантику хранения. Это усиливает мой MAJOR-2: plumbing не просто мёртв, он неработоспособен — must-fix №1 обязателен, иначе мы храним сломанный задел».

**Точка напряжения 2: судьба `search_id` — защита vs контракт.**
Марина: «ноль серверной защиты — MAJOR». Тимур: «FK на три таблицы невозможен, альтернатива (три типизированные колонки + CHECK) — избыточна для конфиг-таблицы без CRUD; риск один — висячая ссылка». Консенсус: **не блокер**; защита = документированный FE-контракт деградации (must-fix №2) + валидация при появлении CRUD API (follow-up №7). Переименование колонки — Тимур не настаивает, Игорь отметил прецедент переименования родительского search_id → twin_search_id ради типизированности; панель сошлась на том, что для полиморфной колонки имя `search_id` корректно (тип намеренно вынесен наружу), churn не оправдан.

**Точка напряжения 3: `by_default` vs `show_by_default` + multiple by_default.**
Игорь предложил выровнять naming, пока дёшево. Марина: семантика разная (показ колонки vs пре-применённая группировка), разные имена оправданы; настоящая проблема — неопределённость multiple by_default. Консенсус: имена оставить; семантику зафиксировать в schema (follow-up №1): несколько by_default=true = многоуровневая группировка по `order`. Уникальность (face_wt001_id, twin_class_field_id) в БД не требуем — ни одна face_* таблица её не имеет (Тимур, факт по pg_constraint), валидация — удел будущего CRUD.

**Точка напряжения 4: unit-test на drain (Марина must-fix #3).**
Дмитрий: после Identifiable-фикса цепочка — стандартная машинерия 20+ сущностей, отдельный тест покрывает лишь регистрацию. Виктор: drain per-element без batching — pre-existing, не этой ветки. Консенсус: тест — follow-up №5 (рекомендован, не обязателен); условие — выполнение must-fix №1, иначе тест невозможен в принципе (упадёт на silent drop).

## Раунд 3 — Углубление: dead plumbing как архитектурное решение

Марина (сильнейший контраргумент панели): ветка смешивает живую фичу и мёртвый код с глобальными побочными эффектами (публичная API-схема, RELATED_CLASSES). «Пригодится» — риск sunk cost.
Игорь: цена поддержки ~0 при нуле потребителей; дешевле держать, чем удалять и пересоздавать; риск молчаливого расхождения с entity закрывается javadoc-заметкой (must-fix №4).
Навигатор: решение владельца зафиксировано (политика keep-reusable-infra) и вне мандата панели; зона ответственности панели — сделать спящий код **наблюдаемым и работоспособным**: must-fix №1 (работоспособность) + №4 (наблюдаемость) + follow-up №5 (проверенность).
**Итоговый консенсус: решение принимается при выполнении must-fix №1 и №4.**

## Quality Gates

- [x] Все 5 экспертов высказались, ни один не пропал
- [x] Марина нашла контраргументы (2 MAJOR + pre-mortem ×3) — дискуссия не поверхностная
- [x] Каждый эксперт применил свой чек-лист антипаттернов (Дмитрий: N+1/FK-индексы/authorization; Тимур: DDL/индексы/идемпотентность; Виктор: бюджет запросов/N+1; Марина: 12 проверенных и снятых рисков)
- [x] Рекомендации конкретные (file:line, точные правки)
- [x] Риски имеют mitigation (FE-контракт, валидация при CRUD, кеш rules)
- [x] Разногласия документированы (4 точки напряжения, все разрешены)
- [~] Веб-источники: адаптация гейта — задача является ревью конкретного кода; веб-поиск сознательно заменён построчной верификацией по исходникам (включая исходники cambium в репо) и эмпирическими проверками на живой БД

## Финальные позиции

- **Марина:** «Merge после 4 must-fix. Ветка дисциплинированная, но мёртвый код не должен быть ещё и сломанным — Identifiable обязателен».
- **Игорь:** «Merge. Чистая замена дизайна, аддитивный API, осознанный техдолг с зафиксированными триггерами рефакторинга».
- **Дмитрий:** «Merge с must-fix №1. Основная часть — верное зеркало column-паттерна, N+1 доказанно отсутствует».
- **Тимур:** «Merge. DDL корректен, конвенции соблюдены, расхождения с образцом — только улучшения; идемпотентность проверена прогоном».
- **Виктор:** «Merge. Дельта +2 indexed запроса на виджет, N+1 нет, payload +5-8KB — в пределах шума».

## Инсайты сессии

1. Самый тяжёлый найденный дефект (silent drop в related-objects) находится **вне диффа** — его выявила проверка пригодности pre-existing entity к новой цепочке, а не чтение нового кода.
2. Проверка «снятых» рисков одним экспертом не покрывает семантику, которую проверял другой — столкновение чек-листов Марины и Дмитрия дало главный must-fix.
3. Эмпирическая верификация миграций (повторный прогон, сверка information_schema по всем ~190 face_* таблицам) сняла целый класс гипотетических претензий к «недостающим» колонкам и constraints.

---

## Post-review: статус must-fix (2026-12-01)

По решению владельца применены must-fix №1-3 (№4 — javadoc-заметка о dead plumbing — отложен):

1. ✅ `TwinClassFieldSearchEntity implements Identifiable<UUID>` — цепочка related-objects для search-конфигов работоспособна.
2. ✅ FE-контракт деградации на dead `search_id` зафиксирован в schema description `FaceWT001FilterDTOv1.searchId`.
3. ✅ Stale javadoc `EntityRestMapperRegistry.getMapper` очищен.
4. ⏳ Javadoc-заметка о dead plumbing — не применена (решение владельца).
