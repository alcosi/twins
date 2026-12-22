# TWINS-975 handoff — head via FieldInitializerRootTwin (create form field row) — 2026-12-21

**State:** branch `TWINS-975`, HEAD `6ca1cace7` ("create forms (refactor)") + the UNCOMMITTED config wrapper
refactor described below (`:twins-core:compileJava` SUCCESS on it). No smoke, no tests, no
scratch migration validation were run. Continues `ai/handoff/TWINS-975-chain-create-form.md`.

## Config wrapper refactor (2026-12-21, UNCOMMITTED — owner's architecture decision)

Owner's thesis: face mappers were written after the core ones (entity → DTO), but a cached face entity cannot
carry request-context data; `EntityRequestCacheHolder` + mapper-driven evaluation made the code complex and
mixed the service and mapper layers. Decision: the mapper converts a `FaceConfig` wrapper the service assembles.

- New: interface `org.twins.core.domain.face.FaceConfig<T>` (`getConfig()`), `PointedFace implements FaceConfig`;
  `org.twins.face.domain.widget.wt001.FaceWT001CreateFormConfig` (form, draftTwin, fields) and
  `FaceWT001CreateFormFieldConfig` (row, effective mode, presetValue, chainCreateForm).
- `FaceWT001CreateFormService.getCreateFormConfigs(widget)`: entry = the cached `rootCreateForms` view, valid
  roots sorted; per batch of forms — classes, field kits, drafts, then
  `FaceWT001CreateFormFieldService.loadDraftTwinFields(formConfigs)` (presets head-first, editability last, field
  configs), then the chain form of each row (`chainCreateForm` structural link + `filterVariant`, recursion).
- Gone: the request cache `data:` (`loadDraftTwin`, `getCreateFormTwinDraftSafe`), `loadFaceWT001CreateForms`,
  the mapper's evaluation pipeline (`loadFieldData`, mode/preset getters). Dependency is now form service →
  field service (no constructor cycle).
- Mapper: SRC = `FaceWT001CreateFormConfig`; keeps the standard `load → postpone` for twin class / class fields /
  validator rules in both paths (owner: «так будет проще добавить showMode со временем»).
- Kept by the owner's word: `rootCreateForms` + `collectRootCreateForms` (used as the pipeline entry),
  `KitGroupedObj neadProccess`, the head-first stable sort, editability last.
- Next candidates for the same pattern: `searchParams` WT001, breadcrumbs NB001, WT003 substitution maps, WT006
  fields. Convention docs (`mapper_code_convention.md`, `twinfaces_core_architecture.md`) are NOT updated yet.

## What is implemented (`6ca1cace7`)

1. The head of the created twin is a configured FIELD ROW on `base_head`
   (`SystemIds.TwinClassField.Base.HEAD_ID`) with featurer 5310 `FieldInitializerRootTwin` and the column
   `face_wt001_create_form_field.field_initializer_root_twin_pointer_id` (FK → twin_pointer). The form-level
   `head_twin_pointer_id` is dropped; migration `V1.4.413.04__TWINS-975_create_form_field_root_twin_pointer.sql`
   (backlog) adds the featurer, the column, `search_id`, and backfills the existing form pointers into rows.
2. The draft twin (`FaceWT001CreateFormService.newDraftTwin`) is created WITHOUT head logic: class + the user's
   detected permission schema. The head lands on it through the head row preset:
   `FaceWT001CreateFormFieldService.loadDraftTwinFields` — head rows first (a stable sort of a copy of the
   form's rows), `applyDraftTwinPreset` → `TwinFieldService.setFieldValue` → `TwinHeadService.setHead`, the
   editability last.
3. There is no field mapper: `FaceWT001CreateFormRestDTOMapper` maps the form AND its fields (since the config
   wrapper refactor — from a `FaceWT001CreateFormConfig` assembled by the form service with all the valid rows
   of the form together; a single row cannot be resolved on its own).
4. Also in the commit: `FaceWT001CreateFormFieldRestDTOMapper` deleted, the single-entity
   `loadDraftTwinFields(src)` overload removed, `FieldInitializer` overloads with the root twin.

## Open — NOT decided, nothing implemented

**A head row on a form whose twin class has no head class.**

- The code now has no special handling for it: the row is sent, and its preset is applied with `setHead` on any
  class (the draft takes the head's permission schema).
- What the owner said today:
  - «надо скрывать такое поле, если у класса нет head-класса, и в логах писать ошибку конфига» — said in the
    round that was then reverted as a whole;
  - «зачем ставить head тину, класс которого это запрещает?» — a class without a head class forbids a head;
    the variant "keep the head, detected schema" (create parity) is rejected.
- Tried today and reverted at the owner's word — NONE of it is in the tree:
  1. head set in `newDraftTwin` + the row hidden + `log.error` — «тоже плохо»;
  2. `TwinService.applyHead` (head class → `setHead`; no head class → the head kept as a link + the detected
     schema) — «зачем ставить head…». Before that, a full reuse of `setHeadSafe` was dropped: its validation
     is not only the head class — `validHeadsExpandSearch` applies the class's HeadHunter (by status) and
     `checkSegmentUniq` checks the segment uniqueness;
  3. `getCreateFormFields(form)` in the field service (drops `base_head` rows of a class without a head class
     + `log.error`), called by the form mapper instead of `filterVariantsSorted` — reverted («дичь»).
- Facts for the decision:
  - create (`TwinService.setHeadSafe`): a class without a head class keeps an unvalidated head and the
    detected schema; a class change (`TwinUpdateClassService.changeHead`) drops such a head; factories call
    `setHead` unconditionally; the DB derives the schema from the head chain.
  - data: no such form exists — dev has 3 forms with a head pointer, all on classes with a head class.

**Ask the owner what such a row must do before writing any code for it.**

## Do not repeat

- Keep the owner's constructs: `KitGroupedObj neadProccess` (add-only), the stable head-first sort inside the
  single loop, the editability loaded last.
- Do not move the head to `newDraftTwin`; no guard-wrapper methods; no core change for the form's sake.
- A remark about one fragment of a diff means: fix that fragment and stop — no related "improvements", no
  re-applying an earlier reverted design, no DTO / docs edits unless asked in the same round.

## Next steps

1. The owner decides the open point above.
2. Scratch-validate the migration; apply to the local dev copy.
3. Start the app (local run recipe, `-Pprofile=localhost`), smoke `GET /private/face/wt001/{id}/v1` DETAILED +
   MANAGED: a configured base_head row (5310 + pointer) — `presetValue` = head twin, effective mode TRANSIENT,
   MANAGED raw `fieldInitializerRootTwinPointerId`; a sibling 5308 row gets its preset from that head whatever
   the row order; chain A→B still nests;
   `showFaceWT001CreateFormField2TwinClassFieldMode` still works. Rebuild Project in IDEA first (a stale
   `FaceWT001CreateFormFieldRestDTOMapper.class` may sit in `core/out`).
4. FE handoff + TS-DTO regeneration (`headTwinId` is gone from the form DTO; head now = the base_head field row).
5. Still open from the chain handoff: follow-ups 22 (chain UPDATE guard), 23 (unit tests), 26 (chain form
   batching), 19 (plan rewrite).
