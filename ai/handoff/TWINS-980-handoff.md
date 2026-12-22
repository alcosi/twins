# Handoff: FieldTyperLink search (twin_link based field search)

Jira: **TWINS-980** ([search] twin search by link-typed field (FieldTyperLink 1310))

## Task (as stated by user)

Implement twin search in `FieldTyperLink` (featurer 1310, "Linked twin"):

- The search means: the twin is linked to another twin via the `twin_link` table.
- The target twin passed as the search value (uuid) is the **dstTwin** (`twin_link.dst_twin_id`).
- Support the `fffff` marker (NULLIFY marker): when that value arrives, find twins that have **no such link at all** (NOT EXISTS).
- The link id itself is not part of the search value — it comes from the field typer params (`linkUUID` param of the class field).

## Key facts found

### Where search plugs in

- Base method: `FieldTyper.searchBy(A twinFieldSearch)` — `core/src/main/java/org/twins/core/featurer/fieldtyper/FieldTyper.java:172`. Default throws `FIELD_TYPER_SEARCH_NOT_IMPLEMENTED`.
- Dispatch point: `AbstractTwinEntityBasicSearchSpecification.getTwinSearchFieldsSpecifications` — `core/src/main/java/org/twins/core/dao/specifications/AbstractTwinEntityBasicSearchSpecification.java:124-156`. Conditions inside one clause are OR-ed, clauses are AND-ed. It calls `valueSearch.getFieldTyper().searchBy(valueSearch)` — so the `fieldTyper` field on `TwinFieldValueSearch` must be set by whoever builds the search objects (find that wiring; see "Open questions").
- Existing implementations to copy the shape from: `FieldTyperUser.searchBy` (delegates to `TwinSpecification.checkFieldUser`), `FieldTyperTextField`, `FieldTyperList`, `FieldTyperTwinClass`, `FieldTyperSpaceRoleUsers`.

### FieldTyperLink today

- `core/src/main/java/org/twins/core/featurer/fieldtyper/FieldTyperLink.java`
- Generic signature (line 41): `FieldTyper<FieldDescriptorLink, FieldValueLink, TwinFieldStorageLink, TwinFieldSearchNotImplemented>` — the 4th type param must be replaced with the new search class.
- `linkUUID` param (`FeaturerParamUUIDTwinsLinkId`, line 52) + `getLinkId(Properties)` helper (line 223) give the link id.
- Link direction matters elsewhere in the class: `linkService.detectLinkDirection(linkEntity, twin.getTwinClass())` — forward (far twin = dstTwin) vs backward (far twin = srcTwin). `serializeValue`/`deserializeValue` handle both. For search the user only specified dstTwin semantics; decide whether backward-link fields search by `src_twin_id` instead (open question below).

### Join pattern reference (existing link search, not field-based)

- `AbstractTwinEntityBasicSearchSpecification.checkTwinLinks` (line 192+) — joins `TwinEntity.Fields.linksByDstTwinIdSpecOnly` / `linksBySrcTwinIdSpecOnly`, filters by `TwinLinkEntity.Fields.linkId` + direction field. Driven by `TwinSearch.srcLinksAnyOfList` / `dstLinksAnyOfList` / `...NoAnyOfList` etc. (any/all/no semantics already exist there).
- `TwinLinkEntity` fields: `srcTwinId`, `dstTwinId`, `linkId`.

### fffff marker

- `org.cambium.common.util.UuidUtils.NULLIFY_MARKER = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff")`.
- `ErrorCodeTwins.UUID_NOT_BE_NULLIFY_MARKER(10004, ...)`.
- Used in `BasicUpdateOperationDTOv1` and TwinClass*DTOs — grep those for the parsing pattern (how the marker string is converted to "null/empty" meaning) before inventing a new one.

### Search domain classes

- Package `org.twins.core.domain.search`. Base: `TwinFieldValueSearch` (has `FieldTyper<?,?,?,TwinFieldValueSearch> fieldTyper`). Simple example with uuid lists: `TwinFieldValueSearchId` (`Set<UUID> idList`, `idExcludeList`, `isEmptySearch()`).
- `TwinFieldSearchNotImplemented` is the current placeholder used by FieldTyperLink.

## Suggested implementation shape

1. New class `TwinFieldValueSearchLink extends TwinFieldValueSearch` in `org.twins.core.domain.search`:
   - value(s) of the searched dst twin(s) + a flag or marker-aware representation for "no link at all" (see open questions).
2. `FieldTyperLink`:
   - change 4th generic param to the new class;
   - override `searchBy(...)`:
     - normal uuid → `EXISTS (select 1 from twin_link tl where tl.src_twin_id = twin.id and tl.link_id = :linkUUID and tl.dst_twin_id = :value)` (expressed as Specification with a join or subquery — prefer the subquery/`cb.exists` form to avoid interfering with pagination count queries; `checkTwinLinks` uses joins, both patterns exist in the codebase);
     - marker value → `NOT EXISTS (same correlated subquery with dst filter removed or kept per decided semantics — user said "вообще нет такой линки", i.e. no link of this link_id at all, most likely regardless of dst)`.
3. Wire the DTO → search-object conversion (find where field search DTOs become `TwinFieldValueSearch` subclasses and where `fieldTyper` is set on them; likely near TwinSearchDTOReverseMapper / field filter parsing service).
4. Tests: follow existing search tests; remember the repo convention — test packages in `unit/` often declare package without `.unit`, filter `--tests` by the package from the first line of the file.

## Open questions (decide with user or in code)

1. Marker semantics: "no link of this link_id at all" vs "no link to any of the given dst twins" (user wording: «твинов, у которых вообще нет такой линки» → no link row with this link_id from the twin at all).
2. Backward links: for a field whose link is backward for the searched twin's class, should the value match `src_twin_id` instead of `dst_twin_id` (mirroring `detectLinkDirection`)? User explicitly said dstTwin only — maybe keep it simple for now and note the limitation.
3. Multiple values in one condition (idList semantics) — reuse the any/exclude conventions of `TwinFieldValueSearchId` or keep single value + marker for MVP.
4. Archived twins on the other end of the link — filter or not (twin_link rows themselves have no archived flag? verify `TwinLinkEntity`).

## Context from earlier in the session (already answered, for reference)

- TWINS-974 main_alias ↔ twin_alias type M relation was reviewed: `twin.main_alias` is set once by the class `AliasGenerator` before INSERT (`TwinAliasService.defineMainAliases`, TwinAliasService.java:229); an M row is inserted only when the generated value matches none of the twin's reserved system aliases (TwinAliasService.java:230-235); M rows are unique per domain via partial index `twin_alias_d_c_s (domain_id, alias_value) WHERE type IN ('D','C','S','M')`. Known gap: class change does not re-run the generator (todo in TwinUpdateClassService.java:72-74).
- A backfill INSERT for twins of a class having `main_alias` but no matching `twin_alias` row was delivered in-chat (M-row insert with counter = numeric tail; NOT EXISTS guard on same-value rows of the twin; unique violation means duplicate main_alias in domain — broken data, not a query bug).

## Implementation status (2026-12-21, staged, uncommitted)

DONE. Decisions taken with the user:
- **DTO pair**: reused `TwinFieldSearchIdDTOv1` / `TwinFieldValueSearchId` (no new DTO type); FE sends `type = "TwinFieldSearchIdV1"`.
- **Direction**: strictly `dst_twin_id` (user's explicit choice): searched twin is always the link src. For backward-link fields the search does NOT reflect the displayed value — documented as a known limitation in `FieldTyperLink.searchBy` javadoc.
- **Marker semantics** (open questions 1/3): `fffff...` alone in `idList` → NOT EXISTS any twin_link of the field's link_id (no dst filter); alone in `idExcludeList` → has at least one such link (symmetric "not empty"). Mixed with real ids → eager `TWIN_FIELD_VALUE_INCORRECT` (10902) from `FieldTyperLink.searchBy`. Multi-value = any-of, same as `TwinFieldValueSearchId` parity.
- Open question 4 (archived twins on the far end): NOT filtered — twin_link rows carry no archived flag; semantics follow raw rows.

Changes:
- `FieldTyperLink` — 4th generic param `TwinFieldSearchNotImplemented` → `TwinFieldValueSearchId`; `searchBy` extracts linkId from field typer params, validates marker mixing, delegates to `TwinSpecification.checkFieldLink`.
- `TwinSpecification.checkFieldLink(search, linkId)` + private `existsTwinLink` helper — `cb.exists` correlated subqueries on `twin_link` (src_twin_id = twin.id, link_id = :linkId, dst_twin_id IN (...)); no joins → safe for pagination count queries.
- `TwinFieldSearchIdDTOv1` — @Schema descriptions updated (link-field semantics + NULLIFY_MARKER contract).
- Wiring needed none: `TwinFieldSearchMapDTOReverseMapper` / `TwinFieldFilterConditionListDTOReverseMapper` already dispatch on `fieldTyper.getTwinFieldSearch()` equality, which now resolves to `TwinFieldValueSearchId` via the generic-reflection in the `FieldTyper` constructor.

Verification:
- `:twins-core:compileJava` + `compileTestJava` clean; existing `FieldTyperLinkTest` unaffected.
- SQL semantics verified on local PG (`Temp/fieldtyper_link_search_verify.sql`): EXISTS form == plain-join form (16 = 16); include+exclude and both marker cases are exact complements summing to `total_twins` (2319).
- Unit tests added: `FieldTyperLinkSearchTest` (6/6 green) — delegation to `TwinSpecification.checkFieldLink` with the linkId extracted from field typer params (mockStatic), marker-alone in either list delegates, empty search delegates, marker mixed with real ids in either list throws 10902. Existing `FieldTyperLinkTest` re-run green (8/8). Predicate branch logic inside `checkFieldLink` itself has no executable test (no in-repo harness executes Specifications without Docker/testcontainers) — covered by the local-PG SQL verification instead.
