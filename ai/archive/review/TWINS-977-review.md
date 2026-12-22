# PR-TWINS-977 — экспертная панель: code review ветки TWINS-977

**Дата:** 2026-12-20 · **Ветка:** TWINS-977 (1 коммит `f7a809144`, 7 файлов, +375/−7) → main
**Фича:** cascading-фильтры `face_wt001_filter` — self-nesting ЦЕПОЧКОЙ (chain, не дерево: ≤1 ребёнок
на родителя, `unique(parent_face_wt001_filter_id)`); вложенный фильтр сужает dropdown родительского;
корректно только когда поле родителя link-typed (`FieldTyperLink`). Композитный FK `(parent, face_wt001_id)
→ (id, face_wt001_id)` — same-widget гарантия; ltree `parent_hierarchy_tree` + триггеры (зеркало
V1.4.400.03) — write-time reject циклов. Java: roots-only kits + `chainFilter` transient (in-memory
linking одним bulk-запросом), DTO `chainFilter` (@RenderedConfig, все режимы) + `parentFaceFilterId`
(MANAGED-only), два новых базовых хелпера: `KitUtils.toChainRootsKit` (cambium) и
`FaceVariantsService.filterVariant(T)`.

## Вердикт панели: MERGE WITH MUST-FIXES

> **Все 3 must-fix применены 2026-12-20** (рабочее дерево поверх `f7a809144`, `:twins-core:compileJava`
> зелёная): N+1-батч цепочек, симметричная link-валидация, Schema-текст. Мерж после вашего коммита.
> Should-fix (№4-5) и open decisions (№6-7) остались как были.

Ядро зрелое: структурные инварианты целиком на DB-guards и проверены прогоном на локальной PG 17
(12 сценариев Тимура: self-parent / цикл / cross-widget / второй ребёнок / reparent-rebuild /
delete-parent / batch-удаление виджета / глубина 12 — всё зелёное); загрузка — базовый `loadKit` +
in-memory linking (1 запрос на виджет); уроки NB001/PG002 учтены (2-arg convert, Java same-widget
проверка — её у PG002 даже нет). Найденное — качество отказа на границах, не корректность состояния.

## Состав панели

| Эксперт | Роль | Вердикт Раунда 1 |
|---|---|---|
| Марина «Скальпель» | критик / Devil's Advocate | MERGE_WITH_FIXES |
| Игорь «Телескоп» | системный аналитик | MERGE_WITH_FIXES |
| Дмитрий «Бин» | Java/Spring, N+1 | MERGE_WITH_FIXES |
| Тимур «Индекс» | DBA / миграции | MERGE |
| Виктор «Секундомер» | performance | MERGE |
| Алексей «Навигатор» | модератор | — |

Расхождения (severity N+1: MAJOR vs MINOR; «второй ребёнок»: локальный фикс vs глобальный слой)
разрешены в Раундах 2-3; особое мнение Марины по п.4 запротоколировано. Модератор независимо
верифицировал по коду: отсутствие глобального `DataIntegrityViolationException`-обработчика
(`ValidationExceptionHandlingAdvice` ловит только request-validation) и одностороннюю
link-валидацию (см. Must-fix 2).

## Must-fix (блокируют мерж)

### 1. MAJOR — N+1 на элементах цепочки + ложный комментарий
`FaceWT001FilterRestDTOMapper.java:30,54` + `:61-69`. Батч `beforeCollectionConversion` получает
только корни (kit roots-only); рекурсия `convert(chain, mapperContext)` идёт мимо батча → на каждом
вложенном фильтре singleton `loadTwinClassFields` (+ `loadTwinPointerValidatorRules` в MANAGED).
Подсчёт Виктора: DETAILED +1 sub-ms PK-лукап на вложенный фильтр с непрогретым полем (частично гасится
REQUEST-кэшем `TwinClassFieldService`), MANAGED — до +2-6 на виджет; Дмитрия: до +11-25 в худшем
холодном случае. Комментарий `:64-65` «children need no batch loading» — **неверен** (прелоадены
строки, не транзиенты) и провоцирует копирование паттерна.

**Фикс (~6 строк, по правилу load-плейсмента — хелпер на сервисе):** в
`beforeCollectionConversion` обойти `chainFilter`-транзиенты от каждого src, собрать плоский список
элементов цепочки, отдать его в `loadTwinClassFields(all)` / `loadTwinPointerValidatorRules(all)`
(MANAGED-ветка) — singleton-вызовы в `map()` короткозамкнутся через single-item shortcut базы. Итог:
2 запроса на поддерево любой глубины. Комментарий `:64-65` переписать.
**APPLIED (итоговая форма после итераций владельца):** `FaceWT001Entity.filters` снова хранит ВСЕ
строки виджета (каноническая семантика loadKit), отдельный transient `rootFilters` — roots-only
rendering-view (виджет-маппер: `filterVariantsSorted(getRootFilters())`); связывание цепочек —
`loadRootFilters` (`toChainRootsKit` на полном kit, идемпотентность через сам view). Transient-батч
полей — в виджет-маппере (`beforeCollectionConversion`, сразу после `loadFilters`): полный набор
собирается generic-хелпером `KitUtils.collectKitItems(configs, FaceWT001Entity::getFilters)`
(отвергнутые итерации: walk-хелпер `withChainFilters` — обходной путь; батч внутри `loadFilters` —
принудительный; лямбда через back-pointer в маппере фильтров — хуже прямой ссылки на владельца kit'а).
Rules на вложенных (редко) — request-cached singleton в `map()`. Итог: 2 запроса на поддерево
любой глубины.

### 2. MAJOR — односторонняя link-валидация: мутация РОДИТЕЛЯ ломает цепь молча
`FaceWT001FilterService.java:52-63` (Игорь; верифицировано модератором). `validateEntity` проверяет
link-тип поля родителя только при сохранении РЕБЁНКА; родитель с живым ребёнком выходит по
`parentFaceFilterId == null` → `return true` без проверок. Сценарий: цепь создана → админ меняет у
родителя `twin_class_field` на не-link → цепь сохранена, но поле ребёнка ссылается на класс, куда
родительский link больше не ведёт → рендер отдаёт неконсистентную семантику ровно там, где коммит
обещал её не отдавать. Не «FE contract» (как непроверка класса child-поля) — дыра в Java-gate,
введённая этим же коммитом.

**Фикс (~6 строк):** в `beforeSave`, когда entity — потенциальный родитель, найти ребёнка
(новый `existsByParentFaceFilterId…` в репозитории; unique-индекс делает лукап PK-дешёвым) и при его
наличии прогнать ту же проверку `getConfiguredLink(entity.getTwinClassField()) != null` →
`logErrorAndReturnFalse`.
**APPLIED:** `existsByParentFaceFilterId(UUID)` в репозитории + root-ветка в `validateEntity`
(exists → `loadTwinClassFields(entity)` → `getConfiguredLink` → `logErrorAndReturnFalse`).

### 3. MINOR (бесплатный) — двусмысленный Schema-текст `chainFilter`
`FaceWT001FilterDTOv1.java:44-45` «at most one nesting level per filter» читается как «глубина ≤1»,
тогда как модель и рекурсия маппера допускают цепь любой глубины (A→B→C). Игорь и Марина сошлись
дословно. **Фикс:** «at most one nested filter per filter; chains may be arbitrarily deep».
**APPLIED:** текст Schema обновлён.

## Should-fix (желательно до мержа, не блокируют)

### 4. Контракт `KitUtils.toChainRootsKit` (cambium-база)
Игорь MAJOR-low / Марина и Дмитрий MINOR. При >1 ребёнке одного родителя `HashMap.put` молча
перезаписывает первого (строка теряется и из roots); orphan-строки (parent-id вне kit) выпадают
бесследно. У текущего потребителя недостижимо (composite FK + полный fetch виджета), но хелпер
размещён в cambium-базе как generic — первый потребитель без DB-гарантий получит тихую порчу выдачи.
**Фикс:** `putIfAbsent` + `IllegalStateException` при конфликте (fail-loud, паритет с
`DuplicateKeyMode.THROW` у Kit) + warn-лог orphan-строк; javadoc уже честен. ~4 строки.

### 5. Юнит-тесты (в хандоффе зафиксировано как open — состав согласован панелью)
`toChainRootsKit` (пустой kit / links / duplicate-child / orphan / повторный прогон — 5),
`validateEntity` (4 пути + 2 новых из Must-fix 2), mapper-рекурсия + variant-обрезка цепи (3),
`filterVariant` null-контракт. Чистая Java, без Spring-контекста. Перенести
`Temp/wt001_filter_chain_verify_r2.sql` (рабочая копия; старый `_parent_verify.sql` ссылается на
переименованное имя файла) в тестовые ресурсы или зафиксировать расположение.

## Open decisions (решение за владельцем ветки)

### 6. «Второй ребёнок» = сырой 500 вместо дружелюбной ошибки
Марина MAJOR: самый вероятный ошибочный ввод в конфиг-редакторе падает
`DataIntegrityViolationException` → дефолтный Spring error body. Модератор подтвердил: глобального
обработчика констрейнт-виолейшенов в проекте нет. Контраргументы: проверка «parent already has a
nested filter» была **сознательно удалена** (решение зафиксировано в хандоффе: «unique constraint is
the guard»); Java-проверка остаётся TOCTOU — гонка всё равно даёт сырую 23505 (прогон Тимура №5);
поведение в паритете со всеми unique-констрейнтами платформы. Рекомендация панели: правильный слой —
**глобальный** `@ExceptionHandler(DataIntegrityViolationException.class)` в
`ValidationExceptionHandlingAdvice` → VALIDATION-код + human-readable детали (отдельный инфра-
тикет, на все таблицы разом); точечный возврат проверки — опциональный стоп-гэп. Не блокер мержа.
Особое мнение Марины: UX-регрессия видима уже на этом PR (chain-специфичный сценарий), вернуть
точечную проверку сейчас.

### 7. Глубина цепи не ограничена (ширина — да)
Дмитрий MINOR-4: зловредный импорт может собрать цепь глубины 10⁴ → StackOverflow в рекурсии
`convert()` (циклы исключены триггерами, глубина — нет). Виктор: payload/стек линейны, реалистично
1-3. Тимур: метка ltree 32Б, лимит 256Б/1000Б — предел недостижим. Опции: cap
(`nlevel(parent_hierarchy_tree) <= N` в validateEntity через SELECT, или CHECK) vs админ-дисциплина.
Follow-up note; при реализации Must-fix 2 лукап ребёнка уже есть — cap добавляется дёшево.

## Follow-ups вне PR (зарегистрировать тикетами)

- **`FOR UPDATE` в `*_tree_compute`** (Марина MAJOR-low, унаследовано): SELECT дерева родителя без
  lock → два конкурентных репарентинга A→B / B→A под READ COMMITTED могут закоммитить цикл;
  следствие — строки цикла тихо исчезают из API (roots пустые), диагностика на проде затруднена.
  Присутствует в main на nb001/pg002; здесь третья копия. Фикс — одна строка `for update`,
  рекомендовано одним тикетом на все три таблицы.
- **Канон DB+Java для вложенностей**: WT001 имеет DB composite FK + Java `validateEntity` same-widget;
  PG002 (TWINS-976) — только DB (must-fix того ревью, не применён). Синхронизировать, чтобы паттерн
  не разъехался (вопрос Тимура №3).
- **Косметика миграции** (Тимур MINOR-1/3): сообщение при dangling parent говорит «parent … has no
  hierarchy tree» (BEFORE-триггер срабатывает раньше FK) — разделить not-found/null-tree через
  `if not found`; комментарий do-блока «fail loudly on pre-existing bad data» — для ЭТОЙ миграции
  мёртвая ветка (колонка добавлена здесь же, все строки — корни), пометить как belt-and-braces.
- **DomainDuplicate stage 1**: self-FK + unique(parent) требуют двухфазной вставки (родители раньше
  детей) при копировании домена — заложить в план (Игорь).

## Контракты FE (коммуницировать явно)

1. Поле вложенного фильтра живёт на twin class цели родительской ссылки; сервер НЕ проверяет
   соответствие (нет link-direction resolution) — FE-ответственность.
2. Variant-hidden фильтр в середине цепи обрезает хвост каскада (нет anchor).
3. Rule-guarded chain-фильтр без twin-контекста невидим и в MANAGED (fail-closed `isValid`; своей
   строки в roots-kit нет) — редактор не увидит/не поправит такое вложение. Pre-existing платформенное
   поведение `filterVariants`, цепочка делает заметнее.
4. Пока нет глобального advice (п.6), «второй ребёнок» и cross-widget parent возвращают 500 с именем
   констрейнта (23505/23503), не 4xx.

## Протокол

Раунд 1 — пять изолированных субагентов (параллельно), полные отчёты сохранены в сессии. Раунд 2 —
столкновение по 6 точкам напряжения; спор N+1 severity (MAJOR/Дмитрий vs MINOR/Виктор-Марина) снят
ценой фикса; спор «второго ребёнка» (локальная проверка vs глобальный слой) → open decision.
Раунд 3 — резолюция без фундаментальных разногласий; вопросы Тимура закрыты прогонами, вопрос
Дмитрия о cap глубины → follow-up. Веб-источники (ltree limits): thenile.dev/docs/extensions/ltree,
sai.msu.su/~megera/postgres/gist/ltree, git.redxen.eu (PG commit о max label length).
