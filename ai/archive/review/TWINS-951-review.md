# Протокол экспертной панели

**Дата:** 2026-11-30
**Задача:** Code review ветки TWINS-951 («add MANAGED mode mappings for face variants», коммит 28812c835, 88 файлов, +1374/-100) перед мержем в main
**Тип:** Код-ревью

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор
- **Марина «Скальпель»** — Критик / Devil's Advocate
- **Игорь «Телескоп»** — Системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot — *профильный стек изменения*
- **Олег «Замок»** — Security — *новый MANAGED-режим расширяет границу exposure конфигов*
- **Виктор «Секундомер»** — Performance — *новые bulk-loaders и relatedObjects-пути на горячем mapper-слое*

---

## Описание изменения

Rollout `FaceMode.MANAGED(3)` на все face-компоненты (WT001–WT011 + WT006v2, BC001, TC001, PG001/PG002, NB001):
- Raw config FK-ids в face DTOs маппятся только в MANAGED; общая пара `twinPointerValidatorRuleId`/`targetTwinPointerId` захоистена в `FaceWidgetDTOv1` (база всех pointed WT)
- Гейт декларативный: `@ProtectedBy(Permissions.FACE_MANAGE)` на константе `FaceMode.MANAGED` (TWINS-955), enforce при парсинге запроса → SHOW_MODE_ACCESS_DENIED (11701/403); 6 pointer-enums получили MANAGED-константы без собственной защиты (наследование через `collectProtections`)
- Новые relatedObjects-типы: `ResourceEntity` и `TwinPointerValidatorRuleEntity` (теперь `Identifiable<UUID>`, в `RELATED_CLASSES`, `RelatedObjectsDTOv1.resourceMap/twinPointerValidatorRuleMap`, registry, converter descriptors)
- Новый `TwinPointerValidatorRuleDTOv1` + mapper + `TwinPointerValidatorRuleMode`; `ResourceMode`; shared pointer-enums (`FaceVariant2TwinPointerValidatorRuleMode`, `FaceVariant2ResourceMode`, `FaceWidget2TwinPointerMode` и др.) — shipment строго opt-in (дефолт HIDE)
- Entity-перестройка: `TwinPointerValidatorRuleEntity` — EAGER→@Transient + SpecOnly-тройки; `FacePointedEntity` — ковариантный сеттер `setTargetTwinPointer`
- Codegen `GenerateRelatedObjectsTask` сканирует +face DTO tree (+4.7% классов), fail-fast на невалидном `@RelatedObject.type`
- Поведенческое изменение: `targetTwinPointer` и rule/resource-объекты больше не авто-шипятся — opt-in через show-pointer параметры

Diff: `Temp/twins951_review_diff.txt` (3512 строк). Контекст: `ai/archive/handoff/TWINS-951-handoff.md`.

---

## Исследовательская база

### Ключевые источники
1. Oracle — Switch Expressions and Statements — https://docs.oracle.com/en/java/javase/23/language/switch-expressions-and-statements.html — *Дмитрий* (expression-switch требует exhaustiveness; statement — молчаливый runtime-гэп)
2. ErrorProne — MissingCasesInEnumSwitch — https://errorprone.info/bugpattern/MissingCasesInEnumSwitch — *Дмитрий*
3. Baeldung — N+1 Problem — https://www.baeldung.com/spring-hibernate-n1-problem — *Дмитрий, Виктор*
4. KnowledgeFactory — JPA Batch Fetching — https://www.knowledgefactory.net/2025/03/spring-boot-jpa-batch-fetching-optimize-large-queries-and-fix-n1-problem.html — *Виктор*
5. SO — Why EAGER by default on @ManyToOne — https://stackoverflow.com/questions/27519399/why-does-jpa-use-fetchtype-eager-by-default-for-the-manytoone-relationship — *Дмитрий* (EAGER @ManyToOne = антипаттерн)
6. OWASP API Security Top 10 2023 — https://api-security.owasp.org/editions/2023/en/0x11-t10/ — *Олег* (API3 BOPLA, API5 BFLA)
7. Backward-compatible API changes — https://blog.ensam.pl/posts/2022/backward-compatible-change-api-web-rest-http/ — *Игорь* (аддитивная совместимость)
8. API versioning deep dive — https://irina.codes/api-versioning-a-deep-dive/ — *Игорь* (Tolerant Reader)
9. API versioning strategies — https://kappafy.com/research/api-versioning-strategies.html — *Марина* (mode-вариативность не выразима в OpenAPI, фрагментация кэша)
10. Shopify API basics — https://dtn-e.com/blog/shopify-api-basics — *Марина* (разделение Admin vs Storefront API)

### Ключевые факты из исследования
- Switch-expression по enum = compile-time страховка при добавлении константы; switch-statement — молчаливый гэп (подтверждено на WT006)
- Аддитивные изменения (новые опциональные поля/параметры) обратно-совместимы; глобальный Jackson NON_NULL (application.properties:67) исключает мусор в ответах не-MANAGED режимов
- Удалённые enum'ы `FaceTC0012TwinClassFieldMode`/`FaceTC0012TwinClassMode` никогда не были `@MapperModeBinding`-bound (0 ссылок) — параметрами контракта не являлись, удаление безопасно

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель»
**Позиция:** MERGE WITH MUST-FIX (must-fix — документационные). Кодовых блокеров нет: security-шов MANAGED-gate→postpone проверен end-to-end, N+1 в load-shortcut исключён, EAGER→Transient без регресса, все 12 корневых мапперов заполняют hoisted-поля.
**Найденные дефекты:** 6 MINOR — форматирование `TwinValidatorSetMode.java:122`; устаревший комментарий `FaceMode.java:19`; handoff §4.1 врёт про TC001; недокументированный контракт admin-потребителя (lazyRelation=false + DETAILED-pointer'ы); `HashMap` вместо `Map` в WT006; косметика в FaceWidgetRestDTOMapper.
**Pre-mortem:** admin FE получает молчаливо пустые relatedObjects (lazyRelation=true по дефолту) — интеграция отстаёт на спринт; матрица режимов растёт без тестовой матрицы.
**Ключевой вопрос:** покрывает ли `collectProtections` ВСЕ новые pointer-константы; семантика `@ProtectedBy({FACE_MANAGE, FACE_VIEW})` на FaceViewController.

### Игорь «Телескоп»
**Позиция:** MERGE. Все критические цепочки замкнуты: relatedObjects wiring полный (RELATED_CLASSES → registry → converter → DTO → codegen), fail-fast при неполной регистрации на старте, drain ограничен 3 уровнями, гейт наследуется всеми 6 nested-pointer'ами. Изменение контракта чисто аддитивное.
**Найденные дефекты:** 6 MINOR — форматирование; handoff drift (§4.1 TC001, §3.6 showTwinPointerMode — фактически подавляется scan-логикой); доку-гэп (нет MANAGED-секции в docs/architecture/twinfaces_core_architecture.md); `FaceDTOv1.createdByUserId` — «аннотация врёт» (pre-existing); NB001MenuItem2PermissionMode type mismatch (pre-existing, §5.5).
**Ключевой вопрос:** подтвердить opt-in модель для FE; второе мнение по postpone/load парам в ~13 вариантах.

### Дмитрий «Бин»
**Позиция:** MERGE. Все house rules соблюдены и подтверждены чтением файлов: load*-паттерн (3-строчные делегации на сервисах родителей), SpecOnly-тройки на всех FK, N+1-запрет (load-shortcut + пары single/bulk с идентичными гейтами во всех ~30 мапперах), отсутствие permission-кода в мапперах, face DTO без *I18nId. Все expression-switch'и в point() исчерпывающи и обновлены; null-safe postpone подтверждён (MapperContext.java:229-231).
**Найденные дефекты:** 4 MINOR — `FaceWT006RestDTOMapper.java:40-49` switch без case HIDE/default; устаревший комментарий FaceMode.java:18-19; форматирование TwinValidatorSetMode.java:122,137; MINOR-4 pre-existing N+1 singleton pointer-loads в permission-loop (follow-up).
**Ключевой вопрос:** обход гейта через ручное построение `new MapperContext()` — проверить; подтверждение MINOR-4 от Виктора.

### Олег «Замок»
**Позиция:** MERGE. Уязвимостей нет. Гейт `@ProtectedBy(FACE_MANAGE)` fail-closed на всех путях (прямые widgets, nested page/navbar/modal, relatedObjects shipment): enforce до маппинга при парсинге (MapperContextHandlerMethodArgumentResolver.java:93-101), наследование через collectProtections подтверждено, domain isolation related objects сохранена через safe loads (ResourceService.java:352-354, TwinPointerService.java:59-61, TwinPointerValidatorRuleService.java:48-51). Ошибка 403 не leak'ает internals. Все postpone-вызовы физически внутри MANAGED if-веток (инвентарь по 17 мапперам) — негейтованные show-knobs инертны без MANAGED.
**Найденные риски:** 4 MINOR — NB001 shipment PermissionDTO без FACE_MANAGE (pre-existing, BOPLA low); NB001 config ids во всех режимах (pre-existing); Enum.valueOf → 500 вместо 400 на невалидном show*Mode (pre-existing, TWINS-955 механика); защита shipment держится на конвенции «postpone под MANAGED if», не на механизме.
**Ключевой вопрос:** gate-test по инвентарю postpone-путей; integration-тесты 403.

### Виктор «Секундомер»
**Позиция:** MERGE WITH MUST-FIX. Бюджет запросов существующих путей не изменён (SHORT: +0, DETAILED: +0 — проверено по телам всех мапперов). Дефолтный MANAGED бесплатен (все pointer-knobs HIDE по дефолту); opt-in knobs почти везде bulk'овы.
**Найденные дефекты:** 🔴 MAJOR — N+1 в новом `loadTwinPointerValidatorRules`: base load → findEntitiesSafe → per-entity `isEntityReadDenied` → `loadTwinPointer(entity)` singleton (TwinPointerValidatorRuleService.java:49 + EntitySecureFindServiceImpl.java:117); K правил = 1+K запросов; дедупа нет. Фикс ~10 строк (override findEntities с bulk preload). 🔴 MINOR — per-resource storage query в drain конвертера (RelatedObjectsRestDTOConverter.java:184-186 single-convert, beforeCollectionConversion недостижим; ~9 новых postpone-путей иконок). 🔴 MINOR — nested knobs rule-DTO грузят per-rule (TwinPointerValidatorRuleRestDTOMapper.java:56-63).
**Ключевой вопрос:** behavior change isEntityReadDenied (throw vs silent drop) — осознанно?; удалённые showFaceTC0012* — контракт?; WT006v2 loadFields per-element — намеренно?

### Точки напряжения (выявлены Навигатором)
1. **Severity N+1** — Виктор: MAJOR must-fix; Дмитрий: MINOR-4 follow-up; Марина в R1 не обнаружила путь («N+1 исключён»)
2. **Behavior change isEntityReadDenied** — throw/NPE vs silent filtering (флаг Виктора, никем не подтверждён)
3. **Must-fix Марины — документация** vs кодовый фокус остальных
4. **Конвенция vs механизм** защиты shipment (Олег)

---

## Раунд 2 — Столкновение

### Повестка (от Навигатора)
Четыре точки напряжения выше + перекрёстные вопросы из Раунда 1.

### Дискуссия

**Навигатор:** Прежде чем спорить о severity — верификация. Прочитан `TwinPointerValidatorRuleService.java`: строка 49 — `loadTwinPointer(entity)` внутри `isEntityReadDenied`; базовый `findEntities` (EntitySecureFindServiceImpl.java:117) гоняет permission-loop per entity после одного IN-select. Факт N+1 подтверждён: K правил = 1+K pointer-select'ов через НОВЫЙ bulk-loader.

**Марина:** Признаю — моя проверка load-shortcut покрыла связку «bulk в beforeCollectionConversion + single в map()», но НЕ путь через permission-loop. Снимаю своё «N+1 исключён»; Виктор прав по факту.

**Дмитрий:** Уступаю по классификации: домашнее правило «N+1 запрещён» нарушено в НОВОМ коде — это MAJOR по определению правила. Но impact bounded: путь admin-only (FACE_MANAGE), N ограничено числом вариантов на странице (обычно <20), лишние K RTT ≈ +10..50ms на редком admin-запросе. Принимаю условие «обязательный follow-up тикет в PR description» как достаточное для мержа.

**Виктор:** Фикс ~10 строк — override `findEntities` в TwinPointerValidatorRuleService с `loadTwinPointer(kit)` после findByIdIn; тогда per-rule вызов shortcut-хитится. Предпочитаю до мержа, но тикет в PR description — приемлемый минимум. Фиксирую severity: MAJOR-low.

**Навигатор:** Консенсус по точке 1: MAJOR-low, мерж разрешён при тикете; фикс до мержа — по желанию автора.

**Навигатор (точка 2):** Верификация behavior change: новый explicit load через `findEntitiesSafe` оставляет `getTwinPointer()` null при denied/missing pointer → строка 50 `twinPointerService.isEntityReadDenied(null)` — domain-check по null-ссылке, риск NPE/500 на весь face-ответ. До ветки EAGER-ассоциация разрешалась иначе.

**Дмитрий:** FK-констрейнт делает «missing pointer» невозможным; cross-domain pointer — только при порченом конфиге (FK чужого домена в своём конфиге). Реальный, но крайний edge case. Рекомендация: null-guard в isEntityReadDenied (`if (entity.getTwinPointer() == null) return true;` — deny) тем же тикетом, что N+1, — один метод, один патч.

**Олег:** Поддерживаю deny-on-null: безопасная сторона. И фиксирую: текущее поведение (fail на битом конфиге вместо silent drop) с security-точки зрения даже предпочтительнее — loud failure лучше молчаливого пропуска контроля.

**Навигатор:** Консенсус по точке 2: MINOR edge case, null-guard в тикет N+1.

**Навигатор (точка 3):** Марина настаивает на доку-must-fix.

**Марина:** Контракт admin-потребителя существует только в handoff и в голове автора: relatedObjects материализуются при `lazyRelation=false`, rule/pointer DTO уходят id-only (SHORT) без явных DETAILED-pointer'ов, shipment opt-in через show-параметры. FE без этого знания получит молчаливо пустые ответы — мой pre-mortem сценарий. Это must-fix документации, не кода.

**Игорь:** Усиливаю: конвенция из ~17 MANAGED-веток не зафиксирована в docs/architecture/twinfaces_core_architecture.md вообще; плюс handoff §3.6 неточён (showTwinPointerMode подавляется scan-логикой) и §4.1 врёт (TC001 enums удалены). Доку-пакет обязателен.

**Олег:** Документирование контракта закрывает и мой пункт про «инертные knobs»: их существование станет объяснимым, а не мусором поверхности.

**Дмитрий:** Согласен. Мой вопрос Q3 из R1 ровно об этом же.

**Навигатор:** Консенсус: обязательный документационный пакет (контракт MANAGED + правки handoff + секция в twinfaces-доке). Спор «must-fix до мержа vs до подключения admin FE» оставлен на решение пользователя.

**Навигатор (точка 4):** Олег: конвенция vs механизм.

**Олег:** Защита shipment держится на дисциплине «postpone только под MANAGED if». Один будущий маппер с postpone вне if откроет shipment без FACE_MANAGE. Предлагаю follow-up: gate-test, проходящий по инвентарю face-мапперов и проверяющий недостижимость postpone config-объектов без MANAGED, плюс integration-тесты (MANAGED без FACE_MANAGE → 403 на прямом и nested путях; негативный: showFaceVariant2ResourceMode без MANAGED → 200 без resourceMap). Но гейт сегодня проверен fail-closed — не условие мержа.

**Виктор, Дмитрий, Марина:** Согласны — тикет, не блокер.

**Навигатор:** Снятые вопросы R1: удалённые TC001 enums (Игорь и Марина независимо: никогда не bound, 0 ссылок — контракт не менялся) — Виктор принимает, вопрос закрыт. Наследование `@ProtectedBy` по point()-цепочкам покрывает все 6 face-pointer'ов (Дмитрий, Олег); новые shipment-enums (rule/resource/widget-pointer) сознательно без защиты — инертны без MANAGED, инвентарь Олега по 17 мапперам это подтверждает. Семантика FaceViewController @ProtectedBy({FACE_MANAGE, FACE_VIEW}): mode-гейт независим от endpoint-гейта; FACE_VIEW-only пользователь при запросе MANAGED получает 403 на парсинге (Олег). Вопрос Дмитрия про `new MapperContext()` — контроллеры строят контекст только через resolver; обходного пути не найдено. WT006v2 loadFields per-element — осознанное («per-config field search, not bulkable»), pre-existing на DETAILED, принимается.

### Статус разногласий (итог Навигатора)
- **Консенсус достигнут:** факт и fix N+1; null-guard; доку-пакет; gate-test как follow-up; TC001 безопасно; NB001-family — отдельный тикет (handoff §5.5); createdByUserId «аннотация врёт» — отдельный тикет
- **Раскол сохраняется:** классификация N+1 (Виктор MAJOR vs Дмитрий MINOR по impact) — зафиксирована как MAJOR-low; «доку-пакет до мержа» (Марина) vs «до подключения admin FE» (остальные)
- **Новые вопросы:** smoke-матрица режимов (Марина, из pre-mortem)

---

## Раунд 3 — Углубление

### Фокус
Сборка финального пакета: что до мержа, что в follow-up; приоритизация.

### Дискуссия
**Виктор:** Мой пакет follow-up: (1) N+1+null-guard; (2) drain конвертера через convertCollection — одним тикетом закрывает per-resource storage и per-rule nested loads, разумная стоимость; (3) BC001 pre-existing N+1 теперь закрывается новым loadItemTwinPointers — дёшево.
**Марина:** Smoke-матрица режимов: минимальный набор запросов (SHORT/DETAILED/MANAGED × lazyRelation × pointer-modes) как интеграционный тест или хотя бы документированный чеклист — иначе матрица комбинаций будет отлаживаться в проде.
**Дмитрий:** Однострочные фиксы до мержа (дешевле тикетов): WT006 `case HIDE -> {}` — и зафиксировать конвенцию «statement-switch по FaceMode всегда исчерпывающий», потому что expression-switch'и в point() показали себя страховкой, а WT006 — противоположный пример; комментарий FaceMode; форматирование TwinValidatorSetMode; правки handoff §3.6/§4.1.
**Игорь:** Плюс тикеты: NB001-family (§5.5), createdByUserId аннотация, WT006 HashMap→Map. И зафиксировать в twinfaces-доке codegen-правило: `@RelatedObject.type` обязан быть value-типом карты RelatedObjectsDTOv1 — это теперь архитектурная страховка на build-time.
**Олег:** Плюс мой тикет: gate-test + integration 403 + негатив инертных knobs. И Enum.valueOf→400 — копеечный fix в resolver, в тот же тикет.
**Навигатор:** Пакет собран. Финальные позиции — в синтезе.

### Статус
Полный консенсус по пакету; раскол только по классификации severity N+1 и таймингу доку-пакета (зафиксированы как нерешённые разногласия без блокировки мержа).

---

## Quality Gates ✓

- [x] Все эксперты высказались (5/5 независимых отчётов R1 + раунды 2–3)
- [x] Марина нашла контраргументы: pre-mortem «пустые relatedObjects», атака на хойстинг/OpenAPI-вариативность, конвенция-vs-механизм, признание собственной ошибки по N+1 в R2
- [x] Антипаттерны проверены: Дмитрий (N+1, EAGER, switch-exhaustiveness), Олег (Broken Access Control — наоборот реализован, error messages #15), Виктор (N+1, batch loading) — все релевантные отмечены
- [x] Рекомендации конкретные: file:line, имена классов/методов, конкретные патчи
- [x] Риски с mitigation strategies (таблица ниже)
- [x] Источники с URL: 10
- [x] Разногласия документированы (severity N+1, тайминг доку-пакета)

---

## Синтез

### Ключевые выводы
1. **Ветка готова к мержу.** Блокеров нет у всех 5 экспертов; единогласный вердикт MERGE (Виктор и Марина — с условиями, не блокирующими). Все house rules соблюдены: load*-паттерн, SpecOnly-тройки, N+1-запрет (кроме одной точки), отсутствие permission-кода в мапперах, face DTO без *I18nId.
2. **Security-шов безупречен:** декларативный гейт FACE_MANAGE fail-closed на всех путях (прямые, nested, relatedObjects), domain isolation сохранена через safe loads, shipment opt-in и инертен без MANAGED. TWINS-955-модель переиспользована без единой строчки permission-кода в 88 файлах.
3. **Единственный структурный дефект** — N+1 в новом `loadTwinPointerValidatorRules` через permission-loop (TwinPointerValidatorRuleService.java:49): MAJOR-low, фикс ~10 строк либо обязательный follow-up тикет. Плюс обязательный документационный пакет (контракт MANAGED для admin FE).

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|-------------|-----------|-------------|------------------|
| 1 | Задокументировать контракт MANAGED-потребителя: `lazyRelation=false` + show-pointer параметры ≠ HIDE (id-only SHORT без них); handoff §4.2 + docs/architecture/twinfaces_core_architecture.md (MANAGED-секция) + Confluence WT011 (id 2427060233); заодно исправить handoff §3.6 (showTwinPointerMode подавляется) и §4.1 (TC001 enums удалены) | Критический | Pre-mortem Марины: FE получит молчаливо пустые relatedObjects; конвенция из ~17 веток нигде не зафиксирована | Марина, Игорь, Олег, Дмитрий |
| 2 | N+1 fix в `TwinPointerValidatorRuleService`: override findEntities с bulk `loadTwinPointer(kit)` после findByIdIn + null-guard в isEntityReadDenied (`return true` на null pointer); либо follow-up тикет, зафиксированный в PR description | Высокий | Домашнее правило «N+1 запрещён» нарушено в новом коде; K правил = 1+K запросов; edge NPE на порченом конфиге | Виктор, Дмитрий, Марина, Олег |
| 3 | Follow-up: drain `RelatedObjectsRestDTOConverter` через convertCollection — одним тикетом закрывает per-resource storage selects (ResourceRestDTOMapper.loadStorage) и per-rule nested loads (TwinPointerValidatorRuleRestDTOMapper) | Высокий | Архитектурный N+1 на opt-in путях, bounded, но масштабируется | Виктор, Игорь |
| 4 | Однострочные фиксы до мержа: `FaceWT006RestDTOMapper` + `case HIDE -> {}`; комментарий FaceMode.java:18-19 (декларативный гейт, не «mappers must gate»); форматирование TwinValidatorSetMode.java:122,137; конвенция «statement-switch по FaceMode исчерпывающий» | Средний | Молчаливый runtime-гэп vs compile-time страховка; комментарий дезориентирует (TWINS-955 отменил императивный стиль) | Дмитрий, Марина, Игорь |
| 5 | Follow-up security-пакет: gate-test «postpone config-объектов недостижим без MANAGED» + integration-тесты (MANAGED без FACE_MANAGE → 403 прямой + nested; негативный инертный knob → 200 без map); Enum.valueOf→400 в resolver | Средний | Защита shipment держится на конвенции, не на механизме; тестовая матрица режимов отсутствует | Олег, Марина |
| 6 | Follow-up тикет NB001-family (handoff §5.5): shipment PermissionDTO без FACE_MANAGE (BOPLA low), config ids во всех режимах, `FaceNB001MenuItem2PermissionMode implements MapperModePointer<FaceMode>` mismatch | Средний | Pre-existing, но живой exposure permission-структуры без admin-прав | Олег, Игорь, Марина |
| 7 | Мелкие follow-up: `FaceDTOv1.createdByUserId` — аннотация без postpone; WT006 `HashMap`→`Map`; BC001 pre-existing N+1 закрыть новым loadItemTwinPointers; smoke-матрица режимов (чеклист/тест) | Низкий | Гигиена кодбазы и контракта | Игорь, Марина, Виктор |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|------|------------|---------|------------|----------|
| Admin FE получает пустые/усечённые relatedObjects (не знает про lazyRelation=false + pointer-modes) | Высокая | Среднее (спринт интеграции) | Рекомендация #1 — документ-пакет | Автор ветки |
| N+1 масштабируется с ростом форм WT011 (C+S+R+F уровни правил) | Средняя | Низкое–среднее (+10..50ms admin path) | Рекомендация #2 | Автор ветки |
| Будущий маппер с postpone вне MANAGED if открывает shipment без FACE_MANAGE | Низкая | Высокое (BOPLA) | Рекомендация #5 — gate-test | Команда |
| Матрица режимов (MANAGED × lazy × pointers) растёт без тестов, OpenAPI не выражает mode-вариативность | Средняя | Среднее | Smoke-матрица (рекомендация #7) + документация контракта | Команда |
| Entry point: admin ходит в те же /private/face/** endpoints (handoff §5.4) — продуктовое решение не подтверждено | Открытый вопрос | — | Подтвердить у FE/продукта перед интеграцией | Пользователь |

### Инсайты
- Expression-switch'и в `point()` pointer-enums дали compile-time страховку при добавлении MANAGED — все места обновлены; единственный statement-switch без case HIDE (WT006) — ровно противоположный пример. Конвенция «исчерпывающие switch по FaceMode» стоит закрепить.
- `showTwinPointerMode`, заявленный в handoff как новый параметр на всех face endpoints, фактически подавляется scan-логикой (foundPointer) — документация неточна, поверхность меньше заявленной.
- Codegen fail-fast на невалидном `@RelatedObject.type` (pre-existing) стал архитектурной страховкой с расширением на face tree — правило «type = value-тип карты RelatedObjectsDTOv1» стоит зафиксировать в docs.
- Удаление EAGER @ManyToOne с `TwinPointerValidatorRuleEntity` — избавление от признанного JPA-антипаттерна без регресса (validation-путь замкнут через `TwinValidatorSetService.isValid:80`).

### Нерешённые разногласия
- **Severity N+1:** Виктор — MAJOR по домашнему правилу (нарушение в новом коде); Дмитрий — MINOR по impact (admin-only, N<20). Панель зафиксировала «MAJOR-low»; мерж разрешён при тикете. Разногласие по классификации, не по факту.
- **Тайминг доку-пакета:** Марина — must-fix до мержа; остальные — до подключения admin FE. Оставлено на решение пользователя.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** MERGE WITH MUST-FIX, где must-fix — документационные: контракт MANAGED-потребителя и правки handoff. Код пережил огонь: gate→postpone шов, load-shortcut, hoisted-поля во всех 12 мапперах. Не мержить молча — задокументировать.
- **Игорь «Телескоп»:** MERGE. Цепочки замкнуты, контракт аддитивен, fail-fast на старте. Долг — документация конвенции и handoff drift; закрывается последующими коммитами.
- **Дмитрий «Бин»:** MERGE. House rules соблюдены и проверены по файлам; expression-switch'и — эталон. Три однострочных MINOR'а — оппортунистически до мержа; N+1 — follow-up тикет.
- **Олег «Замок»:** MERGE. Гейт fail-closed на всех путях, domain isolation сохранена, уязвимостей нет. Security-долг (NB001-family, конвенция-vs-механизм, Enum.valueOf) — отдельными тикетами, не блокерами.
- **Виктор «Секундомер»:** MERGE WITH MUST-FIX. Существующие пути не регрессированы, дефолтный MANAGED бесплатен. Требую N+1 fix (~10 строк) до мержа либо обязательный тикет в PR description; drain-конвертер — следующий perf-тикет.

---

## Источники
1. https://docs.oracle.com/en/java/javase/23/language/switch-expressions-and-statements.html
2. https://openjdk.org/jeps/441
3. https://errorprone.info/bugpattern/MissingCasesInEnumSwitch
4. https://www.baeldung.com/spring-hibernate-n1-problem
5. https://www.knowledgefactory.net/2025/03/spring-boot-jpa-batch-fetching-optimize-large-queries-and-fix-n1-problem.html
6. https://stackoverflow.com/questions/27519399/why-does-jpa-use-fetchtype-eager-by-default-for-the-manytoone-relationship
7. https://api-security.owasp.org/editions/2023/en/0x11-t10/
8. https://owasp.org/projects/api-security-project
9. https://blog.ensam.pl/posts/2022/backward-compatible-change-api-web-rest-http/
10. https://irina.codes/api-versioning-a-deep-dive/
11. https://www.speakeasy.com/api-design/versioning
12. https://endgrate.com/blog/api-versioning-best-practices-for-backward-compatibility
13. https://kappafy.com/research/api-versioning-strategies.html
14. https://codelit.io/blog/api-versioning-header-based
15. https://developers.redhat.com/blog/2016/06/13/api-versioning-methods-a-brief-reference
16. https://dtn-e.com/blog/shopify-api-basics

---

*Протокол сгенерирован навыком «Экспертная панель»*
