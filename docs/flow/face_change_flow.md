# Face Change Flow: changing the config structure of a face component

**Status:** Draft
**Date:** 2026-12-22

Workflow for a change to the **config tree** of a TwinFaces component: the tables under
`face_{component}*` and the DTO tree the FE renders from them. Typical requests: add a child
collection, split or re-parent a table (rows move to another owner), add / drop a column of a
config table, add a show mode.

Such a request usually names only the database part ("add table X, move the rows there, clear Y,
drop column Z"). This flow turns it into the complete change:

migration → entities → services → DTOs → mappers → docs → report

The rules quoted here are the parts of the convention docs that a face config change needs.
Open a full convention doc only in the cases listed in §12 ("When to open more docs").

Related documents:

- [twinfaces_core_architecture.md](../architecture/twinfaces_core_architecture.md) — components, variants, REST conventions of faces
- [entity_changes_flow.md](entity_changes_flow.md) — generic propagation of entity field changes
- [api_or_dto_changes_flow.md](api_or_dto_changes_flow.md) — what follows after the BE part (JIRA UI elements, FE handoff)
- [mapper_code_convention.md](../conventions/mapper_code_convention.md), [load_method_pattern.md](../conventions/load_method_pattern.md) — full mapper and loader rules

Terms used here:

- **Component** — `NB001`, `PG001`, `PG002`, `TC001`, `WT001`…`WT011`. `{C}` is its class prefix (`PG002`), `{c}` the lower-case id (`pg002`).
- **Config tree** — the root config row of a component (`face_{c}`) and its child tables (`face_{c}_{child}`).
- **Owner** — the row a child table belongs to: the root row (`face_{c}.id`) or a row of a parent child table.
- **Variant** — one config row of a face. Its `twin_pointer_validator_rule_id` decides when it applies.
- **Kit** — `Kit<E, UUID>`: a `@Transient` collection on the owner entity, filled by a `load*` method with one query for all owners.
- **Postpone / related object** — a referenced entity is not mapped inline. The mapper puts it into `relatedObjects` of the response; the DTO keeps the raw id.
- **Show mode** — a request parameter `show…Mode` that tells the mapper which parts of the response to fill.

---

## 1. Scope

| Change | Follow |
|---|---|
| Add a column to a config table | §6 recipe C, §7 step 1 and step 8 (map the scalar), §8 if it needs a mode, §9–11 |
| Add a show mode only | §8, §9–11 |
| Add a new child collection | §4–11 |
| Split / re-parent a table (rows move, the owner changes) — the main scenario | §4–11 (recipe B + the whole §7) |
| Nest rows of one table (parent link, hierarchy tree, recursion) | This flow for the DTO / mapper part; DB side has triggers — see `db_trigger_functions_convention.md` |

Not covered: a new face component → [twinfaces_core_architecture.md](../architecture/twinfaces_core_architecture.md) §8; core (non-face) entities → [entity_changes_flow.md](entity_changes_flow.md).

What one child table costs:

| Files | New table | Re-purposed table |
|---|---|---|
| Migration | 1 new | 1 new |
| Entity, repository, service, DTO, mapper | 5 new | 5 edited |
| Owner entity (kit) + owner DTO (list) | 2 edited | — |
| `Face{C}Modes`, owner mapper | 2 edited | — |
| [twinfaces_core_architecture.md](../architecture/twinfaces_core_architecture.md) | edited | edited |

---

## 2. How a component is laid out

Packages for a component of family `{f}` (`navbar`, `page`, `tc`, `widget`):

| Layer | Package | Example (`PG002`) |
|---|---|---|
| Entities, repositories | `org.twins.face.dao.{f}.{c}` | `org.twins.face.dao.page.pg002` |
| Enums (DB-valued, `@Enumerated`) | `org.twins.face.enums.{f}` — flat, all components of the family | `org.twins.face.enums.page.FacePG002Layout` |
| Services | `org.twins.face.service.{f}` — flat, all components of the family | `org.twins.face.service.page.FacePG002TabService` |
| DTOs | `org.twins.face.dto.rest.{f}.{c}` | `org.twins.face.dto.rest.page.pg002` |
| Mappers, modes | `org.twins.face.mappers.rest.{f}.{c}` | `FaceConfigPG002TabMapper`, `FacePG002Modes` |
| Controller | `org.twins.face.controller.rest.{f}` | `FacePG002Controller` |

An enum a column of a face config table stores (`@Enumerated(EnumType.STRING)` — e.g. `FaceWT001ViewMode`, `FaceWT001ColumnVisibility`) lives in `org.twins.face.enums.{f}`, never next to the entity in `dao.{f}.{c}`.

Base classes are in `org.twins.core.service.face`, interfaces in `org.twins.core.dao.face`:

| Kind of config row | Entity implements | Service extends | Mapper filters with |
|---|---|---|---|
| Child rows without an order (widget slots, buttons) | `FaceVariantEntity` | `FaceVariantsService<T>` | `filterVariants(...)` |
| Child rows with an `order` column (tabs, menu items) | `FaceMultiVariantEntity` | `FaceMultiVariantsService<T>` | `filterVariantsSorted(...)` |
| Root config of a widget that shows a twin (`WT*`) | `FacePointedEntity` | `FacePointedService<T, C>` | — (resolved with `findPointedFace`) |

Five rules of the model. They decide most names and places, so check them before writing:

1. **Config tree.** Root row `face_{c}` → child tables `face_{c}_{child}` → `face_{c}_{child}_{grandchild}`.
2. **Every child table has an owner.** FK column `<owner_table>_id` pointing to the owner row (`face_{c}.id`), not to `face_id`. A table without an owner is dead config. If the request leaves a table without one ("drop column X" and nothing else), add the owner FK and report it as your decision.
3. **Every child table is a variant table**: `twin_pointer_validator_rule_id` (when the row applies) and `active` (ops switch, `boolean default true not null`).
4. **A row can point at another object** (`widget_face_id`, `icon_resource_id`, …): the DTO carries the raw id, the object goes to `relatedObjects`.
5. **The DTO tree mirrors the config tree.** One child table = one entity, repository, service, DTO and mapper; one collection show mode on the owner; one related-object show mode per postponed reference.

---

## 3. Read only the files of the component

A split of one child table needs about 15–20 component files and the migrations of its tables. Nothing else.

1. **DDL first.** Find every statement that touched the tables (pattern `face_{c}_{child}\b` in `core/src/main/resources/db`) and read the `create table` plus all later `alter table`. The real column list and the constraint / index names come from here, not from the entity.
2. **Entities and repositories** of the component (`dao/{f}/{c}`).
3. **Services** (`service/{f}/Face{C}*Service.java`).
4. **DTOs** (`dto/rest/{f}/{c}`).
5. **Mappers and `Face{C}Modes`** (`mappers/rest/{f}/{c}`).
6. **Controller** — only to confirm the root mapper in `@MapperContextBinding(roots = FaceConfig{C}Mapper.class, …)`. It is almost never edited.

Then find everything that can break:

| What to find | Pattern | Where | Why |
|---|---|---|---|
| Code and tests of the component | `{c}` (case-insensitive), e.g. `pg002` | `core/src/main/java`, `core/src/test/java` | the full list of files to edit and tests to re-run |
| Users of a table or column that will be dropped | `face_{c}_{child}\b` or the column name | `core/src/main/resources/db` (including the backlog), `core/src/main`, `core/src/test`, `docs` | triggers, functions, views, seeds, docs |
| A field or getter that is renamed | old camelCase and snake_case names | `core/src` | usages the compiler cannot see: strings in specifications, featurer params |

A backlog migration of the same release can run **after** the new one. If it writes into the table with the old column list, it breaks — check the backlog too.

Do not read: other components (open one only as a copy source — Appendix), the convention docs in full, the internals of `FaceVariantsService`.

---

## 4. Turn the request into a model

Do this before touching any file. Write four lines. Each must have an answer. A missing answer is either your question to the user or a decision you make and report.

| # | Question | Example (PG002: widgets above the tabs) |
|---|---|---|
| 1 | Which rows live in which table **after** the change? | widgets inside a tab → `face_pg002_tab_widget`; widgets above the tabs → `face_pg002_widget` |
| 2 | Who owns each table? | tab widgets → a tab; widgets above the tabs → the page |
| 3 | Which DTO list does each table feed? | `page.tabs[].widgets` and `page.widgets` |
| 4 | What must the FE still get that it gets today? | `page.tabs[].widgets` with the same fields |

Line 4 is the guard against regressions: the FE contract of everything that exists today stays the same, unless the request changes it.

**Reading a short request.** A request is a list of DB operations plus one sentence of purpose. Resolve "this table" and similar words with the five rules of §2: the reading under which a table is left without a role or without an owner is the wrong one. State the reading in one line at the top of the report.

**Decide or ask?**

| Situation | Do |
|---|---|
| The request leaves a gap that has one sensible answer (owner FK for a re-purposed table, repository methods, mapper wiring, the name and the default of a new show mode — follow §5 and the sibling modes of the component) | Decide, list it under "my decisions" in the report |
| The new collection is what the FE must render — it is the purpose of the change | Bring it up to the DTO without asking. [entity_changes_flow.md](entity_changes_flow.md) §4 asks before an added field goes up; here the request itself gives the answer. Say so in the report |
| Two reasonable options with different results (owner `face_id` vs `face_{c}_id`; an `order` column or not; whether a parameter the FE already sends must keep its old meaning) | Ask before implementing |
| Something to create, edit or delete in JIRA or Confluence | Never without an explicit go-ahead — offer it at the end |
| Ticket for the migration file name | Take it from the request or the branch name. If unknown, name the file without it and ask in the report |

Keep the `id`s of moved rows: nothing has to be re-pointed and FE caches stay valid.

---

## 5. Names are derived, not chosen

Everything follows from the table name. Nothing here is a decision.

| Artifact | Name | Example (`face_pg002_tab_widget`) |
|---|---|---|
| Entity | `Face{C}{Child}Entity` | `FacePG002TabWidgetEntity` |
| Repository | `Face{C}{Child}Repository` | `FacePG002TabWidgetRepository` |
| Service | `Face{C}{Child}Service` | `FacePG002TabWidgetService` |
| DTO | `Face{C}{Child}DTOv1`, `@Schema(name = "Face{C}{Child}V1")` | `FacePG002TabWidgetV1` |
| Mapper | `FaceConfig{C}{Child}Mapper` | `FaceConfigPG002TabWidgetMapper` |
| Kit on the owner entity | `Kit<Face{C}{Child}Entity, UUID> {children}` | `widgets` |
| List on the owner DTO | `@RenderedConfig List<Face{C}{Child}DTOv1> {children}` | `widgets` |
| Collection show mode | `Face{C}{Child}CollectionMode` → `showFace{C}{Child}CollectionMode` (not on a level of the `FaceConfig` pattern) | `showFacePG001WidgetCollectionMode` |
| Related-object show mode | `Face{C}{Child}2{Target}Mode` → `showFace{C}{Child}2{Target}Mode` | `showFacePG002TabWidget2FaceMode` |
| DTO field for the owner | camelCase of the owner FK column | `facePG002TabId` |
| FK column | `<owner_table>_id` (DB convention: every FK is `<ref table>_id`) | `face_pg002_tab_id` |
| Constraint, index | `<table>_<column>_fk`, `<table>_<column>_idx` | `face_pg002_tab_widget_face_pg002_tab_id_fk` |
| Migration file | `V1.4.xxx.<TICKET>.<nn>__TWINS-<TICKET>_<description>.sql` | `V1.4.xxx.976.01__TWINS-976_face_pg002_tab_parent_and_counters.sql` |

A table keeps its entity / DTO / service names when it is re-purposed. The rows that move to a new table get the new names. So a moved collection changes its swagger schema name (`FacePG002WidgetV1` → `FacePG002TabWidgetV1`). The FE generates its types from these names — list every rename in the report.

The `FaceConfig…Mapper` name marks the face mapper family: the client renders the whole config and the show modes only gate the rendering, unlike a core `<Entity>RestDTOMapper` — see §2 of [mapper_code_convention.md](../conventions/mapper_code_convention.md).

---

## 6. Migration

Place: `core/src/main/resources/db/migration_backlog/`. The user moves the file to `db/migration` at release; never move it yourself. Never edit an applied migration.

Rules (README golden rule #9): FKs inline in `CREATE TABLE`, `IF NOT EXISTS` everywhere, no `public.` schema qualifier, an index per FK column, FK columns named `<ref table>_id`. On top of that, for this flow:

- **Re-runnable.** A second run must change nothing and must not fail.
- **Loud instead of silent.** Before a destructive step whose precondition can be false, `raise exception` with a message that says what to fix. Precedent: TWINS-961 refuses to drop a table that is not empty.
- **Header comment** of 2–6 lines: what moves where and why. The next reader starts here.
- **Do not execute it** — see §9.

### Recipe A — new child table, no data to move

`create table if not exists` + `create index if not exists`. Copy the DDL of a sibling child table.

### Recipe B — split or re-parent a table (rows move)

Placeholders: `{child}` is the table that keeps its name, `{new_child}` the table that receives the rows, `{old_owner}` / `{new_owner}` the owner tables.

```sql
-- <TICKET>: <what moves where and why>
-- Re-runnable: the data move is guarded by the presence of the old {old_owner}_id column.

-- 1. target table: same columns and constraints as the source
create table if not exists face_{c}_{new_child} (…);
create index if not exists …;   -- one per FK column

-- 2. move the rows, then clear the source
do
$$
    begin
        if exists (select 1
                   from information_schema.columns
                   where table_schema = current_schema()
                     and table_name = 'face_{c}_{child}'
                     and column_name = '{old_owner}_id') then
            insert into face_{c}_{new_child} (<all columns>)
            select <all columns>
            from face_{c}_{child}
            on conflict do nothing;

            truncate table face_{c}_{child};
        end if;
    end
$$;

-- 3. the old owner link is gone (its FK and index are dropped together with the column)
alter table face_{c}_{child}
    drop column if exists {old_owner}_id;

-- 4. the new owner link. The table is empty here, so NOT NULL needs no backfill.
alter table face_{c}_{child}
    add column if not exists {new_owner}_id uuid;

alter table face_{c}_{child}
    alter column {new_owner}_id set not null;

alter table face_{c}_{child} drop constraint if exists face_{c}_{child}_{new_owner}_id_fk;
alter table face_{c}_{child}
    add constraint face_{c}_{child}_{new_owner}_id_fk
        foreign key ({new_owner}_id) references {new_owner}
            on update cascade on delete cascade;

create index if not exists face_{c}_{child}_{new_owner}_id_idx
    on face_{c}_{child} ({new_owner}_id);
```

Why it is written this way:

- The guard makes step 2 a no-op on a re-run: by then the old column is gone. Keep it a separate `if` — a condition joined with `and` is planned as a whole and fails on the missing column.
- `on conflict do nothing` skips only rows that are already in the target (same `id`). So `truncate` never removes a row that is not stored in the target.
- Flyway applies a migration in one transaction: either every step is applied or none.
- Before step 3, run the second search of §3. `drop column` removes the FK and the index of the column by itself. A view, function or trigger that reads the column needs a decision, not `cascade`.

### Recipe C — add a column with an FK (re-runnable)

```sql
alter table face_{c}_{child}
    add column if not exists {column} uuid;

alter table face_{c}_{child} drop constraint if exists face_{c}_{child}_{column}_fk;
alter table face_{c}_{child}
    add constraint face_{c}_{child}_{column}_fk
        foreign key ({column}) references {ref_table} on update cascade on delete restrict;

create index if not exists face_{c}_{child}_{column}_idx
    on face_{c}_{child} ({column});
```

### Recipe D — drop a column

```sql
alter table face_{c}_{child}
    drop column if exists {column};
```

If existing rows need a value first (rename, re-point): add the nullable column, backfill, then `alter column … set not null`. Precedent: TWINS-961, `face_nb001_menu_item.face_id` → `face_nb001_id`.

---

## 7. Code, bottom-up

Cheapest way: copy the files of the closest reference implementation (Appendix), rename them with the table of §5, then check them against the lists below. Write in this order — the compiler points to the next step.

### Step 1 — entity (`dao/{f}/{c}/Face{C}{Child}Entity.java`)

- Annotations: `@Getter @Setter @Accessors(chain = true) @FieldNameConstants @Entity @Table(name = "face_{c}_{child}")`. Never `@Data` on an entity.
- `implements FaceVariantEntity` (or `FaceMultiVariantEntity` for ordered rows). It brings `EasyLoggable` and `Identifiable<UUID>`.
- Columns: `id`, owner FK, `twinPointerValidatorRuleId`, `active`, `styleClasses`, … — wrapper types, explicit `@Column(name = "snake_case")`.
- Every FK = up to three fields: the raw id; `{owner}SpecOnly` (`@ManyToOne(fetch = FetchType.LAZY)`, `@JoinColumn(insertable = false, updatable = false)`, `@Getter(AccessLevel.NONE)`); `@Transient {owner}` for runtime use.
- A `@Transient` field for everything the mapper reads. `@EqualsAndHashCode.Exclude @ToString.Exclude` on each of them.
- `easyLog(Level)` built from raw fields only.

### Step 2 — repository

- `extends CrudRepository<Entity, UUID>, JpaSpecificationExecutor<Entity>`, annotated `@Repository`.
- Bulk loader: `findBy<OwnerField>IdInAndActiveTrue(Set<UUID>)`. For ordered rows it ends with `…OrderByOrderAsc`. `<OwnerField>` is the camelCase of the owner FK column: `FacePG002TabId` for `face_pg002_tab_id`.
- For `getVariants`: `findBy<OwnerField>IdAndActiveTrue(UUID)`.
- `AndActiveTrue` on both: enumeration never returns switched-off rows.

### Step 3 — service (`service/{f}/Face{C}{Child}Service.java`)

- `@Slf4j @Service @Lazy @RequiredArgsConstructor`, `extends FaceVariantsService<Entity>` (`FaceMultiVariantsService` for ordered rows).
- The four overrides: `entityRepository()`, `entityGetIdFunction()`, `isEntityReadDenied()` → `false`, `validateEntity()` → `true`.
- The loader, in a single-entity and a collection form. One `loadKit(...)` call:

```java
loadKit(srcList,
        Owner::getId,                                                       // whose kit
        Owner::getChildren, Owner::setChildren,
        face{C}{Child}Repository::findBy<OwnerField>IdInAndActiveTrue,  // one query for all owners
        Face{C}{Child}Entity::getId,
        Face{C}{Child}Entity::get<OwnerField>Id, Face{C}{Child}Entity::set<Owner>);
```

- `getVariants(UUID)` → the single-owner query.
- One `load<Related>s(...)` per postponed reference, delegating to the service of that entity:
  `faceService.load(srcCollection, Entity::getWidgetFaceId, Entity::getWidgetFace, Entity::setWidgetFace)`.

In face components the loader of a child collection lives on the child's service; mappers call it there (`facePG001WidgetService.loadWidgets(src)` in [mapper_code_convention.md](../conventions/mapper_code_convention.md)).

### Step 4 — owner entity: add the kit

```java
@Transient
@EqualsAndHashCode.Exclude
@ToString.Exclude
private Kit<Face{C}{Child}Entity, UUID> children;
```

`Kit` is `org.cambium.common.kit.Kit`.

### Step 5 — DTO (`dto/rest/{f}/{c}/Face{C}{Child}DTOv1.java`)

- `@Data @Accessors(chain = true) @Schema(name = "Face{C}{Child}V1")`, public fields, no entity types.
- The scalar fields of the table (`id`, `styleClasses`, …).
- A reference to another object: the raw id with `@RelatedObject(type = TargetDTOv1.class, name = "<target>")`.
- The owner id and `twinPointerValidatorRuleId`: the description ends with `(mapped only in MANAGED face mode)`.
- One blank line between fields; annotations stay on consecutive lines right above their field.

### Step 6 — owner DTO: add the list

```java
@Schema(description = "<what the list is>")
@RenderedConfig
public List<Face{C}{Child}DTOv1> children;
```

`@RenderedConfig` (`org.twins.core.dto.rest.face`) marks config the FE renders directly. Only variants resolved for the current request may be embedded this way.

### Step 7 — modes (`Face{C}Modes`)

- `Face{C}{Child}CollectionMode { HIDE(0), SHOW(1) }` implements `MapperMode`.
- `Face{C}{Child}2{Target}Mode { HIDE(0), SHORT(1), DETAILED(2) }` implements `MapperModePointer<TargetMode>`; `point()` maps constant to constant. Add `MANAGED(3)` when the target is `FaceMode`.

Both are boilerplate — copy an enum of the same kind from the same file. The order of the constants is a decision: see §8.

### Step 8 — child mapper

- `@Component @RequiredArgsConstructor`, `extends RestSimpleDTOMapper<Entity, DTO>` (the owner config mapper extends `FaceConfigMapper<Config, DTO, Entity>`). No class-level `@MapperModeBinding`.
- Fields: `@MapperModePointerBinding(modes = Face{C}{Child}2FaceMode.class) FaceRestDTOMapper`; the child service; `@MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class) TwinPointerValidatorRuleRestDTOMapper`.
- `map()`:
  1. Scalar fields. Usual conversions: `StringUtils.splitToSet(src.getStyleClasses(), " ")`, `I18nCacheHolder.addId(...)`; a resource ships as its id plus a related object (no resource urls in the face DTOs).
  2. `if (mapperContext.hasModeButNot(…2FaceMode.HIDE))` → load, then `faceRestDTOMapper.postpone(src.getWidgetFace(), mapperContext.forkOnPoint(…2FaceMode.SHORT))`.
  3. `if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED)` → the owner id and the rule id; postpone the rule unless its mode is `HIDE`.
- `beforeCollectionConversion()`: `super…` first, then the same loads in bulk (`loadWidgetFaces(srcCollection)`, `loadTwinPointerValidatorRules(srcCollection)`) under the same conditions.

`convert(src)` calls only `map()`. `convertCollection(...)` calls `beforeCollectionConversion()` once and then `map()` per element. Both paths must load.

### Step 9 — owner mapper: three edits

1. Class: `@MapperModeBinding(modes = {…, Face{C}Modes.Face{C}{Child}CollectionMode.class})`.
2. Fields: `FaceConfig{C}{Child}Mapper`, `Face{C}{Child}Service`.
3. `map()`:

```java
if (mapperContext.hasModeButNot(Face{C}Modes.Face{C}{Child}CollectionMode.HIDE)) {
    face{C}{Child}Service.loadChildren(src);
    dst.setChildren(faceConfig{C}{Child}Mapper.convertCollection(
            face{C}{Child}Service.filterVariants(src.getChildren()), mapperContext));
}
```

   And in `beforeCollectionConversion()`, under the same condition: `face{C}{Child}Service.loadChildren(srcCollection);`.

Ordered rows: `filterVariantsSorted(...)` instead of `filterVariants(...)`.

Steps 7–9 are the legacy shape, kept for reference only: no component works this way any more (every level moved
to the `FaceConfig` pattern on 2026-12-23). Do not copy it into a new component. On the pattern (every level now):

- the service resolves the collection into the config (valid rows, sorted) and the mapper only converts it — no
  collection mode, no `filterVariants` in the mapper;
- no detail mode (`FaceMode`) and no validator-rule fields in the DTO: it is a rendering DTO, the admin DTOs will
  carry the config-management data (WT001: the raw form configuration went too — the root flag, the chain
  binding ids, the initializer featurer and params);
- the only modes are the related-object ones (`…2FaceMode`, `…2TwinClassFieldMode`, the icon resource mode).

See "FaceConfig" in [twinfaces_core_architecture.md](../architecture/twinfaces_core_architecture.md) §4 and the
pattern rows in the Appendix.

### Step 10 — sweep

Run the third search of §3 for every renamed or removed name. Update the `@Operation(summary)` of the controller if the response got a new part.

---

## 8. Show modes need no registration

`MapperModesResolveService` scans the root mapper named in the controller and follows its mapper-typed fields. Every mode class it meets becomes a request parameter `show` + enum name. A new mode is exactly two things: an enum in `Face{C}Modes` and a binding in the mapper that uses it.

| Mode kind | Declared on | Controls | Parameter |
|---|---|---|---|
| `…CollectionMode` | class level of the **owner** mapper (`@MapperModeBinding`) | whether the owner's DTO list is filled | `showFace{C}{Child}CollectionMode` |
| `…2{Target}Mode` | the **child** mapper field that postpones the object (`@MapperModePointerBinding`) | how detailed that related object is | `showFace{C}{Child}2{Target}Mode` |
| Shared modes (`TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode`, `ResourceMode.FaceVariant2ResourceMode`) | the mapper field that postpones that object | same, reused across components | `show` + enum name |

**A level on the `FaceConfig` pattern has no collection mode and no detail mode.** Every level (2026-12-23) is rendered the same way on every request, and its controller blocks the detail mode (`@MapperContextBinding(block = FaceMode.class)`); only the related-object rows apply. The old collection-mode parameters (`showFacePG001WidgetCollectionMode`, the two NB001 ones) are not read any more.

**The first constant is the default.** When a request has no value for a parameter, `MapperContextHandlerMethodArgumentResolver` puts the first constant of the enum into the context, and Swagger shows it as the default (`MapperContextOperationCustomizer`). Consequences:

- `{ HIDE(0), SHOW(1) }` means *hidden unless the FE sends `SHOW`*. No face collection mode is left; new collection modes must not appear — the config is rendered in full.
- `…2{Target}Mode` enums of config tables start with `HIDE`: a related object is added only when the FE asks for `SHORT` or `DETAILED`. (The two NB001 twin modes are the deliberate exception: `SHORT` first, so the twin DTO rides the response by default.)
- `showFaceMode` is not accepted by any face endpoint: the parameter is blocked on the controller and the DTO always has its own fields (the base face part is mapped through a fork set to `DETAILED`).
- A protected constant cannot be the first one. `FaceMode.MANAGED` carries `@ProtectedBy(FACE_MANAGE)`; a pointer enum with `MANAGED` inherits the gate through `point()`.

So the order of the constants is part of the FE contract. Decide it on purpose and state the default in the report.

**Renaming a mode is a contract change.** A mode name belongs to the collection it was made for. When rows move to a new collection, give that collection its own mode (`FacePG002Widget2FaceMode` → `FacePG002TabWidget2FaceMode` for the widgets inside a tab). The old name keeps serving the table it was named for. Report every added and renamed parameter.

---

## 9. Verify without a database

**Working agreement.** Do not start the application, a Spring context, a temporary database or integration tests to check a face change. Do not execute the migration. The limit is compilation and unit tests without a context.

1. Compile main and test: `./gradlew :twins-core:compileTestJava` (JDK 21).
2. Find the tests of the component (first search of §3) and run exactly those: `./gradlew :twins-core:test --tests "<package>.<TestClass>"`. Take the package from the first line of the file.
3. New logic (aggregation, sorting, filtering) gets a plain unit test without a Spring context — precedent: `FaceCounterBadgeServiceTest`. Loaders and mappers have no unit tests; the lists of §7 are their check.
4. Tell the user what was not checked and hand over the dry run:

```
begin;
\i core/src/main/resources/db/migration_backlog/<file>.sql
rollback;
```

Known and accepted until the release: test profiles apply only `db/migration`, so `ddl-auto=validate` reports the new tables and columns as missing while the migration sits in the backlog.

---

## 10. Docs and delivery

In the same change:

- [twinfaces_core_architecture.md](../architecture/twinfaces_core_architecture.md): the component row of §7 (purpose, config tables); §5 if the slot / face resolution table is affected.
- A convention doc, if the change showed that one of its rules is missing or wrong.
- This flow, if the change needed a step that is not here.

After the BE part, follow [api_or_dto_changes_flow.md](api_or_dto_changes_flow.md). Each step is an **offer** — nothing is done without a go-ahead:

1. UI elements in the `TWINFACES` JIRA project.
2. FE handoff file `ai/handoff/<scope>-fe-handoff.md`: API calls, JSON fields, show-mode parameters with their defaults, old → new.
3. The component's Confluence page (ids in §11 of the architecture doc) — its DTO field tables and show modes are now stale.

Housekeeping: `git add` every new file right after creating it. Never commit or push.

---

## 11. Report to the user

Short, in this order:

1. One line: how the request was read (lines 1–2 of the model in §4).
2. What is done. What was checked (compile, tests) and what was not (migration not executed).
3. The migration file and its steps, as a numbered list.
4. API changes as a table "was → became": new fields, renamed schemas, added and renamed show-mode parameters **with their defaults**.
5. "My decisions" — everything the request did not say, one line each.
6. Open items for the user: the ticket number, the dry run.
7. Offers: JIRA UI elements / FE handoff / Confluence page.

---

## 12. Agent checklist

1. Model of §4 written: every table has a role and an owner.
2. DDL of all touched tables read from the migrations; users of dropped tables / columns searched, backlog included.
3. Migration in `db/migration_backlog`: re-runnable, header comment, not executed.
4. Every new child table has the full set: entity, repository, service, DTO, mapper, kit on the owner entity, list on the owner DTO.
5. Enumeration queries end with `AndActiveTrue`; for plain collections the mappers call `filterVariants` / `filterVariantsSorted` before `convertCollection`.
6. Every load is present in both `map()` and `beforeCollectionConversion()`, under the same mode condition.
7. New modes: enum in `Face{C}Modes` + a binding. The first constant is the intended default. Renamed modes and defaults are in the report.
8. Renamed and removed names searched across `core/src` (main and test).
9. `:twins-core:compileTestJava` is green; the tests of the component pass.
10. `twinfaces_core_architecture.md` updated; new files are `git add`-ed; no commit.
11. Report per §11; JIRA, handoff and Confluence offered, not done.

### When to open more docs

| If the change… | Open |
|---|---|
| adds a trigger or a trigger function | [db_trigger_functions_convention.md](../conventions/db_trigger_functions_convention.md) |
| protects a mode with a permission of its own | [permission_convention.md](../conventions/permission_convention.md) |
| adds an i18n field to a config row | [entity_code_convention.md](../conventions/entity_code_convention.md) §6 |
| leaves the mapper shapes of this flow | [mapper_code_convention.md](../conventions/mapper_code_convention.md), [load_method_pattern.md](../conventions/load_method_pattern.md) |
| touches request DTOs or renames a schema | [dto_code_convention.md](../conventions/dto_code_convention.md) §2.4, §8 |

---

## Appendix. Copy sources

| Need | Copy from |
|---|---|
| Owner → widgets without an order | PG001: `dao/page/pg001/FacePG001Widget*`, `service/page/FacePG001WidgetService`, `dto/rest/page/pg001/FacePG001WidgetDTOv1`, `mappers/rest/page/pg001/FaceConfigPG001WidgetMapper`, `FaceConfigPG001Mapper`, `FacePG001Modes` |
| Owner → ordered tabs → tab widgets (two levels) | PG002: the same names with `PG002Tab` and `PG002TabWidget` |
| A level that evaluates something for the request (a tree with counters) | PG002 tabs on the `FaceConfig` pattern: `domain/page/pg002/FacePG002TabConfig`, `FacePG002TabService#getTabConfigs` (called by the page service), the mapper `FaceConfigPG002TabMapper`, test `FacePG002TabServiceTest`; forms: the two WT001 form configs and mappers |
| A whole component on the `FaceConfig` pattern — the wrapper tree mirrors the config tree, the service hands the mapper a ready config | PG002: `FacePG002Service#getConfig` assembles `FacePG002Config` with its `widgets` and `tabs`; `FacePG002TabConfig` holds its `widgets`, `children` and `counter`; a row without request data of its own stays a plain entity inside the owner's config (`FacePG002Config.widgets`); tests `FacePG002ServiceTest`, `FacePG002TabServiceTest`. WT001: `FaceWT001Service#getConfig` assembles `FaceWT001Config` (a `FaceConfigPointed` with `searchParams`, `columns`, `groupings`, `filterForms`, `createForms`); test `FaceWT001ServiceTest` |
| A pointed widget on the `FaceConfig` pattern — the shared pointed part of the DTO | every WT* mapper inherits `FaceConfigPointedMapper` (the face part in its single detail level, `pointedTwinId`, the pointed twin as a related object) and overrides `mapWidget` with its own fields; WT001 adds the modal face on top of it |
| Ordered items + related-object modes (resource, twin pointer, permission) | NB001: the `navbar/nb001` packages, `FaceNB001Modes` (menu tree: `FaceNB001MenuItemService#getMenuItemConfigs`, breadcrumbs: `FaceNB001BreadcrumbsItemService#getItemConfigs`) |
| Counter badge on a config row | `FaceCounterBadgeOwner`, `service/face/FaceCounterBadgeService`, test `FaceCounterBadgeServiceTest` |
| Migration: data move with guards | `V1.4.403.01__TWINS-961_face_bc001_to_nb001_breadcrumbs.sql` |
| Migration: recipe B (first use: `face_pg002_widget` → `face_pg002_tab_widget`) | the PG002 tab-widget split migration (`__face_pg002_tab_widget.sql`) |
| Migration: recipe C, nesting with a hierarchy tree and triggers | `V1.4.412.01__TWINS-976_face_pg002_tab_parent_and_counters.sql` |
| Migration: recipe D | `V1.4.397.02__TWINS-951_face_nb001_menu_item_drop_target_page_face_id.sql` |
