# TWINS-924: remove TwinLinkEntity dependency from linked-twin field values

## What

- Link-type field values now carry the far `TwinEntity` instances (`FieldValueLink` items = far twins) instead of
  `TwinLinkEntity` storage rows; `twin_link` is re-materialized in the single point — `FieldTyperLink.serializeValue`.
- Parse/materialize split: `TwinService.parseFieldValue` returns a pure id-carrier `FieldValueReference` (no entity
  accessors, fail-fast on `instanceof`); `materializeFieldValues` bulk-resolves the whole batch — one query per
  entity type (link / user / twin class list), no N+1, no id-only stub entities. `FieldValueSelect` deliberately
  stays on the legacy in-place path (resolution needs featurer params).
- ~20 conditioners / fillers / lookupers / multipliers switched to the shared `FieldValueLink.getSingleLinkedTwin(Safe)`
  idiom (−6 duplicated `extractTwin*` helpers, −84 net lines).
- `TemporalIdContext` is now a registry of the batch twins (temporalId → `TwinEntity`): `collectTemporalIds` creates
  the entity with the generated id, `TwinCreateRqRestDTOReverseMapper.map()` populates the same instance; batch-internal
  references (link fields, relation twin fields, temporal links) resolve to the registry entity — batch create with
  `temporalId:*` references works pre-persist (creation order via `extractDependencies`); references outside the batch
  still load strictly (`findEntitiesSafe`: ifMissedThrows + read permission).
- `TwinLinkAddTemporalRestDTOReverseMapper` pre-sets `@Transient dstTwin` for batch-internal links — consumers
  (fillers, lookupers) read it without resolution.
- Fail-fast null guard in `FieldValueCollection.setItems` (clear `IllegalArgumentException` instead of a raw NPE).
- Migration `V1.4.xx.04` (backlog): drops the obsolete `linkId` hstore key from filler 2343 pipeline steps —
  cosmetic cleanup, runtime-safe without it; idempotent; rollback only from a pre-migration snapshot.

## Behavior changes (intentional)

1. **Filler hardening:** an empty link field now fails the factory step (`FACTORY_PIPELINE_STEP_ERROR`) instead of a
   silent skip; a multi-valued (>1) link field fails instead of last-wins. Link-based lookup fillers
   (e.g. `FillerForwardLinkToTwinFoundByHeadAndContextLinkDst`) keep the graceful skip — no forward link on the
   context twin legitimately means "nothing to link to".
2. **Create contract:** link / user / twinClassList field values are validated at create — referenced entities must
   exist and be readable (`ifMissedThrows` / `ifDeniedThrows`); previously id-only stubs were accepted unchecked.
3. **Text-field-as-twin-id fallback removed** in `ConditionerTwinExistsByTwinLinkAndFieldEqualsBase` /
   `MultiplierIsolatedTwinsByHeadLinkAndFieldEquals`: configs that pointed to a twin via a TEXT field holding a UUID
   no longer match.

## Review

Expert-panel review protocol: `ai/archive/review/TWINS-924-review.md` (2 blockers found and fixed; read-path performance
verified query-neutral: Δ0 vs main; write path +2–3 queries per batch — the price of fail-fast validation).
