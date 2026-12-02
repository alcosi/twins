# Architecture: Count and Group APIs for Search

**Date:** 2026-06-01 (updated 2026-12-01 — TWINS-956: group sorting/pagination moved to SQL, scalar count fast-path)
**Status:** Done
**Context:** TWINS-831 — count API alongside every search API

---

## Endpoint taxonomy

Every searchable entity may expose up to six list-producing endpoints. The rule set is uniform across domains:

| Endpoint | Purpose | Client sort |
|---|---|---|
| `POST /private/{entity}/search/v1` | Free search (full criteria DTO) | yes — entity sort fields |
| `POST /private/{entity}/search/{searchId}/v1` | Configured search | yes — client sorts + configured sorter |
| `POST /private/{entity}/count/v1` | **Total** count by free search criteria | no — single scalar |
| `POST /private/{entity}/count/{searchId}/v1` | **Total** count by configured search | no — single scalar |
| `POST /private/{entity}/group/v1` | **Grouped** counts by free search criteria | yes — shared `GroupSort` enum |
| `POST /private/{entity}/group/{searchId}/v1` | **Grouped** counts by configured search | yes — shared `GroupSort` enum (configured sorter NOT applied) |

Naming rules:

1. **`/count` returns one number** — the total number of records matching the filter. No `groupFields`, no pagination, no sort (sorting a scalar is meaningless).
2. **`/group` returns rows** — one row per group (`groupFields` values + `count`), paginated and sortable. Grouped counting is an aggregation API, so it lives under the `/group` segment, not `/count`.
3. **`/count` and `/group` are siblings of `/search`** — never nested under it (`/private/{entity}/search/count/v1` is a legacy anti-pattern, do not introduce it).
4. Legacy exceptions (kept for backward compatibility, do not copy): `POST /private/twin/search/count/v1` and `POST /private/twin/search_by_alias/count/v1` — twin **batch** total counts (map of frontendId/alias → count). They predate this taxonomy.
5. A **Group API is created only for entities that have low-cardinality groupable fields** (UUID references, enums, booleans, status ids). If there is nothing meaningful to group by, the entity gets no `/group` endpoints at all (see "Critical rules"). `/count` has no such restriction — any entity with a search may expose a total count.
6. A `/group/{searchId}` or `/count/{searchId}` variant exists only for entities that have a configured search (see `configured_search_architecture.md`).

---

## Context

Each search API may be paired with a **Group API** that calculates the number of records grouped by one or more grouping attributes. For example: how many users are in each business account, how many records exist per creation date, etc. Search criteria (`SearchDTO`) are reused from the search API — sort fields remain in `SearchRqDTO` and are not part of `SearchDTO`.

---

## Decision

### Principle

The **Group API** accepts the **same SearchDTO** (search criteria) + **Set<enum> groupFields** (grouping fields) + an optional **sort** (`GroupSort` — group row ordering). The result is an array of `{Entity}GroupDTOv1[]`, where each element extends the base `GroupDTOv1` (provides `count`) and explicitly declares only the groupable fields for the domain.

The **Count API** accepts the **same SearchDTO** only and returns a single `count` number.

### Why enum for groupFields

* Similar to sortField — compile-time whitelist, Swagger displays a dropdown
* Enum in `enums.sort` — reuse the same package
* Only direct entity fields (without JOIN) — simplifies `GROUP BY`

### Why dedicated GroupDTO with explicit fields (not inheritance from DTOv1)

* Base `GroupDTOv1` provides only the `count` field — clean and minimal
* Each domain group DTO extends `GroupDTOv1` and **explicitly declares** groupable fields as `UUID` / enum / etc.
* No partial population: only the requested group fields are present in the response, everything else simply doesn't exist in the DTO
* Schema is explicit and stable — client sees exactly what fields are possible, no surprise `null`s from unrelated entity fields
* `@RelatedObject` annotations on fields enable related-object enrichment (e.g., resolve `userId` → user details)

### Why SearchDTO is reused

* Search criteria are identical for search, count and group
* Sort fields remain in `SearchRqDTO` — `SearchDTO` is clean and suitable for count/group
* Backward compatibility: changes to search criteria are automatically applied to count and group

### Group row sorting

`/group` is the only aggregation endpoint with sortable output. A group row displayed to the client consists of exactly two things: the **group value(s)** and the **count**. The sort key is therefore a single shared enum (in `enums.sort`, no per-entity variants), and the direction is passed separately — the standard `SortDirection` enum (ASC/DESC), exactly as in the search API:

```java
public enum GroupSort {
    VALUE,    // by group field values (each requested groupField, in order)
    COUNT     // by count, tie-break: values ASC
}
```

* One sort key per request (`sort` field, not a list) + separate `sortDirection` — the client sorts one displayed column at a time.
* `VALUE` sorts by the requested group fields themselves, so it is always valid for any `groupFields` set — no "sort key must be grouped" validation is needed.
* Defaults: `sort` absent → `COUNT`; `sortDirection` absent → `DESC` (biggest groups first). The values-ASC tie-break keeps pagination deterministic (group rows are unique by value combination).
* For `/group/{searchId}` the configured-search **sorter featurer is not applied** — it is a row-level sorter and cannot order an aggregation. Only the client `GroupSort` + `SortDirection` applies.
* **Sorting is done in SQL, not in Java.** `COUNT` orders by the count aggregate; `VALUE` orders by the values the client actually displays (related entity names, i18n translations), while raw group columns hold ids / i18n keys — so display-aware ordering is provided per domain by overriding `EntitySearchService.createGroupSortFieldSpecification(GF field, SortDirection direction)` with the grouped variants of the search-sort helpers (`CommonSpecification.toSortSpecificationGrouped` / `I18nSpecification.toSortSpecificationGroupedDirect`). A null spec (the default) orders by the raw group column — correct for enums/booleans/numbers/dates/strings and deterministic (but not display-aware) for UUIDs. Pagination is SQL LIMIT/OFFSET; the total group count is fetched by a second lightweight query (Criteria API cannot nest a grouped subquery in a COUNT). Overrides must only use to-one joins (a to-many join would inflate COUNT), and the grouped helpers append their sort expression to GROUP BY as well — SQL requires ORDER BY expressions of a grouped query to be grouping expressions or aggregates, and functional dependency (e.g. an i18n name determined by its holder id + locale) keeps group cardinality unchanged.

---

## Components

### 1. Enum for Grouping

```java
package org.twins.core.enums.sort;

public enum DomainBusinessAccountUserGroupField {
    userId,
    businessAccountId
}
```

Simple enum without fieldPath — only direct entity fields (without JOIN).

### 1a. Shared Enum for Group Sorting

```java
package org.twins.core.enums.sort;

public enum GroupSort {
    VALUE,
    COUNT
}
```

One enum for all domains — a group row has only two sortable columns (value, count), so no per-entity sort enum is needed. The direction is NOT part of this enum: it is passed as a separate `sortDirection` field using the standard `SortDirection` enum (ASC/DESC), same as the search API.

### 2. Group Request DTO

```java
// DomainBusinessAccountUserGroupRqDTOv1.java
@Schema(name = "DomainBusinessAccountUserGroupRqV1")
public class DomainBusinessAccountUserGroupRqDTOv1 extends Request {
    @Schema(description = "search params")
    public DomainBusinessAccountUserSearchDTOv1 search;

    @Schema(description = "Group by fields")
    public Set<DomainBusinessAccountUserGroupField> groupFields;

    @Schema(description = "Group row sort key. Default: COUNT")
    public GroupSort sort;

    @Schema(description = "Group row sort direction. Default: DESC")
    public SortDirection sortDirection;
}
```

* Reuses `DomainBusinessAccountUserSearchDTOv1` (search criteria without sort)
* `groupFields` — Set enum, Swagger displays a dropdown
* `sort` — optional shared `GroupSort` enum (`VALUE`/`COUNT`); Jackson rejects unknown values with 400
* `sortDirection` — optional standard `SortDirection` enum (`ASC`/`DESC`), same as the search API

The configured variant (`/group/{searchId}`) mirrors the configured search request:

```java
@Schema(name = "DomainBusinessAccountUserGroupConfiguredRqV1")
public class DomainBusinessAccountUserGroupConfiguredRqDTOv1 extends SearchConfiguredRqDTOv1 {
    public DomainBusinessAccountUserSearchDTOv1 narrow;
    public Set<DomainBusinessAccountUserGroupField> groupFields;
    public GroupSort sort;
    public SortDirection sortDirection;
}
```

### 2a. Count Request/Response DTO (total)

```java
// DomainBusinessAccountUserCountRqDTOv1.java — free total count
@Schema(name = "DomainBusinessAccountUserCountRqV1")
public class DomainBusinessAccountUserCountRqDTOv1 extends Request {
    @Schema(description = "search params")
    public DomainBusinessAccountUserSearchDTOv1 search;
}

// DomainBusinessAccountUserCountRsDTOv1.java — shared by /count and /count/{searchId}
@Schema(name = "DomainBusinessAccountUserCountRsV1")
public class DomainBusinessAccountUserCountRsDTOv1 extends Response {
    @Schema(description = "total records matching the search")
    public Long count;
}
```

No `groupFields`, no `sorts`, no pagination. The configured variant (`/count/{searchId}`) gets its own request DTO — do **not** reuse `{Entity}SearchConfiguredRqDTOv1` here: it advertises a `sorts` field that a scalar count would silently ignore, and the swagger contract must not offer sorting on a count endpoint:

```java
// DomainBusinessAccountUserCountConfiguredRqDTOv1.java — configured total count
@Schema(name = "DomainBusinessAccountUserCountConfiguredRqV1")
public class DomainBusinessAccountUserCountConfiguredRqDTOv1 extends SearchConfiguredRqDTOv1 {
    @Schema(description = "search narrow")
    public DomainBusinessAccountUserSearchDTOv1 narrow;
}
```

`params` comes from the shared `SearchConfiguredRqDTOv1` base; `narrow` is the only own field.

### 3. Base Group DTO

```java
// org.twins.core.dto.rest.GroupDTOv1
@Data
@Accessors(chain = true)
@Schema(name = "GroupDTOv1")
public class GroupDTOv1 {
    @Schema(description = "count of records in this group")
    public Long count;
}
```

Minimal base class with only the `count` field. Each domain group DTO extends it and declares its own groupable fields.

### 4. Domain Group DTO — Explicit Groupable Fields

```java
// DomainBusinessAccountUserGroupDTOv1.java
@Schema(name = "DomainBusinessAccountUserGroupV1")
public class DomainBusinessAccountUserGroupDTOv1 extends GroupDTOv1 {
    @Schema(description = "user id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = UserDTOv1.class, name = "user")
    public UUID userId;

    @Schema(description = "business account id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = BusinessAccountDTOv1.class, name = "businessAccount")
    public UUID businessAccountId;
}
```

Extends `GroupDTOv1` (not `DomainBusinessAccountUserDTOv1`). Each groupable field is declared explicitly — no inheritance from entity DTO. Only the fields requested in `groupFields` are populated; absent group fields remain `null`. `@RelatedObject` annotations allow the controller to enrich group values with related-object details.

### 5. Group Response DTO

```java
// DomainBusinessAccountUserGroupRsDTOv1.java
@Schema(name = "DomainBusinessAccountUserGroupRsV1")
public class DomainBusinessAccountUserGroupRsDTOv1 extends ResponseGroupDTOv1 {
    @Schema(description = "count results grouped by requested fields")
    public List<DomainBusinessAccountUserGroupDTOv1> groups;
}
```

Extends `ResponseGroupDTOv1` (which extends `ResponseRelatedObjectsDTOv1` and adds `PaginationDTOv1 pagination`) — enables related-object enrichment and pagination metadata.

### 6. Generic Result Wrapper

```java
// org.twins.core.domain.GroupResult
@Data
@Accessors(chain = true)
public class GroupResult<E, GF> {
    private E entity;           // partially populated — only group fields filled
    private Long count;
    private Set<GF> groupFields; // which group fields were requested — used by mapper for conditional loading
}
```

Typed alternative to raw `Object[]`. The `EntitySearchService` populates only group fields on the entity via `mapGroupedField()` and stores the requested `groupFields` set. The dedicated group mapper uses `groupFields` in `needLoad()` to conditionally load related objects only when the corresponding group field was actually requested.

### 7. Base Search Class — `EntitySearch<E>`

```java
// org.twins.core.domain.search.EntitySearch
public abstract class EntitySearch<E> {
}
```

Marker base class for all search objects. Each domain search object extends it, binding the entity type. Example:

```java
public class DomainBusinessAccountUserSearch extends EntitySearch<DomainBusinessAccountUserEntity> {
    private List<UUID> userIdList;
    private List<UUID> businessAccountIdList;
    // ... other filter fields
}
```

### 8. Abstract Service — `EntitySearchService<S, E, SF, GF>`

```java
// org.twins.core.service.EntitySearchService
public abstract class EntitySearchService<S extends EntitySearch<E>, E, SF, GF> {

    // Abstract methods — each domain implements these:

    JpaSpecificationExecutor<E> jpaSpecificationExecutor();   // repository
    S newSearch();                                            // empty search instance
    Class<E> entityClass();                                   // entity class for CriteriaQuery
    Specification<E> createFilterSpecification(S search, UUID domainId, Locale locale);
    Specification<E> createSortSpecification(SF sortField, SortDirection sortDirection, Locale locale);
    SF defaultSortField();                                    // fallback sort field
    String convertToEntityField(GF groupField);               // enum → entity field name
    void mapGroupedField(E entity, GF field, Object value);   // populate entity from row
    E newEntity();                                            // entity factory

    // Shared logic — provided by the base class:

    PaginationResult<E> search(S search, SimplePagination pagination, SF sortField, SortDirection sortDirection);
    Long count(S search);                                     // total count — backs /count
    List<GroupResult<E, GF>> groupByFields(S search, Set<GF> groupFields);
    PaginationResult<GroupResult<E, GF>> groupByFields(S search, Set<GF> groupFields, GroupSort sort, SortDirection direction, SimplePagination pagination);
}
```

Generic parameters:
- `S` — search type (extends `EntitySearch<E>`)
- `E` — JPA entity type
- `SF` — sort field enum type
- `GF` — group field enum type

The base class implements `search()`, `count()`, `groupByFields()`, and `groupByFields(paginated)` with all shared logic. The paginated overload pushes ordering (see "Group row sorting" above) and offset/limit into SQL via `GroupQueryExecutor` and fetches the total group count with a second lightweight query. Returns `PaginationResult` with `total`, `offset`, `limit`, and `list`. Concrete services only provide domain-specific mappings via abstract methods. This eliminates duplication across all search/count/group APIs.

### 9. `GroupQueryExecutor` — Grouped Count via Criteria API

```java
// org.twins.core.dao.specifications.GroupQueryExecutor
@Component
public class GroupQueryExecutor {
    @Autowired
    private EntityManager entityManager;

    // Ordered + paginated variant: SQL ORDER BY + LIMIT/OFFSET
    public <E> List<Object[]> executeGroupedCount(
            Class<E> entityClass,
            Specification<E> filterSpec,
            List<String> groupFieldNames,
            List<Specification<E>> valueOrderSpecs, // aligned with groupFieldNames; null entry = raw group column order
            GroupSort sort,
            SortDirection direction,
            SimplePagination pagination) {
        // SELECT field1, field2, ..., COUNT(*) FROM Entity GROUP BY field1, field2, ...
        // ORDER BY COUNT(*) dir [, value-expr dir ...]; LIMIT/OFFSET from pagination
    }

    // Same, but dimensions are GroupExpressionProviders (JOIN-backed: dynamic twin fields, links)
    public <E> List<Object[]> executeGroupedCountByProviders(
            Class<E> entityClass,
            Specification<E> filterSpec,
            List<GroupExpressionProvider<E>> groupProviders,
            List<Specification<E>> valueOrderSpecs,
            GroupSort sort,
            SortDirection direction,
            SimplePagination pagination) {
    }

    // Total group count for pagination metadata
    public <E> long countGroups(Class<E> entityClass, Specification<E> filterSpec, List<String> groupFieldNames) {
    }
    public <E> long countGroupsByProviders(Class<E> entityClass, Specification<E> filterSpec, List<GroupExpressionProvider<E>> groupProviders) {
    }
}
```

Uses `EntityManager` + Criteria API directly (instead of Spring Data `findAll` with `Specification`) to avoid `Specification` limitations with `GROUP BY` + `multiselect`. Ordering is SQL-based (never in Java): `COUNT` sorts by the count aggregate in the requested direction, with group values ASC as tie-breaker; `VALUE` sorts by per-field order specs from `EntitySearchService.createGroupSortFieldSpecification` (display-aware, e.g. i18n name) in the requested direction, falling back to the raw group expression for fields without a spec. Sort expressions that are not grouping expressions or aggregates are appended to GROUP BY by the grouped sort helpers (SQL requirement; functional dependency keeps group cardinality unchanged). Pagination is SQL LIMIT/OFFSET; the total group count is fetched separately via `countGroups*` — Criteria API cannot express `SELECT COUNT(*) FROM (grouped subquery)`, so the group rows themselves are counted (cheap at the conventional low cardinality).

### 10. Concrete Service — `DomainBusinessAccountUserSearchService`

```java
// DomainBusinessAccountUserSearchService.java
@Service
public class DomainBusinessAccountUserSearchService extends EntitySearchService
        <DomainBusinessAccountUserSearch, DomainBusinessAccountUserEntity,
         DomainBusinessAccountUserSortField, DomainBusinessAccountUserGroupField> {

    private final DomainBusinessAccountUserRepository domainBusinessAccountUserRepository;

    @Override public JpaSpecificationExecutor<DomainBusinessAccountUserEntity> jpaSpecificationExecutor() {
        return domainBusinessAccountUserRepository;
    }
    @Override public DomainBusinessAccountUserSearch newSearch() {
        return new DomainBusinessAccountUserSearch();
    }
    @Override protected DomainBusinessAccountUserEntity newEntity() {
        return new DomainBusinessAccountUserEntity();
    }
    @Override protected Class<DomainBusinessAccountUserEntity> entityClass() {
        return DomainBusinessAccountUserEntity.class;
    }

    @Override public Specification<DomainBusinessAccountUserEntity> createFilterSpecification(...) {
        return Specification.allOf(
            checkFieldUuid(domainId, Fields.domainId),
            checkUuidIn(search.getUserIdList(), false, false, Fields.userId),
            checkUuidIn(search.getBusinessAccountIdList(), false, false, Fields.businessAccountId),
            // ... other filters
        );
    }

    @Override public Specification<DomainBusinessAccountUserEntity> createSortSpecification(...) {
        return switch (sortField) {
            case createdAt          -> toSortSpecification(ascending, Fields.createdAt);
            case lastActivityAt     -> toSortSpecification(ascending, Fields.lastActivityAt);
            case userName           -> toSortSpecification(ascending, Fields.user, UserEntity.Fields.name);
            case businessAccountName -> toSortSpecification(ascending, Fields.businessAccount, BusinessAccountEntity.Fields.name);
        };
    }

    @Override public String convertToEntityField(DomainBusinessAccountUserGroupField groupField) {
        return switch (groupField) {
            case userId            -> Fields.userId;
            case businessAccountId -> Fields.businessAccountId;
        };
    }

    @Override public void mapGroupedField(DomainBusinessAccountUserEntity entity,
                                           DomainBusinessAccountUserGroupField field, Object o) {
        switch (field) {
            case userId            -> entity.setUserId((UUID) o);
            case businessAccountId -> entity.setBusinessAccountId((UUID) o);
        }
    }
}
```

All shared logic (`search`, `count`, `groupByFields`) is inherited from `EntitySearchService`. The concrete service only implements domain-specific mappings: filter specification, sort specification, group field → entity field conversion, and row → entity population.

### 11. Dedicated Group Mapper

```java
// DomainBusinessAccountUserGroupRestDTOMapper.java
@Component
@MapperModeBinding(modes = DomainBusinessAccountUserMode.class)
public class DomainBusinessAccountUserGroupRestDTOMapper
        extends RestSimpleDTOMapper<GroupResult<DomainBusinessAccountUserEntity, DomainBusinessAccountUserGroupField>,
                                    DomainBusinessAccountUserGroupDTOv1> {

    @MapperModePointerBinding(modes = UserMode.DomainBusinessAccountUser2UserMode.class)
    private final UserRestDTOMapper userRestDTOMapper;

    @MapperModePointerBinding(modes = BusinessAccountMode.DomainBusinessAccountUser2BusinessAccountMode.class)
    private final BusinessAccountDTOMapper businessAccountDTOMapper;

    private final DomainBusinessAccountUserService domainBusinessAccountUserService;

    @Override
    public void map(GroupResult<DomainBusinessAccountUserEntity, DomainBusinessAccountUserGroupField> src,
                    DomainBusinessAccountUserGroupDTOv1 dst, MapperContext mapperContext) {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst.setUserId(entity.getUserId())
           .setBusinessAccountId(entity.getBusinessAccountId())
           .setCount(src.getCount());
        // Conditional related-object loading — only if group field was actually requested
        if (needLoad(mapperContext, UserMode.DomainBusinessAccountUser2UserMode.HIDE,
                     src, DomainBusinessAccountUserGroupField.userId)) {
            domainBusinessAccountUserService.loadUser(entity);
            userRestDTOMapper.postpone(entity.getUser(), mapperContext.forkOnPoint(...));
        }
        if (needLoad(mapperContext, BusinessAccountMode.DomainBusinessAccountUser2BusinessAccountMode.HIDE,
                     src, DomainBusinessAccountUserGroupField.businessAccountId)) {
            domainBusinessAccountUserService.loadBusinessAccount(entity);
            businessAccountDTOMapper.postpone(entity.getBusinessAccount(), mapperContext.forkOnPoint(...));
        }
    }

    @Override
    public void beforeCollectionConversion(
            Collection<GroupResult<DomainBusinessAccountUserEntity, DomainBusinessAccountUserGroupField>> srcCollection,
            MapperContext mapperContext) {
        var entityCollection = srcCollection.stream().map(GroupResult::getEntity).toList();
        // Batch-load related objects — only for group fields that appear in at least one result
        if (srcCollection.stream().anyMatch(r -> r.getGroupFields().contains(DomainBusinessAccountUserGroupField.userId))
                && mapperContext.hasModeButNot(UserMode.DomainBusinessAccountUser2UserMode.HIDE))
            domainBusinessAccountUserService.loadUser(entityCollection);
        if (srcCollection.stream().anyMatch(r -> r.getGroupFields().contains(DomainBusinessAccountUserGroupField.businessAccountId))
                && mapperContext.hasModeButNot(BusinessAccountMode.DomainBusinessAccountUser2BusinessAccountMode.HIDE))
            domainBusinessAccountUserService.loadBusinessAccount(entityCollection);
    }
}
```

Dedicated mapper for `GroupResult<E, GF>` → `GroupDTOv1`. Maps group fields from the partially populated entity and the `count` value. Key difference from regular mappers: **conditional loading via `needLoad()`** — related objects are only loaded when the corresponding group field is present in `src.getGroupFields()`. This avoids unnecessary DB queries when the client didn't request a particular grouping dimension. `beforeCollectionConversion` batch-loads only related objects for group fields that actually appear in the result set.

### 12. Controllers

**Group controller** (`/group`):

```java
@PostMapping(value = "/private/domain/business_account_user/group/v1")
public ResponseEntity<?> domainBusinessAccountUserGroupV1(
        @MapperContextBinding(...) MapperContext mapperContext,
        @SimplePaginationParams SimplePagination pagination,
        @RequestBody DomainBusinessAccountUserGroupRqDTOv1 request) {

    DomainBusinessAccountUserGroupRsDTOv1 rs = new DomainBusinessAccountUserGroupRsDTOv1();
    try {
        var results =
                domainBusinessAccountUserSearchService.groupByFields(domainBusinessAccountUserSearchDTOReverseMapper
                        .convert(request.getSearch(), mapperContext), request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
        rs
                .setGroups(domainBusinessAccountUserGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
                .setPagination(paginationMapper.convert(results))
                .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
    } catch (ServiceException se) {
        return createErrorRs(se, rs);
    } catch (Exception e) {
        return createErrorRs(e, rs);
    }
    return new ResponseEntity<>(rs, HttpStatus.OK);
}
```

The group controller accepts `@SimplePaginationParams` (offset/limit via query params, same as search endpoints) and passes it to the paginated `groupByFields` overload together with the request's `sort`/`sortDirection` (`null` → `COUNT`/`DESC` defaults). Pagination metadata is set via `paginationMapper.convert(results)`. Related objects are populated by the mapper and collected via `relatedObjectsRestDTOMapper.convert(mapperContext)`.

**Count controller** (`/count`):

```java
@PostMapping(value = "/private/domain/business_account_user/count/v1")
public ResponseEntity<?> domainBusinessAccountUserCountV1(
        @RequestBody DomainBusinessAccountUserCountRqDTOv1 request) {

    DomainBusinessAccountUserCountRsDTOv1 rs = new DomainBusinessAccountUserCountRsDTOv1();
    try {
        rs.setCount(domainBusinessAccountUserSearchService
                .count(domainBusinessAccountUserSearchDTOReverseMapper.convert(request.getSearch())));
    } catch (ServiceException se) {
        return createErrorRs(se, rs);
    } catch (Exception e) {
        return createErrorRs(e, rs);
    }
    return new ResponseEntity<>(rs, HttpStatus.OK);
}
```

No mapper context, no pagination, no related objects — a single number. The configured variant (`/count/{searchId}`) delegates to `<X>SearchConfigService.countConfigured(searchId, params, narrow)`; `/group/{searchId}` delegates to `groupConfigured(searchId, params, narrow, groupFields, sort, pagination)`.

---

## API Contract

### Group API

**Request (body):**

```json
{
  "search": {
    "businessAccountIdList": ["uuid-1", "uuid-2"]
  },
  "groupFields": ["userId", "businessAccountId"],
  "sort": "COUNT",
  "sortDirection": "DESC"
}
```

**Pagination (query params):** `offset=0&limit=50` — same `@SimplePaginationParams` mechanism as search endpoints.

**Response:**

```json
{
  "groups": [
    {
      "userId": "user-uuid-1",
      "businessAccountId": "ba-uuid-1",
      "count": 42
    },
    {
      "userId": "user-uuid-2",
      "businessAccountId": "ba-uuid-1",
      "count": 7
    }
  ],
  "pagination": {
    "offset": 0,
    "limit": 50,
    "total": 150
  }
}
```

Fields not included in `groupFields` are `null`. `count` is the number of records in the group. `pagination.total` is the total number of distinct groups (not the total number of records).

### Count API

**Request (body):**

```json
{
  "search": {
    "businessAccountIdList": ["uuid-1", "uuid-2"]
  }
}
```

**Response:**

```json
{ "count": 1234 }
```

---

## Critical Rules

1. **Only direct fields** — `groupField` works only with direct entity fields. JOIN fields (`user.name`, etc.) are not supported.
2. **groupFields are mandatory** — if the Set is empty → return the total number of records matching the search criteria (single-element `groups` list). Clients that need only the total should prefer the lighter `/count` API.
3. **NULL grouping** — PostgreSQL `GROUP BY` automatically groups `NULL` into a separate group. This is correct behavior.
4. **Sort scope** — `/count` never accepts sort (single scalar). `/group` accepts only the shared `GroupSort` enum (`VALUE`/`COUNT`) + the standard `SortDirection` (`ASC`/`DESC`) as a separate field; defaults are `COUNT`/`DESC`. Row-level sort fields from the search API are not valid group sort keys — a group row exposes only its value(s) and its count. Group sorting is SQL-based (`GroupQueryExecutor` ORDER BY + LIMIT/OFFSET), never in Java; display-aware VALUE ordering comes from per-service `createGroupSortFieldSpecification` overrides (see "Group row sorting").
5. **Type safety** — enum whitelist, invalid `groupField`/`sortField` → 400 from Jackson.
6. **No primary key** — do not put `id` in a group enum. Grouping by the primary key yields one group per row.
7. **No request-fixed field** — do not group by a column the search already pins from the token (the caller's domain id). Every row shares that value.
8. **No high-cardinality fields** — do not add timestamp/date fields (e.g., `createdAt`, `lastActivityAt`, `updatedAt`) as group fields. Each value is almost unique, producing one group per row. Only low-cardinality fields (UUID references to related entities, enums, booleans, status IDs) are valid grouping candidates. An entity without such fields gets no Group API at all.

---

## Example: DomainBusinessAccountUser

### Available groupField Values

| Enum value          | Entity field        | Type          | Field in GroupDTOv1 |
| ------------------- | ------------------- | ------------- | ------------------- |
| `userId`            | `userId`            | UUID          | `userId`            |
| `businessAccountId` | `businessAccountId` | UUID          | `businessAccountId` |

### Request Examples

**Count users by business account:**

```json
{ "groupFields": ["businessAccountId"] }
```

**Count by user + business account pair:**

```json
{ "groupFields": ["userId", "businessAccountId"] }
```

**Total count (without grouping):**

```json
{ "groupFields": [] }
```

→ response: `{ "groups": [{ "count": 1234 }] }` (prefer `POST /count` for this)

---

## Example: Resource

`POST /private/resource/group/v1`. Reuses `ResourceSearchDTOv1`. Guarded by `RESOURCE_MANAGE` or `RESOURCE_VIEW`. Show modes `showResource2UserMode` and `showResource2StorageMode` load the grouped reference into `relatedObjects` only when that field is in `groupFields`.

| Enum value | Entity field | Type | Field in GroupDTOv1 |
| --- | --- | --- | --- |
| `uploadedByUserId` | `uploadedByUserId` | UUID | `uploadedByUserId` |
| `storageId` | `storageId` | UUID | `storageId` |

`createdAt`, `originalFileName`, `storageFileKey` and `sizeInBytes` stay out of the enum: high cardinality. Indexes for the two group columns already exist: `idx_resource_uploaded_by_user_id`, `idx_resource_storage_id` (plus `idx_resource_domain_id` for the domain filter).

```json
{ "groupFields": ["uploadedByUserId", "storageId"] }
```

```json
{ "groupFields": [] }
```

---

## Phased Rollout

| Phase | What                                                                                                              | Status   |
| ----- | ----------------------------------------------------------------------------------------------------------------- | -------- |
| 1     | GroupField enum + GroupRq/Rs DTO + GroupService for DomainBusinessAccountUser                                     | Done     |
| 2     | Abstract `EntitySearchService` + `EntitySearch` + `GroupQueryExecutor` — eliminated code duplication              | Done     |
| 3     | Generalization to 3-5 priority APIs using EntitySearchService template                                            | Done     |
| 4     | Template for new group/search APIs (enum mandatory, extend EntitySearchService)                                   | Done     |

---

## Indexes (Mandatory)

`GROUP BY` without an index causes Full Table Scan + Sort. Each `groupField` requires an index:

```sql
CREATE INDEX IF NOT EXISTS idx_dba_user_id ON domain_business_account_user(user_id);
CREATE INDEX IF NOT EXISTS idx_dba_ba_id ON domain_business_account_user(business_account_id);
CREATE INDEX IF NOT EXISTS idx_dba_last_activity ON domain_business_account_user(last_activity_at);
CREATE INDEX IF NOT EXISTS idx_dba_created_at ON domain_business_account_user(created_at);
```

For combined grouping (frequent query) — composite index:

```sql
CREATE INDEX IF NOT EXISTS idx_dba_user_ba ON domain_business_account_user(user_id, business_account_id);
```
