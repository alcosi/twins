# Code Review — TwinValidator CRUD + Factory/Validator mapper renames (uncommitted, target: main)

Effort: **high**. Scope: working-tree + staged changes vs `origin/main` (`git diff HEAD -- core/`).
Compile check: `:twins-core:compileJava` **BUILD SUCCESSFUL** — no broken references from the renames/deletion.

## Verdict
Mergeable **after one mandatory fix** (migration filename placeholder) and ideally two cheap correctness fixes
(featurer validation on create; Jackson dual-getter). The rest are low-severity / cleanup.

## Findings (most severe first)

### 1. [BLOCKER/Convention] Migration filename keeps `TWINS-XXX` placeholder
`core/src/main/resources/db/migration/V1.4.355.01__TWINS-XXX_twin_validator_permissions.sql` (filename + line 2 TODO).
CLAUDE.md “Database” requires `V1.x.y.z__TICKET_description.sql`. Flyway bakes the description into
`flyway_schema_history` on first apply; renaming afterwards breaks the checksum. The file itself still has
`-- TODO: replace TWINS-XXX in the filename with the actual ticket number.`
**Fix:** rename to the real ticket before running the migration; drop the TODO. (Content verified clean: UUID
range `0060` and grant ids `344–348` are free; 5 permission UUIDs match `SystemIds.Permission.TwinValidator`;
group ids match siblings; version `1.4.355.01` is the correct next after `1.4.354.01`.)

### 2. [Correctness, PLAUSIBLE] `createTwinValidators` skips featurer validation
`TwinValidatorService.java:62-75`. The create loop only defaults `invert`/`active` and saves — it never validates
the featurer, unlike the update path (`updateEntityFeaturerField`, line 91-95, calls `featurerService.checkValid`)
and the sibling `TwinTriggerService.createTriggers`. `twin_validator.twin_validator_featurer_id` is `NOT NULL` but
has **no FK** (only an index), so a non-existent featurer id persists silently.
**Failure scenario:** client creates a validator with `validatorFeaturerId=999999` (non-existent). Persist succeeds.
Later, when a flow evaluates the set, `TwinValidatorSetService.isValid()` resolves the featurer and throws — with no
trace back to the bad create. (null featurer is blocked by the DB NOT NULL constraint, so only the invalid-id case
is exposed.)

### 3. [Correctness, PLAUSIBLE/latent] Jackson dual-getter conflict on `TwinValidatorEntity`
`TwinValidatorEntity.java:41-75`. Diff changed `boolean invert`/`isActive` → `Boolean invert`/`active`. Lombok now
generates `getInvert()`/`getActive()`; the diff also adds manual `@Transient public boolean isInvert()`/`isActive()`.
`@Transient` is a JPA annotation — Jackson ignores it, so for property `invert`/`active` it sees two getters
(`getX` + `isX`) and throws `InvalidDefinitionException: Conflicting getter definitions`. No current HTTP path
serializes the entity (all map to DTO first; error responses wrap in `Response`; checked `JacksonConfig`,
`UncaughtExceptionFilter`, Rabbit payloads, cache). So latent today — one `ResponseEntity<TwinValidatorEntity>` or
JSON-serializing test/cache/event away from a runtime exception.
**Fix:** `@JsonIgnore` on `isInvert()`/`isActive()` (or drop them and use `Boolean.TRUE.equals(...)` at call sites).

### 4. [Correctness, LOW] `updateTwinValidators` returns duplicate entries on duplicate ids
`TwinValidatorService.java:84-87`. `entitiesKit.get(id)` returns the same entity reference for a repeated id; both
iterations push it into `allEntities`, and the response mapper does not dedupe.
**Failure scenario:** request `[{id:X,active:true},{id:X,active:false}]` → persisted `active=false`, but response
JSON has two identical rows for `X`. Clients assuming 1:1 request/response mis-count.

### 5. [Correctness/UX, LOW] Update id has no `@NotNull`; null id aborts the whole batch
`TwinValidatorUpdateDTOv1.java` (`public UUID id;` — no `@NotNull`) + `TwinValidatorService.java:78-83`.
A null id flows into `findEntitiesSafe(..., ifMissedThrows)`, failing the entire batch with a generic lookup error.
**Failure scenario:** one malformed entry (id omitted) among N valid → all N aborted with a vague error instead of a
clear 400 “id is required”.

### 6. [Cleanup, LOW] Unused injected field in two reverse mappers
`mappers/rest/twinflow/TransitionValidatorRuleCreateRestDTOReverseMapper.java:16` and
`TransitionValidatorRuleUpdateRestDTOReverseMapper.java:16` inject `TwinValidatorRestDTOReverseMapper` but both
`map()` bodies are fully commented (`//todo think about cud logic`). Spring starts fine (bean exists). Not a
regression (field was unused before the rename too). Delete the field + import or wire it up.

### 7. [Cleanup, LOW] Dead DTO left behind after CUD mapper deletion
`dto/rest/validator/cud/TransitionValidatorRuleCudDTOv1.java` — no longer referenced anywhere after
`TransitionValidatorRuleCUDRestDTOReverseMapper` was deleted. Compiles fine as an unused class; remove it.

### 8. [Correctness, LOW/inherited] `checkTernary` on nullable `active`/`invert` excludes NULL rows
`TwinValidatorSearchService.java:65-66` via `CommonSpecification.checkTernary` (emits `= true`/`= false`). For
`active=FALSE` this silently misses NULL rows, which is inconsistent with the entity’s “null treated as inactive”
semantics. Same pattern is used by sibling services (TwinValidatorSetSearchService, FactoryTriggerSearchService),
so this is an inherited convention, not a regression — flag for a product/data decision (are NULLs ever written?).

## Verified clean (no action)
- All renames resolve; deleted `TransitionValidatorRuleCUDRestDTOReverseMapper` (was fully commented) is safe.
- `@PutMapping` on update and `throws ServiceException` (no try/catch) on the export controller both match the
  established sibling convention (`TwinValidatorSetUpdateController`, `TwinStatusExportSqlController`).
- `findEntitiesSafe` uses `ifMissedThrows` → missing update id fails the batch atomically (intentional).
- `TwinValidatorSaveRestDTOReverseMapper` field mapping is correct (`validatorFeaturerId` → `setTwinValidatorFeaturerId`).
- Search: no domain-predicate crash (base delegates to the override; entity has no domain column — correct).
- Count mapper: no N+1 — `loadTwinValidatorSet(Collection)` short-circuits when already loaded by the batch preload.
- `mapGroupedField` casts match projected column types.
- No production caller unboxes `getActive()`/`getInvert()` (all evaluation paths use null-safe `isActive()`/`isInvert()`).
