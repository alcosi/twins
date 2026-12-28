# Search Base Service: EntitySearchService&lt;S, E, SF, GF&gt;

Base for **free search** over an entity: filter specification + dynamic sorting + count/group.
~41 descendants. The search service is a **separate class** from the CRUD service —
`XxxSearchService` lives next to `XxxService` in `service/{domain}/`, and controllers inject
both.

Related documents:

- [api_sorting_architecture.md](api_sorting_architecture.md) — dynamic sorting contract (mandatory)
- [api_counting_architecture.md](api_counting_architecture.md) — `/count` vs `/group` taxonomy (mandatory)
- [service_architecture.md](service_architecture.md) — base-class routing

## Type parameters

| Param | Meaning | Example |
|---|---|---|
| `S extends EntitySearch<E>` | Domain search object (`domain/{domain}/`) holding the filter criteria | `TwinClassFieldValidatorSearch` |
| `E` | The JPA entity | `TwinClassFieldValidatorEntity` |
| `SF` | Sort field enum (`enums/sort/` — names only, no mapping) | `TwinClassFieldValidatorSortField` |
| `GF` | Group field enum (`enums/group/`) | `TwinClassFieldValidatorGroupField` |

## Required overrides

```java
@Override
public JpaSpecificationExecutor<TwinClassFieldValidatorEntity> jpaSpecificationExecutor() { return repository; }

@Override
protected TwinClassFieldValidatorSearch newSearch() { return new TwinClassFieldValidatorSearch(); }

@Override
protected Class<TwinClassFieldValidatorEntity> entityClass() { return TwinClassFieldValidatorEntity.class; }

@Override
protected Specification<TwinClassFieldValidatorEntity> createFilterSpecification(TwinClassFieldValidatorSearch search, UUID domainId, Locale locale) throws ServiceException {
    return Specification.allOf(
            // domain isolation FIRST — via the SpecOnly join path when the entity has no domain_id column
            checkFieldUuid(domainId, TwinClassFieldValidatorEntity.Fields.twinClassField, TwinClassFieldEntity.Fields.twinClass, TwinClassEntity.Fields.domainId),
            checkUuidIn(search.getIdList(), false, false, TwinClassFieldValidatorEntity.Fields.id),
            checkIntegerIn(search.getValidatorTypeIdList(), false, TwinClassFieldValidatorEntity.Fields.validatorType),
            checkTernary(search.getActive()));
}

@Override
protected Specification<TwinClassFieldValidatorEntity> createSortSpecification(TwinClassFieldValidatorSortField sortField, SortDirection direction, Locale locale) {
    return switch (sortField) {
        case NAME -> I18nSpecification.toSortSpecificationDirect(TwinClassFieldValidatorEntity.Fields.twinClassField, TwinClassFieldEntity.Fields.nameI18n, locale, direction);
        case ID, ORDER -> toSortSpecification(sortField, direction);   // falls back to defaultSortField() on unknown
    };
}

@Override
protected String convertToEntityField(TwinClassFieldValidatorGroupField field) {
    return switch (field) {
        case VALIDATOR_TYPE -> TwinClassFieldValidatorEntity.Fields.validatorType;   // direct entity field
        case TWIN_CLASS_FIELD -> TwinClassFieldValidatorEntity.Fields.twinClassFieldId;
    };
}

@Override
protected void mapGroupedField(TwinClassFieldValidatorEntity entity, TwinClassFieldValidatorGroupField field, Object value) {
    switch (field) {
        case VALIDATOR_TYPE -> entity.setValidatorType((Integer) value);
        case TWIN_CLASS_FIELD -> entity.setTwinClassFieldId((UUID) value);
    }
}

@Override
protected TwinClassFieldValidatorEntity newEntity() { return new TwinClassFieldValidatorEntity(); }

@Override
protected TwinClassFieldValidatorSortField defaultSortField() { return TwinClassFieldValidatorSortField.ORDER; }
```

Rules for `createFilterSpecification`:

- **Domain isolation is the first conjunct.** When the entity has no `domain_id` column, walk the
  SpecOnly relation chain (`Fields.parent, ParentEntity.Fields.domainId`) — never join for
  filtering, the SpecOnly relation is the join path.
- Compose with `Specification.allOf(...)` from `CommonSpecification` check helpers
  (`checkUuidIn`, `checkFieldUuid`, `checkFieldLikeIn`, `checkTernary`, `checkIntegerIn`, …).
  Return `null`-safe: every helper already no-ops on empty criteria.
- Locale-aware filters (i18n `LIKE`) receive the `locale` parameter.

## Hooks (override only when needed)

| Hook | Default | When to override |
|---|---|---|
| `defaultSortDirection()` | `ASC` | e.g. `DESC` for `TwinEntity.Fields.createdAt` |
| `prepareSearch(search)` | no-op | Pre-query mutation of the criteria (normalize, derive). Runs before paged search **and** `findAllUnpaged` |
| `sortTieBreakerEnabled()` | `true` | Appends `id ASC` as the last `ORDER BY` — deterministic paging. Works for any id type (the type comes from the JPA metamodel, not assumed `UUID`). Disable only for exotic queries |
| `pageable(pagination)` | strict offset check | Entities allowing arbitrary page offsets |
| `preloadSortFields(Set<SF>)` | no-op | N+1 guard: batch-load metadata that dynamic sort specifications resolve per field |
| `resolveGroupProviders(search, fieldOrder)` | `null` | Group dimensions that need a JOIN (not a direct entity field) |
| `createGroupSortFieldSpecification(field, direction)` | basic | Display-aware `VALUE` sort for UUID group fields over to-one joins |

## What you get for free

| API | Purpose |
|---|---|
| `search(S, pagination)` / `search(S, pagination, sortField, dir)` / `search(S, pagination, Map<SF, SortDirection>)` | Paged search; the Map variant keeps client sort order |
| `search(S)` / `search(S, projection)` | Unpaged; projection variant selects partial columns |
| `findAllUnpaged(S, sort, maxResult)` | Export-style full read; queries `maxResult + 1` rows and throws `TOO_MANY` on overflow |
| `searchIds(S, limit)` | Id-only search with `limit + 1` cap detection. Returns `Set<UUID>`, so it is UUID-id only: for an entity with another id type (e.g. `FeaturerEntity`, `Integer`) it throws `NOT_IMPLEMENTED` |
| `count(S)` / `count(List<S>)` / `countBatch(List<S>)` | `/count` endpoint backends — one number |
| `exists(...)` | Existence check |
| `groupByFields(...)` (3 variants) | `/group` endpoint backends — SQL-level grouping, pagination and display-aware sort via `GroupQueryExecutor` |

## Critical rules

- **Sorting is Specification-based only** — never `Pageable.getSort()` (Spring Data #2253 breaks
  joins). See [api_sorting_architecture.md](api_sorting_architecture.md).
- `/count` returns a scalar; `/group` returns rows. Group APIs exist **only** for low-cardinality
  groupable fields — see [api_counting_architecture.md](api_counting_architecture.md).
- Every filterable/sortable column needs a DB index (see the sorting doc's mandatory index rule).
- `createSortSpecification` must handle every enum constant; fall back to `defaultSortField()`
  for anything unexpected rather than returning `null`.

## Reference implementation

`TwinClassFieldValidatorSearchService` — the canonical small implementation (110 lines):
`allOf` filter, switch-based sort with an i18n sort entry, group field mapping, explicit default
sort field.
