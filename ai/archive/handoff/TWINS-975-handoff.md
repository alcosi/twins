# TWINS-975 handoff — chain create form (v4: FK on the form) — 2026-12-20

**Where:** branch `TWINS-975`, committed in `c96545253` + `d75b3f662` (the earlier `abaa7c7cf` + `32c47dfb0`
contain the superseded form-level children design reviewed by the panel, see `ai/archive/review/TWINS-975-review.md`,
section «Ревью каскадного создания»).

**What the feature is (owner's final design, 4th revision):** chain creation of twins bound to the FIELD —
`face_wt001_create_form.chain_face_wt001_create_form_field_id` (nullable FK → `face_wt001_create_form_field`,
**stored on the form, not on the field** — the owner inverted the previous revision's direction on 2026-12-20):
the create form opened from this field («+ create» on the field); the twin created through it is sent as the value
of exactly this field. **A chain, not a tree**: one form per field (partial unique index); the chain continues
through a `chainCreateForm` field of the chain form itself. Chain forms never appear in the top-level `createForms`.

## The old blocker is GONE — resolved by the storage inversion

The v3 storage (FK on the field) forced the FIELD mapper to convert the chain form → the field mapper injected the
form mapper while the form mapper converts the fields → constructor cycle, decorative `@Lazy`, app would not start.
With the FK on the form there is **no cross-mapper dependency at all**:

- the form service loads **ALL forms of the widget in one query** (`findByFaceWT001IdIn`) — roots and chain forms
  alike — and builds the `rootCreateForms` rendering view on the widget (the `filters`/`rootFilters` pattern:
  `FaceWT001Entity.rootCreateForms` kit, filled by `collectRootCreateForms`, idempotent);
- the widget mapper lists only the roots (`filterVariantsSorted(config.getRootCreateForms())`) + variants;
- the chain forms are **linked in memory STRUCTURALLY** (the `chainFilter` pattern of the filters — no variant
  data on the cacheable entities): `loadFields` calls `collectChainCreateForms(pendingForms)` for the
  just-loaded forms — every form gets its `chainFormByFieldId` transient map (its own fields' chain forms,
  built once per form; the sibling chain forms are reached through the `faceWT001` back-pointer) and every
  field its `chainCreateForm` transient; chain forms load their fields through the same `loadFields` when the
  mapper converts them;
- the FORM mapper nests `chainCreateForm` into each field DTO (`nestChainCreateForms`): reads the structural
  transient, runs the twin-context check AT MAPPING TIME (`filterVariant` — the filter mapper pattern) and
  converts what passes by a **plain recursive `convert` through the form mapper itself**;
- the field mapper is back to pure field concerns (no form mapper injection, no `@Lazy`, no lombok config).

## Implemented state (all in the working tree)

| Piece | State |
|---|---|
| Migration `V1.4.xxx.975.01__TWINS-975_wt001_create_form.sql` (**consolidated**: 975.01 + the former 975.03 chain file merged — nothing was ever applied, so no guarded drops / existence checks; the 975.03 file is deleted; 975.02 face_view_permission stays separate) | Creates both tables WITH the chain binding: `face_wt001_create_form.chain_face_wt001_create_form_field_id` + plain `ALTER` FK after both tables exist (NO ACTION; the field table references the form table — circular FKs) + `idx_…_chain_field_id` + **partial unique** `face_wt001_create_form_chain_field_uindex` (one form per field) + **same-widget rule** (chain field's form must be of the same widget — flagged for the owner below) + cycle guard `face_wt001_create_form_chain_cycle_guard()` (recursive CTE walking DOWN from the new form to the owner of the chained field, UNION-dedup, advisory lock) on `…_before_insert_wrapper`/`…_before_update_wrapper` triggers (face_nb001 naming convention). The show_create_button cleanup block kept (a face_wt001 column, that table exists everywhere). NOT re-runnable as a whole anymore (plain FK ALTER) — fine for Flyway single application. |
| `FaceWT001CreateFormEntity` | `chainFaceWT001CreateFormFieldId` + SpecOnly + `@Transient chainFaceWT001CreateFormField` |
| `FaceWT001CreateFormFieldEntity` | chain column/relations removed (back to pre-chain shape) + `@Transient chainCreateForm` — STRUCTURAL link (no variant filtering: the entity can be cached), variant check at mapping time |
| `FaceWT001CreateFormRepository` | `findByFaceWT001IdIn` (all forms, one query); NOT EXISTS roots query deleted |
| `FaceWT001Entity` | `rootCreateForms` transient kit (the `filters`/`rootFilters` pattern) — chain roots only, the rendering view; `createForms` keeps ALL rows |
| `FaceWT001CreateFormEntity` | `chainFormByFieldId` transient map — THIS form's fields' chain forms keyed by field id, STRUCTURAL (cache-safe, no variant filtering), built once by `collectChainCreateForms` |
| `FaceWT001CreateFormService` | `loadCreateForms` loads ALL forms + fills `rootCreateForms` (`collectRootCreateForms`, idempotent); `loadFields` links the chains onto the just-loaded forms via `collectChainCreateForms(Collection<FaceWT001CreateFormEntity>)` — per-form `chainFormByFieldId` map + field `chainCreateForm`, purely structural, no per-field loop at mapping time |
| `FaceWT001CreateFormFieldService` | `loadChainCreateForms`/`getChainCreateForm` removed (chain binding is form-level data now) |
| `FaceWT001CreateFormRestDTOMapper` | `nestChainCreateForms(fields, fieldDtos, ctx)` after `setFields` — pairs DTOs by id, `filterVariant` twin-context check at mapping time, recursive `convert`; MANAGED: `chainFaceWT001CreateFormFieldId` |
| `FaceWT001CreateFormFieldRestDTOMapper` | purified — no chain logic, no form mapper injection |
| `FaceWT001RestDTOMapper` | top-level `createForms` = `filterVariantsSorted(config.getRootCreateForms())` |
| DTOs | form DTO: + `chainFaceWT001CreateFormFieldId` (MANAGED); field DTO: − `chainFaceWT001CreateFormId` (the binding is a form attribute now; FE contract for the rendered config unchanged — `chainCreateForm` stays); `FaceWT001DTOv1.createForms` wording updated |
| Compile | `:twins-core:compileJava` SUCCESS |
| Scratch validation (twins_mig_check2, dropped after) | the consolidated 975.01 alone on a full copy of local `twins`; functional test 8/8 PASS: chain A→B→C builds, top-level = A only, cycle rejected, self-chain rejected, cross-widget rejected, duplicate field binding rejected (unique), unchain (update→null) ok. **The test caught a real bug earlier** (recursive CTE missed the `walk` self-join → runtime «таблица "walk" отсутствует») — fixed. |

## New decisions to confirm with the owner (added with the inversion, not asked for explicitly)

1. **Partial unique index** on `chain_face_wt001_create_form_field_id` — with the FK on the field (v3) "one form
   per field" was structural; on the form two rows could bind to the same field and the field's `chainCreateForm`
   would be ambiguous. Remove it if the owner wants multiple forms per field.
2. **Same-widget rule** in the guard — the render finds the chain form among the forms of the widget loaded in one
   query; a cross-widget binding would be silently dropped there, so it is rejected at write time instead.

## Not done / next steps

1. **Start the app** (local run recipe: `-Pprofile=localhost`, readiness by «Started oejs.ServerConnector»); the dev
   copy `twins_dev_copy_20261218` needs the (consolidated) 975.01 applied first (`ddl-auto=validate` will fail
   otherwise; its schema still carries the older pre-mode create form shape — re-create the copy or re-apply from
   scratch, the migration is no longer guarded for that). No mapper cycle exists anymore — nothing else blocks
   the start.
2. **Docs are NOT synced to the chain shape**: `ai/archive/plans/TWINS-975-plan.md` (D18, §7 rule 9, §4, §5) and
   `ai/archive/review/TWINS-975-review.md` (owner-decision section) still describe the intermediate `cascadeForm` /
   `nestCascadeForms` / field-level-FK / lombok.config stories — update them after the smoke (this handoff is the
   current truth).
3. Smoke: `GET /private/face/wt001/{id}/v1` DETAILED with a chain A→B — `chainCreateForm` nesting, null on unbound
   fields, MANAGED plain `chainFaceWT001CreateFormFieldId`; one live render has never run.
4. Review panel leftovers (see the protocol): D-D same-widget invariant (now DB-enforced), D-E chain show-mode,
   follow-ups 20–26 (NB001 mapperContext loss on children, NB001 race window, tests, getVariants landmine…).
5. FE handoff + TS-DTO regeneration (the binding is explicit — no class matching).

## Decision log (short)

1. v1: `parent_face_wt001_create_form_id` on the form + plain id — rejected (no nesting).
2. v2: NB001 children mirror (form-level children kit) — rejected («я неправильный дал референс»).
3. v3: field-level `chain_face_wt001_create_form_id`, nesting in the field mapper — **blocked** by the field↔form
   mapper constructor cycle (decorative `@Lazy` under `org/twins/face`, lombok.config rejected); parked.
4. v4 (current, owner: «добавь поле chain_face_wt001_create_form_field_id в таблицу face_wt001_create_form —
   упростятся мапперы, сразу можно все формы подгрузить»): FK inverted onto the form; one query loads all forms;
   nesting is a self-recursion of the form mapper; no cycle, no Lazy, no config. Cycle guard + advisory lock kept
   (panel recommendation); + partial unique (one form per field) and same-widget rule (see above).
