# TWINS-977 — WT001 cascading filters: handoff

Date: 2026-12-19. State: **implemented, compiles, DB verified locally, NOT committed** (working tree on `main`;
branch `TWINS-977` exists). Migration is git-added, the rest is unstaged modifications.

## Feature

`face_wt001_filter` gains self-nesting (`parent_face_wt001_filter_id`) so the FE can build **cascading
filter dropdowns**: a task table filtered by "project", where the project dropdown is narrowed by a nested
filter on the project class ("status = active"). The nested (chain) filter narrows the options of the parent
filter's dropdown.

**A cascade is a CHAIN, not a tree** (user correction mid-task — the initial NB001-menu-item-style tree
implementation was reworked): at most ONE nested filter per parent. Nesting is only semantically correct when
the PARENT filter's `twin_class_field` is link-typed (`FieldTyperLink` — "works via a link"): the nested
filter's own field belongs to the twin class the parent's link points to (server does NOT validate that the
child field's class matches the link target — would need link-direction resolution; FE contract).

## Files

| File | Change |
|---|---|
| `core/src/main/resources/db/migration_backlog/V1.4.xxx.977.01__TWINS-977_face_wt001_filter_parent.sql` | NEW (staged) |
| `core/src/main/java/org/twins/face/dao/widget/wt001/FaceWT001FilterEntity.java` | parent id + SpecOnly + `parentFaceFilter`/`chainFilter` transients |
| `core/src/main/java/org/twins/face/dao/widget/wt001/FaceWT001Entity.java` | `rootFilters` transient kit (rendering view; `filters` stays the full set) |
| `core/src/main/java/org/twins/face/dao/widget/wt001/FaceWT001FilterRepository.java` | `existsByParentFaceFilterId` (review must-fix 2) |
| `core/src/main/java/org/twins/face/service/widget/FaceWT001FilterService.java` | `loadFilters` + `loadRootFilters` (full kit + rendering view), `loadParentFaceFilter(s)`, `validateEntity` |
| `core/src/main/java/org/twins/face/dto/rest/widget/wt001/FaceWT001FilterDTOv1.java` | `parentFaceFilterId` (MANAGED-only) + `chainFilter` |
| `core/src/main/java/org/twins/face/mappers/rest/widget/wt001/FaceWT001FilterRestDTOMapper.java` | chain recursion, MANAGED gating, chain batch flatten |
| `core/src/main/java/org/cambium/common/util/KitUtils.java` | helpers `toChainRootsKit` + `collectKitItems` |
| `core/src/main/java/org/twins/core/service/face/FaceVariantsService.java` | NEW helper `filterVariant(T)` |

## How it works

### DB (migration, verified on local PG)

- `parent_face_wt001_filter_id uuid`, self-FK **NO ACTION** (a parent cannot be deleted while nested).
- **`unique (parent_face_wt001_filter_id)`** — the chain guarantee (≤1 child per parent; NULLs are distinct,
  roots unlimited). The implicit unique index also serves find-by-parent lookups — no extra plain index.
- `unique (id, face_wt001_id)` + composite FK `(parent_face_wt001_filter_id, face_wt001_id) → (id, face_wt001_id)`
  — same-widget guarantee. This is a CONSTRAINT, deliberately not trigger logic: it covers every writer
  (API, featurer, raw SQL) including later reparenting/moves.
- `parent_hierarchy_tree ltree` + triggers (`face_wt001_filter_tree_compute`, before insert/update wrappers,
  after-update descendants rebuild) — write-time cycle rejection; chain is a path, so the NB001/PG002 tree
  machinery (`V1.4.400.03`) applies as is. Backfill + `NOT NULL` at the end.
- Local verification: `Temp/wt001_filter_parent_verify.sql` (scratch table inside a tx, rollback at the end;
  8 checks: backfill trees, insert-time tree, self-parent / cycle / cross-widget / second-child rejections,
  reparent rebuild, parent-delete rejection). All green.

### Loading (service)

`loadFilters(widgets)` = base `loadKit(...)` (one `findByFaceWT001IdIn` query, grouping, back-pointers
`setFaceWT001`; the `filters` kit keeps ALL rows — roots + nested, the canonical loadKit semantics)
+ `loadRootFilters(widgets)` (links chains via `KitUtils.toChainRootsKit` on the FULL kit and fills
the `rootFilters` rendering view; idempotency marker: `rootFilters != null || filters == null` → skip —
every row gets its `chainFilter` linked exactly once).

Widget mapper renders `filterVariantsSorted(widget.getRootFilters())`.

Transient batching lives in the WIDGET mapper (`FaceWT001RestDTOMapper.beforeCollectionConversion`,
DETAILED/MANAGED gate): right after `loadFilters` the full set (roots + nested) is collected from
the widget kits with the generic `KitUtils.collectKitItems(configs, FaceWT001Entity::getFilters)`
and `loadTwinClassFields` runs over it — nested filters are converted through single convert()
recursion and bypass the filter mapper's collection-level batch. Validator rules are batched by the
filter mapper over the roots only; rules on nested filters (rare) are covered by the request-cached
singleton in `map()`.

### Validation (`validateEntity`, beforeSave)

All checks via load* methods (reuse preloaded transients): `loadParentFaceFilter(entity)` (base secure load;
dangling parent id throws inside it) → same `faceWT001Id` → `loadTwinClassFields(parentFilter)` →
`twinClassFieldService.getConfiguredLink(parent.getTwinClassField()) != null`.
The "parent already has a nested filter" Java check was **intentionally removed** — the unique constraint is
the guard.

Symmetric check (review must-fix 2, 2026-12-20): a ROOT filter with an existing child must keep its
field link-typed — `existsByParentFaceFilterId(entity.getId())` → `loadTwinClassFields(entity)` →
`getConfiguredLink != null`; otherwise changing the parent's field to a non-link type silently breaks
the chain (the child's field lives on the class the parent link points to).

### DTO / mapper

- `chainFilter` — single nested `FaceWT001FilterDTOv1` (`@RenderedConfig`), mapped in every mode;
  recursion `convert(filterVariant(src.getChainFilter()), mapperContext)` (mapperContext is passed — see the
  known NB001 1-arg convertCollection bug); a variant-hidden chain filter cuts the rest of the chain.
  Nested elements bypass `beforeCollectionConversion` (single convert() recursion), so the hook
  batches both transients over the full set collected via `KitUtils.collectKitItems` from the widget
  kits (review must-fix 1).
- `parentFaceFilterId` — **MANAGED mode only** (config-editor data; rendered clients read the nesting from
  `chainFilter`).

## Decisions log (corrections that shaped the final shape)

1. NB001 tree reference was wrong → chain, `child`→`chainFilter`, unique on parent column.
2. Per-level `loadChildChains` walk rejected (N+1) → single fetch + in-memory linking.
3. `loadChainFilter` (point reverse-lookup) deleted as unnecessary.
4. `validateEntity` rewritten onto load* methods (reuse preloaded).
5. `loadFilters` stays a base `loadKit` delegate + per-widget `toChainRootsKit` post-pass (2026-12-20 rework
   of the initial `findIdsByFaceWT001IdIn` + `findEntitiesSafe` version: read checks are vacuous for this
   entity — `isEntityReadDenied` always false — the ids-first routing only added a second query and
   reimplemented the base helper).
6. Cross-widget protection stays in the composite FK, not duplicated in triggers.

## Open

- Panel review 2026-12-20: MERGE WITH MUST-FIXES, all 3 must-fixes APPLIED (N+1 chain batch,
  symmetric link validation, Schema text) — see `ai/archive/review/TWINS-977-review.md`. Still open from it:
  should-fix `toChainRootsKit` fail-loud, global `DataIntegrityViolationException` advice (separate
  ticket), `FOR UPDATE` in the three `*_tree_compute` (separate ticket), chain depth cap.
- No unit tests written yet (mapper nesting, `toChainRootsKit`, `filterVariant`, validateEntity paths
  incl. the two new root-parent branches).
- FE contract to communicate: nested filter's field lives on the linked twin class; variant-hidden chain
  filter hides the rest of the chain.
- Migration stays in `db/migration_backlog` until release (standard workflow).
- Compile verified (`:twins-core:compileJava`, JDK 21 via `-Dorg.gradle.java.home=D:/Program Files/Java/jdk-21`);
  full test suite NOT run.
