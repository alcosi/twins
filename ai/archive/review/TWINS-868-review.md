# Expert-Panel Review — TWINS-868: `twin_class_field_action = CREATE`

**Дата:** 2026-07-29
**Скоуп:** незакоммиченные правки перед merge (рабочее дерево vs HEAD).
**Состав панели:** Марина «Скальпель» (критик), Игорь «Телескоп» (системный аналитик), Дмитрий «Бин» (Java/Spring), Тимур «Индекс» (data/DBA). Модерация — Алексей «Навигатор».
**Компиляция:** `:twins-core:compileJava` — BUILD SUCCESSFUL.

---

## Скоуп правок

1. `enums/action/TwinClassFieldAction.java` — enum `EDIT, VIEW` → `CREATE, EDIT, VIEW`.
2. `db/migration/V1.4.346.04__TWINS-868_nm1_twin_class_field_action_create.sql` — seed `INSERT 'CREATE' ON CONFLICT DO NOTHING` в FK-словарь `twin_class_field_action(id)`.
3. `service/twin/TwinService.java` — `loadEditableFlag(Collection<TwinField>)` и `loadFieldEditability(Collection<TwinEntity>)` разбивают коллекцию по `TwinEntity.isCreateElseUpdate()` на create/edit бакеты и зовут приватный overload с конкретным `CREATE`/`EDIT`. Общие методы (`loadFieldPermissionFlag`/`loadFieldAccessibility`) и viewability-путь НЕ менялись.
4. `domain/twinoperation/TwinCreateStage.java` (правка автора) — `add()` выставляет `createElseUpdate=true` на сборке стейджа (единый источник истины; флаг true **до** `loadFieldEditability`).
5. `db/migration/V1.4.346.05__TWINS-868_nm1_twin_class_field_action_create_migrate_edit_rules.sql` — data-миграция: копирует существующие EDIT validation rules → CREATE (решение B, см. merge-gate).

---

## Правки, применённые во время ревью

| # | Проблема | Кто нашёл | Фикс |
|---|---|---|---|
| 1 | **Blocker:** коллизия версий Flyway `V1.4.346.01` (занято TWINS-890) → `FlywayException`, деплой не стартует | Тимур + Игорь | Миграция перенумерована `V1.4.346.01` → **`V1.4.346.04`** |
| 2 | **Major:** NPE — `loadEditableFlag` разыменовывает `twinField.getTwin()` без null-check; `TwinField` с null-twin — поддерживаемое состояние (calc-children) | Дмитрий | null → EDIT (legacy-поведение), `TwinService:1789-1798` |
| 3 | **Minor:** избыточный `setCreateElseUpdate` в `createTwins` (дублирует `TwinCreateStage.add():53`) | автор | строка убрана |

Дублей версий Flyway на диске нет (верифицировано `uniq -d`). Create-flow `TwinService` не содержит `setCreateElseUpdate` (верифицировано diff).

---

## 🔴 Ключевая открытая проблема (merge-gate, решение за автором/продуктом)

**Сдвиг семантики editability при create.** Поднимли Игорь и Марина (консенсус).

- **Было:** create шёл через `EDIT`-правила (`loadFieldEditability(..., TwinClassFieldAction.EDIT)`).
- **Стало:** create идёт через `CREATE`-правила, которых у **существующих** полей нет → `activeRulesFor(field, CREATE)` возвращает пустой список (fallback на EDIT отсутствует — верифицировано `KitGrouped.getGrouped`, возвращает `emptyList()` при отсутствии ключа) → `activeRules.isEmpty()` → поле помечается editable **без rule-валидации**.
- **Data-миграции `EDIT → CREATE` нет** (в таблице `twin_class_field_action_validation_rule` существующие ряды остаются с `action_id='EDIT'`).

**Pre-Mortem (Марина):** «Деплой → все существующие field-validation-rules перестают применяться при СОЗДАНИИ twin-а → в проде появились данные, которые раньше блокировались → обнаружили по жалобе через 2 недели».

**РЕШЕНО (автор): вариант B — регрессия, сохранить статус-кво.** Существующие EDIT-правила концептуально были про editability вообще. Добавлена data-миграция `V1.4.346.05`, копирующая все EDIT validation rules → CREATE (тот же validator set / order / active), идемпотентно через `ON CONFLICT DO NOTHING` по unique-индексу `(field_id, action_id, "order")`. После наката create получает копии прежних EDIT-правил, пока админы не перенастроят. Миграция НЕ перетирает CREATE-правила, уже сконфигурированные админом (ON CONFLICT).

---

## Остальные находки

### Major — нет тестов (Марина)
`grep` по `core/src/test` по `loadFieldEditability|createElseUpdate|TwinClassFieldAction` → **0 совпадений**. Поведенческий split create/edit validation (security-flavored) покрыт только ручной проверкой.
Минимум: (а) twin с EDIT-only правилом + create → assert поведения (блокирует или пропускает — зафиксировать решение A/B); (б) mixed collection create+update → каждый бакет своим action; (в) persisted twin на чтении → EDIT.

### Minor — распределение состояния `createElseUpdate` (Игорь)
Флаг выставляется в `TwinCreateStage.add():53`, `createTwinEntity:648` (дублирует stage, pre-existing), `DraftService:682` (на `DraftTwinPersistEntity` — отдельная сущность). Появление 5-й create-точки без `setCreateElseUpdate(true)` → тихо уйдёт в EDIT-бакет. Mitigation: assertion в `loadFieldEditability` или убрать избыточный `createTwinEntity:648` (он теперь избыточен после `TwinCreateStage.add`).

### Minor (теоретический) — кэш editability-map не тегирован action (Марина)
`loadFieldAccessibility` кэширует результат в `twinFieldEditability` без метки action. Если в пределах одного request-а `createElseUpdate` инвертируется после первого вычисления → повторный вызов переиспользует stale-карту. Конкретного call-сайта с таким flip-ом не найдено → низкая вероятность. Cheap fix: ключ `(fieldId, action)` или инвалидировать map в `setCreateElseUpdate`.

### Minor — DRY (Дмитрий + Игорь)
Два идентичных partition-блока в `loadEditableFlag` и `loadFieldEditability`. Для 2 call-сайтов — допустимо; при появлении 3-го вынести `partitionBy` в Kit.

---

## Карта консенсуса

| Тема | Вердикт |
|---|---|
| Производительность / N+1 при двойном вызове `loadFieldAccessibility` | **OK** — idempotent null-guards (`Kit.getTwinClassFieldKit != null` и т.д.), empty-бакет → early-return. В типичном create-flow один реальный вызов + один мгновенный return. Дублирующего SQL нет (Дмитрий). |
| Rules bulk-load | **OK** — грузятся один раз на все action, фильтрация по action в памяти (`KitGrouped`). |
| Пустой бакет | **OK** — `needLoad.isEmpty()` → return до side-effects (Дмитрий + Марина). |
| `@Transient` флаг `createElseUpdate` | **OK** — `@Transient @EqualsAndHashCode.Exclude @ToString.Exclude`, не персистится, request-scoped, гонок нет (Дмитрий). |
| Viewability-путь | **OK** — не тронут, всегда VIEW (Марина). |
| Миграция: idempotency / FK / индексы / varchar(15) | **OK** — `ON CONFLICT DO NOTHING`, FK default `NO ACTION` (RESTRICT — защита), переиспользуется индекс `..._action_idx`, 'CREATE'=6 ≤ 15 (Тимур). |
| Обратная совместимость EDIT/UPDATE flow | **OK** — update-путь маршрутизируется через EDIT как раньше. |
| Enum evolution | **OK** — `switch` по `TwinClassFieldAction` отсутствует, default-веток нет, расширение дёшево (Игорь). |

---

## Рекомендации (по приоритету)

1. **[Done]** Решение по сдвигу семантики create — принято **B**; data-миграция EDIT→CREATE добавлена (`V1.4.346.05`).
2. **[Merge-gate]** Добавить поведенческие тесты на create/edit validation split (минимум 3 сценария выше).
3. **[Done]** Коллизия Flyway `.01`→`.04`; NPE null-twin; избыточный setter — починено в этом ревью.
4. **[Nice-to-have]** Зафиксировать инвариант «`createElseUpdate` не меняется в пределах жизни entity в одном request» ИЛИ тегировать кэш action-ом.
5. **[Nice-to-have]** Рассмотреть cleanup избыточного `createTwinEntity:648`.

---

## Источники
- Flyway — Migrations naming and duplicates: https://documentation.red-gate.com/fd/migrations-184127470.html
- PostgreSQL — FK constraint (ON DELETE default = NO ACTION): https://www.postgresql.org/docs/current/ddl-constraints.html#DDL-CONSTRAINTS-FK

---

## Финальные позиции (2-3 предложения)

- **Марина:** Код аккуратный, empty/VIEW/transient — чисто. Но молчаливый обход EDIT-правил при create — это потенциальная data-integrity-регрессия; без решения продукта и без тестов мержить нельзя.
- **Игорь:** Архитектурно разделение create/edit правильное, N+1 нет, backward-compat EDIT/UPDATE сохранён. Главный риск — недокументированный сдвиг дефолта; нужно ADR/заметка и data-migration-решение.
- **Дмитрий:** Performance-опасения не подтвердились — partition-then-reduce фактически бесплатен благодаря null-guards. Один реальный NPE (null-twin) починен; остальное cosmetic.
- **Тимур:** Миграция написана качественно (комментарий, idempotency, FK-целостность). Единственный блокер — не по SQL-логике, а по коллизии версий (починено переименованием).

**Итог Навигатора:** Код к мержу готов после закрытия merge-gate (решение A/B + тесты). Технические блокеры (Flyway, NPE) сняты в ревью.
