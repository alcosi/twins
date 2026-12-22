# Протокол экспертной панели — ревью ветки TWINS-952

**Дата:** 2026-11-26
**Задача:** Code review ветки TWINS-952 (1 коммит `f56f7e5a1` «TWINS-952: add WT011 twin form widget», 30 файлов, +1504) перед merge в main
**Тип:** Код-ревью

---

## Вердикт панели

**APPROVE с обязательными правками документации контракта (must-fix перед merge).** Код, миграция и security — без блокеров; N+1 исключён конструкцией; конвенции проекта соблюдены, местами лучше референсов. Обязательные правки — три точечные редактуры Swagger/документации (дефолтный ответ эндпоинта нефункционален для рендера формы, и это нигде не зафиксировано). Плюс 4 дешёвых рекомендуемых фикса и список системных follow-up'ов, не блокирующих merge.

Голосование: 4×APPROVE (Телескоп, Бин, Индекс, Замок-GO), 1×Approve-с-правками-документации (Компонент), 1×Request-changes → понижено до must-fix-docs в Раунде 2 (Скальпель).

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор
- **Марина «Скальпель»** — Критик / Devil's Advocate
- **Игорь «Телескоп»** — Системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring — *Spring Boot 3.5 / Java 21 кодбейз, JPA, N+1, конвенции сервисов и мапперов*
- **Тимур «Индекс»** — Data/PostgreSQL — *SQL-миграция на 5 таблиц, data model, индексы*
- **Олег «Замок»** — Security — *новый REST-эндпоинт, multi-tenant domain isolation, BOLA/IDOR*
- **Даша «Компонент»** — Frontend/TS — *DTO-контракт для динамического рендера формы, TS-codegen*

---

## Объект ревью

WT011 «Twin form widget» — face-виджет декларативной формы: иерархия конфигурации **Form → Columns → Sections → Rows → Fields** (5 таблиц, 5 сущностей, 5 сервисов, 5 мапперов, 6 DTO, 1 контроллер, 1 миграция). Относительная ширина через `width_weight` (flex-grow семантика), адаптив через `adaptive_order`/`allow_wrap` (брейкпоинты захардкожены на FE), условная видимость через `twin_pointer_validator_rule_id` на каждом уровне. Pointed-виджет: `target_twin_pointer_id` выбирает твина-источник данных (null = текущий).

Эндпоинт: `GET /private/face/wt011/{faceId}/v1?twinId=...` (read-only, write-операций нет).

---

## Исследовательская база

### Ключевые источники
1. OWASP API Security Top 10 2023, API1 BOLA — https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/ — *Замок*
2. Vlad Mihalcea — N+1 query problem — https://vladmihalcea.com/n-plus-1-query-problem/ — *Бин*
3. Load recursive object graph без N+1 Cartesian Product (JPA/Hibernate) — https://stackoverflow.com/questions/24341533/load-recursive-object-graph-without-n1-cartesian-product-with-jpa-and-hibernate — *Бин*
4. PostgreSQL JSONB vs Relational Schema — https://armordb.org/blog/postgresql-jsonb-vs-relational-schema — *Телескоп, Индекс*
5. Modeling hierarchical tree data in PostgreSQL — https://leonardqmarcq.com/posts/modeling-hierarchical-tree-data — *Индекс*
6. What is Server-Driven UI — https://nativeblocks.io/blog/server-driven-ui-definition/ — *Телескоп*
7. Config-Driven UI: conditional visibility as a graph — https://allahabadi.dev/frontend-system-design/components/config-driven-ui/ — *Скальпель*
8. Dynamic Schema-Driven Forms — failure modes (hidden required field blocks submit) — https://blog.ranveerkumar.com/articles/dynamic-scalable-ui-schema-driven-forms-configurable-screens-notification-systems — *Скальпель, Телескоп*
9. DoorDash — Generic Server-Driven UI Components (discoverability требует тяжёлой документации) — https://careersatdoordash.com/blog/improving-development-velocity-with-generic-server-driven-ui-components/ — *Скальпель*
10. rjsf uiSchema reference (schema/uiSchema/formData separation) — https://rjsf-team.github.io/react-jsonschema-form/docs/api-reference/uiSchema/ — *Компонент*

### Ключевые факты из исследования
- Flat bulk fetch по уровням + сборка в памяти — рекомендуемая JPA-стратегия для глубоких деревьев (JOIN FETCH даёт декартово произведение); ветка реализует именно её через `loadKit` (Бин, [3]).
- Для данных с FK-целостностью (живые ссылки на twin_class_field, i18n, validator rules) нормализованные таблицы предпочтительнее JSONB (Телескоп, Индекс, [4][5]).
- Индустриальные SDUI-провалы: скрытое required-поле блокирует submit; discoverability контракта — главная боль SDUI (Скальпель, [7][8][9]).
- Контракт WT011 соответствует канонической тройке rjsf: uiSchema ≈ дерево WT011, schema ≈ TwinClassFieldV1 в relatedObjects, formData ≈ TwinV2.fieldsMap (Компонент, [10]).

---

## Раунд 1 — Разведка (независимые позиции)

### Олег «Замок» — GO
**Позиция:** Специфичных для WT011 уязвимостей нет. Оба входных id проходят доменную проверку ДО выборки конфига: `faceId` → `FaceService.isEntityReadDenied` (FaceService.java:52-60), `twinId` → `TwinService.isEntityReadDenied` (TwinService.java:201-231). IDOR закрыт на обоих. Дочерние сервисы с `isEntityReadDenied=false` соответствуют системному паттерну (доступ только через проверенного родителя). DTO чистые: без `*I18nId`, без `domainId`, без `twinPointerValidatorRuleId`.
**Найденное:** 2 системных LOW (не блокеры PR): (1) `pointedTwinId` отдаётся безусловно, а read-check target-твина выполняется только при `FaceWidget2TwinMode ≠ HIDE` (FaceWidgetRestDTOMapper.java:30-31) — наследуется всеми WT001–WT011; (2) инвариант child-сервисов не задокументирован и не enforced.
**Ключевой вопрос:** зафиксировать ли инвариант «variants читаются только через проверенный face» в javadoc FaceVariantsService.

### Игорь «Телескоп» — APPROVE без обязательных правок
**Позиция:** Самый дисциплинированный виджет подсистемы: не копирует WT010, а применяет УТОЧНЁННЫЙ паттерн (load* на родителе по docs/conventions/load_method_pattern.md, entity-аннотации TWINS-951, FK-actions с rationale в шапке миграции). Нормализация vs JSONB — правильный выбор (FK-целостность + variant-машинерия на каждом уровне ценой 4 плоских bulk-запросов). Запрос на рендер: ~12-15 плоских queries независимо от размера формы, O(уровни), не O(элементы). Регистрация через `face_component` + docs (строка в §7 + Confluence pageId 2427060233) — ADR-дисциплина.
**Найденное:** MINOR easyLog печатает faceId под меткой «id» (FaceWT011Entity.java:94-102); MINOR недетерминизм сортировки при равных `order`; NOTE validator-rule amplification (до N эвалуаций на рендер, кэш per-request по rule id — FaceTwinPointerValidatorRuleService.java:25-27).
**Ключевой вопрос:** поднимаем ли отсутствие тестов face-подсистемы как отдельный техдолг-тикет (WT011 — первый кандидат).

### Дмитрий «Бин» — APPROVE (с косметическим фиксом easyLog)
**Позиция:** Эталонное расширение face-фреймворка. N+1 исключён конструкцией: batch на каждом уровне через `beforeCollectionConversion`, повторные load в `map()` — no-op благодаря needLoad-фильтру loadKit (EntitySecureFindServiceImpl.java:696-707). Все 4 обязательных override на месте; read-check делегирован face — построчно как WT010. Миграция по всем SQL-конвенциям; FK-действия сверены с прецедентами (WT008 main-cascade, PG002 children-restrict). Потенциальный NPE в FaceWT011FieldRestDTOMapper.java:31 FK-защищён, идентичен референсу.
**Найденное:** из 15 антипаттернов релевантных нарушений нет (N+1 — нет, индексы — есть, authorization — на месте, pagination/validation — N/A для GET конфига). Единственное отклонение — easyLog.
**Ключевой вопрос:** `face_wt011.key` nullable без unique, тогда как `face_wt001.key` NOT NULL — осознанное ослабление?

### Тимур «Индекс» — APPROVED
**Позиция:** Миграция конвенционно чистая; сверил с живой PostgreSQL 17 построчно — расхождения entity↔DDL **ноль** (39 колонок, 5 таблиц). Все 13 FK-колонок проиндексированы; композитные `(parent_id, "order")` покрывают parent-FK по leftmost — дублей нет (NB001-прецедент). EXPLAIN ANALYZE на синтетике (50 форм/5400 полей): Bitmap Index Scan по sibling_order_idx, 0.1 мс. Рост — config-scale, партиционирование не нужно. Объёмная модель правильнее JSONB (FK на twin_class_field, variant-правила).
**Найденное:** MINOR нет CHECK `width_weight > 0` (миграция:80,154 — деление на 0 в weight/sum на FE); MINOR нет UNIQUE(parent_id, order) + нет детерминированного tie-break; NOTE смешанный cascade(main)/restrict(children) на validator_rule — задокументирован, осознан.
**Ключевой вопрос:** где гарантируется детерминированный порядок при равных `order`?

### Марина «Скальпель» — REQUEST CHANGES (мягкий блокер)
**Позиция:** Код аккуратный, но дефолтный ответ эндпоинта не содержит ни дерева формы, ни дескрипторов полей, ни actions — виджет неотрендериваем «из коробки»; требуемый набор из 4-5 show*-параметров нигде не задокументирован в репо. Комментарий миграции (строки 14-16) обещает editability/edit-mode, которые дефолтный ответ не доставляет.
**Pre-mortem топ-сценарии:** (1) «форма пустая, все паникуют» — FE без параметров получает обёртку без columns; (2) «поля чужого класса» — нет связи twin_class_field с классом target-твина, validateEntity=true везде; (3) «required-поле скрыто, submit сломан» — семантика неявная; (4) «удалили правило — пропала форма» — cascade на главной строке сносит 5-табличное дерево; (5) «layout пляшет» — нет tie-break сортировки; (6) «NaN на фронте» — width_weight=0.
**Ключевой вопрос:** осознан ли дефолт pointer-режима SHORT для twinClassField, если без DETAILED форма не рендерится?

### Даша «Компонент» — Approve с обязательными правками документации контракта
**Позиция:** Архитектура контракта правильная — каноническая rjsf-тройка uiSchema/schema/formData; серверная variant-фильтрация сильнее клиентских SHOW/HIDE rules; nullability корректна (коллекции — `[]`, строки — `""`, не null); `id` на каждом уровне — готовые React keys. Структуру DTO менять НЕ надо.
**Найденное:** [MAJOR] вводящий в заблуждение @Schema на twinClassFieldId (FaceWT011FieldDTOv1.java:17-18): descriptor шипится только при DETAILED pointer-режиме, а editability вообще в `TwinV2.fieldsMap[].editable` (TwinFieldDTOv2.java:21); [MAJOR] обязательные show*-параметры скрыты (@Schema(hidden=true) на MapperContext) и не задокументированы — дефолт резолвера = первая константа enum = HIDE (MapperContextHandlerMethodArgumentResolver.java:62-64, FaceMode.java:13), switch в маппере HIDE не матчит → ответ без key/columns; [MINOR] boxed-типы для NOT NULL колонок; [MINOR] нет @RelatedObject на twinClassFieldId; [MINOR] empty-state (`fields: []` после variant-фильтрации) не задокументирован.
**Ключевой вопрос:** где будет жить FE integration guide для WT011 — Swagger параметры скрывает.

### Точки напряжения (выявлены Навигатором)
1. **Дефолтный контракт эндпоинта** — Скальпель считает блокером; Компонент — обязательной правкой документации; остальные 4 проблемой не считали (смотрели код, не DX). Фактология: дефолт = HIDE (не SHORT — поправка Скальпель приняла), но FaceMode-switch — системный паттерн 15+ мапперов, FE всегда передаёт show*-параметры.
2. **Cascade главной строки на validator_rule** — Скальпель: moderate (blast radius 5 таблиц, асимметрия с restrict на детях); Индекс: осознанный задокументированный конвент (WT008/PG002), асимметрия = семантика владения.
3. **Отсутствие twin_class_id на корне** — Скальпель: регрессия дизайна (у WT001 есть); Телескоп: следствие pointed-дизайна (класс известен только в рантайме).

---

## Раунд 2 — Столкновение

### Повестка
Т1 (дефолтный контракт), Т2 (cascade), Т3 (twin_class_id). Навигатор внёс фактологию: `MapperContextHandlerMethodArgumentResolver.java:62-64` — дефолт = первая константа enum = `FaceMode.HIDE`; switch в FaceWT011RestDTOMapper.java:38-52 HIDE не матчит → дефолтный ответ = только базовая обёртка FaceWidgetDTOv1.

### Дискуссия

**Т1. Контракт.**
**Скальпель:** Поправка про HIDE усиливает аргумент. Пункт не про системный дефолт, а про враньё документации по умолчанию: комментарий миграции обещает editability/edit-mode, которых в дефолтном ответе нет. SHORT-ответ таблицы (WT001) был полезен; SHORT-ответ формы бесполезен.
**Компонент:** Согласна по существу, не по классификации. Структура DTO правильная (rjsf-тройка), код не трогаем. Блокер — документация: @Schema обещает descriptor+editability, которые при дефолте не приедут никогда; editability живёт в другом DTO. Фикс — 30 минут.
**Бин:** Паттерн системный, код не меняем; @Schema-фикс и пример запроса — до merge, дёшево.
**Телескоп:** Место для абзаца — docs/architecture/twinfaces_core_architecture.md + Confluence. Серверный пресет-режим «form bundle» — отдельная фича, не этот PR.
**Замок:** Скрытые параметры — не security-граница, проверки на сервере. GO не меняется.
→ **Консенсус:** не блокер кода; must-fix документация в этом PR. Скальпель понижает blocker → must-fix-docs.

**Т2. Cascade.**
**Скальпель:** Blast radius вырос с 1 строки (WT008) до 5 таблиц; одно действие админа то блокируется, то аннигилирует форму.
**Индекс:** Сверил эмпирически по живой базе: cascade-on-main + restrict-on-children = конвент PG002 + свежий WT008. Асимметрия — фича: правило на детях защищено; правило только на главной = «вариант не нужен» → дерево корректно умирает с владельцем. Restrict на главной создаст orphan-варианты — хуже.
**Телескоп:** Шапка миграции (строки 18-19) — мини-ADR. Менять задокументированный выбор по вкусу критика — дрейф конвенций. Достаточно предупреждения в Confluence.
**Скальпель:** Аргумент семантики владения main→children принят. Снимаю до note при условии предупреждения в Confluence-гайде.
→ **Консенсус:** оставить cascade; blast radius документируется в Confluence WT011.

**Т3. twin_class_id.**
**Скальпель:** У WT001 twin_class_id NOT NULL (V1.3.297.02:419); здесь нет — регрессия.
**Телескоп:** Следствие pointed-дизайна: target_twin_pointer_id в рантайме указывает на разные классы. Жёсткий twin_class_id сделал бы форму одноклассовой — потеря гибкости. Выбор варианта под класс — работа twin_pointer_validator_rule_id.
**Компонент:** Деградация определена: поле чужого класса не появится в fieldsMap target-твина → фронт скрывает. Работоспособно; но молчаливая конфиг-ошибка — плохой DX админа → follow-up runtime-варнинг.
**Бин:** Валидации класса место в admin CRUD, которого пока нет. Follow-up.
→ **Консенсус:** осознанный class-agnostic дизайн; follow-up на runtime-варнинг + документирование допущения.

### Статус разногласий (итог)
- **Консенсус достигнут:** по всем трём точкам (Т1 — must-fix docs; Т2 — оставить + документировать; Т3 — осознанный дизайн + follow-up).
- **Раскол сохраняется:** нет.
- **Новые вопросы:** `key` nullable — открытый вопрос автору (осознанно?); где жить FE integration guide (Swagger скрывает show*-параметры) → Confluence 2427060233.

---

## Раунд 3 — Углубление: консолидация повторяющихся находок

Навигатор сгруппировал находки, всплывшие у нескольких экспертов независимо (самый надёжный сигнал панели):

1. **easyLog: faceId под меткой «id»** (Телескоп, Бин, Скальпель — независимо) — FaceWT011Entity.java:94-102: SHORT логирует faceId, default печатает `"faceWT011[id:" + faceId`. Референс WT010 (FaceWT010Entity.java:120-123) логирует id. Фикс: 2 строки, до merge.
2. **Недетерминизм при равных `order`** (Телескоп, Индекс, Скальпель — независимо). Репозитории без ORDER BY; `filterVariants` сортирует Java-side стабильно, но tie-break = heap order БД. Общий `filterVariants` не трогаем (системный). Решение по NB001-прецеденту (findByParentFaceMenuItemIdInOrderByOrderAscKeyAsc): добавить `OrderByOrderAscIdAsc` в derived-запросы 4 репозиториев wt011 — стабильная Java-сортировка поверх детерминированного порядка БД = полный детерминизм. До merge, дёшево.
3. **width_weight без CHECK > 0** (Индекс, Скальпель). CHECK в проекте не приняты → не вводить ad hoc. Follow-up: валидация в admin CRUD + строка в Confluence (вес > 0).
4. **key nullable** (Бин, Скальпель). Открытый вопрос автору; не блокер.

Системные follow-ups (консенсус, за рамками PR): SEC-1 pointedTwinId без read-check при HIDE (все WT001–WT011); javadoc-инвариант child-сервисов; тесты face-подсистемы (WT011 — первый кандидат); validator-rule amplification → Confluence-гайд (переиспользовать rule id); семантика «скрытое сервером поле выпадает из submit-валидации» → FE integration guide.

---

## Quality Gates ✓

- [x] Все 6 экспертов высказались
- [x] Скальпель нашла контраргументы: блокер по дефолтному контракту, cascade-аннигиляция, регрессия twin_class_id — все три проработаны в Раунде 2
- [x] Антипаттерны проверены: Бин — 15 Java-антипаттернов (нарушений нет), Индекс — data-антипаттерны, Замок — OWASP API Top 10, Компонент — FE-контракт
- [x] Рекомендации конкретные: каждая с file:line
- [x] Риски с mitigation strategies
- [x] Источники с URL: 10
- [x] Разногласия документированы (Т1-Т3, Раунд 2)

---

## Синтез

### Ключевые выводы
1. **Код и миграция — эталонные для face-подсистемы.** WT011 применяет уточнённые конвенции (load* на родителе, entity-аннотации TWINS-951, FK-actions с ADR-шапкой), N+1 исключён конструкцией (~12-15 плоских queries на форму), entity↔DDL сверены с живой базой — расхождений ноль. Security: IDOR закрыт на обоих входных id, изоляция унаследована корректно.
2. **Единственная существенная проблема — не код, а контрактная документация.** Дефолтный ответ (все режимы резолвятся в HIDE) не содержит ни дерева, ни дескрипторов, ни actions; 4-5 обязательных show*-параметров скрыты из Swagger и не задокументированы в репо; @Schema на twinClassFieldId обещает descriptor+editability, которые при дефолте не приезжают. Два эксперта (Скальпель, Компонент) вскрыли это независимо — сильный сигнал.
3. **Дизайн-решения, выглядевшие как дефекты (cascade-асимметрия, отсутствие twin_class_id), при разборе подтвердились как осознанные** — с rationale в шапке миграции и pointed-семантике. Роль критика здесь — заставить задокументировать, а не переделать.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|-------------|-----------|-------------|------------------|
| 1 | Исправить @Schema у `twinClassFieldId`: «descriptor ships in relatedObjects when showFaceWT011Field2TwinClassFieldMode=DETAILED; per-twin editability ships in TwinV2.fieldsMap[].editable» (FaceWT011FieldDTOv1.java:17-18) | **Must-fix до merge** | Текущий текст гарантированно породит баги интеграции фронта | Компонент, Скальпель, Бин |
| 2 | В @Operation контроллера (FaceWT011Controller.java:40) перечислить минимальный набор параметров рабочей формы: `showFaceMode=DETAILED&showFaceWT011Field2TwinClassFieldMode=DETAILED&showFaceWidget2TwinMode=DETAILED&showTwinFieldCollectionMode=SHOW`; тот же пример — в Confluence 2427060233 | **Must-fix до merge** | Дефолт = HIDE → ответ без key/columns; параметры скрыты из Swagger | Скальпель, Компонент, Телескоп |
| 3 | Абзац в docs/architecture/twinfaces_core_architecture.md (секция WT011): обязательные параметры + empty-state семантика (пустые rows/sections приходят `[]`, FE схлопывает; «в layout есть, в fieldsMap нет» = скрыть поле) | **Must-fix до merge** | Контракт должен жить в репо, не только в головах | Компонент, Телескоп, Скальпель |
| 4 | easyLog: `FaceWT011Entity.java:94-102` — SHORT → `"faceWT011[" + id + "]"`, default → id вместо faceId (референс FaceWT010Entity.java:120-123) | Рекомендовано (2 строки) | Найдено 3 экспертами независимо; при отладке «какой вариант выбран» лог бесполезен | Бин, Телескоп, Скальпель |
| 5 | Детерминированный порядок siblings: `OrderByOrderAscIdAsc` в derived-запросах 4 репозиториев wt011 (NB001-прецедент) | Рекомендовано (4 строки) | Два соседа с дефолтным order=0 → недетерминированный layout после UPDATE | Телескоп, Индекс, Скальпель |
| 6 | Добавить `@RelatedObject(type = TwinClassFieldDTOv1.class)` на twinClassFieldId — маппер реально postpone'ит во всех non-HIDE режимах, аннотация не солжёт | Рекомендовано | Codegen-потребители увидят связь со схемой | Компонент |
| 7 | Уточнить у автора: `key varchar` nullable — осознанно? (у face_wt001.key NOT NULL) | Открытый вопрос | Возможное ослабление без rationale | Бин, Скальпель |

### Follow-up (НЕ блокеры merge, отдельные тикеты)

| # | Тема | Суть | Инициатор |
|---|------|-----------|-----------|
| F1 | pointedTwinId без read-check target-твина при FaceWidget2TwinMode=HIDE | Системное, наследуется WT001–WT011: id утекает без проверки (внутридоменная утечка идентификатора). Тикет на FacePointedService/FaceWidgetRestDTOMapper | Замок, Скальпель |
| F2 | Инвариант child-сервисов | javadoc в FaceVariantsService: «variants читаются только через проверенный face; isEntityReadDenied=false — осознанный инвариант» | Замок |
| F3 | Тесты face-подсистемы | 5-уровневый WT011 — первый кандидат на integration-тест (testcontainers уже в проекте) | Телескоп, Скальпель, Бин |
| F4 | Validator-rule amplification | Форма с N разными rule id = N эвалуаций на рендер; Confluence-гайд: переиспользовать rule id между элементами | Телескоп |
| F5 | Runtime-варнинг при несовпадении класса twin_class_field и класса target-твина | Молчаливая конфиг-ошибка; валидация полноценная — при появлении admin CRUD | Компонент, Бин, Телескоп |
| F6 | width_weight > 0 | Валидация при появлении admin CRUD + строка в Confluence (CHECK в проекте не приняты) | Индекс, Скальпель |
| F7 | Blast radius удаления validator rule | Предупреждение в Confluence WT011: правило на главной строке владеет деревом, удаление сносит вариант целиком | Скальпель, Индекс |
| F8 | Скрытое required-поле vs submit | FE integration guide: скрытое сервером поле выпадает из валидации и payload | Скальпель, Компонент |
| F9 | Серверный пресет-режим «form bundle» | Один параметр вместо 4-5 show*-ручек; отдельная фича | Компонент, Телескоп |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|------|------------|---------|------------|----------|
| FE-разработчик получит «пустую форму», следуя дефолтному контракту | Высокая без правок 1-3; низкая с ними | Потеря времени интеграции, ложные баг-репорты на бэк | Must-fix правки 1-3 до merge | Автор PR |
| Недетерминированный layout при равных order | Средняя (дефолт order=0) | Визуальное «плавание» формы после правок конфига | Рекомендация 5 | Автор PR |
| Конфиг-ошибка: поле чужого класса молча скрыто | Средняя (ручной SQL-конфиг) | Поле не отображается без объяснений | F5 + гайд | Platform team |
| Массовое удаление формы при удалении validator rule | Низкая (админ-операция) | Потеря конфига варианта целиком | F7 документирование; FK-семантика осознана | Platform team |

### Инсайты
- **Две независимые экспертизы (критик и FE) сошлись на одной проблеме разными путями** — Скальпель через pre-mortem «форма пустая», Компонент через чтение @Schema глазами потребителя. Независимое пересечение = самый надёжный сигнал панели.
- **WT011 — первый виджет, где SHORT-дефолт системного FaceMode-паттерна нефункционален**: у таблиц (WT001) SHORT нёс полезное содержимое, у формы без descriptor рендерить нечего. Копирование системного паттерна без пересчёта под use case — тонкий тип долга, который стоит явно фиксировать при появлении новых виджетов.
- **Шапка миграции как мини-ADR** (rationale FK-действий, ссылки на прецеденты WT008/PG002) — практика, которую панель рекомендует распространить на все face-миграции.
- **Архитектурно WT011 — каноническая rjsf-тройка** (uiSchema = дерево WT011, schema = TwinClassFieldV1, formData = TwinV2.fieldsMap): платформа независимо пришла к индустриальному паттерну schema-driven forms — это валидация дизайна.

### Нерешённые разногласия
Нет. Все три точки напряжения закрыты консенсусом в Раунде 2. Открытый вопрос к автору (не разногласие): осознанность nullable `key`.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** Снимаю request-changes до must-fix-docs. Код чистый; мои три претензии разрешились: контракт будет задокументирован (правки 1-3), cascade защищён семантикой владения и задокументирован, twin_class_id — осознанный class-agnostic дизайн. Панель сработала: два моих сценария провала (пустая форма, пляшущий layout) конвертировались в дешёвые правки до merge, а не в продакшн-инциденты после.
- **Игорь «Телескоп»:** APPROVE. Самый дисциплинированный виджет подсистемы; load*-конвенция и ADR-шапка миграции — образец для следующих WT. Системный долг (тесты, validator-amplification) вынесен в follow-up'ы — правильно, это не долг ветки.
- **Дмитрий «Бин»:** APPROVE. N+1 исключён конструкцией, конвенции соблюдены построчно, единственный код-фикс — easyLog на 2 строки. Мержить после правок документации.
- **Тимур «Индекс»:** APPROVED. Модель сверена с живой базой — расхождений ноль; индексы покрывают и FK, и sibling-ORDER паттерн; объёмы исключают проблемы роста. Два minor-усиления (CHECK, tie-break) разнесены: tie-break — сейчас (через ORDER BY, не CHECK), CHECK — в follow-up с admin CRUD.
- **Олег «Замок»:** GO. Специфичных уязвимостей нет; оба входных id проверяются по домену до выборки данных. Два системных LOW (pointedTwinId при HIDE, инвариант child-сервисов) — в отдельные тикеты, они старше этой ветки.
- **Даша «Компонент»:** Approve после правок 1-3. Контракт архитектурно правильный (rjsf-совместимая тройка, nullability корректна, серверная variant-фильтрация — сильное решение); проблемы — только в точности документации, и они закрываются за полчаса.

---

## Источники
1. https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/
2. https://www.indusface.com/learning/owasp-api-top-10-broken-object-level-authorization/
3. https://vladmihalcea.com/n-plus-1-query-problem/
4. https://stackoverflow.com/questions/24341533/load-recursive-object-graph-without-n1-cartesian-product-with-jpa-and-hibernate
5. https://thorben-janssen.com/hibernate-best-practices/
6. https://armordb.org/blog/postgresql-jsonb-vs-relational-schema
7. https://dev.to/abdullahmubin/postgresql-design-at-scale-normalization-vs-jsonb-a-real-world-guide-21k9
8. https://leonardqmarcq.com/posts/modeling-hierarchical-tree-data
9. https://appmaster.io/blog/postgresql-jsonb-vs-normalized-tables
10. https://nativeblocks.io/blog/server-driven-ui-definition/
11. https://allahabadi.dev/frontend-system-design/components/config-driven-ui/
12. https://blog.ranveerkumar.com/articles/dynamic-scalable-ui-schema-driven-forms-configurable-screens-notification-systems
13. https://dev.to/dmnchzl/how-to-server-driven-ui-and-why-4an3
14. https://www.mdpi.com/2674-113x/5/4/52
15. https://careersatdoordash.com/blog/improving-development-velocity-with-generic-server-driven-ui-components/
16. https://github.com/MobileNativeFoundation/discussions/discussions/47
17. https://rjsf-team.github.io/react-jsonschema-form/docs/api-reference/uiSchema/

---

*Протокол сгенерирован навыком «Экспертная панель»*
