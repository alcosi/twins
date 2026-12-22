# PR-TWINS-976 — экспертная панель: code review ветки TWINS-976

**Дата:** 2026-12-19 · **Ветка:** TWINS-976 (2 коммита, 6 файлов, +386/−11) → main
**Фича:** вложенные табы (`parent_face_pg002_tab_id`, ltree-иерархия с триггерами) + counter-badges (`counter_twin_search_id`, `counter_aggregate`) для PG002-страниц; полная аналогия `face_nb001_menu_item`.

## Вердикт панели: MERGE WITH MUST-FIXES

Ядро (SQL-миграция, entity, SpecOnly-тройники) — зрелое, эталонно-последовательный порт nb001. Но в текущем виде **вложенность не работает глубже 1 уровня, а counter-агрегация — мёртвый код** (BLOCKER №1). Фикс — одна строка; после него и мелких must-fix — мержить.

## Состав панели

| Эксперт | Роль | Вердикт Раунда 1 |
|---|---|---|
| Марина «Скальпель» | критик / Devil's Advocate | BLOCK (до одного фикса) |
| Игорь «Телескоп» | системный аналитик | MERGE_WITH_FIXES |
| Дмитрий «Бин» | Java/Spring, N+1 | BLOCK (до одного фикса) |
| Тимур «Индекс» | DBA / миграции | MERGE_WITH_FIXES |
| Алексей «Навигатор» | модератор | — |

Расхождение вердиктов разрешено в Раунде 2: Игорь и Тимур не видели BLOCKER №1 (Игорь проглядел, Тимур — SQL-фокус); с ним их must-fix списки поглощают его. Модератор верифицировал BLOCKER по коду независимо.

## Must-fix (блокируют мерж)

### 1. BLOCKER — дети табов маппятся в пустом MapperContext → SHORT
`FacePG002TabRestDTOMapper.java:57` — `convertCollection(filterVariantsSorted(src.getChildren()))` (1-arg) → `new MapperContext()` (`RestListDTOMapper.java:29`) → `getModeOrUse(FaceMode.SHORT)` = SHORT (`MapperContext.java:297-303`).

Последствия: дети рендерятся как `{id, title, widgets}` — без `order`, `styleClasses`, `parentFaceTabId`, counter-полей; внуки не загружаются вовсе (guard `!= SHORT` в `beforeCollectionConversion` ложен на свежем контексте, SHORT-ветка `map()` не грузит); `aggregateCounter` всегда видит null-счётчики детей → **мёртвый код**. Каждый запрос с вложенностью, не угловой кейс.

Не parity-дыра эталона: nb001-маппер не switch'ит по FaceMode, поэтому fresh-контекст ему безвреден. Канонический прецедент — в этом же файле виджеты конвертируются 2-arg формой (`convertCollection(..., mapperContext)`).

**Фикс (1 строка):** `convertCollection(facePG002TabService.filterVariantsSorted(src.getChildren()), mapperContext)` — тогда дети наследуют DETAILED/MANAGED, bulk-загрузки уровня работают, HashMap-дедуп поисков включается.

### 2. MAJOR — нет same-page гарантии родителя
FK `parent_face_pg002_tab_id → face_pg002_tab` не требует совпадения `face_pg002_id`; `validateEntity` parent не проверяет вовсе; `loadChildren` тянет детей без фильтра по странице. Таб страницы A можно вложить в таб страницы B: ребёнок молча исчезает из своей страницы, рендерится в чужой (если пройдёт validator-rule). Тимур проверил на PG 17: удаление страницы-владельца родителя при кросс-страничном ребёнке **падает FK violation**.

**Фикс (оба, дёшево):**
- миграция (ещё в backlog): `unique (id, face_pg002_id)` + composite FK `(parent_face_pg002_tab_id, face_pg002_id) → face_pg002_tab (id, face_pg002_id)` — гарантия для всех писателей (SQL, featurer);
- `validateEntity` beforeSave: load parent, проверить `parent.getFacePG002Id().equals(entity.getFacePG002Id())` — дружелюбная ошибка вместо FK-исключения.

Дефект унаследован из nb001 — зарегистрировать парный фикс.

### 3. MAJOR — head-поиски молча считают неверно
`countConfigured(UUID, ...)` — базовый predicate-only пайплайн: `head_twin_search_id` и concat-исполнители игнорируются (javadoc `TwinSearchConfigService.java:47-51`). Бейдж на head-поиске покажет число без head-ограничения, и никто не заметит.

**Фикс:** в `validateEntity` после `findEntitySafe` отвергать поиски с `headTwinSearchId != null` (колонка новая, существующих конфигов нет — безопасно). Парный фикс nb001 — в follow-up.

### 4. MAJOR — ноль тестов
BLOCKER №1 — ровно того класса, который ловит простейший mapper-тест «дерево 2+ уровней в DETAILED». Минимум: mapper-тест (поля детей, counter, aggregate, SHORT-режим), сервис-тест (дедуп `loadCounters`, деградация `countSafely`), негативы `validateEntity` (чужой search, чужой parent, head-search). Смоук миграции на локальном PG уже выполнен (self-parent/cycle/reparent — зелёные).

### 5. MINOR-пакет (те же 2 файла, включить в патч)
- guard `!= FaceMode.SHORT` → явный `== DETAILED || == MANAGED`: при HIDE сейчас жгутся запросы+COUNT на скрытые табы; будущие константы FaceMode молча дадут пустой DTO (прецедент: `FaceNB001RestDTOMapper`).
- `countSafely`: `log.warn("... {}", searchId, e)` — сейчас только `e.getMessage()` без класса/стека (NPE даст «null»).
- Протухшие ссылки: шапка миграции «TWINS-961» → TWINS-976 (строка 1); комментарий маппера ссылается на несуществующую «V1.4.410.01» → ссылаться на имя файла миграции; коммиты дважды названы «PG001» при фиче PG002.

## Применение must-fix (2026-12-19, после панели; всё в working tree, не закоммичено)

| # | Пункт | Статус |
|---|---|---|
| 1 | BLOCKER: `mapperContext` во вложенный `convertCollection` | ✅ применено (+ комментарий-предохранитель «fresh context defaults children to SHORT») |
| 2 | Same-page гарантия родителя | ✅ composite FK в миграции (`unique(id, face_pg002_id)` + FK `(parent_face_pg002_tab_id, face_pg002_id)`) — проверено на локальном PG: кросс-страничный parent отвергнут, свой принят. **Java-валидация (save+read) отложена владельцем — см. TODO** |
| 3 | Head-search reject | ⏳ отложено владельцем (валидация при сохранении) — TODO |
| 4 | Тесты | ✅ частично: `FacePG002TabServiceTest` (10 тестов: дедуп loadCounters, деградация countSafely, контракт aggregateCounter) — зелёные; mapper tree-тест — TODO |
| 5 | MINOR-пакет | ✅ guard `== DETAILED \|\| == MANAGED`; `log.warn(..., e)` со стеком; шапка миграции TWINS-976; комментарий маппера → имя триггер-функции вместо версии-фантома. Коммиты «PG001» — не правлю (история) |

## Should-fix #2 выполнен (2026-12-19, после панели): лифт counter-триады

Финальная форма — **отдельный сервис** `FaceCounterBadgeService` (не base-класс, не default-методы интерфейса — решено с владельцем): контракт `FaceCounterBadgeOwner` на entity (4 акцессора + children-kit, Lombok-совместимые ковариантные сеттеры), поведение — в standalone `@Service` по идиоме `resourceService.load(...)`/`twinService.load(...)`. Оба листа (nb001 menu item, pg002 tab) теряют дубликаты; мапперы зовут `faceCounterBadgeService.loadCounters/aggregateCounter`; `FaceMultiVariantsService` возвращён к исходному виду (нулевой след, merge-safe); тесты — `FaceCounterBadgeServiceTest` напрямую без рефлексии, 10/10. Третий consumer (WT012) = entity implements + вызов сервиса из маппера, ноль наследования.

## TODO (владелец, отложено 2026-12-19)

1. **Java-валидация same-page parent при сохранении** — `validateEntity` beforeSave: load parent, сверка `facePG002Id`, дружелюбная ошибка вместо FK-исключения (решение владельца: «FK сейчас, валидацию потом»).
2. **Java-валидация при чтении** — по решению владельца; после composite FK кросс-вложение невозможно на записи, поэтому read-side проверка, вероятно, избыточна — подтвердить и закрыть пункт.
3. **Head-search reject в `validateEntity`** — отвергать `counterTwinSearchId` с `headTwinSearchId != null` (countConfigured игнорирует head-пайплайн, бейдж молча неточен). Парный фикс nb001.
4. **Mapper tree-тест** — дерево 2+ уровней в DETAILED: поля детей (order/counter/parentFaceTabId), внуки, aggregateCounter поверх детей (регрессия на BLOCKER №1).
5. Обязательное переименование `V1.4.xxx.976.01` при переносе из backlog (Flyway отвергает `xxx`).

## Should-fix (follow-up, не блокируют)

1. **Переименование при переносе из backlog обязательно:** Flyway 11.14.1 отвергает `1.4.xxx.976.01` («Version may only contain 0..9 and .») — проверено на живой jars; в backlog файл не сканируется, прецедент процесса — TWINS-974.
2. **Лифт counter-триады** (`loadCounters`/`countSafely`/`aggregateCounter`) в базу до третьего consumer (WT012-виджеты в разработке): второй экземпляр посимвольно идентичен nb001, чистая экстракция ~30 мин.
3. **Request-level memo счётчиков** (успехи и отказы): сейчас дедуп searchId только внутри одной под-коллекции, упавший счётчик ретраится на каждом уровне (`counter == null` не запоминается как «уже падало»).
4. **Составной sibling-order индекс** `(face_pg002_id, parent_face_pg002_tab_id, "order")` — эталон navbar имеет (V1.4.394.05); здесь консистентность, не перф.
5. **Шаблон ltree-триггеров** в `db_trigger_functions_convention.md` — третье копирование PL/SQL-трио tree-compute/rebuild/backfill (~90 строк); баг в одной копии не размножится.
6. **nb001 parity:** same-owner валидация + head-search reject + WARN без стека — те же дефекты там.
7. **Schema-описание `counter`** уточнить: «не приходит при значении 0» (сейчас `counter > 0 : null` — «0 найдено» неотличим от «поиска нет»; эталонная семантика, подтвердить FE-контракт).

## Снятые в Раундах 2–3 находки

- **«Агрегат считает variant-скрытых детей» (Дмитрий NOTE) — опровергнуто трассировкой:** `aggregateCounter` итерирует полный kit, но `counter` заполняется только у отфильтрованных детей (`beforeCollectionConversion` получает уже `filterVariantsSorted`-список; скрытый ребёнок в `map()` не попадает → counter null → в сумму не входит).
- **`on update cascade` у counter-FK vs NO ACTION у parent-FK** — не несогласованность: оба зеркалят эталон покомпонентно (V1.4.395.01 / V1.4.400.03), семантика разных ссылок.
- **N+1 у `loadChildren`/`loadCounters` повторными вызовами** — нет: `loadKit` на загруженный kit — настоящий no-op, 0 SELECT (`EntitySecureFindServiceImpl.java:794-795`); post-fix арифметика — D SELECT на дерево + S DISTINCT-поисков, агрегат в памяти.

## Подтверждённые сильные стороны

- SQL-миграция — механически точная копия проверенной V1.4.400.03: конвенция wrapper-имён, `IS DISTINCT FROM`, `UPDATE OF` col-list (не рекурсирует при rebuild — проверено на PG 17), cycle-safe backfill, fail-loudly DO-блок, NOT NULL в конце, полная идемпотентность при повторном прогоне.
- NO ACTION self-FK не конфликтует с каскадным удалением страницы (проверено на PG 17: цепочка 1←2←3 удаляется одной statement-каскадой).
- Roots-only `loadTabs` никого не ломает: единственный потребитель — `FacePG002RestDTOMapper`; плоский список доступен через `getVariants` (семантика не изменилась).
- LAZY-прокси проблем нет: SpecOnly-геттеры `AccessLevel.NONE`, маппер читает только transient-поля и UUID.
- ltree не замаплен в entity — норма (эталон тот же); при появлении Java-читателя маплить как `TwinClassEntity.headHierarchyTree`.

## Quality gates

- [x] Все 4 эксперта высказались; ни один не «пропал»
- [x] Марина дала контраргументы (BLOCK против двух MERGE_WITH_FIXES — разрешён кодом)
- [x] Антипаттерны применены (N+1, silent catch, миграции, индексы)
- [x] Рекомендации конкретны (file:line, патчи в 1 строку)
- [x] Риски имеют mitigation
- [x] Разногласия документированы (вердикты, NOTE Дмитрия, FK-механизм)
- [ ] Веб-поиск ≥2 URL — **отступление**: заменён первичными источниками (живой flyway-core 11.14.1 через jshell, песочница PG 17, исходники cambium в репо). Для ревью приватного diff это сильнее generic-статей; все ключевые утверждения верифицированы исполнением, не цитатами.

## Верификация модератора

BLOCKER №1 подтверждён по коду независимо от обоих авторов: `RestListDTOMapper.java:26-30` (1-arg → fresh context), `MapperContext.java:297-303` (SHORT дефолт), in-file прецедент 2-arg у виджетов. Смоук миграции на локальном PG (self-parent reject / cycle reject / reparent rebuild) выполнен до панели, тестовые данные откачены.
