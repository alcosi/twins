# Configured Search Base Service: ConfiguredSearchService&lt;S, P, R, E, SF, GF&gt;

Base for **configured search**: a persisted search header entity (`<entity>_search`) plus
predicate rows (`<entity>_search_predicate`) resolved through `SearchFinder`/`SearchSorter`
featurers. 7 descendants (`Comment`, `DataListOption`, `Twin`, `TwinClass`, `TwinClassField`,
`TwinStatus`, `User`).

Extends `EntitySecureFindServiceImpl<S>` — the search header is itself a secured CRUD entity, so
the [service_secure_find_architecture.md](service_secure_find_architecture.md) contract applies
to it in full.

Related documents:

- [configured_search_architecture.md](configured_search_architecture.md) — data model, predicate semantics, API shapes (mandatory)
- [featurer_architecture.md](featurer_architecture.md) — the Finder/Sorter featurer machinery
- [service_architecture.md](service_architecture.md) — base-class routing

## Type parameters

| Param | Meaning | Example |
|---|---|---|
| `S extends ConfiguredSearch` | Search header entity | `TwinClassFieldSearchEntity` |
| `P extends ConfiguredSearchPredicate` | Predicate entity | `TwinClassFieldSearchPredicateEntity` |
| `R extends EntitySearch<E> & ConfiguredSearchHolder<S>` | Domain free-search object carrying the header | `TwinClassFieldSearch` |
| `E` | Result entity | `TwinClassFieldEntity` |
| `SF` / `GF` | Sort / group field enums — **the same enums as the free-search service** | `TwinClassFieldSortField` / `TwinClassFieldGroupField` |

## Required overrides

```java
// — CRUD contract for the search HEADER entity (see service_secure_find_architecture.md):
entityRepository()            // repository of S
entityGetIdFunction()
isEntityReadDenied(entity, mode)
validateEntity(entity, mode)

// — configured-search contract:
@Override
protected UUID unlimitedSearchId() { return SystemIds.TwinClassFieldSearch.UNLIMITED; }

@Override
protected void loadPredicates(TwinClassFieldSearchEntity search) {
    search.setPredicates(predicateRepository.findByTwinClassFieldSearchId(search.getId()));
}

@Override
protected Class<FieldFinder> finderClass() { return FieldFinder.class; }

@Override
protected Class<FieldSorter> sorterClass() { return FieldSorter.class; }

@Override
protected JpaSpecificationExecutor<TwinClassFieldEntity> searchExecutor() { return twinClassFieldRepository; }

@Override
protected EntitySearchService<TwinClassFieldSearch, TwinClassFieldEntity, TwinClassFieldSortField, TwinClassFieldGroupField> entitySearchService() {
    return twinClassFieldSearchService;   // the FREE-search service of the result entity
}
```

## What you get for free

| API | Behavior |
|---|---|
| `findConfigured(searchId, namedParams, narrow, pagination)` / `(…, clientSorts, pagination)` | Resolves the header + predicates, builds the effective search, delegates to the free-search service |
| `countConfigured(...)` | Count of the configured search result |
| `groupConfigured(...)` | Grouped rows of the configured search result |
| `findConfiguredIds(...)` | Id-only variant |

Semantics handled by the base class:

- **`UNLIMITED` short-circuit** — `unlimitedSearchId()` returns a well-known id per entity
  (`SystemIds.<Entity>Search.UNLIMITED`) that skips predicate resolution and behaves as a free
  search. Every descendant must expose one.
- **Narrowing** — the client-supplied `narrow` search object can only **restrict** the configured
  result, never extend it. The base class implements the intersection generically by scanning
  `@SearchFilter` fields (cached): `Set` criteria intersect, `exclude` sets union, ranges
  intersect, `TwinFieldFilter`s append in CNF. Override `narrowSearchSpecific(...)` for
  entity-specific narrowing that the generic scan cannot express.
- **Sort precedence** — client sorts &gt; configured sorter (unless `force_sorting` on the header)
  &gt; pagination sort &gt; entity default sort.

## Critical rules

- Narrowing is restriction-only. A narrow value that widens the configured result is a bug —
  fix the narrowing, not the configuration.
- Entity-specific filter extras belong in the **free-search service's**
  `createFilterSpecification`, not in `runConfiguredSearch` overrides — predicates narrow the
  domain search object, they don't replace the base filter.
- Predicates are loaded via `loadPredicates(S)` and resolved through the `finderClass()`
  featurers; keep predicate entities in the `<entity>_search_predicate` table shape (see the
  data-model doc).

## Reference implementation

`TwinClassFieldSearchConfigService` (88 lines) — the canonical descendant: header repository +
predicate repository, `SystemIds.TwinClassFieldSearch.UNLIMITED`, `FieldFinder`/`FieldSorter`
featurer classes, delegation to `TwinClassFieldSearchService`.
