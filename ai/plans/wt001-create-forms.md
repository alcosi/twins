# WT001 Create Forms — Plan

> **[2026-12-20] PARTIALLY SUPERSEDED — chain (cascade) part describes an older revision.** The final chain design
> (v4) stores the binding ON THE FORM (`face_wt001_create_form.chain_face_wt001_create_form_field_id`), not on the
> field; the field-level FK / `cascadeForm` / `nestCascadeForms` / field-mapper-recursion descriptions below are
> outdated. Current truth: `ai/handoff/TWINS-975-chain-create-form.md` + the code. Sections 1–3, 5–8, 10–14
> (forms, fields, mode, presets, permissions) remain accurate.

> **[2026-12-22] CHAIN PART REDESIGNED — see D19, §4a, §7 rules 9 and 11, §14 note 16.** Every chain binding lives
> ON THE FIELD (`face_wt001_create_form_field.chain_face_wt001_create_form_id` / `.chain_face_wt001_filter_form_id`,
> `face_wt001_filter_form_field.chain_face_wt001_filter_form_id`) and a form is top-level by its `root` flag; a form
> can be a root and a chain form at once. The «binding on the form» texts below (D18 tail, §7 rule 9, §14) are
> outdated.

**Status:** Design agreed with Nikita on 2026-12-15. **Implemented 2026-12-15** (branch `TWINS-972`, continued on
`TWINS-975`, committed in `26c7c5cd5`; the merge-gate fixes of 2026-12-18/19 — the constructor cycle, the permission schema
of the draft twin, the per-field `mode` enum instead of the `editable` / `visible` flags with the effective value for the
current user (D8 / D9), the `FACE_VIEW` gate of the face view controllers (D17) — are uncommitted). **2026-12-19, later:
cascade creation added (D18, bound to the field after two form-level redesigns)** —
`face_wt001_create_form_field.cascade_face_wt001_create_form_id` + `cascadeForm` nested into the field DTO
(migration `V1.4.xxx.975.03`, backlog; compiled, scratch-validated incl. the recursive-CTE cycle guard; not run on the dev copy).
Migrations
`V1.4.406.01__TWINS-972_wt001_create_form.sql` (edited in place for `mode`; it was never applied outside local copies) and
`V1.4.406.02__TWINS-975_face_view_permission.sql` are in the backlog. The feature was run for the first time on 2026-12-18
on a local copy of the dev DB (section 14, note 13) and **not re-run after the 2026-12-19 changes**. Deviations from the
design are listed in section 14.
**Date:** 2026-12-15 (updated 2026-12-19)
**Scope:** WT001-native twin creation. The WT001 widget config delivers a list of **create forms** — one per
twin class the user may create from the table — each with an explicit field list (preset, required override,
field mode). Replaces `show_create_button`. `modal_face_id` is kept but no longer drives WT001
creation. Lays the backend foundation for the future JIRA-style in-row add.

---

## 1. Background

WT001 today has a single creation mechanism: `show_create_button` + `modal_face_id` on `face_wt001` — the FE shows a
"Create" button that opens the face (usually TC001). That is not enough for a table:

- rows may belong to several classes (the widget class + descendants) → the user has to pick *what* to create and
  then fill only the fields of that class;
- the table will get an in-row add ("+" between rows; flat mode = class picker + fields in the row, grouped mode =
  class and some fields derived from the neighbouring rows / group) → the field set of the create form is bound to
  the table columns, so the create config must live in WT001 itself, not in a separate face;
- some fields must be prefilled (preset), locked, or hidden from the user but still sent on create.

TC001 is not a fit: its field set comes from a *twin class field search* (dynamic) and it has no per-field
preset / required / visibility settings.

## 2. Current state (verified 2026-12-15)

| Fact | Where |
|---|---|
| `face_wt001`: `twin_class_id` NOT NULL, `search_id`, `context_id` (→ `searchParams`), `show_create_button` NOT NULL default true, `modal_face_id`, `target_twin_pointer_id` | `V1.3.297.02__TWINS-429_nm1_face_pointers_p1.sql:404`, entity `FaceWT001Entity` |
| Child config collections `columns` / `groupings` / `filters` are multi-variant (`FaceMultiVariantEntity`: rule + `"order"`), loaded with `loadKit`, filtered with `filterVariantsSorted` in the mapper | `FaceWT001RestDTOMapper`, `FaceWT001GroupingService` (template), migration template `V1.4.399.02__TWINS-957_face_wt001_grouping.sql` |
| Collection show-mode pattern: request param `show` + enum simple name, default = **first enum constant** | `FaceNB001Modes.FaceNB001BreadcrumbsCollectionMode`; `MapperModesResolveService.java:119`; `MapperContextHandlerMethodArgumentResolver.java:74` |
| On create, the **class-level** initializer runs for every class field without a value, *before* the required check (`twin_class_field.field_initializer_featurer_id` is NOT NULL, default `5301` = `FieldInitializerNull`) | `TwinService.java:615` (`initFields`), `:627` (`initFieldValue`); `V1.4.144.02__TWINS-687_nm1_field_initializer.sql` |
| Missing required field on create: `SKETCH` → ignored; `STRICT` → `TWIN_CLASS_FIELD_VALUE_REQUIRED`; `AUTO` → twin is created as **sketch** | `TwinService.java:2476-2486`, `:572` (`detectSketchMode`) |
| Head twin is mandatory when the class has `head_twin_class_id` | `TwinService.java:647` (`HEAD_TWIN_NOT_SPECIFIED`) |
| Field editability (immutable + edit permission + action rules) is computed for transient twins in the create flow | `TwinService.java:2159` (`loadFieldEditability`), called at `:477` |
| `FieldInitializer.tryToInitializeValue(twin, field)` reads params from the **class field**; `tryToOverrideValue` has the value-type guard | `FieldInitializer.java:48-56`, `:62-73` |
| Field value ↔ string serialization used by the twin API; the forward mapper also postpones related objects (data list option, user, twin class, linked twin) | `TwinFieldValueRestDTOMapperV2`, `TwinFieldValueRestDTOReverseMapperV2` (create map key = field key **or** field id) |
| Create request accepts `fields: Map<String,String>`, `headTwinId`, `afterTwinId` (insert after a sibling — the in-row hook) | `TwinDraftDTOv1`; `TwinCreateController.createTwinV2` |
| `show_create_button` / `showCreateButton` is referenced only by the entity, DTO and mapper of WT001 (repo grep) | `FaceWT001Entity`, `FaceWT001DTOv1`, `FaceWT001RestDTOMapper` |
| Local DB `face_wt001`: 4 rows, all `show_create_button = true`, no `modal_face_id` set | query 2026-12-15 |

## 3. Decisions (agreed)

| # | Decision |
|---|---|
| D1 | Create config is **part of WT001** (new child tables), not a separate face / TC001. |
| D2 | Two tables: `face_wt001_create_form` (one row = a class creatable from this table) and `face_wt001_create_form_field` (per-field settings of that form). Both multi-variant (`twin_pointer_validator_rule_id` + `"order"`); the field table references the concrete form row id. |
| D3 | Field list is **explicit rows only** (no field search). A mixed mode (rows + field search) may come later. |
| D4 | `show_create_button` (column + DTO field) is **removed**. FE rule: create UI ⇔ `createForms` non-empty. The current FE does not read `showCreateButton` (confirmed by Nikita on 2026-12-18), so the removal is not a breaking change for it. |
| D5 | `modal_face_id` is **kept** on WT001, but it is no longer the create path: it will reference an unrelated face for "navigate to create page" buttons. FE rule: button ⇔ `modalFaceId != null`. |
| D6 | Presets are **`FieldInitializer` featurers** (`field_initializer_featurer_id` + `field_initializer_params`), not literal / context-key columns. |
| D7 | Required override column `force_required`: effective `required = twinClassField.required \|\| force_required`. It can make a class-optional field required in this form and can never release a class-required field (follows from the formula). |
| D8 | Per-field enum `mode` — `FaceWT001CreateFormFieldMode` in `face_wt001_create_form_field.mode` — instead of two independent flags (`editable`, `visible`), so that a conflicting combination cannot be configured (changed by Nikita on 2026-12-19; the original two-flag decision is kept in §14, note 15). **`HIDDEN`** — not rendered, the preset is sent on create as is. **`EDITABLE`** — rendered as an input, the value is sent (prefilled with the preset when there is one). **`TRANSIENT`** — rendered read-only with its preset, **not sent** on create. **`IMMUTABLE`** — rendered read-only (locked) with its preset, the preset is sent as is (added by Nikita on 2026-12-19: the former state "visible, locked, preset sent"). The preset is still a `FieldInitializer` featurer (D6) evaluated for every mode. "Not rendered" means only that — the field *is* in the DTO. |
| D9 | Fields the user cannot edit (BE editability) are **not filtered out**: every field variant valid for the twin is sent, and `mode` is the **effective** value — whatever is configured, a field the current user cannot edit on a twin of the form class arrives as `TRANSIENT` (rendered read-only with its preset, not sent: the create API rejects any value of such a field) — whatever is configured: `EDITABLE`, `HIDDEN` or `IMMUTABLE`. *(Changed by Nikita on 2026-12-19; the original decision was to filter such fields out, then it was an effective `editable` flag — see §14, notes 14 and 15.)* |
| D10 | `head_twin_pointer_id` on the form: nullable `TwinPointer`; null ⇒ the head is not needed (changed at implementation, originally "the widget's pointed twin" — see §14). `headTwinId` is a related object (`headTwin`, `TwinDTOv2`). |
| D11 | Presets and `force_required` are UI hints. The BE never enforces them on create (create goes through the standard API). |
| D12 | The class-level initializer is **not** surfaced as a preset when the form field has none (v1). It keeps applying silently on create, as today. |
| D13 | An initializer that fails during config read → `log.error` + `presetValue = null` (field shown empty); the widget response is not failed. |
| D14 | `name` / `assignee` etc. are base class fields (`isBaseField()`) with their own field ids → ordinary rows in `face_wt001_create_form_field`, no special handling. |
| D15 | Collection show-mode `FaceWT001CreateFormCollectionMode { SHOW(0), HIDE(1) }` — SHOW is the default (first constant), HIDE is opt-in. |
| D16 | One configuration, two renders: the sidebar / modal form and the future in-row editor consume the **same** `fields` list; the FE only decides which render is possible. In-row add needs no further BE changes (`afterTwinId` exists). |
| D17 | **Face view permission gate (Nikita, 2026-12-19).** Every face component view controller (`FaceNB001Controller`, `FacePG001Controller`, `FacePG002Controller`, `FaceTC001Controller`, `FaceWT001Controller` … `FaceWT011Controller`) is guarded at class level with `@ProtectedBy({Permissions.FACE_MANAGE, Permissions.FACE_VIEW})` — the read pair of `docs/conventions/permission_convention.md` (OR semantics), the same as the generic `FaceViewController`. Migration `V1.4.406.02__TWINS-975_face_view_permission.sql` backfills `FACE_VIEW` to every user group existing at the migration time (schema-level grant for domain / business account groups, global grant for system groups). Side effect used by WT001: the gate loads the user permissions before the mapping, so the draft twin always has the detected permission schema (the explicit `loadCurrentUserPermissions()` call of note 13 (c) is removed). |
| D18 | **Cascade creation, bound to the FIELD (Nikita, 2026-12-20 — third revision; the first two form-level designs — plain `parent_face_wt001_create_form_id`, then the `face_nb001_menu_item` children mirror — were wrong references for this feature).** `face_wt001_create_form_field.cascade_face_wt001_create_form_id` (nullable FK → `face_wt001_create_form`, NO ACTION, migration `V1.4.xxx.975.03`, backlog): the create form opened from this field — the "+ create" affordance ON the field. The FE sends the twin created through the cascade form as the value of exactly this field, so **no client-side matching of a form to a field is needed** (this resolves the contract gap D-A of the review panel: `twinClassField` metadata is not needed for the cascade at all). DTO: `FaceWT001CreateFormFieldDTOv1.cascadeForm` (`@RenderedConfig`, single `FaceWT001CreateFormDTOv1` — a chain, not a tree: one form per field, continuing through the cascade form's own fields; null when unbound or the cascade form variant is not valid for the twin) + plain `cascadeFaceWT001CreateFormId` (MANAGED). The **whole tree recursion stays in `FaceWT001CreateFormRestDTOMapper`** (`nestCascadeForms`: converts the fields, then nests each field's cascade form into the field DTO by id): converting a cascade form means converting its fields (the field mapper), so a field-mapper → form-mapper edge would close a constructor cycle between the two mappers — the exact startup killer of note 13 (a). Top-level `createForms` = forms not referenced by any field's cascade FK (`findTopLevelByFaceWT001IdIn`, NOT EXISTS). **Cycle protection:** the cascade graph (field → form → its fields → …) is guarded by a BEFORE INSERT/UPDATE trigger with a recursive CTE (UNION dedupes → terminates even on pre-existing cyclic data) + `pg_advisory_xact_lock` serializing cascade writes (closes the race window the review panel found in the walk-trigger design — and that NB001 V1.4.400.03 still has); trigger names follow the `{table}_{before}_{op}_wrapper` convention. Scratch-validated: chain A→B→C ok, cycle C→A and self-cascade rejected, top-level = A only, re-run idempotent. The binding is only correct when the twin class field points to a twin (works by a link) of the cascade form's twin class — future admin CRUD validation (§4). **PARKED 2026-12-20:** superseded by the chain design (`chain_face_wt001_create_form_id`, `chainCreateForm`, conversion in the field mapper) — this D18 text and the review protocol are NOT yet synced to it; the current truth is `ai/handoff/TWINS-975-chain-create-form.md` (app start is blocked by the mapper constructor cycle until resolved). *(Superseded by D19 on 2026-12-22.)* |
| D19 | **Chain bindings on the field + `root` flag + filter form on a create field (Nikita, 2026-12-22).** The v4 storage (binding on the form, «top-level ⇔ referenced by no field») is replaced: **one column per binding, all on the field** — `face_wt001_create_form_field.chain_face_wt001_create_form_id` (the "+ create" form of the field), `face_wt001_create_form_field.chain_face_wt001_filter_form_id` (the filter form narrowing the dropdown of the create field — the new feature), `face_wt001_filter_form_field.chain_face_wt001_filter_form_id` (the same for a filter field). **`root` flag** on `face_wt001_create_form` and `face_wt001_filter_form` (`boolean not null default true`): the form is listed among the top-level `createForms` / `filterForms`. `root` and the bindings are independent — one form can be a root and the chain form of several fields at the same time (reuse inside the widget). Why: the «referenced ⇒ hidden» rule needed an extra query per render, forbade reuse and made the link between a form and its field non-obvious. The bindings are resolved in the services on the `FaceConfig` wrappers: the bound form is taken from the forms of the widget (one query per form family), checked against the twin (`filterVariant`) and nested by the mappers — there is no field mapper, so the old mapper cycle cannot arise. Migration `V1.4.418.01__TWINS-975_wt001_form_chain_on_field_and_root.sql` (backlog; the form-level columns of 413.03 / 415.01 are released): adds the columns, copies the old bindings onto the fields, sets `root = false` for the former chain forms (what they were), drops the form-level columns with their triggers; the same-widget rule, the cycle guard and the advisory lock move to the field tables (the update triggers fire on a change of the owner form too — closes follow-up 22). Defaults taken by the author, not objected to: `root` default `true`; `root` in the DTO in MANAGED only; binding ids in MANAGED on the field DTOs. |

## 4. Data model

```sql
-- one row = a twin class that can be created from this table
create table if not exists face_wt001_create_form
(
    id                             uuid    not null primary key,
    face_wt001_id                  uuid    not null
        constraint face_wt001_create_form_face_wt001_id_fk
            references face_wt001 on update cascade on delete cascade,
    twin_pointer_validator_rule_id uuid
        constraint face_wt001_create_form_twin_pointer_validator_rule_id_fk
            references twin_pointer_validator_rule on update cascade on delete cascade,
    "order"                        integer not null,
    label_i18n_id                  uuid
        constraint face_wt001_create_form_label_i18n_id_fk
            references i18n on update cascade on delete restrict,     -- null => class name
    twin_class_id                  uuid    not null
        constraint face_wt001_create_form_twin_class_id_fk
            references twin_class on update cascade on delete cascade,
    head_twin_pointer_id           uuid
        constraint face_wt001_create_form_head_twin_pointer_id_fk
            references twin_pointer on update cascade on delete cascade  -- null => the head is not needed
);

-- one row = settings of one twin class field inside that create form
create table if not exists face_wt001_create_form_field
(
    id                             uuid    not null primary key,
    face_wt001_create_form_id      uuid    not null
        constraint face_wt001_create_form_field_face_wt001_create_form_id_fk
            references face_wt001_create_form on update cascade on delete cascade,
    twin_pointer_validator_rule_id uuid
        constraint face_wt001_create_form_field_twin_pointer_validator_rule_id_fk
            references twin_pointer_validator_rule on update cascade on delete cascade,
    "order"                        integer not null,
    twin_class_field_id            uuid    not null
        constraint face_wt001_create_form_field_twin_class_field_id_fk
            references twin_class_field on update cascade on delete cascade,
    label_i18n_id                  uuid
        constraint face_wt001_create_form_field_label_i18n_id_fk
            references i18n on update cascade on delete restrict,     -- null => field name
    field_initializer_featurer_id  integer,                            -- null => no preset
    field_initializer_params       hstore,
    force_required                 boolean default false not null,
    mode                           varchar(255) default 'EDITABLE' not null
);
```

- Index every FK column (style of `V1.4.399.02`); inline FKs, `IF NOT EXISTS`, no schema qualifier
  (golden rule #9).
- Initializer column types mirror `twin_class_field` (`V1.4.144.02`).
- Same migration, data-preserving removal of the old flag:

```sql
-- the create button was hidden for these configs => keep it hidden (FE rule becomes modalFaceId != null)
update face_wt001 set modal_face_id = null
 where show_create_button = false and modal_face_id is not null;
alter table face_wt001 drop column if exists show_create_button;
```

### 4a. Chain bindings and `root` (2026-12-22, D19 — replaces the `chain_*_field_id` columns of §4)

| Table | Column | Meaning |
|---|---|---|
| `face_wt001_create_form` | `root boolean not null default true` | listed in the top-level `createForms` |
| `face_wt001_filter_form` | `root boolean not null default true` | listed in the top-level `filterForms` |
| `face_wt001_create_form_field` | `chain_face_wt001_create_form_id uuid` → `face_wt001_create_form` | "+ create" form of the field (`chainCreateForm`) |
| `face_wt001_create_form_field` | `chain_face_wt001_filter_form_id uuid` → `face_wt001_filter_form` | filter form narrowing the dropdown of the create field (`chainFilterForm`) |
| `face_wt001_filter_form_field` | `chain_face_wt001_filter_form_id uuid` → `face_wt001_filter_form` | filter form narrowing the dropdown of the filter field (`chainFilterForm`) |

- FKs are NO ACTION, every FK column is indexed; no unique index — one form serves any number of fields.
- Same-widget rule (the chain form belongs to the `face_wt001_id` of the form owning the field) and the cycle guard
  (recursive CTE + advisory lock) are DB triggers on the two field tables, wrapper-function naming of
  `docs/conventions/db_trigger_functions_convention.md`. The create field → filter form edge needs no cycle guard:
  nothing leads from a filter form back to a create form.
- Resolution: the `root*Forms` views = `root` is true; the chain forms are structural transients linked by id from
  the forms of the widget (`FaceWT001CreateFormService.collectChainCreateForms` / `collectChainFilterForms`,
  `FaceWT001FilterFormService.collectChainFilterForms`) and checked against the twin in `createFormConfigs` /
  `filterFormConfigs`.

Validation rules for the future admin CRUD (not part of this scope, listed to fix the semantics):
form class = widget class or its descendant; field belongs to the form class (incl. inherited);
`mode` ∈ {HIDDEN, TRANSIENT, IMMUTABLE} ⇒ initializer set; initializer id + params via
`TwinClassFieldService.validateAndPrepareFeaturer(id, params, FieldInitializer.class)` (`TwinClassFieldService.java:462`);
chain forms of a field (D19): exist, no cycle in the field→form chain graph (DB triggers already guard both), belong
to the same `face_wt001_id` as the form owning the field, and the twin class field points to a twin (works by a link)
of the class the chain form narrows / creates — the semantic the binding is only correct for. The filter-field
binding is validated in `FaceWT001FilterService.validateEntity`; the create-field bindings have no CRUD yet.

## 5. REST contract

`GET /private/face/wt001/{faceId}/v1?twinId=…` — no signature change; new request parameter
`showFaceWT001CreateFormCollectionMode=HIDE`.

```java
// FaceWT001DTOv1
-   public boolean showCreateButton;                       // removed
+   @RenderedConfig
+   @Schema(description = "top-level twin create forms of this table (one per creatable twin class); cascade create " +
+           + "forms (referenced by a field cascade_face_wt001_create_form_id, D18) are not listed - they arrive only " +
+           + "nested as the cascadeForm of the field they are bound to. Mapped in DETAILED/MANAGED " +
+           + "face mode when showFaceWT001CreateFormCollectionMode=SHOW; null when not requested (mode = HIDE), " +
+           + "empty list when nothing is configured")
+   public List<FaceWT001CreateFormDTOv1> createForms;

// FaceWT001CreateFormDTOv1  (face_wt001_create_form)
    public UUID id;
    public String label;                                   // i18n; null => twin class name
    public Integer order;
    @RelatedObject(type = TwinClassDTOv1.class, name = "twinClass")
    public UUID twinClassId;
    @RelatedObject(type = TwinDTOv2.class, name = "headTwin")
    public UUID headTwinId;                                // resolved: the twin of head_twin_pointer_id, null when there is no pointer
    @RenderedConfig
    public List<FaceWT001CreateFormFieldDTOv1> fields;
    // MANAGED only:
    public UUID faceWT001Id;
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;
    @RelatedObject(type = TwinPointerDTOv1.class, name = "headTwinPointer")
    public UUID headTwinPointerId;

// FaceWT001CreateFormFieldDTOv1  (face_wt001_create_form_field)
    public UUID id;
    public String label;                                   // i18n; null => field name
    public Integer order;
    @RelatedObject(type = TwinClassFieldDTOv1.class, name = "twinClassField")
    public UUID twinClassFieldId;
    public boolean required;                               // twinClassField.required || force_required (static flag; field rules are not evaluated)
    public String presetValue;                             // same string format as twin field values in TwinDTOv2 and as the input of TwinDraftDTOv1.fields
    public FaceWT001CreateFormFieldMode mode;               // HIDDEN / EDITABLE / TRANSIENT / IMMUTABLE (D8); effective (D9): TRANSIENT when the current user cannot edit the twin class field
    // MANAGED only:
    public UUID faceWT001CreateFormId;
    @RelatedObject(type = TwinPointerValidatorRuleDTOv1.class, name = "twinPointerValidatorRule")
    public UUID twinPointerValidatorRuleId;
    public Integer fieldInitializerFeaturerId;             // raw config for the admin area
    public Map<String, String> fieldInitializerParams;

// chain bindings and `root` (D19, 2026-12-22)
FaceWT001CreateFormDTOv1:       Boolean root;                              // MANAGED only; replaces chainFaceWT001CreateFormFieldId
FaceWT001FilterFormDTOv1:       Boolean root;                              // MANAGED only; replaces chainFaceWT001FilterFormFieldId
FaceWT001CreateFormFieldDTOv1:  @RenderedConfig FaceWT001FilterFormDTOv1 chainFilterForm;
                                UUID chainFaceWT001CreateFormId;           // MANAGED only
                                UUID chainFaceWT001FilterFormId;           // MANAGED only
FaceWT001FilterFormFieldDTOv1:  UUID chainFaceWT001FilterFormId;           // MANAGED only
```

Response fragment:

```json
"createForms": [
  {
    "id": "…", "label": "Task", "order": 0,
    "twinClassId": "…", "headTwinId": "…",
    "fields": [
      { "id": "…", "label": "Name",   "order": 0, "twinClassFieldId": "…", "required": true,  "presetValue": null,                  "mode": "EDITABLE" },
      { "id": "…", "label": "Status", "order": 1, "twinClassFieldId": "…", "required": true,  "presetValue": "<dataListOptionId>",  "mode": "HIDDEN" },
      { "id": "…", "label": "Source", "order": 2, "twinClassFieldId": "…", "required": false, "presetValue": "created from table",  "mode": "TRANSIENT" }
    ]
  }
]
```

Related objects pulled in by `createForms`: `twinClass` per form, `twinClassField` per field, i18n labels, and the
preset targets (data list option / user / twin class / linked twin) postponed by `TwinFieldValueRestDTOMapperV2`.

### Show modes

```java
// FaceWT001Modes
public enum FaceWT001CreateFormCollectionMode implements MapperMode { SHOW(0), HIDE(1) }
public enum FaceWT001CreateForm2TwinClassMode           implements MapperModePointer<TwinClassMode>       { HIDE, SHORT, DETAILED, MANAGED }
public enum FaceWT001CreateFormField2TwinClassFieldMode implements MapperModePointer<TwinClassFieldMode> { HIDE, SHORT, DETAILED, MANAGED }
```

- Registered with `@MapperModeBinding(modes = FaceWT001CreateFormCollectionMode.class)` on `FaceWT001RestDTOMapper`;
  the pointer modes with `@MapperModePointerBinding` on the nested mappers (same as the column / grouping / filter modes).
- Gate in **both** `map()` and `beforeCollectionConversion()`:
  `faceMode ∈ {DETAILED, MANAGED} && mapperContext.hasModeButNot(FaceWT001CreateFormCollectionMode.HIDE)`.
- Why `SHOW` first: the default constant is what the FE gets when it sends nothing
  (`MapperContextHandlerMethodArgumentResolver.java:74`). Forgetting the parameter must cost payload, not the create
  button. (NB001 breadcrumbs is the opposite — HIDE default — because without `twinId` there is nothing to map; the NB001
  menu has HIDE default and works around it with `if (true || …)`, `FaceNB001RestDTOMapper.java:70`.)
- With `HIDE` nothing is loaded: no forms / fields / classes / class fields / i18n, no draft twins, no initializer
  evaluation, no edit-permission checks.
- Preset related objects are controlled by the existing modes of `TwinFieldValueRestDTOMapperV2`
  (`DataListOptionMode.TwinField2DataListOptionMode`, `UserMode.TwinField2UserMode`, `RelationTwinMode.TwinByFieldMode`,
  `TwinClassMode.TwinField2TwinClassMode`) — no new modes.
- FE must distinguish `null` (not requested) from `[]` (requested, nothing configured).

## 6. Presets via FieldInitializer

Evaluation happens at config read time on a **draft twin** per create form:

```java
TwinEntity draft = new TwinEntity();
draft.setId(UuidUtils.generate());        // loadFieldEditability keys its result maps by twin id
draft.setTwinClass(form.getTwinClass());  // with the twin class field kit loaded
draft.setHeadTwinId(headTwinId);
// mirror the create flow: TwinHeadService.setHead(draft, headTwin) before permission checks (TwinService.java:475-477)
```

- For every form field with an initializer:
  `featurerService.getFeaturer(id, FieldInitializer.class).tryToInitializeValue(draft, classField, params)`.
  Result (non-null, non-empty `FieldValue`) → `TwinFieldValueRestDTOMapperV2.convert(value, mapperContext).getValue()`
  → `presetValue`; the mapper postpones the preset's related objects through the mapper context.
- **Core change:** `FieldInitializer` gets an overload taking explicit params; the existing
  `tryToInitializeValue(twin, field)` delegates to it with `field.getFieldInitializerParams()` (`FieldInitializer.java:49`).
- **Core change:** value-type compatibility check (initializer's value type vs the field typer's value type), mirroring
  `tryToOverrideValue` (`FieldInitializer.java:63`) → otherwise a misconfigured form ends in a `ClassCastException`
  inside the bridge method instead of `CONFIGURATION_IS_INVALID`.
- Of the existing initializers only `FieldInitializerHead` reads the twin (`FieldInitializerHead.java:29`: loads the head
  twin and copies one of its fields); the rest ignore it.
- Editability (D9) reuses the same drafts: `twinService.loadFieldEditability` is called by the field service for
  the draft twins (`loadDraftTwinFields`); the field mapper sends the result as the effective `mode` of the field
  (`FaceWT001CreateFormFieldService.getCreateFormFieldMode`: the configured mode, or `TRANSIENT` when
  `isEditable(field)` is false). No field is dropped — the form's field kit and the response carry every variant
  valid for the twin (§14, notes 14 and 15).
- Initializer failure (wrong type, `throwIfNull`, head field empty, …) → `log.error` + no preset (D13).

Existing initializers (`org.twins.core.featurer.fieldinitializer`):

| Id | Class | Use as preset |
|---|---|---|
| 5301 | `FieldInitializerNull` | none |
| 5302 | `FieldInitializerTextFixed` | fixed text |
| 5303 | `FieldInitializerList` | fixed data list option |
| 5304 | `FieldInitializerBoolean` | fixed boolean |
| 5305 | `FieldInitializerListDefaultOrNull` | data list default option |
| 5306 | `FieldInitializerDateFixed` | fixed date |
| 5307 | `FieldInitializerUrlFixed` | fixed URL |
| 5308 | `FieldInitializerHead` | copy of a head twin field |
| 5309 | `FieldInitializerDateCurrent` | current date/time |

Gap: no "current user" initializer (needed for presets like "assignee = me") — a separate small follow-up.

## 7. FE rules (contract)

1. Create UI ⇔ `createForms != null && !createForms.isEmpty()`. More than one form → class picker; exactly one →
   straight to the form. "Navigate to create page" button ⇔ `modalFaceId != null` (independent mechanism).
2. Sidebar / modal form and the in-row editor render the **same** `fields` list.
3. `needsInput(f) = f.required && f.mode == EDITABLE && f.presetValue == null`.
4. In-row add is possible ⇔ every `needsInput` field has a visible column (match by `twinClassFieldId`) **and** the
   head twin is known (`headTwinId`, or the group twin in grouped mode) when the class requires a head. Otherwise the FE
   falls back to the sidebar with the same fields (e.g. the user hid the column of a required field).
5. Grouped mode: the value of the field the table is grouped by is taken from the group and **overrides** the configured
   preset — as the prefilled input of an `EDITABLE` field or as the value sent for a `HIDDEN` / `IMMUTABLE` field. A
   `TRANSIENT` field is never sent, whatever the source of the value.
6. Create call: `classId = form.twinClassId`, `headTwinId = form.headTwinId` (or FE-derived), `fields[twinClassFieldId]`
   for every `EDITABLE` field with the value of the input **and for every `HIDDEN` or `IMMUTABLE` field with its
   `presetValue`**; nothing for a `TRANSIENT` field; `afterTwinId` = id of the row above for an in-row insert.
7. Values are strings in the same format as twin field values (ids for reference types, ISO date string, `true/false`).
8. The `mode` of the response is the **effective** one (D9): a field the current user has no right to edit arrives as
   `TRANSIENT` even when it is configured as `EDITABLE`, `HIDDEN` or `IMMUTABLE` — rendered read-only with its
   `presetValue`, not sent (the create API rejects any value of such a field with `TWIN_FIELD_IMMUTABLE`). The BE does
   not enforce the mode on create (D11); the client follows it. A **required** `TRANSIENT` field is not a problem by
   itself: on create the **class-level** initializer fills every class field without a value (D12), so such a field is
   meant to be computed by the server; a required `TRANSIENT` field without a class-level initializer is a
   configuration error (STRICT → `TWIN_CLASS_FIELD_VALUE_REQUIRED`, AUTO → sketch). Nikita, 2026-12-19: no form
   filter / config rule for this case.
9. Cascade creation (D18): a field with `cascadeForm` (the cascade form config nested right into the field DTO — fields with
   presets and effective modes, `headTwinId`) offers "+ create" on that field: the client renders the cascade form, creates
   the twin, and sends its id as the value of **exactly this field** in the create call of the parent form (§7 rule 7 format).
   No client-side matching of a form to a field is needed — the binding is explicit. **A chain, not a tree:** one cascade form
   per field; the chain continues through a `cascadeForm` field of the cascade form itself. `cascadeForm` is null when the
   field has no chain form bound or the chain form variant is not valid for the twin. **Since D19 (2026-12-22):** a
   create form is listed at the top level when its `root` is true, independently of the chain bindings — one form
   can be a root and the chain form of several fields at the same time (the former «referenced ⇒ hidden» rule is
   gone).

10. **Base fields** — a form field row on a system twin class field (`base_head`, `base_name`, `base_description`,
   `base_external_id`, `base_assignee_user`, `base_flavor_data_list_option_id`) — keep their **configured** `mode`: they are
   the exception to rule 8 (owner's decision, Nikita 2026-12-22: a twin cannot be created without them). They are **never
   sent in `fields`**: the create API does not accept a base field there (for `base_name`, `base_description`,
   `base_external_id`, `base_head` and the flavor the create call fails with `TWIN_CLASS_FIELD_VALUE_INCORRECT`). They
   travel as the **top-level fields of the create request** — from the input of an `EDITABLE` row, from `presetValue` of a
   `HIDDEN` / `IMMUTABLE` row, nothing for a `TRANSIENT` row:

   | Form field row | Create request field |
   |---|---|
   | `base_head` | `headTwinId` |
   | `base_name` | `name` |
   | `base_description` | `description` |
   | `base_external_id` | `externalId` |
   | `base_assignee_user` | `assignerUserId` |
   | `base_flavor_data_list_option_id` | `flavorDataListOptionId` |

   `base_owner_user` is a technical field (the server derives the owner from the owner type of the twin class): it has
   no request field and must not be configured in a form. Nikita, 2026-12-22: the client already sends the base fields
   top-level and never writes them into `fields` — this rule records the existing behaviour.

11. **Filter form on a create field (D19).** A create field with `chainFilterForm` renders that filter form as the panel
    narrowing the dropdown options of the field (e.g. choosing the project in a create task form — the panel offers the
    project class fields). `chainFilterForm` is a full filter form config (`FaceWT001FilterFormDTOv1`): the variants
    valid for the twin, sorted by order, each filter field with its own `chainFilterForm`. The same filter form can
    narrow several fields and be a top-level `filterForms` panel of the widget at the same time. Null when the field
    has no filter form bound or the bound form's variant rule is not valid for the twin. The binding does not change
    the create call.

## 8. Backend implementation steps

1. **Migration** — `core/src/main/resources/db/migration_backlog/`: two tables + indexes, data-preserving update,
   `drop column show_create_button` (section 4).
2. **Entities + repositories** — `org.twins.face.dao.widget.wt001`:
   `FaceWT001CreateFormEntity`, `FaceWT001CreateFormFieldEntity` (both `FaceMultiVariantEntity`, template
   `FaceWT001GroupingEntity`: raw id + `SpecOnly` relation + `@Transient` relation per FK, `Kit<…> fields` on the form),
   the enum `FaceWT001CreateFormFieldMode` (`mode`, `@Enumerated(STRING)`, D8);
   `FaceWT001CreateFormRepository` (`findByFaceWT001Id`, `findByFaceWT001IdIn`),
   `FaceWT001CreateFormFieldRepository` (`findByFaceWT001CreateFormIdIn`) — template `FaceWT001GroupingRepository`.
   `FaceWT001Entity`: remove `showCreateButton`, add `@Transient Kit<FaceWT001CreateFormEntity, UUID> createForms`.
3. **Core** — `FieldInitializer`: overload with explicit params + value-type compatibility check (section 6).
4. **Services** — `org.twins.face.service.widget`:
   - `FaceWT001CreateFormService extends FaceMultiVariantsService<FaceWT001CreateFormEntity>` and
     `FaceWT001CreateFormFieldService extends FaceMultiVariantsService<FaceWT001CreateFormFieldEntity>`
     (template `FaceWT001GroupingService`): `getVariants(ownerId)`, `loadFields` (`loadKit`), `loadTwinClasses`,
     `loadTwinClassFields`, `loadHeadTwinPointers`, `loadTwinPointerValidatorRules`.
   - `FaceWT001CreateFormService` owns the form level (changed at implementation — see §14, notes 10 and 12):
     `loadCreateForms(srcCollection)` (`loadKit` into `FaceWT001Entity.createForms`), `loadFields`, `loadTwinClasses`,
     `loadHeadTwinPointers`, `loadDraftTwin(srcCollection)` (one transient draft twin per form per request, kept in the
     request cache — `EntityRequestCacheHolder`, prefix pattern of `SEARCH_PARAMS_CACHE_PREFIX`), getters
     `getCreateFormTwinDraftSafe(form)` / `getCreateFormHeadTwin(form)`.
   - `FaceWT001CreateFormFieldService` owns the field level: `loadTwinClassFields`, `loadDraftTwinFields(srcCollection)`
     (editability and preset values — stored **on the draft twin**: `twinFieldEditability`, `fieldValuesKit` keyed by
     twin class field id), getters `isEditable(field)` / `getCreateFormFieldMode(field)` (the effective mode, D9) /
     `getCreateFormFieldPresetValue(field)`. Context-dependent
     values are **not** stored in transient fields of the config entities (the draft twin is a `TwinEntity` — the
     sanctioned exception).
5. **DTOs** — `org.twins.face.dto.rest.widget.wt001`: section 5.
6. **Modes + mappers** — `org.twins.face.mappers.rest.widget.wt001`: `FaceWT001Modes` (+3 enums),
   `FaceWT001CreateFormRestDTOMapper`, `FaceWT001CreateFormFieldRestDTOMapper` (templates
   `FaceWT001GroupingRestDTOMapper` / `FaceWT001ColumnRestDTOMapper`), wiring and gates in `FaceWT001RestDTOMapper`
   (plain child collection flow — `loadCreateForms → filterVariantsSorted → convertCollection`, see §14, note 12).
   Variants: `filterVariantsSorted` only, no local comparators.
7. **Controllers** — `FaceWT001Controller`: mention `showFaceWT001CreateFormCollectionMode` in the `@Operation`
   summary (as `FaceNB001Controller` does); no signature change. All 15 face view controllers: class-level
   `@ProtectedBy({Permissions.FACE_MANAGE, Permissions.FACE_VIEW})` + migration `V1.4.406.02` (D17).
8. **Build** — `JAVA_HOME="/d/Program Files/Java/jdk-21" ./gradlew compileJava` (the default JDK 25 breaks Gradle 8.8),
   then regenerate the TypeScript DTOs.
9. **Docs + delivery** — section 10.

## 9. Verification

- **Migration:** scratch-DB validation (schema-only `pg_dump -s` of `twins` → `twins_mig_check`, `psql` from
  `C:\Program Files\PostgreSQL\17\bin`, `-v ON_ERROR_STOP=1 --single-transaction`, check the real exit code; drop the
  scratch DB afterwards). Re-run the migration to test the `IF NOT EXISTS` path.
- **Manual (dev DB, WT001 face with a form inserted by SQL):** `GET /private/face/wt001/{faceId}/v1?twinId=…`
  - default → `createForms` with `fields`, `required`, `presetValue`, related objects of class / fields / preset targets;
    `showCreateButton` absent;
  - `showFaceWT001CreateFormCollectionMode=HIDE` → `createForms = null`, no form-related related objects;
  - rule-based form / field variants appear and disappear depending on the twin;
  - a user without edit permission on a field → the field is sent with `mode = TRANSIENT` (with its preset), whatever
    is configured;
  - a user without `FACE_VIEW` / `FACE_MANAGE` (no group) → 403 on every face view controller; after migration
    `V1.4.406.02` a member of any group that existed at the migration time gets the response;
  - a broken initializer (wrong value type, `throwIfNull`) → `presetValue = null`, error logged, HTTP 200;
  - create through `TwinCreateController.createTwinV2` with the returned presets (incl. a hidden one).
- **Regression:** the WT001 response no longer contains `showCreateButton` — the current FE does not read this flag
  (Nikita, 2026-12-18), so no expand step and no FE coordination are needed.

## 10. Docs & delivery

- `docs/architecture/twinfaces_core_architecture.md`: §5 "Modal forms" row (WT001 `modal_face_id` = navigation to an
  unrelated face; creation = `createForms`), §6 (the new mode), §7 WT001 row (tables + create forms), §10 if new gaps.
- Confluence WT001 page `2419359932` (content in Russian; DB details in a separate section at the bottom).
- FE handoff under `ai/handoff/` per `flow/api_or_dto_changes_flow.md`: concrete calls and fields, no DTO `extends` chains.
- TWINFACES JIRA UI elements: describe each element and confirm with Nikita before creating / linking.
- New convention (if any) → register in `docs/README.md` routing.

## 11. Out of scope / follow-ups

- Mixed field mode (explicit rows + field search).
- Surfacing the class-level initializer as a preset (D12).
- `FieldInitializerUserCurrent` ("current user" preset).
- Filtering forms by the create permission of the user.
- In-row add policy flag on `face_wt001` (e.g. disabled / flat only / always).
- Related object for `headTwinId` — **done** at implementation (`headTwin` → `TwinDTOv2`, `showFaceWT001CreateForm2HeadTwinMode`, see §14).
- BE enforcement of presets / `force_required`.
- Admin CRUD + search APIs for the two new tables.
- Moving TC001 onto the same per-field model (conscious duplication for now).

## 12. Risks — verify at implementation time

1. `permissionService.hasPermission(twin, permissionId)` and the action validation rules
   (`TwinService.loadFieldAccessibility`, `:2200-2272`) evaluated on a **transient** draft twin without status / values.
   The create flow does the same at `TwinService.java:475-477` after `setHeadSafe` — mirror it (`TwinHeadService.setHead`).
   Check with a class that has field action rules.
2. Initializer type mismatch → `ClassCastException` in the generic bridge method → needs the guard from section 6.
3. `FieldInitializerHead` loads the head twin and its fields per draft — heads are usually the same pointer twin across
   forms; memoize per head id inside the request.
4. `TwinFieldValueRestDTOMapperV2.beforeCollectionConversion` (linked-twin loading) does not run for single `convert`
   calls — preload linked twins of `FieldValueLink` presets once.
5. `required` uses the static class flag only; rule-based required (`TwinFieldRuleExecutionService.isRequired`) needs a
   persisted twin with values and is intentionally not evaluated.
6. Semantics change of `modal_face_id` (was "create modal", becomes "navigate to create page") — FE label / behaviour.

## 13. Reading list

- `docs/architecture/twinfaces_core_architecture.md` — §3 (variants / pointed configs), §6 (REST conventions), §8 (new component checklist)
- `docs/conventions/entity_code_convention.md`, `docs/conventions/load_method_pattern.md`
- `docs/conventions/mapper_code_convention.md`, `docs/conventions/dto_code_convention.md`
- `docs/flow/entity_changes_flow.md` (removal of `show_create_button`), `docs/flow/api_or_dto_changes_flow.md` (delivery)

## 14. Implementation notes (TWINS-972, 2026-12-15)

Deviations from the design above and facts established during the implementation:

| # | Note |
|---|---|
| 1 | **Head twin semantics (Nikita, 2026-12-16):** `head_twin_pointer_id = null` ⇒ the head is not needed. The head twin is *only* the twin of the form pointer (no fallback to the twin the widget is pointed at any more). `headTwinId` is null when the form has no pointer, the pointer resolves to no twin, or the twin class requires no head (`head_twin_class_id == null`) — so the FE can always send `form.headTwinId` as is. |
| 2 | **5** modes were added, not 3: `FaceWT001CreateFormCollectionMode` + `FaceWT001CreateForm2TwinClassMode` + `FaceWT001CreateFormField2TwinClassFieldMode` + `FaceWT001CreateForm2HeadTwinPointerMode` (the MANAGED DTO ships `headTwinPointerId` as a related object, so the pointer needs its own mode) + `FaceWT001CreateForm2HeadTwinMode` (see 9). The validator rule of a form / field reuses `TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode`. |
| 3 | The collection mode is bound at class level of `FaceWT001RestDTOMapper` (`@MapperModeBinding(modes = {FaceMode.class, FaceWT001CreateFormCollectionMode.class})`, the pattern of `FacePG001RestDTOMapper`); the nested form mapper field is plain, its pointer modes are registered by its own `@MapperModePointerBinding`. |
| 4 | Migration: the data-preserving `update face_wt001 set modal_face_id = null …` + `drop column show_create_button` are wrapped in a `DO $$ … IF EXISTS (information_schema.columns) … END $$` block so the whole file can be re-run (plain statements would fail on the second run, after the column is gone). |
| 5 | `twinService.load(linkedTwins)` in `TwinFieldValueRestDTOMapperV2.beforeCollectionConversion` is **not a loader**: `TwinService` has no `load(List)`, the call resolves to the zero-field varargs overload and does nothing (pre-existing, unrelated). Preset `FieldValueLink` values are not preloaded for the same reason — the linked twins are mapped as they come from the initializer. |
| 6 | The draft twin is memoized per form in the request cache (`EntityRequestCacheHolder`: `data:<formId>` in the `FaceWT001CreateFormEntity` namespace). The request-dependent field data is kept on that draft twin — `twinFieldEditability` map and `fieldValuesKit` (preset values, keyed by twin class field id) — so the draft is loaded once per form per request and no per-field cache is needed. The config entities are not modified for the request (the form's transient `fields` kit keeps all variants; filtering happens in the mappers). |
| 7 | Field **viewability** (`loadFieldViewability`) is not applied: a field the user can edit but must not view (rare: view permission stricter than edit permission) is still listed. Out of scope unless it shows up in practice. |
| 8 | Manual verification on the dev DB (section 9) — **partially done on 2026-12-18** on a local copy of the dev DB (`twins_dev_copy_20261218`: shared dev restored, backlog migration + a test form inserted by SQL), see note 13. Not done on the shared dev DB itself; the create call with the returned presets (last bullet) is not exercised. |
| 9 | `headTwinId` is a **related object** (`@RelatedObject(type = TwinDTOv2.class, name = "headTwin")`, Nikita 2026-12-16): the form mapper postpones the head twin through `TwinRestDTOMapperV2` under the new pointer mode `FaceWT001CreateForm2HeadTwinMode` (HIDE default, like `TwinMode.FaceWidget2TwinMode`; request param `showFaceWT001CreateForm2HeadTwinMode=SHORT/DETAILED`). The service returns the twin (`getCreateFormHeadTwin`), the mapper derives the id. |
| 10 | **`FaceWT001Service` is untouched** — the create forms have their own pair of services (Nikita 2026-12-16): `FaceWT001CreateFormService` (form level) and `FaceWT001CreateFormFieldService` (field level), see note 12. There are **5** modes in `FaceWT001Modes` now (the head twin mode was added). |
| 11 | *(superseded by note 12)* The intermediate structure of 2026-12-18 — mapper entry points `prepareCreateForms` / `convertCreateForms` that called `FaceWT001CreateFormService.resolveCreateFormData` — is gone together with `resolveCreateFormData` and its request-cache records. |
| 12 | **Layer isolation (Nikita, 2026-12-18):** every mapper works with the service of the entity it maps only, in the standard `map()` / `beforeCollectionConversion()` lifecycle at every level. `FaceWT001RestDTOMapper` → `faceWT001CreateFormService.loadCreateForms` + `filterVariantsSorted` + the form mapper's `convertCollection` (the same flow as columns / groupings / filters). `FaceWT001CreateFormRestDTOMapper` → `loadTwinClasses`, `loadFields`, `loadDraftTwin`, `getCreateFormHeadTwin` (form service), fields: field service `filterVariantsSorted` + the field mapper. `FaceWT001CreateFormFieldRestDTOMapper` → `loadTwinClassFields`, `loadDraftTwinFields`, `getCreateFormFieldPresetValue` (field service). The levels are chained through the services: the field service asks the form service for the parent form and the draft twin (`load` / `loadDraftTwin` / `getCreateFormTwinDraftSafe`), so a direct single-entity conversion works at every level. `FaceWT001CreateFormFieldService.loadDraftTwinFields` receives the collection already filtered and sorted by the mappers (no second `filterVariantsSorted`): the fields without a preset value yet are grouped by form with a `KitGroupedObj`, the editability is loaded for their draft twins, and every field's initializer is evaluated **on the draft twin** into its `fieldValuesKit` (keyed by twin class field id) — non-editable fields get their preset too. The D9 result is sent by the field mapper as the effective `mode` (`FaceWT001CreateFormFieldService.getCreateFormFieldMode`, notes 14 and 15) — no field is dropped. |
| 13 | **Merge-gate fixes and first runtime verification (2026-12-18, branch `TWINS-975`).** **(a) Constructor cycle.** `FaceWT001CreateFormService` injected the unused `FaceWT001CreateFormFieldService` while the field service depends on the form service — the context could not start. The unused injection is removed; the dependency is one-directional now (field service → form service). **(b) D9 in the field mapper.** Implemented on 2026-12-18 as a filter: a `convertCollection` override of the field mapper passed only the fields where `isEditable` is true to `super` (the form's field kit was not modified). Replaced on 2026-12-19 by the effective flag — see note 14; the override is gone, so a field whose initializer fails is back to two evaluations per request (review follow-up 12). **(c) Permission schema of the draft twin** (found by the run). A draft without a head pointer takes `permissionSchemaId` from `user.getDetectedPermissionSchemaId()` — the same source as `TwinService.setHeadSafe` on create — but that value is set only by `PermissionService.loadUserPermissions`, and nothing on the widget read path loads the permissions before the draft. The draft got `null`, and the first permission check that reached the DB (`hasPermission` for a user **without** the global field permission) failed: `function permission_check_mater(bytea, uuid, unknown, …) does not exist` — Hibernate binds a null untyped parameter as `VARBINARY` — i.e. HTTP 500 in DETAILED mode, the default one. MANAGED mode was not affected only because the `FACE_MANAGE` check loads the permissions first. `loadDraftTwin` now calls `permissionService.loadCurrentUserPermissions()` (idempotent) before creating the drafts. *(The call is removed on 2026-12-19 — superseded by D17, note 15 (d): the `@ProtectedBy` gate of every face view controller loads the permissions first.)* **(d) `showCreateButton`.** The current FE does not read it (Nikita), the removal is not a breaking change. **Verified on the dev copy** (Stub identity provider, `ddl-auto=validate` passes): the context starts; DETAILED as a company owner returns one form with `price` (required, editable), `reportRequired` (preset `true`, not editable), `progress` (not visible ⇒ not editable) and, by the filter variant of that day, **without** the immutable `childCount` (note 14); `createForms = null` with `showFaceWT001CreateFormCollectionMode=HIDE`; nothing in SHORT; 20–70 ms per request. **(c) is verified by compilation only** — it was fixed after the last run. **Open, found by the run:** a form whose fields are all non-editable for the user (the user lacks the field edit permissions) stays in `createForms` — with `fields: []` under the filter variant, with every field `editable = false` since note 14 — with every field `mode = TRANSIENT` since note 15 — so the FE rule "create UI ⇔ `createForms` non-empty" would still offer a creation the user cannot complete — the class create permission filter of section 11 is needed. |
| 14 | **D9 is the effective flag, not a filter (Nikita, 2026-12-19).** Non-editable fields are not dropped from the response: the client gets every field variant valid for the twin and decides itself how to render — `editable` of the field DTO is filled in `FaceWT001CreateFormFieldRestDTOMapper.map()` as `visible && form field editable && FaceWT001CreateFormFieldService.isEditable(field)` (the create-flow edit check of the current user on the draft twin — immutable, edit permission, action rules). The `convertCollection` override of note 13 (b) is removed; the `@Schema` of `fields` / `editable`, D9, sections 6, 7 (rules 3 and 8) and 9 are updated accordingly. Not re-run on the dev copy after the change (compiled only). Open: FE rule 8 (one flag for a config lock and a missing right), and the "all fields non-editable" form above. *(The flag is replaced by the `mode` enum the same day — note 15; the open question of rule 8 is thereby settled: the effective `mode` tells the two cases apart, a field without the right is `TRANSIENT`.)* |
| 15 | **`mode` enum instead of the `editable` / `visible` flags; face view permission gate (Nikita, 2026-12-19).** **(a) Enum (D8).** Two independent flags allowed conflicting combinations; one column now — `face_wt001_create_form_field.mode varchar(255) not null default 'EDITABLE'` (`@Enumerated(STRING)`, `FaceWT001CreateFormFieldMode`): `HIDDEN` — not rendered, the preset is sent; `EDITABLE` — input, the value is sent; `TRANSIENT` — rendered read-only with its preset, **not sent** (Nikita's correction of the same day: TRANSIENT *is* rendered). Migration 406.01 is edited in place (never applied outside local copies). The former state "visible, locked, preset sent" (`editable = false, visible = true`) is the fourth value `IMMUTABLE` — rendered read-only (locked) with its preset, the preset sent as is (added by Nikita later the same day). **(b) Effective mode (D9).** `FaceWT001CreateFormFieldService.getCreateFormFieldMode(field)`: the configured mode, or `TRANSIENT` when `isEditable(field)` is false — for `EDITABLE`, `HIDDEN` and `IMMUTABLE` alike (a hidden preset of a field the user cannot edit would be rejected by the create API with `TWIN_FIELD_IMMUTABLE`; rendered read-only, the user at least sees the value that is *not* sent). *Chosen by me, not confirmed by Nikita* — the alternative for `HIDDEN` without the right is to keep `HIDDEN` (the field is invisible and the create fails on it). **(c) Gate (D17).** `@ProtectedBy({Permissions.FACE_MANAGE, Permissions.FACE_VIEW})` at class level of the 15 face view controllers (`NB001`, `PG001`, `PG002`, `TC001`, `WT001`…`WT011`) — the `{MANAGE, VIEW}` read pair of `docs/conventions/permission_convention.md` (OR), the same as `FaceViewController`; Nikita's wording was "`FACE_VIEW`", `FACE_MANAGE` is added so that the administrators keep access. Consequence: users **without any user group** lose every face — the backfill is by groups; such users: local DB 156 of 282 (110 `ACTIVE`, 46 `EMAIL_VERIFICATION_REQUIRED`), shared dev DB 327 of 665 (313 `ACTIVE`, 14 `EMAIL_VERIFICATION_REQUIRED`). Migration `V1.4.406.02__TWINS-975_face_view_permission.sql` grants `FACE_VIEW` to every group existing at the migration time: `permission_grant_user_group` with the schema of the group scope (business account schema, else domain schema) for domain / business account groups — the row the admin UI writes, so the grant is visible and revocable there; `permission_grant_global` for system groups. Idempotent (`not exists` + `on conflict do nothing`); the bootstrap-managed groups (`DOMAIN_ADMIN`, `DOMAIN_ADMIN_VIEWER`) already hold `FACE_VIEW` by their grant rule. **(d)** The `loadCurrentUserPermissions()` call of note 13 (c) is removed from `loadDraftTwin`: the gate's check (`ProtectedByAspect` → `loadUserPermissions`) runs before the mapping, so the draft twin always has the detected permission schema. **Validation (2026-12-19):** both migrations on a scratch copy of the local DB (`twins_mig_check975`): exit 0; `mode` column as above; 5 business groups got schema-level grants with the domain schema, `DOMAIN_ADMIN_VIEWER` got it, `DOMAIN_ADMIN` already had it; re-run idempotent (7 grant rows); `permissions_get` returns `FACE_VIEW` for a business-group member; `:twins-core:compileJava` — `BUILD SUCCESSFUL`. **Not done:** no run on the dev copy (its schema still has `editable` / `visible` — `ddl-auto=validate` fails until the copy is altered); the create call with the returned presets is not exercised. **Owner decisions on the open points (Nikita, 2026-12-19, later):** users without any user group lose the faces — accepted, nothing is done for them ((c)); `IMMUTABLE` is the fourth mode ((a)); a required `TRANSIENT` field needs no form filter / config rule — on create the class-level initializer fills every class field without a value (§7, rule 8). **Open:** `HIDDEN` without the right ((b)) — not objected to; a form whose required fields are all `TRANSIENT` for the user while the server fills nothing — the class create-permission filter of section 11. |
| 16 | **Chain bindings on the field, `root` flag, filter form on a create field (2026-12-22, D19).** In the working tree, **not compiled, not run** (no Gradle run by the owner's word). Migration `V1.4.418.01__TWINS-975_wt001_form_chain_on_field_and_root.sql` (backlog; the form-level columns of 413.03 / 415.01 are released, so the change is a new migration with a data move): `root` on both form tables; `chain_face_wt001_create_form_id` + `chain_face_wt001_filter_form_id` on `face_wt001_create_form_field`; `chain_face_wt001_filter_form_id` on `face_wt001_filter_form_field`; the bindings copied onto the fields, `root = false` for the former chain forms; the old columns, unique indexes and triggers dropped; guards (`…_chain_guard` + insert / update wrappers) on the field tables. Code: the form entities lost `chainFace…FieldId` / `chainFormByFieldId` and got `root`; the field entities got the binding columns (raw id + SpecOnly) and keep the structural `chainCreateForm` / `chainFilterForm`; `collectRoot*Forms` = `root` is true; `collectChain*Forms` = a lookup by id in the forms kit of the widget; the create field's filter form is resolved by `FaceWT001FilterFormService.getFilterFormConfig` (service → service) and nested by `FaceWT001CreateFormRestDTOMapper` through `FaceWT001FilterFormRestDTOMapper` (no mapper cycle: the filter form mapper does not depend on the create form level). DTOs: `root` (MANAGED) on both form DTOs instead of the `chainFace…FieldId` ids; `chainFaceWT001CreateFormId` / `chainFaceWT001FilterFormId` (MANAGED) on the create field DTO; `chainFaceWT001FilterFormId` (MANAGED) on the filter field DTO; the rendered `chainFilterForm` on the create field DTO. The filter-field chain validation of the former `FaceWT001FilterFormService.validateEntity` moved to `FaceWT001FilterService.validateEntity`. **Not done:** compile, scratch validation of 418.01 (only the withdrawn first variant — the create-field binding alone — was validated on a scratch copy of `twins_dev_copy_20261220`), live smoke, TS DTO regeneration, FE handoff, sync of `ai/handoff/TWINS-975-chain-create-form.md` and `docs/architecture/twinfaces_core_architecture.md`. The first attempt of the day (the binding on the create field + «a bound form is hidden from the top-level list» through `findChainFilterFormIds`) was rejected by the owner and is gone. |
