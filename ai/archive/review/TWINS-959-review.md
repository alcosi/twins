# Протокол экспертной панели

**Дата:** 2026-12-02
**Задача:** Code review ветки TWINS-959 (коммит f892bcd6a, diff vs main 2e0277009, 6 файлов: entity, DTO, mapper, service, 2 миграции) — оценка готовности к мержу в main. Фича: флаг `counter_aggregate` для face NB001 menu items (бейдж = сумма счётчиков прямых потомков) + миграция `parent_hierarchy_tree` (ltree) с wrapper-триггерами, запрещающими циклы parent.
**Тип:** Код-ревью

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор (работал в основном контексте)
- **Марина «Скальпель»** — Критик / Devil's Advocate
- **Игорь «Телескоп»** — Системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring архитектор — *Причина подключения: diff содержит entity/DTO/mapper/service на Java 21 + Spring Boot 3.5*
- **Тимур «Индекс»** — PostgreSQL/DBA — *Причина подключения: две Flyway-миграции с ltree, plpgsql-триггерами, backfill и NOT NULL-контрактами*

---

## Исследовательская база

### Ключевые источники
1. PostgreSQL ltree docs — https://www.postgresql.org/docs/current/ltree.html — *Тимур (label ≤256B, path ≤65535B, uuid-hex валиден)*
2. LTREE vs Adjacency List vs Closure Table — https://dev.to/dowerdev/implementing-hierarchical-data-structures-in-postgresql-ltree-vs-adjacency-list-vs-closure-table-2jpb — *Тимур, Игорь (гибрид adjacency(write)+ltree(read) — стандартный паттерн)*
3. PostgresOnline: Using LTree to Represent Hierarchy — http://postgresonline.com/article_pfriendly/173.html — *Тимур, Игорь (канонический trigger-maintained path — ровно наш случай)*
4. drawdb: How to store a tree in SQL — https://www.drawdb.app/blog/hierarchical-data-sql — *Тимур, Игорь (канонический cycle-guard BEFORE UPDATE OF parent_id; FK одного уровня циклы не ловит)*
5. Do's and Don'ts of Storing Large Trees in PostgreSQL — https://leonardqmarcq.com/posts/dos-and-donts-of-modeling-hierarchical-trees-in-postgres — *Игорь (subtree move = O(subtree) rewrite; recursive CTE без guard уходит в бесконечность)*
6. NetBox issue #23130 — https://github.com/netbox-community/netbox/issues/23130 — *Марина, Тимур (ltree-операторы в WHEN-клаузах триггеров ломают pg_dump/restore; наши триггеры без WHEN — не подвержены)*
7. PostgreSQL BUG #17134 — https://www.postgresql.org/message-id/17134-41b9adb547cb6e8e%40postgresql.org — *Марина (operator does not exist: ltree = ltree при restore вне search_path)*
8. Gearset: business logic in triggers — https://docs.gearset.com/en/articles/14121580-code-reviews-rule-business-logic-in-triggers ; Brandur — https://brandur.org/fragments/code-database-vs-app — *Марина (БД владеет инвариантами, приложение — политиками; наша раскладка соответствует)*
9. Flyway migration patterns catalog — https://nugrahafajar.my.id/series/learn-java-database-migrations/learn-java-database-migrations-part-033-patterns-and-anti-patterns-catalog/ ; zero-downtime PostgreSQL migrations — https://www.michal-drozd.com/en/blog/zero-downtime-postgresql-migrations/ — *Марина (идемпотентный backfill + verify, стадийный NOT NULL, rollback-план)*
10. Spring Data JPA entity design — https://protsenko.dev/spring-data-jpa-best-practices-entity-design-guide/ ; DeepSource JAVA-E1054 — https://deepsource.com/directory/java/issues/JAVA-E1054 — *Дмитрий (wrapper Boolean + `Boolean.TRUE.equals` против NPE)*
11. N+1 problem — https://www.baeldung.com/spring-hibernate-n1-problem ; https://vladmihalcea.com/n-plus-1-query-problem/ — *Дмитрий*
12. Spring Boot review checklists — https://www.cubic.dev/standards/spring-boot ; https://dev.to/kavitha_pazhanee_034b29ef/spring-boot-spring-data-jpa-code-review-checklist-595m — *Дмитрий*
13. Bottom-up rollup по иерархии — https://sqlbook.io/books/1467636577420185600/ranking-within-hierarchies-the-bottom-up-rollup-pattern/section/1467636577466322944 ; DFS — https://www.baeldung.com/java-depth-first-search — *Дмитрий (post-order rollup паттерн)*

### Ключевые факты из исследования
- Trigger-maintained materialized path поверх adjacency-list FK — канонический паттерн (PostgresOnline, drawdb); наш BEFORE-compute соответствует и архитектурно ЛУЧШЕ эталона twin_class (AFTER detect/update требует второй UPDATE на строку).
- Циклы в adjacency list FK не предотвращает — нужен триггер с проверкой «новый parent не потомок узла» (drawdb). Наша label-проверка по дереву родителя даёт O(1) вместо O(depth) walk.
- ltree-операторы в WHEN-клаузах триггеров ломают pg_dump/restore (NetBox #23130, PG BUG #17134) — наши триггеры column-list без WHEN, не подвержены.
- Двойная защита `UPDATE OF parent_col` + `IS DISTINCT FROM` корректно гасит Hibernate full-column UPDATE (без @DynamicUpdate все колонки в SET).
- `Boolean.TRUE.equals(...)` — канонический fix NPE-риска boxed Boolean в условии (DeepSource JAVA-E1054).

---

## Раунд 1 — Разведка (независимые позиции)

### Дмитрий «Бин» (Java/Spring)
**Позиция:** МЕРЖИТЬ с двумя обязательными мелкими правками: (1) коммент маппера с выдуманным именем триггера + честная оговорка про backlog; (2) unit-тест `aggregateCounter` (5 кейсов, pure logic). Порядок вызовов в `map()` — textbook post-order rollup; N+1 не усугублен (агрегация ноль запросов, loadKit пропускает загруженное); конвенции соблюдены (wrapper Boolean, Boolean.TRUE.equals, SpecOnly-триплет).
**Найденные антипаттерны:** 🟡 stack-safety через ещё не задеплоенный триггер (окно «цикл → SOError» до переноса .05); 🟡 нет тестов на критичный path; 🔴 N+1 — НЕ обнаружен; остальные красные флаги не применимы.
**Рекомендуемые паттерны:** post-order rollup (применён); batch-load через loadKit (применён); follow-up: level-wide батчинг childs; unit-тест.
**Ключевой вопрос:** семантика «own search wins» — зафиксированное требование? Не должен ли `validateEntity` отвергать aggregate+searchId?

### Марина «Скальпель» (Критик)
**Позиция:** МЕРЖИТЬ с обязательными правками, блокеров нет. Атаковала restore-устойчивость (NetBox/PG-баги — неприменимы), синхронность агрегации, FK-семантику, backfill — все гипотезы опровергнуты кодом. Must-fix до мержа: коммент (честность документации); must-fix после: gate-test на DB-инвариант (прецедент TWINS-951/955) + решение race в cycle_check.
**Найденные проблемы:** 🟡 невалидное имя триггера в комменте (minor, must-fix); 🟡 нет автотеста на инвариант и aggregateCounter (**major**, follow-up); 🟡 race двух конкурентных репарентов в cycle_check (SELECT без блокировки); 🟡 агрегат суммирует DISABLED/HIDDEN детей; 🟡 nullable Boolean vs NOT NULL колонка; 🟡 batch-репарент в одном statement порядок-зависим; 🟡 validateEntity молча допускает aggregate+searchId.
**Ключевой вопрос:** нет ли путей map() без заполненных children (postpone/MANAGED/HIDE)? FE-контракт бейджей DISABLED/HIDDEN?

### Игорь «Телескоп» (Системный аналитик)
**Позиция:** МЕРЖИТЬ с одним тривиальным must-fix (коммент mapper:38). Миграция верифицирована на живой PG 17 (backfill, self-parent, multi-hop cycle, reparent-rebuild, fail-loud на циклических данных); aggregate-логика протрейсена по `RestListDTOMapper` и корректна; триггеры строго по wrapper-конвенции и ЛУЧШЕ twin_class (BEFORE-compute); циклы — реальный существующий DoS-вектор, который ветка устраняет; компиляция зелёная.
**Найденные проблемы:** 🟡 коммент mapper:38; 🟡 reparent race (known limitation); 🟡 нет закоммиченных тестов; 🟡 double-count семантика не задокументирована (sum-of-badges может превышать уникальных twin'ов); 🟡 FE-контракт: Confluence NB001 (2418802947) по §11 twinfaces_core_architecture; 🟢 backlog-coupling: гарантия коммента активна только после применения .05; 🟢 perf drift: повторный COUNT одного searchId на разных уровнях.
**Ключевой вопрос:** placement aggregateCounter (сервис vs mapper); null vs 0 семантика (zero-suppression теперь наследуется агрегатами); FOR UPDATE или known limitation?

### Тимур «Индекс» (PostgreSQL/DBA)
**Позиция:** Approved для мержа, ни одного blocker/major. Эмпирически прогнал на локальной PG 17 четыре сценария поверх verify-скрипта автора: pre-existing цикл (fail-loud срабатывает), атомарный swap A↔B (отклонён), bulk reparent одним statement (консистентен), Hibernate no-op update (гасится guard). Wrapper-конвенция соблюдена полностью; колонка не маппится в Java → stale-overwrite невозможен; рекурсия rebuild не упирается в max_stack_depth; GiST не нужен.
**Найденные антипаттерны:** 🟡 денормализация (materialized path) — обоснована, принята как паттерн; 🟡 deploy-time fail-loud (нужен pre-release data-check); 🟡 коммент «cycle or dangling parent» неточен (dangling невозможен при enforced FK); 🟡 tree-колонка уязвима к ручному SQL-дрейфу; остальные флаги не применимы.
**Рекомендуемые паттерны:** pre-release data gate; GiST отдельной миграцией при появлении `<@/@>`-consumer'ов; контракт «Java никогда не пишет parent_hierarchy_tree»; non-null гарантия counterAggregate при insert.
**Ключевой вопрос:** скоуп — consumer'ов колонки в Java пока 0, миграция опережающая (под TWINS-949); подтвердить скоуп TWINS-959.

### Точки напряжения (выявлены Навигатором)
1. **Race в cycle_check** — Марина: `FOR UPDATE` (deadlock приемлем); Игорь: documented known limitation; Тимур: угроза только межтранзакционная; Дмитрий: не blocker.
2. **Тесты до/после мержа** — Дмитрий: unit до; Марина: gate-test major после (прецедент); Игорь: minor после.
3. **Тикет миграций 949/959** — Дмитрий и Тимур независимо: переименовать до переноса.
4. **DISABLED/HIDDEN в сумме** — Марина: возможное расхождение с FE; никто не подтвердил FE-контракт.
5. **Placement aggregateCounter** — Игорь: вопрос конвенции; Дмитрий: одобрено.
6. **Double-count семантика** — Игорь: документировать caveat; изменения кода никто не требовал.

---

## Раунд 2 — Столкновение

### Повестка (от Навигатора)
Шесть точек напряжения выше.

### Дискуссия

**По race:** Марина атаковала «цикл ломает то самое, что ветка чинит». Игорь ответил ключевым различием: цикл через race — НЕ тихая коррупция, а шумный отказ (первый же navbar-запрос → StackOverflow → мгновенное обнаружение, починка ручным SQL); `FOR UPDATE` дал бы deadlock-ошибки на легитимных одновременных правках при той же частоте события (~0, ручные SQL-правки конфига). Тимур подтвердил эмпирику: одиночный swap A↔B одним statement отклонён, угроза только межтранзакционная. **Консенсус: FOR UPDATE не вводить; known limitation комментом в header .05 + release-note.** Марина приняла аргумент «шумный отказ».

**По тестам:** Дмитрий настоял: unit на pure logic — десять минут, нет причин откладывать за мерж. Марина уточнила свой major: не unit, а инвариант — «гарантия "endless looping is impossible" устная, пока gate-test не умер в CI» (прецеденты TWINS-951/955). Игорь предложил компромисс. **Консенсус: unit-тест aggregateCounter — must-fix до мержа; интеграционный testcontainers-тест по спецификации Temp/nb001_hierarchy_tree_verify.sql — must-fix сразу после.**

**По тикету:** независимая конвергенция Дмитрия и Тимура. Контекст: TWINS-949 — родительский эпик navbar counters (V1.4.395.01 под ним), ветка — TWINS-959. **Консенсус: переименовать файлы и шапки .04/.05 до мержа; заодно поправить неточный «cycle or dangling parent» (dangling невозможен при enforced FK).**

**По DISABLED/HIDDEN:** Марина предупредила о «врущем» бейдже, если FE скрывает disabled-пункты. Дмитрий проверил: DTO отдаёт всех детей со статусом-флагом, бейджи считаются независимо от status — сумма консистентна с отданным payload. Игорь связал с пунктом Confluence §11. **Консенсус: поведение задокументировать (Confluence + ADR); status-фильтр не вводить без подтверждённого FE-контракта.**

**По placement:** Дмитрий: javadoc фиксирует контракт «после заполнения детей», коммент у вызова стоит; возвращаемое значение вместо мутации — косметика. **Консенсус: как есть.**

**По double-count:** Игорь: badge = сумма бейджей — осознанная формулировка фичи; дубли при пересекающихся search'ах — семантика, не баг. **Консенсус: задокументировать caveat, код не менять.**

### Статус разногласий (итог Навигатора)
- **Консенсус достигнут:** race → documented known limitation; тесты → unit до мержа + интеграционный после; тикет → переименовать; DISABLED/HIDDEN и double-count → документация; placement → как есть.
- **Раскол сохраняется:** валидация aggregate+searchId (reject vs документация) — вынесено в Раунд 3.
- **Новые вопросы:** контракт триггер-owned колонки (Тимур) — вынесен в Раунд 3.

---

## Раунд 3 — Углубление

### Фокус
Пакет must-fix правок; контракт триггер-owned колонки; раскол по валидации конфигурации.

### Дискуссия
**Тимур:** колонка NOT NULL безопасна именно потому, что Java её не маппит: stale-overwrite невозможен, insert'ы заполняет триггер. Будущий MANAGED-маппинг `parent_hierarchy_tree` в entity молча сломает Java-insert'ы. **Принято: ADR-заметка «tree-колонка owned by trigger, в entity не маппится» — follow-up.**

**Марина + Тимур:** nullable `Boolean` при NOT NULL колонке — при появлении Java CRUD insert с неустановленным флагом упадёт на constraint (full-column INSERT с явным null пробивает NOT NULL, default не спасёт). **Принято: `private Boolean counterAggregate = false;` в entity — must-fix, однострочная страховка.**

**Тимур:** GiST откладываем до появления `<@/@>`-consumer'ов — seqscan оптимален на десятках строк. Игорь согласен. **Консенсус.**

**Валидация aggregate+searchId (раскол):** Дмитрий предлагал reject противоречивой конфигурации. Марина возразила: reject ломает легитимную задокументированную семантику «own search wins»; warning показать некому (нет UI). **Разрешено в пользу документации: @Schema `counterTwinSearchId` дополнить оговоркой; reject не вводить.** Зафиксировано как принятый трейдофф, не полный консенсус Дмитрия.

### Статус
Все вопросы закрыты; единственное нерешённое разногласие (валидация конфигурации) задокументировано с принятым трейдоффом.

---

## Quality Gates ✓

- [x] Все эксперты высказались (4/4, независимые отчёты Раунда 1)
- [x] Марина нашла контраргументы: 7 находок, включая атаку на «устную гарантию» инварианта и race-сценарий; steel man защиты сформулирован и атакован
- [x] Антипаттерны проверены: Дмитрий — 15-флаговый чеклист (1 обнаружен как риск, N+1 опровергнут); Тимур — 15-флаговый (4 minor, остальные не применимы); Марина — методология Red Team/Pre-Mortem; Игорь — NFR/FMA
- [x] Рекомендации конкретные: файл:строка, имена триггеров, номера миграций, Confluence page id
- [x] Риски с mitigation strategies (таблица ниже)
- [x] Источники с URL: 13 источников
- [x] Разногласия документированы (включая нерешённое)

---

## Найденные проблемы в коде (сводно)

| # | Проблема | Где | Серьёзность | Статус |
|---|----------|-----|-------------|--------|
| 1 | Коммент ссылается на несуществующий триггер `face_nb001_menu_item_compute_tree_trigger`; реальные: `..._before_insert_wrapper_trigger` / `..._before_update_wrapper_trigger` | FaceNB001MenuItemRestDTOMapper.java:38 | minor (must-fix: несёт safety-обоснование рекурсии) | до мержа |
| 2 | Миграции названы TWINS-949, ветка/коммит — TWINS-959 | V1.4.397.04/.05 (имена файлов + шапки) | minor (must-fix: точность тикет-трекинга) | до мержа |
| 3 | Неточный коммент «cycle or dangling parent» (dangling невозможен при enforced FK) | V1.4.397.05:176-177 | minor | до мержа (в том же пакете) |
| 4 | Nullable `Boolean counterAggregate` при NOT NULL колонке — будущий Java-insert с null пробьёт constraint | FaceNB001MenuItemEntity.java:57-58 | minor (страховка: default false) | до мержа |
| 5 | Нет автотестов: unit на aggregateCounter; gate-test на DB-инвариант (прецедент TWINS-951/955) | core/src/test — 0 hits | unit — до мержа; интеграционный — **major** после | must-fix |
| 6 | Race конкурентных репарентов в cycle_check (SELECT без FOR UPDATE, READ COMMITTED) | V1.4.397.05:34-37 | minor (шумное обнаружение, ~0 вероятность) | known limitation, коммент в header .05 |
| 7 | Агрегат суммирует DISABLED/HIDDEN детей; FE-контракт не подтверждён | FaceNB001MenuItemService.java:169-173 | minor | документировать (Confluence), open question FE |
| 8 | Double-count: sum-of-badges дублирует twin'ов при пересекающихся search'ах; zero→null suppression наследуется агрегатами | семантика DTO | minor | документировать (Confluence + ADR) |
| 9 | FE-контракт изменён: поле counterAggregate в DTO — Confluence NB001 (2418802947) по §11 twinfaces_core_architecture | FaceNB001MenuItemDTOv1.java | minor | после мержа (must-fix) |
| 10 | validateEntity молча допускает aggregate+searchId (silent win задокументирован) | FaceNB001MenuItemService.java:52-72 | minor | документировать в @Schema; reject не вводить (трейдофф) |
| 11 | Backlog-coupling: гарантия коммента mapper:38 активна только после применения .05 | процесс | note | релиз атомарно 04+05+код; pre-flight SELECT |
| 12 | Perf drift: повторный COUNT одного searchId на разных уровнях (counts-map per вызов) | FaceNB001MenuItemService.java:132 | note (pre-existing) | follow-up кандидат |

Блокеров для мержа НЕТ.

---

## Синтез

### Ключевые выводы
1. **Вердикт панели 4/4: МЕРЖИТЬ с must-fixes; блокеров нет.** Все независимые позиции сошлись на «мержить с обязательными правками»; архитектурные атаки критика опровергнуты кодом и живой верификацией на PG 17.
2. **Раскладка слоёв правильная:** БД владеет инвариантом cycle-free (ltree + wrapper-триггеры строго по docs/conventions/db_trigger_functions_convention.md; BEFORE-compute архитектурно ЛУЧШЕ эталона twin_class — строка вставляется с готовым деревом без второго UPDATE); Java владеет вычислением бейджа (post-order rollup по уже загруженному для рендера дереву, ноль дополнительных запросов, N+1 не усугублен).
3. **Главная системная находка:** safety-комментарий маппера декларирует гарантию, которая физически активна только после применения V1.4.397.05 из backlog — документация должна быть честной, а инвариант — защищён gate-тестом («гарантия устная, пока её некому умереть в CI»).

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|-------------|-----------|-------------|------------------|
| 1 | Исправить коммент mapper:38 → реальные имена триггеров + оговорка «защита действует после применения V1.4.397.05» (вернуть смысл старого «be afraid» до релиза) | Критический (тривиальный) | Коммент несёт safety-обоснование рекурсии; неверная ссылка дезинформирует | все 4 |
| 2 | Переименовать V1.4.397.04/.05: TWINS-949 → TWINS-959 (файлы + шапки); поправить «cycle or dangling parent» → «cycle» | Высокий | Точность тикет-трекинга; dangling невозможен при enforced FK | Дмитрий, Тимур |
| 3 | `private Boolean counterAggregate = false;` в entity | Высокий | Страховка NOT NULL при будущем Java CRUD (full-column INSERT с null пробивает constraint) | Марина, Тимур |
| 4 | Unit-тест `aggregateCounter` (5 кейсов: own search wins / нет флага / пустые дети / сумма / null-badge) | Высокий | Pure logic, дёшево, закрывает критичный path | Дмитрий (до мержа), Марина, Игорь |
| 5 | Коммент known-limitation про race cycle_check в header .05 | Средний | Честная документация принятого риска | Марина, Игорь |
| 6 | Интеграционный gate-test миграции (backfill/self-parent/cycle/reparent) по спецификации Temp/nb001_hierarchy_tree_verify.sql | Высокий (после мержа) | Инвариант, на котором построена рекурсия маппера; прецедент TWINS-951/955 | Марина (major), Игорь |
| 7 | Confluence NB001 (2418802947): поле counterAggregate, семантика sum-of-badges, double-count caveat, zero→null, DISABLED/HIDDEN в сумме | Высокий (после мержа) | §11 twinfaces_core_architecture: FE-контракт изменён | Игорь, Марина |
| 8 | ADR-заметка: ltree-модель NB001 как новый эталон (BEFORE-compute), fail-loud, контракт «tree-колонка owned by trigger, в entity не маппится», GiST отложен | Средний | Будущий MANAGED-маппинг колонки молча сломает Java-insert'ы | Игорь, Тимур |
| 9 | Release notes: pre-flight verify-SELECT «строки без дерева» по env'ам до переноса .05 из backlog | Средний | fail-loud не должен стать сюрпризом при деплое | Тимур, Марина, Игорь |
| 10 | Документировать в @Schema counterTwinSearchId: «own search wins при обоих заданных» | Низкий | Silent win сейчас виден только в javadoc | Марина (Дмитрий предлагал reject — не принято) |
| 11 | Follow-up кандидаты: level-wide батчинг childs; dedupe counts-map по всему дереву; retry падающего search в loadCounters | Низкий | Pre-existing, не этой ветки | Дмитрий, Игорь |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|------|------------|---------|------------|----------|
| Цикл в данных до применения .05 → SOError на navbar endpoint | Низкая (ручные SQL-правки) | Среднее (500 на hot path) | Честный коммент (must-fix #1); релиз атомарно 04+05+код; шумное обнаружение | Релиз-процесс |
| Deploy-time fail-loud на env с pre-existing циклом | Низкая | Высокое (деплой заблокирован) | Pre-flight verify-SELECT по env'ам (рекомендация #9); DDL транзакционна → чистый откат, fix-and-rerun | DBA / релиз |
| Reparent race → цикл с битым деревом | Очень низкая (2 одновременных ручных репарента) | Среднее (SOError до ручного repair) | Known limitation (must-fix #5); шумное обнаружение; repair = walk-скрипт из миграции | Принят панелью |
| Дрейф двух реализаций tree-compute (trigger fn vs backfill walk) | Низкая | Низкое | One-shot walk только в backfill; repair-скрипт зафиксирован в Temp; ADR | Тимур следит |
| Ручной SQL-дрейф tree-колонки в обход триггеров | Низкая | Среднее | ADR-контракт «Java не маппит колонку» (#8); gate-test (#6) ловит регрессию триггеров | ADR |
| FE-контракт DISABLED/HIDDEN в сумме не подтверждён | Неизвестна | Низкое (визуальное расхождение) | Open question к FE; DTO консистентен (children и бейджи отдаются для всех статусов) | FE-команда |

### Инсайты
- **BEFORE-compute строго лучше twin_class-эталона** (AFTER detect + update_tree требует второй UPDATE на вставленную строку) — NB001-модель кандидат на новый эталон для будущих деревьев (зафиксировать в ADR).
- **Цикл через race — шумный отказ, не тихая коррупция** (SOError на первом же запросе) — это различие перевернуло резолюцию race с «FOR UPDATE» на «приемлемый known limitation».
- **NOT NULL колонка безопасна именно потому, что Java её не маппит** — контракт хрупкий к будущему MANAGED-маппингу; зафиксирован в ADR-рекомендации.
- **4/4 независимая конвергенция** на двух дефектах документации (имя триггера в комменте, тикет в миграциях) — подтверждает их реальность; ни один эксперт не нашёл blocker.
- Триггерная защита циклов устраняет **реальный существующий DoS-вектор**: старый коммент «be afraid of endless looping!» описывал бесконечную рекурсию convertCollection → SOError на каждом navbar-запросе при битых данных.

### Нерешённые разногласия
- **Валидация сочетания counterAggregate=true + counterTwinSearchId:** Дмитрий предлагал reject противоречивой конфигурации; Марина/панель — документация (reject ломает задокументированную легитимную семантику «own search wins», warning показать некому). Принят трейдофф: @Schema-документация, reject не вводится. Позиция Дмитрия зафиксирована.

---

## Финальные позиции экспертов (по 2-3 предложения)

- **Марина «Скальпель»:** Мержить с обязательными правками. Каждая моя атака (restore-устойчивость, синхронность, FK, backfill) опровергнута кодом — ветка соответствует канонам. Но safety-гарантия рекурсии останется устной, пока gate-test не умрёт в CI, — must-fix сразу после мержа, без исключений.
- **Игорь «Телескоп»:** Мержить с тривиальным must-fix (коммент). Миграция верифицирована на живой PG 17 по пяти сценариям плюс fail-loud; триггеры строго по конвенции и архитектурно лучше twin_class; ветка устраняет существующий DoS-вектор. Follow-ups: тест, Confluence, ADR — все дёшевы.
- **Дмитрий «Бин»:** Мержить с двумя десятиминутными правками (коммент + unit-тест). Порядок вызовов — textbook post-order rollup с нулём дополнительных запросов; конвенции соблюдены; N+1 не обнаружен. Миграция .05 — образцовая: fail-loud, cycle-safe backfill, column-list triggers, verify-скрипт.
- **Тимур «Индекс»:** Approved. Schema sound, trigger-архитектура соответствует конвенции и каноническим паттернам, cycle-prevention проверен эмпирически на четырёх дополнительных сценариях, rollback чистый, индексная политика соответствует объёму данных. Обязателен pre-release data gate по env'ам — fail-loud не должен стать сюрпризом при деплое.

---

## Источники
1. https://www.postgresql.org/docs/current/ltree.html
2. https://dev.to/dowerdev/implementing-hierarchical-data-structures-in-postgresql-ltree-vs-adjacency-list-vs-closure-table-2jpb
3. http://postgresonline.com/article_pfriendly/173.html
4. https://www.drawdb.app/blog/hierarchical-data-sql
5. https://leonardqmarcq.com/posts/dos-and-donts-of-modeling-hierarchical-trees-in-postgres
6. https://github.com/netbox-community/netbox/issues/23130
7. https://www.postgresql.org/message-id/17134-41b9adb547cb6e8e%40postgresql.org
8. https://docs.gearset.com/en/articles/14121580-code-reviews-rule-business-logic-in-triggers
9. https://brandur.org/fragments/code-database-vs-app
10. https://nugrahafajar.my.id/series/learn-java-database-migrations/learn-java-database-migrations-part-033-patterns-and-anti-patterns-catalog/
11. https://www.michal-drozd.com/en/blog/zero-downtime-postgresql-migrations/
12. https://protsenko.dev/spring-data-jpa-best-practices-entity-design-guide/
13. https://deepsource.com/directory/java/issues/JAVA-E1054
14. https://www.baeldung.com/spring-hibernate-n1-problem
15. https://vladmihalcea.com/n-plus-1-query-problem/
16. https://www.cubic.dev/standards/spring-boot
17. https://dev.to/kavitha_pazhanee_034b29ef/spring-boot-spring-data-jpa-code-review-checklist-595m
18. https://sqlbook.io/books/1467636577420185600/ranking-within-hierarchies-the-bottom-up-rollup-pattern/section/1467636577466322944
19. https://www.baeldung.com/java-depth-first-search

---

*Протокол сгенерирован навыком «Экспертная панель»*
