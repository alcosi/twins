# Plan: `relation_twin_class_id` — shadow "relation twin" for relation attributes

> Status: **decisions locked · ready for implementation** · Area: `dao/link`, `dao/twin`, `service/twinlink`, `mappers/rest/link` · Mirrors: `job_twin_class_id` (TWINS-770)
>
> Naming token: **`relation_twin`** (decision #7). A `twin_link` is a relation instance; the shadow twin that carries its extra attributes is the "relation twin". Replaces the earlier `link_twin` token (overloaded "link").

## 1. Goal

`twin_link` stores only endpoint IDs + audit columns (`id, src_twin_id, dst_twin_id, link_id, created_by_user_id, created_at`) — no `domain_id`, no type, no custom fields. It therefore **cannot hold additional relation attributes**.

We add an **optional** `relation_twin_class_id` to `link`. When a `twin_link` of such a link is created, a new twin of that class is auto-created as a **shadow "relation twin"** that carries the relation's extra attributes. This generalizes the `job_twin_class_id` → job-twin pattern in `twin_trigger`: like the job-twin, the relation twin **shares its id with its twin_link** (`relation_twin.id == twin_link.id`). We additionally keep an explicit **`twin_link.relation_twin_id`** FK column — **redundant** (it equals `twin_link.id`), but it hosts the FK to `twin(id)` for referential integrity + reverse cascade; co-lifecycle (delete) is enforced at DB level by a trigger (decision #6).

## 2. Reference pattern (`job_twin_class_id`) — recap

- Migration `V1.4.225.02__TWINS-770_kk1_job_twin_class.sql`:
  ```sql
  ALTER TABLE twin_trigger ADD COLUMN IF NOT EXISTS job_twin_class_id UUID REFERENCES twin_class(id);
  ```
- `TwinTriggerEntity`: `@Column jobTwinClassId` + EAGER `@ManyToOne jobTwinClass` (`insertable=false, updatable=false`). **No `job_twin_id` column** — trigger↔job-twin link is pure ID equality.
- `TwinTriggerService.createJobTwin(...)` (`TwinTriggerService.java:186-205`): if `jobTwinClassId != null`, build `TwinEntity` with **`id = triggerTaskId`**, `twinClass = jobTwinClass`, wrap in `TwinCreate` (`canTriggerAfterOperationFactory=false`, `launcher=trigger`, `sketchMode=false`), call `twinService.createTwin(...)`.
- Assigned-ID strategy works because `TwinService.initIds` / `createTwinEntity` / `@PrePersist` all use `UuidUtils.ifNullGenerate(...)` — a pre-set ID is respected.

We reuse the create-via-`TwinCreate` mechanism, but the relation twin gets its **own generated id** (NOT the twin_link id) and is wired back via `relation_twin_id`.

## 3. Design overview

```
link (relation type metadata)
  └─ relation_twin_class_id  (nullable, FK -> twin_class)   <-- opt-in config

twin_link (relation instance: src_twin ──link──> dst_twin)
  └─ relation_twin_id  (nullable, FK -> twin(id) ON DELETE CASCADE; == twin_link.id — redundant, hosts the FK)
        │  + AFTER DELETE trigger: delete the relation twin (DB-level cascade twin_link -> relation twin)
        ▼
  relation twin (normal twin of class relation_twin_class_id; id == twin_link.id)
        └─ its fields = the relation's extra attributes
```

- `link.relation_twin_class_id` is opt-in per relation type. `null` → legacy behavior, no relation twin.
- On `twin_link` creation (`TwinLinkService.addLinks`), for each new twin_link whose `link.relationTwinClassId != null`, create a relation twin of that class with **`id = twin_link.id`** (ID equality, mirrors job_twin), then write that same value into the redundant `twin_link.relation_twin_id` column. **createStrategy = AUTO** (decision #3) and **initial relation-attribute fields** come from `TwinLinkAddDTOv1.relationTwinFields` (decision #2).
- The relation twin is a **normal twin** → its fields are the relation attributes; clients read them via the standard twin API using `relation_twin_id`, seed initial values at link creation, and update further values through the twin update API.
- Exposure in `TwinLinkDTOv1`: add `relationTwinId` (+ `@RelatedObject relationTwin`); in `TwinLinkRestDTOMapper`, enrich it gated by the **existing `TwinLink2TwinMode`** (decision #1).
- Lifecycle: deleting a `twin_link` deletes its relation twin via an **AFTER DELETE trigger** (decision #6). Deleting the relation twin directly cascades the `twin_link` via the FK.

## 4. Implementation steps

### A. DB migration (backlog)

File: `core/src/main/resources/db/migration_backlog/V<ver>__TWINS-<ticket>_relation_twin_class.sql`
```sql
-- relation twin: a shadow twin that carries a twin_link's extra relation attributes.
-- 1) link.relation_twin_class_id: opt-in class pointer (admin configures per relation type).
ALTER TABLE link
ADD COLUMN IF NOT EXISTS relation_twin_class_id UUID REFERENCES twin_class(id);

-- 2) twin_link.relation_twin_id: explicit pointer to the shadow twin instance.
--    Redundant (== twin_link.id) but hosts the FK. ON DELETE CASCADE: deleting the relation twin
--    directly removes the twin_link (reverse direction).
ALTER TABLE twin_link
ADD COLUMN IF NOT EXISTS relation_twin_id UUID REFERENCES twin(id) ON DELETE CASCADE;
CREATE INDEX IF NOT EXISTS idx_twin_link_relation_twin_id ON twin_link (relation_twin_id);
-- Defensive: enforce the redundancy invariant (relation_twin_id, when set, equals the twin_link's own id).
ALTER TABLE twin_link
ADD CONSTRAINT twin_link_relation_twin_id_eq_id CHECK (relation_twin_id IS NULL OR relation_twin_id = id);

-- 3) AFTER DELETE trigger: deleting a twin_link removes its relation twin (forward direction).
--    The FK above only cascades relation-twin -> twin_link; this trigger covers twin_link -> relation twin.
--    AFTER (not BEFORE) + the fact that a relation twin is never an endpoint of any twin_link
--    makes this recursion-free in both directions.
CREATE OR REPLACE FUNCTION twin_link_delete_relation_twin() RETURNS TRIGGER AS $$
BEGIN
    IF OLD.relation_twin_id IS NOT NULL THEN
        DELETE FROM twin WHERE id = OLD.relation_twin_id;
    END IF;
    RETURN OLD;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS twin_link_delete_relation_twin ON twin_link;
CREATE TRIGGER twin_link_delete_relation_twin
AFTER DELETE ON twin_link
FOR EACH ROW
EXECUTE FUNCTION twin_link_delete_relation_twin();
```
(Per project convention: backlog dir, idempotent `IF NOT EXISTS`, inline FK in `ADD COLUMN`, no `public.` schema, index on the FK column. You move it to `migration/` at release.)

> Verified: `twin`'s child tables cascade on delete — `twin_link` itself references `twin(id) ON DELETE CASCADE` for both endpoints (`V1.3.98.01:8141,8157`), and typed field-value tables (`twin_field_simple`, `_boolean`, `_decimal`, `_data_list`, `_user`, `_i18n`, `_timestamp`, `_twin_class`) follow the same pattern. The bulk twin delete (`TwinService.deleteAllByBusinessAccountIdAndDomainId`, line 2208) relies on this. So the trigger's raw `DELETE FROM twin` cleanly removes the relation twin **and all its field/marker/tag/attachment data** — no orphans.

### B. `LinkEntity` + `LinkService`

`dao/link/LinkEntity.java` — follow the **local SpecOnly convention** (NOT the trigger's EAGER join), consistent with `srcTwinClassSpecOnly` (line 87):
```java
@Column(name = "relation_twin_class_id")
private UUID relationTwinClassId;

@Deprecated // for specification only
@Getter(AccessLevel.NONE)
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "relation_twin_class_id", insertable = false, updatable = false)
@EqualsAndHashCode.Exclude
@ToString.Exclude
private TwinClassEntity relationTwinClassSpecOnly;

@Transient
@EqualsAndHashCode.Exclude
@ToString.Exclude
private TwinClassEntity relationTwinClass;
```

`service/link/LinkService.java`:
- Add `loadRelationTwinClass(entity)` / `loadRelationTwinClass(collection)` — mirror `loadLinks(...)` / the trigger's `loadJobTwinClass(...)`, fill the transient `relationTwinClass` via `twinClassService`.
- In `createLink(...)` and `updateLink(...)`: **validate** that `relationTwinClassId` (when set) resolves to a `TwinClass` in the same `domainId` as the link (reject cross-domain). Optional field → `null` allowed.

### C. `TwinLinkEntity` — real pointer + `TwinLinkCreate` composition carrier

`dao/twin/TwinLinkEntity.java`:
```java
@Column(name = "relation_twin_id")
private UUID relationTwinId;            // <-- REAL column (decision #6). Redundant: == id. Hosts the FK to twin(id); value == relation twin id == this twin_link id.

@Transient
@EqualsAndHashCode.Exclude
@ToString.Exclude
private TwinEntity relationTwin;        // loaded for the mapper (by relationTwinId)
```
Update `clone()` to carry `relationTwin`. The creation-only `relationTwinFields` **do NOT live on the entity** — they live on a dedicated composition domain object (mirrors `TwinClassSave`/`TwinClassCreate`):
```java
// domain/twinlink/TwinLinkSave.java — common base (mirrors TwinClassSave), shared by create and update paths
public class TwinLinkSave {
    private TwinLinkEntity twinLink;
    private List<FieldValue> relationTwinFields; // converted by the reverse mapper (batch link loading)
}

// domain/twinlink/TwinLinkCreate.java — extends TwinLinkSave
public class TwinLinkCreate extends TwinLinkSave {
    public static List<TwinLinkCreate> wrapAll(Collection<TwinLinkEntity>) // null-safe; factory multipliers etc.
}

// domain/twinlink/TwinLinkUpdate.java — extends TwinLinkSave
public class TwinLinkUpdate extends TwinLinkSave { }
```
The composition travels **natively through the whole flow** — no unwrap crutches:
- `TwinCreate.linksCreateList` is `List<TwinLinkCreate>` (+ `addLink(TwinLinkEntity)` convenience + `getLinksEntityList()` read-only entity view for fillers/lookupers);
- dedicated **`TwinLinkCUD`** domain class replaces `EntityCUD<TwinLinkEntity>` in `TwinUpdate`/`TransitionContext`: createList is `List<TwinLinkCreate>`, update/delete stay plain entities (+ `addCreate(entity)`, `getCreateEntityList()` view);
- `TwinLinkService.addLinks(TwinEntity, List<TwinLinkCreate>[, collector])` — the only public entries; the **whole pipeline is composition-native**: `prepareTwinLinks` / `processAlreadyExisted` / `createRelationTwins` all take `List<TwinLinkCreate>` (removals in `processAlreadyExisted` apply to the same list, fields travel WITH their link — no parallel identity map); entity-typed bulk loaders receive a `twinLinkEntities(...)` view (same instances);
- producers: `TwinLinkAddRestDTOReverseMapper`, `TwinLinkAddTemporalRestDTOReverseMapper` (v2), `TwinLinkCUDRestDTOReverseMapper(V2)`, both twin-create controllers; factory fillers via `TwinCreate.addLink(entity)` / `TwinLinkCUD.addCreate(entity)`; multipliers via `TwinLinkCreate.wrapAll(entities)`.

### D. `TwinLinkService` — creation hook (NO app-level delete cascade)

New private method `createRelationTwins(List<TwinLinkEntity>, TwinChangesCollector)`, called in `addLinks(3-arg)` **after `processAlreadyExisted`** and before the history/collector loop. The relation twin gets its **own id** (no ID equality); after creation we store it back on `relation_twin_id`. **It integrates with the parent `TwinChangesCollector`** — it must NOT use the standalone `createTwin(TwinCreate)` (`TwinService.java:396`, which spins up its own collector + runs status triggers + aliases, unwanted for a shadow). Instead it uses the collector-aware overload `createTwin(TwinCreate, TwinChangesCollector)` (`TwinService.java:536`), which accumulates into the shared collector and lets the caller apply everything in one `applyChanges`.
```java
private void createRelationTwins(List<TwinLinkEntity> linksEntityList,
                                 TwinChangesCollector twinChangesCollector) throws ServiceException {
    // Phase 1: filter, assign ids, BULK idempotency check (relink may reuse ids whose relation twins already exist)
    Map<UUID, TwinLinkEntity> candidates = new LinkedHashMap<>();
    for (TwinLinkEntity tl : linksEntityList) {
        LinkEntity link = tl.getLink();                              // loaded in prepareTwinLinks
        if (link == null || link.getRelationTwinClassId() == null) continue;
        if (tl.getId() == null) tl.setId(UuidUtils.generate());      // assign now so the relation twin can share it
        candidates.putIfAbsent(tl.getId(), tl);
    }
    if (candidates.isEmpty()) return;
    // bulk exists check — one query for the whole batch (confirm helper name; JpaRepository.findAllById works)
    candidates.keySet().removeAll(twinService.findExistingIds(candidates.keySet()));
    if (candidates.isEmpty()) return;
    // Phase 2: build the batch — one TwinCreate per link
    List<TwinCreate> twinCreates = new ArrayList<>();
    for (TwinLinkEntity tl : candidates.values()) {
        LinkEntity link = tl.getLink();
        if (link.getRelationTwinClass() == null) linkService.loadRelationTwinClass(link);  // prefer bulk load for distinct classes
        TwinEntity relationTwin = new TwinEntity()
                .setId(tl.getId())                                   // ID equality: relation_twin.id == twin_link.id (mirrors job_twin)
                .setTwinClassId(link.getRelationTwinClassId())
                .setTwinClass(link.getRelationTwinClass())
                .setName(/* link forward name / "relation twin" */);
        tl.setRelationTwinId(tl.getId());                            // redundant (== id) — hosts the FK; safe to set now (rollback is shared)
        tl.setRelationTwin(relationTwin);
        twinCreates.add(new TwinCreate()
                .setTwinEntity(relationTwin)
                .setCanTriggerAfterOperationFactory(false)           // recursion guard (mirrors job_twin)
                .setLauncher(TwinOperation.Launcher.link)            // decision #4
                .setCreateStrategy(TwinCreateStrategy.AUTO)          // decision #3: sketch iff required attrs missing
                .setFields(tl.getRelationTwinFields()));             // List<FieldValue>, already converted in the reverse mapper (section H)
    }
    // Phase 3: ONE batch create call — single pipeline run for the whole list (bulk convention)
    twinService.createTwins(TwinCreateStage.of(twinCreates), twinChangesCollector);
}
```
> Implementation notes:
> - **Why the batch collector call**: `twinService.createTwins(TwinCreateStage.of(twinCreates), collector)` (`TwinService.java:446`, public; `TwinCreateStage.of(Collection)` at `TwinCreateStage.java:34`) accumulates ALL relation twins + their fields into the shared collector in **one pipeline run** — bulk convention, no N× (loadClass → detectStatus → saveTwinFields → triggerAffected). A single stage is correct because relation twins have no interdependencies (no links among themselves) — `splitOnStages` is not needed. The single-item `createTwin(tc, collector)` (`:536`) and the standalone `createTwin(tc)` (`:396`, own collector + status triggers + aliases) are both wrong here — the former loses the batch, the latter is out-of-band from the link-add flow.
> - **FK ordering is safe**: `applyChanges` (`TwinChangesService.java:79`) calls `saveTwinEntitiesAndFlush` FIRST (all `TwinEntity` flushed before anything else — see the comment at `:78` about transient-value references), then field entities, then `TwinLinkEntity` (`:85`). The collector groups by class, so insertion order is irrelevant. The relation twin row therefore exists before `twin_link.relation_twin_id` references it. ✔
> - **Id is pre-set (ID equality)**: we call `relationTwin.setId(tl.getId())` BEFORE `createTwin`, so `createTwinEntity` (`TwinService.java:647`) sees a non-null id and skips generation (the same assigned-id mechanism job_twin relies on). `tl.getId()` is generated just above if null. After the call `relationTwin.getId() == tl.getId()`; that value is also written to the redundant `relation_twin_id` column.
> - **Nesting (createTwin path only)**: when `addLinks` runs inside the parent `createTwins` (`:476`), `createRelationTwins` nests **one batched** `createTwins(stage, collector)` call. This is a single controlled level: relation twins have no links (no re-entry into `addLinks`) and `canTriggerAfterOperationFactory=false` (no factory cascade). `saveTwinFields` / `triggerAffected` run once more on the shared collector — additive, applied together. Confirm via integration test. (Controller path is not nested — clean single `createTwins` into the 2-arg collector.)
> - **No mapper calls at the service layer**: `Map<String,String> → List<FieldValue>` conversion happens in `TwinLinkAddRestDTOReverseMapper` via `twinFieldValueRestDTOReverseMapperV2.mapFields(classId, fieldsMap)` — the exact same call and layer as `TwinCreateRqRestDTOReverseMapper:47`. The service receives ready `List<FieldValue>` on the transient carrier and just does `tc.setFields(...)`. (`TwinSave.fields` is `LinkedHashMap<UUID,FieldValue>` keyed by `twinClassFieldId` — `TwinSave.java:14,48-55` — so `setFields(list)` is the correct sink.)
> - `twin_link.relation_twin_id` is persisted when `twinChangesService.applyChanges` saves the twin_link (the `addLinks` loop adds it to the collector after `createRelationTwins` sets the id). No extra save call.
> - **Relink idempotency — resolved by ID equality**: `processAlreadyExisted` (line 170) reuses an existing twin_link id for `uniqForSrcTwin` links. Because `relation_twin.id == twin_link.id`, the guard `twinService.existsById(tl.getId())` directly tells whether the relation twin already exists — no need to load `relation_twin_id` from the `TwinLinkNoRelationsProjection`. Confirm the exists-by-id helper on `TwinService` (or use `twinRepository.existsById`). Carries the same UUID-collision assumption as job_twin (astronomically unlikely).

Wire into `addLinks(srcTwinEntity, linksEntityList, twinChangesCollector)` (`TwinLinkService.java:188-195`):
```java
prepareTwinLinks(srcTwinEntity, linksEntityList);
processAlreadyExisted(linksEntityList);
createRelationTwins(linksEntityList, twinChangesCollector);  // <-- NEW (passes the parent collector)
for (TwinLinkEntity twinLinkEntity : linksEntityList) { ... }
```

Also in `TwinLinkService`:
- Add `loadRelationTwin(entity)` / `loadRelationTwin(collection)` for the mapper. Bulk approach: pre-filter to twin_links whose `relationTwinId != null`, collect those IDs, `twinService.load(filtered, TwinLinkEntity::getRelationTwinId, TwinLinkEntity::getRelationTwin, TwinLinkEntity::setRelationTwin)`. Filtering avoids resolving IDs for non-applicable links.
- **Delete cascade — now at DB level (decision #6)**: `deleteTwinLinks(...)` (lines 314-331) needs **no relation-twin logic** — the AFTER DELETE trigger cleans up the relation twin when the twin_link row is deleted by `twinChangesService.applyChanges`. Keep the existing `LinkStrength.MANDATORY` guard and history recording unchanged.
- **Transaction (decision #5)**: `TwinLinkService` has **no** `@Transactional` anywhere. The controller entry `TwinLinkAddController` is not transactional; it calls `addLinks(TwinEntity, List)` (2-arg) directly. The `createTwin` path (`addLinks` 3-arg, called from `TwinService.java:476`) is already inside `createTwin`'s `@Transactional(rollbackFor = Throwable.class)` (`TwinService.java:396`). → **Annotate the 2-arg `addLinks` with `@Transactional(rollbackFor = Throwable.class)`.** Then relation-twin creation (`twinService.createTwin`, joins via REQUIRED) and twin_link persistence (`twinChangesService.applyChanges`, line 185) commit/rollback together. The self-invocation caveat (2-arg → 3-arg via `this`) is harmless: the 2-arg's own annotation (hit via the controller proxy) opens the tx and the 3-arg runs inside it.

### E. `TwinOperation.Launcher`

`domain/twinoperation/TwinOperation.java` (lines 20-24, currently `{direct, factory, trigger}`) — add `link` (decision #4) for traceability in logs/history.

### F. DTO exposure — react to existing `TwinLink2TwinMode` (decision #1)

`dto/rest/link/TwinLinkDTOv1.java` — add:
```java
@Schema(description = "shadow relation-twin id carrying this link's relation attributes (present only if link.relation_twin_class_id is set)", example = DTOExamples.TWIN_ID)
@RelatedObject(type = TwinDTOv2.class, name = "relationTwin")
public UUID relationTwinId;
```

`mappers/rest/link/TwinLinkRestDTOMapper.java`:
- In `map(...)`, extend the existing `TwinLink2TwinMode` block (lines 59-63):
```java
if (mapperContext.hasModeButNot(TwinMode.TwinLink2TwinMode.HIDE)) {
    twinLinkService.loadTwin(src);
    twinBaseRestDTOMapper.postpone(src.getSrcTwin(), ...);
    twinBaseRestDTOMapper.postpone(src.getDstTwin(), ...);
    // relation twin (relation-attribute carrier):
    twinLinkService.loadRelationTwin(src);
    if (src.getRelationTwin() != null) {
        dst.setRelationTwinId(src.getRelationTwinId());
        twinBaseRestDTOMapper.postpone(src.getRelationTwin(),
                mapperContext.forkOnPoint(mapperContext.getModeOrUse(TwinMode.TwinLink2TwinMode.SHORT)));
    }
}
```
- In `beforeCollectionConversion(...)` (lines 76-86), add a bulk `twinLinkService.loadRelationTwin(srcCollection);` under the same mode guard (avoids N+1, per project bulk convention).

This is exactly "react to the existing `TwinLink2TwinMode`": the relation twin is exposed at the same detail level the caller already requests for the endpoint twins — no new mode surface.

### G. Link DTO / reverse mapper (admin configures the class)

So admins can set `relation_twin_class_id` on a link:
- `LinkSaveDTOv1` / `LinkCreateDTOv1` (the create/update payloads): add `relationTwinClassId`.
- `LinkSaveRestDTOReverseMapper` / `LinkCreateRestDTOReverseMapper`: map `relationTwinClassId` → `LinkEntity`.
- `LinkRestDTOMapper`: expose `relationTwinClassId` in DETAILED + enrich the `TwinClass` via a **new `TwinClassMode.LinkRelationTwin2TwinClassMode`** pointer (mirrors `LinkSrc2TwinClassMode`): `loadRelationTwinClass` + `twinClassRestDTOMapper.postpone(...)` under the mode guard (null-guarded — the class id is nullable), bulk load in `beforeCollectionConversion`.

### H. Writing relation attributes (decision #2 — initial fields at creation)

Two write paths, both reuse standard twin machinery — no new write-API:
- **Initial values at link creation**: extend `TwinLinkAddDTOv1` with a `Map<String,String> relationTwinFields` (mirrors `TwinDraftDTOv1.fields`, line 46). **Conversion + validation live in `TwinLinkAddRestDTOReverseMapper`** (mapper layer, same call as `TwinCreateRqRestDTOReverseMapper:47`), with **no N+1**: `beforeCollectionConversion` batch-loads all referenced links via ONE `linkService.findAllByIdIn(...)` query and stashes them in the `MapperContext` cache; `map()` reads the link from the cache (fallback: single `findEntitySafe` for the single-`convert()` path), throws `TWIN_LINK_INCORRECT` if fields are provided but the link has no `relation_twin_class_id`, and converts via `twinFieldValueRestDTOReverseMapperV2.mapFields(classId, fields)`. The service (`createRelationTwins`) receives the ready `List<FieldValue>` and just does `tc.setFields(...)` — **zero mapper calls from the service layer**.
- **Further updates — two paths**:
  - **inline via link update**: `TwinLinkUpdateDTOv1.relationTwinFields` → `TwinLinkUpdate` composition (update-path sibling of `TwinLinkCreate`, carried by `TwinLinkCUD.updateList`) → `TwinLinkUpdateRestDTOReverseMapper` converts via `RelationTwinFieldsConverter.convertForRelationTwin` (resolved against the relation TWIN itself — its id equals the twin_link id by ID equality, so its own class is `link.relation_twin_class_id`; batched via `preloadRelationTwins`) → `updateTwinLinks` collects field-only `TwinUpdate`s (db=relation twin, twin=clone, `Launcher.link`, factory guard off) and applies them via ONE batched `twinService.updateTwin(list, collector, false)` — the full update pipeline (field validation, sketch finalize, history, recompute) through the shared collector;
  - the relation twin is a regular twin → also updatable through the **existing twin update API** using `relation_twin_id` as the twin id.
- **The temporal/v2 add path (`TwinLinkAddDTOv2`) is fully supported too**: the DTO carries `relationTwinFields`; `TwinLinkAddTemporalRestDTOReverseMapper` converts them via the shared `RelationTwinFieldsConverter` (extracted from the v1 mapper: batch link preload through the MapperContext cache + single-load fallback + validation + mapFields). Temporal references are also resolved inside field VALUES (`TwinCreateRqRestDTOReverseMapper.validateTemporalIdReferencesAndReplace`) — relation attributes can be twin-typed and point at twins from the same batch. (See edge case: temporal ≠ draft.)

### G+. Sort / count(group) fields

Per the sorting convention (`ai/plans/SORTING-ALL-SEARCH-API_save.md`): sort by **name via join**, never by raw id; group-by uses ids.
- `TwinLinkSortField` += **`relationTwinName`** → `toSortSpecification(asc, relationTwinSpecOnly, Twin.name)` (same as `srcTwinName`).
- `LinkSortField` += **`relationTwinClassName`** → `I18nSpecification.toSortSpecificationDirect(asc, locale, relationTwinClassSpecOnly, TwinClass.nameI18nTranslationsSpecOnly)` (same as `srcTwinClassName`).
- `TwinLinkGroupField` += `relationTwinId`, `LinkGroupField` += `relationTwinClassId` (count group-by — ids are the established pattern) + `convertToEntityField`/`mapGroupedField` cases in both search services.

## 5. Edge cases & risks

- **relink / REUSE**: for `uniqForSrcTwin` links, `processAlreadyExisted` reuses an existing twin_link id. The relation twin belongs to the link INSTANCE and **survives the relink**: `createRelationTwins` detects it via the `createElseUpdate` flag (mirrored from TwinEntity; set in prepareTwinLinks, flipped on relink in processAlreadyExisted), batch-loads the surviving twins, wires `relation_twin_id` back on the relinked row (a plain skip would null the column on merge — fixed), and applies any relink-provided `relationTwinFields` as ONE batched field-only `updateTwin` (never re-runs the create pipeline: repository save with a preset id MERGES, silently clobbering name/status — not an exception).
- **Recursion guard**: relation-twin creation uses `canTriggerAfterOperationFactory=false` and creates no twin_links itself → no re-entry. Confirm the relation-twin's class is not itself factory-wired to links that carry `relation_twin_class_id` (extreme edge).
- **Delete cascade (decision #6)**: twin_link → relation twin via AFTER DELETE trigger; relation twin → twin_link via FK `ON DELETE CASCADE`. Recursion verified safe in both directions (a relation twin is never a twin_link endpoint; `AFTER` avoids the in-progress row). No app-level delete code needed.
- **Trigger raw-DELETE cleanup**: the trigger does `DELETE FROM twin` in bypass of `TwinService`. Verified safe because `twin`'s child tables (field values, twin_link endpoints, markers, tags, attachments) all `ON DELETE CASCADE` from `twin(id)` — same mechanism the bulk twin delete relies on. No orphans.
- **Transaction**: resolved in decision #5 — annotate the 2-arg `addLinks`. relation-twin (`twinService.createTwin`) and twin_link (`twinChangesService.applyChanges`) share one tx on both call paths (controller via the new annotation; create-twin via `createTwin`'s own `@Transactional`).
- **PK uniqueness / ID equality**: `relation_twin.id == twin_link.id == twin_link.relation_twin_id` (all three equal). The same UUID is legal across `twin` and `twin_link` (separate tables). The `existsById(tl.getId())` idempotency guard carries the same UUID-collision assumption as job_twin (astronomically unlikely). `relation_twin_id` is redundant (= `id`) — kept only to host the FK; the CHECK constraint (section A) guards the invariant.
- **Draft / sketch behavior (decision #3 — clarified, was conflated with "temporal")**:
  - There is **no separate "draft link" concept**. `createStrategy = AUTO` makes the relation twin follow normal twin sketch semantics: sketch iff its required relation-attributes are missing, exactly like any other twin (`TwinService.java:548-552`, `2230-2232`). Complete `relationTwinFields` → real twin; otherwise → sketch, finalized later via the standard twin update API.
  - **"Temporal link" ≠ draft**: `TwinLinkAddDTOv2.dstTwinId = "temporalId:XXX"` is merely dst resolution within one bulk create payload (`TemporalIdContext`); no bearing on relation-twin semantics. No special handling.
  - `addLinks` (line 476) runs even when the src twin is a sketch, so the hook fires in draft context too — covered by AUTO.
- **Owner**: `twinService.createTwin` fills owner from the current `ApiUser` (link creator). Alternative: inherit the src twin's owner. Default = creator.
- **Relation twin head**: when the relation twin's class has `headTwinClassId`, the head is resolved from the src twin's head hierarchy via `TwinHeadService.resolveHeadTwinId(srcTwin, classId)` (memoized per distinct class per batch, ≤1 query); `null` → `HEAD_TWIN_NOT_SPECIFIED`. Only `headTwinId` is set — `createTwins`/`setHeadSafe` loads + validates the head entity and fills `hierarchyTree`/permission space (handoff decision #14).
- **Domain consistency**: `relation_twin_class_id` must resolve to a `TwinClass` in `link.domain_id` (section B validation).
- **`cudTwinLinks` via twin create/update**: relation-twin creation also fires when a twin is created with embedded links (`TwinService.createTwins` → `addLinks` 3-arg); the recursion guard covers it, and `createTwin`'s tx covers atomicity.
- **Performance**: bulk everywhere — one batched `createTwins(TwinCreateStage.of(list), collector)` call (single pipeline run), bulk `findExistingIds` idempotency check, bulk `loadRelationTwin` in `beforeCollectionConversion` (avoids N+1, project bulk convention).

## 6. Testing

Unit test mirroring `core/src/test/java/org/twins/core/unit/service/trigger/TwinTriggerServiceJobTwinTest.java`:
- link with `relationTwinClassId == null` → no twin created.
- link with class set, no initial fields → relation twin created with correct class, **sketch** (AUTO, required attrs missing), `relationTwinId` set on the twin_link.
- link with class set, complete `relationTwinFields` → relation twin created **real** (AUTO, required attrs filled).
- relink (`uniqForSrcTwin`, 2nd creation) → no 2nd relation twin (idempotency via existing `relation_twin_id`).
- delete twin_link → relation twin deleted (via trigger — integration test against a real DB).
- mapper: `TwinLink2TwinMode.HIDE` → `relationTwinId` absent; `DETAILED` → present and `== twin_link.relation_twin_id`.

Integration (needs PostgreSQL/Testcontainers for the trigger): create link with class → add twin_link (with initial fields) → GET twin_link → assert `relationTwinId` set and the attribute persisted → update twin by `relation_twin_id` → assert updated → delete twin_link → assert relation twin gone.

## 7. Decisions (locked)

1. **Exposure mode** → **reuse `TwinLink2TwinMode`**. relation twin exposed at the same detail level the caller already requests for endpoint twins; no new mode surface.
2. **Writing attributes** → **extend `TwinLinkAddDTOv1` with `relationTwinFields` (initial fields)** + standard twin update API by `relation_twin_id` for further writes.
3. **Draft / sketch** → **`createStrategy = AUTO`** for the relation twin. Dissolves the "draft links" question: relation twin follows normal twin sketch semantics (sketch iff required relation-attributes missing). (Clarified that "temporal link" is unrelated — it is dst-id resolution, not a draft.)
4. **Launcher** → **add `Launcher.link`**.
5. **Transaction** → **annotate the 2-arg `addLinks` with `@Transactional(rollbackFor = Throwable.class)`**. `TwinLinkService` had zero `@Transactional`; the controller path had no surrounding tx. The `createTwin` path was already covered by `TwinService.createTwin`'s own transaction.
6. **Cascade / schema** → **ID equality (`relation_twin.id == twin_link.id`) + redundant `twin_link.relation_twin_id` FK column (`ON DELETE CASCADE`) + AFTER DELETE trigger**. The redundant column (= `id`) hosts the FK for referential integrity + reverse cascade; the trigger handles the forward direction. Best of job_twin convenience + DB guarantees. Verified recursion-free and cleanup-safe (twin children cascade). Bonus: ID equality resolves relink idempotency cleanly via `existsById`.
7. **Naming** → **`relation_twin`** token throughout (`link.relation_twin_class_id`, `twin_link.relation_twin_id`, Java fields `relationTwinClassId` / `relationTwinId` / `relationTwin`, method `createRelationTwins`, DTO `relationTwinId`). Avoids the `link_twin` overload.

## 8. Files touched (summary)

| File | Change |
|---|---|
| `db/migration_backlog/V..__.._relation_twin_class.sql` | `relation_twin_class_id` on link; `relation_twin_id` + FK CASCADE + index on twin_link; AFTER DELETE trigger |
| `dao/link/LinkEntity.java` | `relationTwinClassId` + SpecOnly + transient |
| `service/link/LinkService.java` | `loadRelationTwinClass`, domain validation in create/update |
| `dao/twin/TwinLinkEntity.java` | real `relationTwinId` column (redundant, = id) + transient `relationTwin` + transient `List<FieldValue> relationTwinFields` carrier, `clone()` |
| `service/twinlink/TwinLinkService.java` | `createRelationTwins(list, collector)` hook — batched `createTwins(TwinCreateStage.of(list), collector)`, ID equality, AUTO, bulk idempotency; `loadRelationTwin`; `@Transactional` on 2-arg `addLinks` (NO app-level delete — trigger handles it) |
| `domain/twinoperation/TwinOperation.java` | `Launcher.link` |
| `dto/rest/link/TwinLinkDTOv1.java` | `relationTwinId` |
| `mappers/rest/link/TwinLinkRestDTOMapper.java` | expose relation twin via `TwinLink2TwinMode` |
| **`dto/rest/link/TwinLinkAddDTOv1.java`** | **`relationTwinFields` (Map<String,String>)** — decision #2 |
| **`mappers/rest/link/TwinLinkAddRestDTOReverseMapper.java`** | **convert `relationTwinFields` (Map→`List<FieldValue>` via `mapFields`, same as `TwinCreateRqRestDTOReverseMapper:47`) → `TwinLinkEntity` transient; validate link has `relation_twin_class_id`** — decision #2 |
| `dto/rest/link/LinkSaveDTOv1` (+ create) | `relationTwinClassId` |
| `mappers/rest/link/Link*ReverseMapper.java` | map `relationTwinClassId` |
| `mappers/rest/link/LinkRestDTOMapper.java` | expose `relationTwinClassId` |
