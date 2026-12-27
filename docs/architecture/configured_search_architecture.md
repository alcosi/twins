# Configured Search — Architecture

## What it is

A **configured search** is a named, domain-owned, DB-stored search configuration for a given entity type. Instead of sending a full search payload, a caller sends only `searchId` (+ optional runtime params and a "narrow" filter). The server loads the configured search, expands it into a regular domain search object, intersects it with the caller's narrow filter, and runs the standard search pipeline.

Example (twin class field):

```
POST /private/twin_class_fields/search/{searchId}/v1
{
  "params": { "currentTwinClassId": "..." },
  "narrow": { "keyLikeList": ["%name%"] }
}
```

The configured search itself is **not** a stored JSON of search criteria. It is a list of rows in a `_search_predicate` table, where each row points to a **Finder featurer** + its params (hstore). Executing a configured search = running each finder featurer to accumulate criteria into a domain search object. This makes configured searches programmable: a finder can resolve runtime named params (`currentTwinClassId`, `currentTwinId`), look up related data, and then fill the search object.

## Existing implementations

| Entity | Search table | Predicate table | Finder featurer | Sorter featurer | Extras |
|---|---|---|---|---|---|
| twin | `twin_search` | `twin_search_predicate` | TwinFinder (TYPE_27) | `twin_search_sort` table | alias + SearchDetector, permission_id, head_twin_search_id, TwinSearchExecutor (TYPE_57) |
| twin_class | `twin_class_search` | `twin_class_search_predicate` | ClassFinder (TYPE_39) | ClassSorter (TYPE_58) + force_sorting | |
| twin_class_field | `twin_class_field_search` | `twin_class_field_search_predicate` | FieldFinder (TYPE_32) | FieldSorter (TYPE_40) + force_sorting | context params |
| user | `user_search` | `user_search_predicate` | UserFinder (TYPE_43) | UserSorter (TYPE_42) + force_sorting | |
| data_list_option | `data_list_option_search` | `data_list_option_search_predicate` | DataListOptionFinder (TYPE_51) | DataListOptionSorter (TYPE_52) + force_sorting | |
| twin_comment | `twin_comment_search` | `twin_comment_search_predicate` | CommentFinder (TYPE_59) | CommentSorter (TYPE_60) + force_sorting | |
| twin_status | `twin_status_search` | `twin_status_search_predicate` | TwinStatusFinder (TYPE_61) | TwinStatusSorter (TYPE_62) + force_sorting | |
| worklog | `worklog_search` | `worklog_search_predicate` | WorklogFinder (TYPE_12) | WorklogSorter (TYPE_14) + force_sorting | reuses freed low type slots (12 vacant, 14 ex WidgetAccessor) |

Each table set seeds one system row — the **UNLIMITED** configured search (`domain_id = null`, ids `00000000-0000-0000-0014-000000000001..008`, see `SystemIds`). `UNLIMITED` means "no configured search": the service skips predicate loading and runs the narrow filter directly.

## Data model

### `<entity>_search` (the configured search header)

```sql
create table twin_class_field_search (
    id         uuid primary key,
    domain_id  uuid references domain (id) on delete cascade,  -- null = system-wide
    name       varchar not null,
    -- sorter block:
    force_sorting            boolean not null default false,
    field_sorter_featurer_id integer not null references featurer (id),
    field_sorter_params      hstore
);
```

`twin_search` deviates on purpose (see "Accepted differences"): extra `permission_id`, `twin_search_alias_id`, `head_twin_search_id`, `twin_search_executor_featurer_id` + params, and a separate `twin_search_sort` table instead of the sorter block. Its `domain_id` is nullable with NULL meaning a global (system) search, readable cross-domain (V1.4.395.02) — unlike the other tables, where NULL is allowed too but most rows are domain-owned.

### `<entity>_search_predicate` (one finder call per row)

```sql
create table twin_class_field_search_predicate (
    id                       uuid primary key,
    twin_class_field_search_id uuid references twin_class_field_search (id) on delete cascade,
    field_finder_featurer_id integer not null references featurer (id) on delete restrict,
    field_finder_params      hstore default ''::hstore
);
```

Predicate rows are always loaded in bulk by `findBy<Search>Id(...)` and executed in a loop (all predicates AND-accumulate into one search object).

### JPA entities

- Header entity (`TwinClassFieldSearchEntity`): flat `@Id` + columns, hstore via `@Type(PostgreSQLHStoreType.class)` → `HashMap<String,String>`. Implements `ConfiguredSearch` (`getSorterFeaturerId`/`getSorterParams` delegate to the entity-specific sorter columns).
- Predicate entity: same + a lazy `@ManyToOne` back-reference to the header marked `@Deprecated // for specification only` (SpecOnly pattern) plus a `@Transient` header field loaded on demand. Implements `ConfiguredSearchPredicate` (`getFinderFeaturerId`/`getFinderParams` delegates).
- Domain search object (`TwinClassFieldSearch`): implements `ConfiguredSearchHolder<<X>SearchEntity>` — Lombok chained accessors satisfy it; the configured search header travels inside the search object as `configuredSearch`, and the `emptySearch` flag lets a finder short-circuit the flow to an empty page.

## Featurer contracts

All configured-search finders and sorters extend two generic base classes (`org.twins.core.featurer.search`):

```java
public abstract class SearchFinder<S> extends FeaturerTwins {
    public void concatSearch(HashMap<String, String> finderParams, S search, Map<String,String> namedParamsMap)       // extracts params, delegates
    protected abstract void concatSearch(Properties properties, S search, Map<String, String> namedParamsMap);      // implement this
}

public abstract class SearchSorter<E> extends FeaturerTwins {
    public Function<Specification<E>, Specification<E>> createSort(HashMap<String, String> sorterParams)              // extracts params, delegates
    public abstract Function<Specification<E>, Specification<E>> createSort(Properties properties);                   // implement this
}
```

Concrete finder/sorter featurer types are thin subclasses pinning the generic parameter and the `@FeaturerType` annotation (e.g. `FieldFinder extends SearchFinder<TwinClassFieldSearch>`, `FieldSorter extends SearchSorter<TwinClassFieldEntity>`). A new configured search only adds two such subclasses — no boilerplate.

`namedParamsMap` carries runtime context from the caller (e.g. `FieldFinder.PARAM_CURRENT_TWIN_CLASS_ID`, `PARAM_CURRENT_TWIN_ID` — faces pass them when rendering).

The sorter is applied when `force_sorting = true` **or** the client did not request a sort (neither request-body `sorts` nor the pagination query sort). The sort function wraps the filter specification; `pagination.setSort(null)` is then cleared so the two sort sources do not conflict.

If the sorter does not apply (no sorter configured, it returned `null`, and the client did not request a sort), the configured pipeline falls back to the **entity default sort** — the base service's `createDefaultSortSpecification` builds it from the free-search service's `defaultSortField()` (ASC); a `null` default sort field keeps no ORDER BY. This keeps offset pagination deterministic. The sort precedence is: **client sorts (body `sorts`) > configured sorter (unless force_sorting) > pagination query sort > entity default**, uniform with the free pipeline.

Not covered by the base classes: `TwinSorter` (TYPE_41) sorts twins by a *field value* (`createSort(params, twinClassFieldEntity, direction)`) — a different contract, not a configured-search sorter.

## Execution flow

The flow is owned by the **config service** (`<X>SearchConfigService`), so the plain `<X>SearchService` stays free-search only and new configured searches never touch it. All five non-twin implementations extend the common base `org.twins.core.service.ConfiguredSearchService<S, P, R, E, SF, GF>` (SF = the entity sort field type, which types the client sorts map; GF = the entity group field type, which types the /group endpoints), which implements the flow once as a template method `findConfigured(searchId, namedParamsMap, narrowSearch, pagination)` over small per-entity hooks (twin runs the same base flow in `TwinSearchConfigService` plus a second, executor-based pipeline — see "Accepted differences"):

1. **UNLIMITED short-circuit** — `search(narrowSearch, pagination)` directly.
2. **Load header** via `findEntitySafe(searchId)` on the config service itself — a plain `EntitySecureFindServiceImpl` doing the domain check (`checkDomainAccessDenied(entity.getDomainId(), ...)`; `domain_id = null` passes for everyone).
3. **Load predicates** in one query (`findBy<Search>Id`).
4. **Accumulate**: `mainSearch = entitySearchService().newSearch()`; for each predicate resolve the finder featurer and call `concatSearch(params, mainSearch, namedParamsMap)`.
5. **Narrow**: `narrowSearch(mainSearch, narrowSearch)` in the base — intersects the configured search with the client filter (see below).
6. **Remember the header**: `mainSearch.setConfiguredSearch(searchEntity)` — the header travels inside the domain search so the sort step can reach it later.
7. **Empty-search short-circuit**: if a finder marked `mainSearch.setEmptySearch(true)` (it detected an impossible condition, e.g. `FieldFinderStub`), return an empty page without hitting the DB.
8. **Sort**: if `forceSorting` or the client did not request a sort → run the sorter featurer (for twin: `twin_search_sort` rows or TwinSearchExecutor); client-requested body sorts are applied when present (they beat a non-forced sorter); the entity default sort is the final fallback.
9. Run the default execution: filter specification + sort wrapper + page fetch via the entity repository (base `runConfiguredSearch`; for twin: TwinSearchExecutor pipeline).

Twin adds one level of indirection: the header selects a `TwinSearchExecutor` featurer (default ID_5701) that performs steps 4–8, enabling alternative execution strategies (e.g. id-only queries, count-only, recursion-guarded subsearches). This executor pipeline (`TwinSearchConfigService.findTwins(searchId | TwinSearchEntity, ...)`, `toBasicSearch`/`resolveSorts`, the head-search-aware `findConfiguredIds` override, `getSearchById`) is separate from the base `findConfigured` flow: it supports `head_twin_search_id` and concat executors, takes sorts as an explicit ordered `Map<TwinSort, SortDirection>` (iteration order = ORDER BY precedence), and its entry by id resolves the header via `findEntitySafe` (the domain read check applies). The capped id lookup itself lives in the base as `ConfiguredSearchService.findConfiguredIds` (predicate-only expansion over the generic `EntitySearchService.searchIds`); twin overrides it to route the expansion through `toBasicSearch`, so a saved search with a head search keeps its head restriction when used as a subquery source.

## Narrow semantics

Narrowing is a **restriction, never an extension** — the client can only shrink the configured search's result set. The base `ConfiguredSearchService.narrowSearch(mainSearch, narrowSearch)` (null-safe) narrows every field annotated with **`@SearchFilter`** — fields are scanned once per search class (walk the class hierarchy) and cached in a static map inside the base service. The annotation carries an `exclude` flag for NOT-semantics fields (`...ExcludeList`, `...NotLikeList`, `...ExcludeMap`, `...NoAnyOfList`, `...NoAllOfList`): intersecting exclusions would silently drop some of them and widen the result, so exclude fields narrow by **union** instead:

- `Set` fields: `SetUtils.narrowSet(..., exclude)` — intersect for include fields (empty main = take narrow, i.e. main was "no restriction"; an empty intersection keeps main — a narrowing conflict never produces an empty result), union for `exclude = true` fields.
- `Ternary` fields: `TernaryUtils.narrow`.
- `Map<UUID,Boolean>` fields: include maps narrow flag-wise via `MapUtils.narrowMapOfBooleans(..., Boolean.TRUE)`; `exclude = true` maps (`twinClassIdExcludeMap`) union the keys via `MapUtils.narrowExcludeMapOfBooleans` — a dropped key would silently drop its exclusion, and on a colliding key the wider scope wins (`true` = exclude with the extends hierarchy).
- `Map<UUID,Set<UUID>>` link maps: the mode is derived from the field name (`AnyOf`/`AllOf`, fail-fast otherwise) plus the `exclude` flag:

  | mode | keys | colliding values |
  |---|---|---|
  | `AnyOf` (OR-ed keys) | narrow-only keys dropped (a new OR alternative would extend) | intersect |
  | `AllOf` (AND-ed keys) | narrow-only keys added (one more AND-ed predicate restricts) | intersect |
  | `NoAnyOf` (exclude, OR-ed keys) | narrow-only keys dropped | union; an empty set is a wildcard ("no such link at all") — the strongest exclusion, it wins |
  | `NoAllOf` (exclude, AND-ed keys) | narrow-only keys added | union, wildcard wins |

  Main-only keys always survive — a narrow must never drop a configured restriction.
- Range fields (`DataTimeRange` — twin `createdAt`, comment `createdAt`/`updatedAt`, worklog `changedAt`; `DateRange` — worklog `loggedAt`; `IntegerRange` — twin class `twinCounterRange`, worklog `minutesSpent`; `LongRange` — twin class field `orderRange`): intersection (latest `from` / earliest `to` via `DateUtils.narrowDataTimeRange` / `RangeUtils.narrowDateRange` / `narrowIntegerRange` / `narrowLongRange`; disjoint ranges keep main, the same soft-conflict convention as `narrowSet`).
- `TwinFieldFilter` fields (twin `fieldsFilter`): narrow clauses are appended — CNF, AND over OR-clauses, so appending is a pure restriction.
- Anything the scan cannot express: override `narrowSearchSpecific(mainSearch, narrowSearch)` in the config service (e.g. `UserSearchConfigService` narrows `childTwinSearches` there). Twin needs no hook — all its filter fields are annotated.

Adopted values are always **copied**, never taken by reference: the narrow object is reused downstream (main + head + concat children of the twin executor pipeline) and mutable filters pass through mutators (e.g. `detectSystemClassSearchCheck` adds exclude entries in place) — adoption by reference would let one branch pollute the shared narrow.

The twin executor pipeline narrows through the same scan: `TwinSearchConfigService.narrowTwinSearch` calls the base `narrowSearchFields` hook directly, because it also serves head searches, whose type is `TwinSearch` rather than `BasicSearch`.

Fields of unsupported types (hierarchy objects, composite lists like `spaceRoleUsersList`) are skipped with a scan-time **WARN** — a narrowing skip resurfaces as an FE-visible "filter ignored" bug, so it must stay loud. A `Map` whose value type resolves to neither `Set` nor `Boolean` (or cannot be resolved at all) **fails the scan** — the legacy silent fallback to Boolean semantics resurfaced as a `ClassCastException` mid-request. Both checks run once per class at first use; a broken field fails every configured search of that entity until fixed.

## REST API pattern

Per entity, in the existing search controller. The full taxonomy (see `api_counting_architecture.md` for the count/group semantics):

```
POST /private/<entity>/search/v1|v2            — free search (full DTO body); sortable
POST /private/<entity>/search/{searchId}/v1    — configured search; sortable
POST /private/<entity>/count/v1                — total count by free search criteria; NOT sortable
POST /private/<entity>/count/{searchId}/v1     — total count by configured search; NOT sortable
POST /private/<entity>/group/v1                — grouped counts by free search criteria; sortable (GroupSort)
POST /private/<entity>/group/{searchId}/v1     — grouped counts by configured search; sortable (GroupSort)
```

`/count/{searchId}` delegates to the base `ConfiguredSearchService.countConfigured` (filter specification only — the configured sorter is meaningless for a scalar). `/group/{searchId}` delegates to `groupConfigured`: predicates + narrow expand the same way as a configured search, but the configured **sorter featurer is not applied** (it is row-level); only the client `GroupSort` (`VALUE`/`COUNT`) + `SortDirection` pair orders the aggregation. `/count` and `/group` are siblings of `/search` — never nested under it; twin's batch counters (`/private/twin/search/count/v1`, `/private/twin/search_by_alias/count/v1`) are legacy exceptions, not a pattern to copy.

Configured-search request DTO (`TwinClassFieldSearchConfiguredRqDTOv1` style) — the shared base `SearchConfiguredRqDTOv1` (in `org.twins.core.dto.rest`) carries `params`:

```java
public class XSearchConfiguredRqDTOv1 extends SearchConfiguredRqDTOv1 {
    public XSearchDTOv1 narrow;          // client-side narrowing (same DTO as free search)
}
```

Every configured request DTO also carries an optional client-side `sorts` list (`@Valid @Size(max = 2)`, list order defines precedence). All sort DTOs extend the shared `SortDTOv1` base (`sortDirection`); each subclass pins its own sort field: twin uses `TwinSortDTOv1.twinClassFieldId`, the others use their entity `XSortField` enum (`CommentSortDTOv1`, `TwinClassSortDTOv1`, `TwinClassFieldSortDTOv1`, `DataListOptionSortDTOv1`, `UserSortDTOv1`). The controller converts the list into an ordered sortField→direction LinkedHashMap (a `SortDTOReverseMapper` subclass) and passes it to `findConfigured(searchId, params, narrow, clientSorts, pagination)`; the base `ConfiguredSearchService` applies it via the free-search service's `createSortSpecification` (Specification-based, never Pageable sort) with the precedence stated above. Twin is the exception in shape, not in support: its REST endpoints route through `TwinSearchConfigService` (executor pipeline), where client sorts travel as an explicit `List<TwinSort>` parameter on the `TwinSearchExecutor` contract (`execute`/`doExecute`/`executeChild`) and the precedence client sorts > configured sort kit (`twin_search_sort`) is resolved by `TwinSearchConfigService.resolveSorts`. Twin search objects are sort-free on purpose (`BasicSearch` also drives count queries, where ORDER BY is meaningless): the free-search and UNLIMITED endpoints pass converted sorts as an explicit execution parameter, never inside the search object. The map form (keys = twinClassFieldId) works on the `TwinSearchConfigService` configured pipeline and on the free-search v4 endpoint (`TwinSearchService.search`).

Response is identical to free search (paged entity list + relatedObjects). Controllers are `@ProtectedBy` entity permissions; configured-search read access is domain-checked in the config service.

## Consumers

- **Faces** store a FK to a configured search: `face_tc001_option.twin_class_field_search_id`, `face_tc001_option.twin_class_search_id`, `face_wt006.twin_class_field_search_id`, `face_wt010.twin_class_search_id`, `face_wt001.twin_search_id`. Face services call `findConfigured(searchId, contextParams, null, FRIENDLY)` directly (e.g. `FaceWT006Service`).
- **twin_search aliases** (`twin_search_alias` + SearchDetector featurer) let a client reference a configured search by a stable alias and resolve 1..N searches at runtime. `TwinSearchAliasService` (an `EntitySecureFindServiceImpl` over the alias table) is the dispatcher: it detects the searches behind the alias, then hands execution to `TwinSearchConfigService` (single detected search — the executor pipeline; batch counts likewise) or merges several detected searches in memory via `TwinSearchService` (per-search sorting is not resolved on the merged path).
- Permission system: `twin_search.permission_id` gates a configured search itself.

## Lifecycle / CRUD

Every configured-search table has the full management API (built by `docs/flow/api_create_flow.md`, without Group): **create, update, delete, view, search, count, duplicate, export SQL**. It is what the admin UI and the MCP server use; Flyway migrations stay the way to ship system (`domain_id IS NULL`) rows.

| Table | API entity (URL = `/private/<snake_case>/...`) | CRUD service | Permission family |
|---|---|---|---|
| `twin_search` | `TwinSearchConfig` | `TwinSearchConfigService` | `TWIN_SEARCH_CONFIG_*` |
| `twin_search_predicate` | `TwinSearchPredicate` | `TwinSearchPredicateService` | `TWIN_SEARCH_CONFIG_*` |
| `twin_search_sort` | `TwinSearchSort` | `TwinSearchSortService` | `TWIN_SEARCH_CONFIG_*` |
| `twin_search_alias` | `TwinSearchAlias` | `TwinSearchAliasService` | `TWIN_SEARCH_ALIAS_*` |
| `twin_class_search` (+ `_predicate`) | `TwinClassSearchConfig`, `TwinClassSearchPredicate` | `TwinClassSearchConfigService`, `TwinClassSearchPredicateService` | `TWIN_CLASS_SEARCH_CONFIG_*` |
| `twin_class_field_search` (+ `_predicate`) | `TwinClassFieldSearchConfig`, `TwinClassFieldSearchPredicate` | `TwinClassFieldSearchConfigService`, `TwinClassFieldSearchPredicateService` | `TWIN_CLASS_FIELD_SEARCH_CONFIG_*` |
| `user_search` (+ `_predicate`) | `UserSearchConfig`, `UserSearchPredicate` | `UserSearchConfigService`, `UserSearchPredicateService` | `USER_SEARCH_CONFIG_*` |
| `data_list_option_search` (+ `_predicate`) | `DataListOptionSearchConfig`, `DataListOptionSearchPredicate` | `DataListOptionSearchConfigService`, `DataListOptionSearchPredicateService` | `DATA_LIST_OPTION_SEARCH_CONFIG_*` |
| `twin_comment_search` (+ `_predicate`) | `CommentSearchConfig`, `CommentSearchPredicate` | `CommentSearchConfigService`, `CommentSearchPredicateService` | `COMMENT_SEARCH_CONFIG_*` |
| `twin_status_search` (+ `_predicate`) | `TwinStatusSearchConfig`, `TwinStatusSearchPredicate` | `TwinStatusSearchConfigService`, `TwinStatusSearchPredicateService` | `TWIN_STATUS_SEARCH_CONFIG_*` |
| `worklog_search` (+ `_predicate`) | `WorklogSearchConfig`, `WorklogSearchPredicate` | `WorklogSearchConfigService`, `WorklogSearchPredicateService` | `WORKLOG_SEARCH_CONFIG_*` |

Naming: the header API entity is `<X>SearchConfig`, not `<X>Search`, because `<X>SearchDTOv1` / `<X>SearchController` already belong to the free search. Per entity there are `<Api>SearchService` (management search/count, `Void` group field), `<Api>DuplicateService` and `<Api>ExportService`; domain objects live in `org.twins.core.domain.searchconfig`.

Rules the services enforce:

* **Header CRUD lives in the `*SearchConfigService`** (it is the secure-find service of the header), next to the execution path.
* **Domain**: a new header / alias always gets the current domain. Reads see the own domain plus system rows; predicates and sorts have no domain of their own and follow their header.
* **System rows are read-only**: update / delete of a `domain_id IS NULL` header or alias, and any write to its predicates / sorts, fails with `CONFIGURED_SEARCH_UPDATE_RESTRICTED` (11607). Duplicating a system search is allowed — the copy is an ordinary search of the current domain.
* **Featurers** are validated against the family's finder / sorter type (`checkValid`) and params are normalized (`prepareForStore`) on create and on every update — also a params-only update (`updateEntityFeaturerFieldStrict`). Switching the featurer without sending params means "no params".
* **References** are checked before saving: head search, alias and permission of a twin search, twin class field of a sort row.
* **Parent is immutable**: a predicate / sort cannot be moved to another search by update; duplicate it into the other search instead (`new<Header>Id`).
* **Delete** of a header removes its predicates (and sorts) first — the FK is not `ON DELETE CASCADE` in every table. A header or alias that is still referenced (face counters, widgets, another search's head, ...) is not deleted: the request fails with `ENTITY_IN_USE` (11609). An alias referenced by a twin search fails with `TWIN_SEARCH_ALIAS_ALREADY_IN_USE` (11608); the same code reports a taken alias key, also when it repeats inside one batch.
* **Duplicate** of a header copies predicates (and sorts) by default (`duplicatePredicates` / `duplicateSorts`); `twin_search.twin_search_alias_id` is deliberately not copied, otherwise the alias would start resolving to both searches. One request may ask for one copy per original (and target parent); a repeated original is rejected.
* **Export** of a header writes FK-safe SQL: aliases (twin only) → header → predicates → sorts, each part switchable by an `include*` flag. Head searches (`head_twin_search_id`) of the exported twin searches are always added, heads first, so the script applies to a database that does not have them yet.

DTO field names are uniform across families (`sorterFeaturerId` / `sorterParams` on headers, `searchId` + `finderFeaturerId` / `finderParams` on predicates); the twin family keeps its own extra fields. `TwinClassFieldSearchConfigDTOv1` / `TwinClassFieldSearchPredicateDTOv1` additionally keep the older `fieldSorter*` / `fieldFinder*` / `predicates` fields (deprecated) because they are already rendered as related objects.

## Accepted differences (twin is the heavyweight variant)

1. `twin_search.domain_id` is nullable and was backfilled as NULL (global, cross-domain readable); access is additionally gated by `permission_id`. Domain-level backfill of real domain ids is owned by domain migrations, not the engine.
2. twin sorting lives in a separate `twin_search_sort` table (multi-field sort by twin class fields); the embedded sorter block used by other configured searches was dropped from `twin_search` in `V1.3.431.01`.
3. twin configured searches support aliases, a head-search composition, and a pluggable executor.
4. user: no longer a custom execution path. The childTwinSearches subquery weaving lives in `UserSearchService.createFilterSpecification` (the standard filter hook), so the configured/free/count pipelines run unchanged — including counts, which previously skipped the child twin filters silently. With the custom `findUsers` went its two historical quirks: the childTwinSearches branch no longer skips the configured sorter, and the base default-sort fallback (name ASC) now fires when nothing else sorted the query. The free user search endpoint behaves like every other free search: the pagination query sort is ignored and the entity default (name ASC) applies instead of the old createdAt query-sort default.
5. twin search is split into three services. `TwinSearchService` (ex `TwinSearchService` + `TwinSearchServiceV2`) is free-search only: the standard `EntitySearchService` heir (filter/sort/group contracts; plain `count`/`exists`/`countBatch` are inherited) whose paged free search is the standard base `search(S, pagination, Map)` pipeline — twin specifics are the `prepareSearch` hook (the upfront DBU system-class check), the CREATED_AT DESC entity default, `TwinSort` sort keys (twinClassFieldId + metadata batch-filled by `preloadSortFields`; keys compare by field id only, so the metadata can be attached to an already inserted key), the id tie-breaker from the base and the `pageable` seam (offset-based, so concat executor child windows with unaligned offsets fit the same funnel). The only extra execution is the temporal multi-search in-memory merge. `TwinSearchConfigService` (ex `TwinSearchServiceV3`) owns everything saved-search: the `ConfiguredSearchService`-based `findConfigured`/`countConfigured` pipeline AND the `TwinSearchExecutor` pipeline (`findTwins(searchId | TwinSearchEntity, ...)`, `toBasicSearch`/`resolveSorts`, the head-search-aware `findConfiguredIds` override, `getSearchById`), delegating free executions to `TwinSearchService` via `entitySearchService()`. `TwinSearchAliasService` owns aliases (`twin_search_alias` + SearchDetector) and dispatches alias executions into the other two.

## Unified in the 2026-11 consistency pass

- All finders accept `namedParamsMap` and share the `SearchFinder<S>` base class (ClassFinder gained named params; TwinFinder now takes `HashMap<String,String>` params instead of the whole predicate entity, and its `concat` was renamed to `concatSearch`).
- All sorters share the `SearchSorter<E>` base class.
- All non-twin configured searches have the sorter block (`force_sorting` + `<entity>_sorter_featurer_id` + `<entity>_sorter_params`); `twin_class_search` got `ClassSorter` (TYPE_58).
- `force_sorting` is the `Boolean` wrapper everywhere (entity convention).
- All search/predicate entities carry `@FieldNameConstants`.
- Domain search objects carry the configured search header as `configuredSearch`.

## Recipe: add configured search for a new entity

Checklist per entity `<X>` (existing free-search service `<X>SearchService extends EntitySearchService` is a prerequisite):

1. **Migration** (`db/migration_backlog/`):
   - `create table <x>_search (id, domain_id, name, force_sorting, <x>_sorter_featurer_id, <x>_sorter_params)`;
   - `create table <x>_search_predicate (id, <x>_search_id → cascade, <x>_finder_featurer_id → restrict, <x>_finder_params hstore)`;
   - indexes on `<x>_search_id` and both featurer columns (and `domain_id`);
   - insert featurer_type rows (`<X>Finder`, `<X>Sorter`) and stub featurers;
   - insert the UNLIMITED row (`domain_id = null`), register its UUID in `SystemIds`.
2. **DAO**: `<X>SearchEntity` (implements `ConfiguredSearch` — two delegate getters for the sorter columns), `<X>SearchPredicateEntity` (implements `ConfiguredSearchPredicate`; SpecOnly back-reference, `@FieldNameConstants`), two `CrudRepository` interfaces with `findBy<X>SearchId`.
3. **Featurers**: thin subclasses `<X>Finder extends SearchFinder<<X>Search>` and `<X>Sorter extends SearchSorter<<X>Entity>` with the `@FeaturerType` annotation, plus at least one stub implementation each.
4. **Domain search**: add `<X>SearchEntity configuredSearch` and `boolean emptySearch` fields to `<X>Search`, `implements ConfiguredSearchHolder<<X>SearchEntity>`, and annotate every narrowable filter field with `@SearchFilter` — with `exclude = true` for NOT-semantics fields (exclusion lists/maps, `NotLike`, `NoAnyOf`/`NoAllOf` link maps), so they narrow by union instead of intersection.
5. **Config service**: `<X>SearchConfigService extends ConfiguredSearchService<<X>SearchEntity, <X>SearchPredicateEntity, <X>Search, <X>Entity, <X>SortField, <X>GroupField>>` — the whole flow comes from the base (`findConfigured` + default `runConfiguredSearch`); implement the hooks: the 4 `EntitySecureFindServiceImpl` overrides (`isEntityReadDenied` = domain check), `unlimitedSearchId()`, `entitySearchService()` (return the `<X>SearchService` — mandatory; the base takes `newSearch()`, `createFilterSpecification()`, `createSortSpecification()` and the default sort fallback from it), `loadPredicates()`, `finderClass()`, `sorterClass()`, `searchExecutor()` (the entity repository). `runFreeSearch()` defaults to `<X>SearchService.search` and `runConfiguredSearch()` to filter spec + sorter + page fetch — override either only for a non-standard execution shape; entity-specific filter extras (subqueries, cross-entity conditions) belong in `<X>SearchService.createFilterSpecification` instead (see how `UserSearchService` weaves childTwinSearches there), and `narrowSearchSpecific()` only for narrowing the generic `@SearchFilter` scan cannot express. `authService`/`featurerService` are inherited from the base.
6. **Search service**: untouched — no configured-search code there.
7. **DTO + mapper**: `<X>SearchConfiguredRqDTOv1 extends SearchConfiguredRqDTOv1 { narrow }` (`params` comes from the shared base); reuse the existing free-search DTO for `narrow` and its reverse mapper.
8. **Controller**: `POST /private/<x>/search/{searchId}/v1` in the existing search controller, calling `<x>SearchConfigService.findConfigured(searchId, request.getParams(), narrow, pagination)`, mirroring the free-search endpoint's mapper context and response DTO. Add `POST /private/<x>/count/{searchId}/v1` (→ `countConfigured`) on the count controller; if the entity has a Group API, also `POST /private/<x>/group/{searchId}/v1` (→ `groupConfigured`) on the group controller.
9. **Management API**: create/update/delete/view/search/count/duplicate/export for `<X>SearchConfig` and `<X>SearchPredicate` by `docs/flow/api_create_flow.md`, copying an existing family (see "Lifecycle / CRUD"); add the `<X>_SEARCH_CONFIG_*` permissions.
10. **Consumers** (optional): add `<x>_search_id` FK columns to faces/permissions/factories that should reference configured searches.

Recommended baseline to copy: **data_list_option** (newest, cleanest) or **twin_class_field**. Copy twin only when you need aliases/executor/permissions — it is deliberately the heavyweight variant.

### Candidate entities (already have a free-search service)

twinflow, twinflow_transition, link, permission, permission_schema, space_role, user_group, data_list, factory, attachment, history, scheduler_log, notification, featurer (admin).
