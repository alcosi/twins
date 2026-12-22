# HANDOFF: relation twin (`relation_twin_class_id`) — TWINS branch2

> Self-contained handoff for a fresh session. The feature is **implemented and green (staged, not committed)**,
> but the user judged parts of the service-layer code OVERLOADED — the next session **rewrites the overloaded
> parts simpler**, keeping the locked decisions below. Working plan: `ai/archive/plans/TWINS-913-plan.md` (design + decisions).

## 1. Feature in one paragraph

`link.relation_twin_class_id` (nullable, opt-in per relation type). When a `twin_link` of such a link is created,
a shadow **relation twin** is auto-created: a normal twin of that class with **`id == twin_link.id`** (ID equality,
mirrors `job_twin_class_id`/TWINS-770), carrying the relation's extra attributes (`twin_link` has no attribute columns).
DB co-lifecycle: `twin_link.relation_twin_id` (redundant, `== id`, hosts FK `ON DELETE CASCADE`) + CHECK constraint
(`relation_twin_id IS NULL OR = id`) + AFTER DELETE trigger on twin_link deleting the relation twin.
Verified: twin's child tables cascade from `twin(id)`, so the raw trigger DELETE leaves no orphans.

## 2. Locked decisions (do not re-litigate)

| # | Decision |
|---|---|
| 1 | Naming token **`relation_twin`** everywhere (columns, Java fields, methods, DTOs) |
| 2 | ID equality `relation_twin.id == twin_link.id` + redundant `relation_twin_id` column + FK CASCADE + CHECK + AFTER DELETE trigger |
| 3 | Relation twin `createStrategy = AUTO` (sketch iff required attrs missing; "temporal link" ≠ draft — it's dst-id resolution) |
| 4 | `TwinOperation.Launcher.link` |
| 5 | `@Transactional(rollbackFor=Throwable.class)` on the 2-arg `addLinks` (controller path had no tx) |
| 6 | Exposure: reuse `TwinLink2TwinMode` for `TwinLinkDTOv1.relationTwinId`; new `TwinClassMode.LinkRelationTwin2TwinClassMode` for Link DTO |
| 7 | Initial attribute values: `relationTwinFields` (Map<String,String>) on `TwinLinkAddDTOv1`, **v2**, and `TwinLinkUpdateDTOv1` |
| 8 | Conversion at the MAPPER layer via `RelationTwinFieldsConverter` (shared: `mapFields` = same call as `TwinCreateRqRestDTOReverseMapper:47`; link/twin lookups batched through the `MapperContext` cache — no N+1; single-load fallback) |
| 9 | Composition domain objects (mirror `TwinClassSave`/`TwinClassCreate`): common base **`TwinLinkSave`** (twinLink + List&lt;FieldValue&gt; relationTwinFields) extended by **`TwinLinkCreate`** (+ null-safe `wrapAll`) and **`TwinLinkUpdate`**; **`TwinLinkCUD`** (createList of TwinLinkCreate / updateList of TwinLinkUpdate / deleteList of entities). `TwinCreate.linksCreateList: List<TwinLinkCreate>` (+ `addLink(entity)` convenience + `getLinksEntityList()` view). `TwinUpdate.twinLinkCUD`/`TransitionContext` typed `TwinLinkCUD`. Pipeline is composition-native: `prepareTwinLinks`/`processAlreadyExisted`/`createRelationTwins`/`updateTwinLinks` all take the composition lists. Chained setters across the TwinLinkSave hierarchy degrade to the parent type — call sites use statement style (same as TwinSave/TwinOperation) |
| 10 | Relation twin field UPDATES (update path + relink): field-only `TwinUpdate` (db=twin, twin=clone, guard off, Launcher.link) applied via ONE batched `twinService.updateTwin(list, collector, false)` — full pipeline (validation, sketch-finalize, history, recompute), shared collector |
| 11 | Relink (`processAlreadyExisted` uniqForSrcTwin): REUSE semantics — the relation twin belongs to the link instance and survives. Driven by **`TwinLinkEntity.createElseUpdate`** transient flag (mirror of TwinEntity's; set true in `prepareTwinLinks` when id==null, flipped false in the relink branch). `findExistingIds` existence probing was REMOVED in favor of the flag |
| 12 | Sort by NAME via join (per SORTTING-ALL-SEARCH-API doc): `TwinLinkSortField.relationTwinName`, `LinkSortField.relationTwinClassName`; group-by by id: `TwinLinkGroupField.relationTwinId`, `LinkGroupField.relationTwinClassId` |
| 13 | `gradle.properties`: `org.gradle.jvmargs=-Xmx4g` (daemons were OOM-ing, 20-min builds) |
| 14 | **Relation twin head** (2026-09-03): when the relation twin's class has `headTwinClassId`, the head is resolved via the EXISTING `TwinHeadService.resolveHeadTwinId(srcTwin, classId)` (soft-loop over loaded heads + ONE `getHeadTwinIdOfClass` query over `headTwinsIdSet`), memoized per distinct head class in the batch (≤1 query/class), `null` → throw `HEAD_TWIN_NOT_SPECIFIED`; only `headTwinId` is set on the twin — `createTwins`/`setHeadSafe` loads + validates the head entity and fills `hierarchyTree`/permission space. Known limitation (accepted): `getHeadTwinIdOfClass` matches the twin's class strictly (no extends-awareness) — if needed later, extend the query, not the callers |
| 15 | **FieldTyperLink unified onto TwinLinkService** (2026-09-04, supersedes the B4 fail-fast): new state-based BATCH entry `reconcileLinks(Collection<TwinLinkReconcile>, collector)` — `TwinLinkReconcile(twin, link, desiredLinks)` is one pair (a link-typed field serializes into exactly one; single-pair overload delegates to the batch). ALL stored links of the batch load via ONE query (`findAllByLinkIdInAndSrcTwinIdInOrDstTwinIdIn`), grouped per pair by far endpoint (direction-aware); diff per pair (unchanged drop / pairing adopts id → UPDATE / extras CREATE / leftovers DELETE) merges into ONE `TwinLinkCUD` per twin → one `cudTwinLinks` per twin. `FieldTyperLink.serializeValue` = allowMultiply check + reconcileLinks (fast paths, direct collector/history writes, `deleteOutOfDateLinks` deleted; `FieldValueChangeHelper.isAnyToSingleValueUpdate` dead → removed). Field writes now: create empty AUTO relation twins (incl. head resolve), reuse on relink, go through the MANDATORY delete guard (behavior change: mandatory links no longer silently overwritten via fields — accepted). Desired items carry the far endpoint in dstTwinId (raw convention); backward stored-loading FIXED on the write side (old code read an always-empty backward kit) |
| 16 | **validateEntity `!=` → `.equals()`** (2026-09-04): TwinLinkService.validateEntity compared id vs loaded entity id by UUID REFERENCE — for DB-loaded entities (id parsed, twin loaded separately) they are never the same instance, so every validated update of a loaded twin_link was silently dropped. Plus `updateTwinLinks` now refreshes the stale src/dst twin transient after repointing (id/entity pair must stay consistent for validation) |
| 17 | **CudUtils TwinLinkCUD overload restored** (2026-09-04): the squash-merge (#1082) shipped `TwinUpdate` using `CudUtils.isNotEmpty(twinLinkCUD)` while the tracked `CudUtils` (came from main) only had the `EntityCUD<?>` overload — main did not compile. Overload `isEmpty/isNotEmpty(TwinLinkCUD)` added back. Also: local `gradle-wrapper.properties` is UNTRACKED (per-developer); bumped 8.8 → 8.14.3 because Spring Boot 4.0.8 (from main) requires Gradle ≥8.14 |
| 18 | **Link fields are FORWARD-ONLY** (2026-09-04, owner decision): a twin's backward links are unbounded (hundreds+ of sources point at one dst) — a state-based field diff over them is a memory bomb. `FieldTyperLink` renamed to **`FieldTyperForwardLink`** (featurer id 1310 unchanged — DB-stable): backward write → `TWIN_LINK_INCORRECT` throw; legacy backward-configured field READ → undefined value (does not break GETs, does not load backward links). `reconcileLinks`/`loadStoredLinks` forward-only by contract (backward pair throws); the batch stored query is src-side only: `findBySrcTwinIdInAndLinkIdIn` (replaces `findAllByLinkIdInAndSrcTwinIdInOrDstTwinIdIn` which pulled the unbounded dst side) |
| 19 | **Backward link fields for OneToOne + TwinEntity-based value + explicit direction** (2026-09-07, supersedes #18's forward-only hard ban): (1) shared abstract **`FieldTyperLinkBase`** (params + serialize/deserialize/storedLinks; `linkDirection()` abstract, `isSupportedLinkType()` overridable) with two thin concrete typers: **`FieldTyperForwardLink`** (id 1310, forward, any link type) and new **`FieldTyperBackwardLink`** (featurer id **1359**) — allowed ONLY for `LinkType.OneToOne` (uniqForDstTwin bounds a twin's backward links to <=1; many-typed backward stays forbidden and throws). (2) **`FieldValueLink` items are `TwinEntity`** (the far twins), not TwinLinkEntity — mirrors FieldValueLinkSingle; consumers (conditioners/fillers/lookupers/REST mapper/TwinService) take the twin directly, no loadDstTwin/getDstTwinSafe hops. (3) **`TwinLinkReconcile(twin, link, linkDirection, toTwins)`** — the caller sets the direction EXPLICITLY (the typer knows it). (4) `LinkDirection.invalid` renamed to **`undetected`**; `isForwardLink`/`isBackwardLink` are NOT mutually exclusive (a link between the same twin class on both ends matches both — only the typer choice disambiguates). (5) `reconcileLinks` loads stored per direction (forward: src-side batch; backward: dst-side batch `findByDstTwinIdInAndLinkIdIn`, OneToOne-guarded), groups CUD per (twin, direction), and the direction flows through `cudTwinLinks` -> `addLinks` -> `prepareTwinLinks(twin, list, direction)` (null keeps the old inline class-detection; explicit direction overrides the branch for same-class links) |

## 3. Current state

- Everything **staged** (`git add`-ed, never committed — per CLAUDE.md). Migration: `db/migration_backlog/V1.4.359.01__TWINS-relation_twin_class.sql` (version/ticket are placeholders).
- Tests green: `TwinLinkServiceRelationTwinTest` (6), `RelationTwinFieldsConverterTest` (5), `TwinLinkAdd/Update/Temporal RestDTOReverseMapperTest` (2+2+4), link/filler packages. Known pre-existing baseline failures: ~10 `FillerHead*`/`FieldLookuper*` tests fail on a clean tree too (in my memory index).
- Test gotcha: `@InjectMocks` + `@RequiredArgsConstructor` = constructor injection only → the base class' private `entitySmartService` is null; the test injects it via reflection (`injectSuperclassField` helper). Also stub `twinService.load` with `any(LoadedField[].class)` (varargs!), and entities need `TwinStatusEntity` set before `TwinUpdate.setDbTwinEntity` (calls `isSketch()`).

## 4. THE REWRITE TASK: what was overloaded — DONE (2026-09-01)

**2026-09-03 addendum:** extracted `TwinLinkSave` base (common twinLink + relationTwinFields fields) per the
TwinClassSave pattern; `wrapAll` made null-safe — this fixed a BRANCH REGRESSION (9 `MultiplierIsolatedCopy*`
tests crashed: `wrapAll(copyContext.getLinksCopy())` NPE'd for twins without links; pre-branch
`setLinksEntityList(...)` was null-safe). Remaining `MultiplierIsolatedCopyTest.multiply_copyHeadTrue_...`
failure is pre-existing baseline noise (`twinService is null` in `loadHead`, fails on clean tree too).

The user's verdict: recent service code became overloaded. Their consistent style (seen in their own edits):
**reuse existing infra, minimal diffs, no speculative defensive layers.**

`createRelationTwins` rewrite is **DONE** (92 → ~30 lines + 2 extracted helpers):

- Main method: collect candidates (assign twin_link ids) → `CollectionUtils.distinctBy` (NEW generic method
  in cambium `CollectionUtils`, first-wins, order-preserving — real duplicate path: a unique link relinked
  twice in one request adopts the same db id in `processAlreadyExisted`) → flag partition → two batch calls.
- **`reuseRelationTwins(relinked)`**: uses the `Kit` returned by `findEntitiesSafe` directly (no manual
  LinkedHashMap copy), wires pointer/transient, builds field-only TwinUpdates. **Self-heal REMOVED**:
  `findEntitiesSafe` is `ifMissedThrows`, so a missing surviving relation twin (late-enabled class) now
  fails fast — per user's lean.
- **`relationTwinCreates(toCreate)`**: `loadTwinClasses` over the toCreate links only, builds the TwinCreate batch.
- Dropped: redundant safety `loadLink` (prepareTwinLinks already loads), `linkWithRelationTwinClass` set
  (replaced by inline stream), self-heal branch.
- **Pre-existing bug fixed** in `processAlreadyExisted`: `dbTwinLinkList.get(1)` → `get(0)` — the relink
  branch threw `IndexOutOfBoundsException` every time (size > 1 throws above ⇒ list has exactly 1 element);
  relink had never actually worked.
- Gotcha: cambium `CollectionUtils.collect(collection, lambda)` is AMBIGUOUS vs inherited commons-collections
  `collect(Collection, Transformer)` — use an explicit stream instead.

`updateTwinLinks` stays as-is (user's own edit; direction is right).

Design principles the user enforced (keep them):

1. **Mappers in the mapper layer** — no mapper calls from services; but also **no service-logic in mappers** (dumb carry + conversion via the shared converter).
2. **No N+1** — batch via `Kit`, `findEntitiesSafe`, `LoadedField`, MapperContext cache. One query per collection, not per item.
3. **Reuse > invent**: `updateEntityFieldByValue`/`updateEntityFeaturerField` (LinkService.updateLink was refactored onto them, obsolete private methods deleted), `loadTwinClasses` consolidated to load all three classes, `twinLinkEntities()` view, `TwinLinkCreate.wrapAll()`.
4. **Single source of truth**: relink knowledge lives in `processAlreadyExisted` (the flag), not re-derived by DB probing.
5. Sort — by name (join), never by raw id; group-by — by id.

## 5. Traps discovered (verify the rewrite against these)

1. **Preset-id save MERGES silently** — `repository.saveAllAndFlush` with a preset id → merge, NOT an exception. Re-running the create pipeline over a living relation twin (relink) silently clobbers name/status. This is why relink must reuse, never recreate.
2. **Skipped wiring nulls the column** — a relinked entity saved with `relationTwinId == null` nulls the DB column on merge (breaks the invariant + FK/trigger linkage). Reuse MUST wire `relationTwinId = id`.
3. **`unlinkedTwinEntity`/`forward` must pair per-link** — they were loop-external vars applied to all history records; fixed by recording history inside the loop with per-iteration locals.
4. **`findEntitiesSafe` = `ifMissedThrows`** — one bad id fails the whole batch (old code used `ifEmptyLogAndNull` + skip). Semantics change is deliberate but flagged.
5. **Chained setters across the TwinSave/TwinOperation hierarchy break** (`setTwinEntity` returns TwinOperation → TwinSave setters vanish). Use statements.
6. `updateTwin(List, collector, false)` runs `cudTwinLinks(dbTwin, twinUpdate.getTwinLinkCUD(), ...)` inside — null CUD is a safe early-return (no recursion); relation-twin updates keep `canTriggerAfterOperationFactory=false`.
7. Mapper-layer `linkUpdated`/`linkCreated` must return a real `HistoryCollectorMultiTwin` in tests (`add(null)` NPEs).
8. `loadTwin`'s relationTwin `LoadedField` is keyed by `getRelationTwinId` — for update entities the mapper sets `relationTwinId = id` (invariant) **only when fields are present**; unconditional set would make plain updates throw on `ifMissedThrows` for links without a relation twin.

## 6. Open items

- **Integration test** (Testcontainers/PostgreSQL): trigger + FK CASCADE + CHECK + relink reuse end-to-end.
- Migration: move backlog → `migration/` at release; pick real ticket number/version.
- `ai/archive/plans/TWINS-913-plan.md` sections 5/8 describe some older intermediate states — treat section 2 of THIS file as the source of truth on decisions.
