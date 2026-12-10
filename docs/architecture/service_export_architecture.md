# Export Base Service: EntityExportService&lt;E&gt;

Base for **SQL export** services: entities → a deterministic `.sql` text of `INSERT` statements.
17 descendants (the factory family plus twinclass/twinflow/twinstatus and friends).

Related documents:

- [api_export_architecture.md](api_export_architecture.md) — API side: `/export/sql` endpoints, request DTO, file download (mandatory)
- [service_architecture.md](service_architecture.md) — base-class routing

## Contract

One abstract method:

```java
public abstract String exportCollectionToSql(Collection<E> entities) throws ServiceException;
```

plus the single-entity convenience `exportToSql(E)` provided by the base.

## What the base provides

| Member | Purpose |
|---|---|
| `sqlBuilder` | Reflection-based INSERT/UPSERT generation from JPA annotations |
| `i18nExportService`, `i18nService` | i18n row export for i18n-id fields |
| `exportChildren(enabled, parents, childExtractor, exporter, sqlParts)` / `exportChildrenKit(...)` | Flag-gated child composition: when `enabled`, extract children from the parents and append the child export service's output |
| `buildInsertsSorted(entities, idExtractor)` | `INSERT ... ON CONFLICT DO NOTHING`, **sorted by id** — deterministic, diff-able output. Instance + static forms |
| `buildUpsertsSorted(entities, idExtractor)` | `ON CONFLICT DO UPDATE` variant |

## Descendant shape

```java
@Service
@RequiredArgsConstructor
public class XxxExportService extends EntityExportService<XxxEntity> {
    private final XxxService xxxService;
    private final XxxChildExportService childExportService;   // composition, not inheritance

    public String exportToSql(Set<UUID> ids) throws ServiceException {
        return exportCollectionToSql(xxxService.findEntitiesSafe(ids).getList());
    }

    @Override
    public String exportCollectionToSql(Collection<XxxEntity> entities) throws ServiceException {
        if (CollectionUtils.isEmpty(entities)) {
            return "";
        }
        var sqlParts = new StringList();
        // 1. i18n rows first, 2. self, 3. children — FK-safe order for the import side
        ...
        sqlParts.addNotBlank(buildInsertsSorted(entities, XxxEntity::getId));
        return String.join("\n", sqlParts);
    }
}
```

## Critical rules

- **Empty collection → `""`** — never `null`, never an exception.
- **Deterministic output** — always via `buildInsertsSorted`/`buildUpsertsSorted` (id-sorted), so
  two exports of the same data diff cleanly.
- **FK-safe ordering** — i18n rows and parents come before the rows referencing them.
- **Composition over inheritance** for children: the parent export service calls the child's
  export service (`exportChildren*`), children don't inherit the parent's exporter.
- Load children through the **parent service's `load*` method** (bulk, one query), not by
  querying per parent.
- The static `buildInsertsSorted`/`buildUpsertsSorted` forms exist for services that cannot
  extend the base class.

## Reference implementations

- `FactoryBranchExportService` (36 lines) — minimal composite: load children via the parent
  service, delegate to the child export service, `buildUpsertsSorted`.
- `TwinClassExportService` — composite parent with several child exports.
