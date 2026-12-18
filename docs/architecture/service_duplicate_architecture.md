# Duplicate Base Service: EntityDuplicateService&lt;D, E, P&gt;

Two-phase engine for **duplicate / clone** APIs. 13 descendants (the factory family plus
`TwinClass`, `TwinClassField`, `TwinStatus`).

Phases:

1. **Collect** — validate keys, load originals, `createNewEntity` builds the clones in memory,
   new ids are reserved, i18n fields are remapped to fresh copies, cascades (`childCascades`)
   recurse. Nothing is persisted yet.
2. **Commit** — bulk-persist the i18n copies, save entities in topological order
   (`commitAfter`, Kahn's algorithm), run `afterCommit` hooks.

Related documents:

- [api_duplicate_architecture.md](api_duplicate_architecture.md) — API side: request/response DTOs, controllers, patterns A/B/C (mandatory)
- [service_architecture.md](service_architecture.md) — base-class routing

## Type parameters

| Param | Meaning | Example |
|---|---|---|
| `D extends EntityDuplicate<E, P>` | Duplicate descriptor (original id, new key, cascade flags) | `TwinClassFieldDuplicate` |
| `E extends Identifiable<UUID>` | The entity being cloned | `TwinClassFieldEntity` |
| `P` | Parent type; **`Void` for top-level** duplicates | `TwinClassEntity` (field duplicates cascade under a class) |

## Required overrides

```java
@Override
protected EntitySecureFindServiceImpl<TwinClassFieldEntity> entityService() { return twinClassFieldService; }

@Override
protected EntitySecureFindServiceImpl<TwinClassEntity> entityParentService() { return twinClassService; }  // null when P == Void

@Override
protected TwinClassFieldEntity createNewEntity(TwinClassFieldDuplicate duplicate, EntityDuplicateCollector collector) throws ServiceException {
    TwinClassFieldEntity original = duplicate.getOriginalEntity();
    return new TwinClassFieldEntity()
            .setId(null)                                     // fine — the engine reserves the new id
            .setTwinClassId(null)                            // parent FK is set by setNewParentEntity
            .setKey(resolveKey(duplicate))                   // KeyUtils.lowerCaseNullSafe for keys
            .setNameI18nId(original.getNameI18nId())         // copy fields explicitly; i18n ids are remapped by the engine
            ...;
}

@Override
protected ErrorCodeCommon getKeyDuplicatedErrorCode() { return ErrorCodeTwins.TWIN_CLASS_FIELD_KEY_ALREADY_IN_USE; }

@Override
protected TwinClassFieldDuplicate createNewDuplicate() { return new TwinClassFieldDuplicate(); }

// — cascade plumbing:
@Override
protected List<TwinClassFieldEntity> loadFor(List<TwinClassEntity> parents) throws ServiceException { ... }
@Override
protected List<TwinClassFieldDuplicate> extractorChildren(TwinClassEntity parent) { ... }
@Override
protected UUID extractParentId(TwinClassEntity parent) { return parent.getId(); }
@Override
protected void setNewParentEntity(TwinClassFieldEntity newEntity, TwinClassEntity parent) {
    newEntity.setTwinClassId(parent.getId()).setTwinClass(parent);   // set BOTH the id and the transient entity
}

@Override
protected Class<TwinClassFieldEntity> getEntityClass() { return TwinClassFieldEntity.class; }
```

Inside `createNewEntity`, use **`lookupOrCollect(otherDuplicate)`** for cross-entity FK targets
(e.g. a field pointing at a data list that is duplicated in the same run) — it returns the
already-collected clone or registers a new one, keeping the run consistent.

## Hooks

| Hook | Default | Purpose |
|---|---|---|
| `i18nFields()` | empty | `I18nFieldDuplicate.of(getter, setter)` pairs — engine creates fresh i18n copies and bulk-persists them in commit |
| `childCascades()` | empty | `ChildCascade(flagExtractor, childService)` — which children duplicate when a descriptor flag is set |
| `commitAfter()` | empty | Topological commit dependencies, e.g. `Set.of(TwinClassEntity.class)` = fields commit **after** their class |
| `afterCommit(savedEntities)` | no-op | Post-save side effects (hierarchy refresh, cache priming) |
| `loadRequiredRelations(originals)` | no-op | Bulk-load extra relations before the build phase |
| `extractOriginalParentId(original)` | `null` | "Duplicate in place": defaults the new parent to the original's parent |
| `extractOriginalKey(original)` | `null` | Cascaded key reuse for per-parent-unique keys |
| `generateKey(duplicate)` | throws | Domain key generation when the descriptor has no explicit new key |
| `customizeCollectedDuplicate(duplicate, collector)` | no-op | Adjust cascaded descriptors (e.g. force flags) |

## Entry points and invariants

- `duplicate(D)` / `duplicate(Collection<D>)` — top-level runs; `duplicateFor(Map<P, P>)` —
  the cascade flow when children follow their parent's duplication. All are
  `@Transactional(rollbackFor = Throwable.class)`.
- **Dedup invariant:** `(entityClass, originalId, newParentId)` identifies one shared duplicate —
  requesting the same original twice in a run returns the same clone, so cross-references stay
  consistent.
- Key uniqueness is validated up front against the target parent scope; failures throw
  `getKeyDuplicatedErrorCode()` before anything is persisted.

## Reference implementation

`TwinClassFieldDuplicateService` (141 lines) — the canonical descendant: `commitAfter =
Set.of(TwinClassEntity.class)`, in-place defaulting via `extractOriginalParentId`, key handling
with `KeyUtils.lowerCaseNullSafe`, four `I18nFieldDuplicate` entries, `setNewParentEntity`
setting both id and entity.
