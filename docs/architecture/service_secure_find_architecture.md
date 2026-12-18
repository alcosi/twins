# CRUD Base Services: EntitySecureFindServiceImpl / TwinsEntitySecureFindService

The base for every entity CRUD service. `EntitySecureFindServiceImpl<T>`
(`org.cambium.service`, ~98 direct descendants) provides find/save/update/delete with
permission checks, caching, validation, and the `load*` machinery.
`TwinsEntitySecureFindService<T>` (`org.twins.core.service`, ~22 descendants) adds
domain-scoped key lookup on top.

Related documents:

- [../conventions/load_method_pattern.md](../conventions/load_method_pattern.md) — the `load*` style guide (mandatory)
- [../conventions/domain_save_envelope.md](../conventions/domain_save_envelope.md) — create/update with i18n fields
- [service_architecture.md](service_architecture.md) — base-class routing

## Which one to extend

| Situation | Base class |
|---|---|
| Default for any entity service | `EntitySecureFindServiceImpl<T>` |
| Entity has a business `key` column that is unique **per domain** (settings-like entities) | `TwinsEntitySecureFindService<T>` — adds `findByKey(String)` scoped to the current domain |

`TwinsEntitySecureFindService` contract: override `findByDomainIdAndKeyFunction()` to return a
repository method reference (`repository::findByDomainIdAndKey`); `findByKey` then resolves the
domain from the thread-local `ApiUser` itself. `findEntitySafe(String key)` works via this path.

## Required overrides (the CRUD contract)

```java
@Override
public CrudRepository<XxxEntity, UUID> entityRepository() { return repository; }

@Override
public Function<XxxEntity, UUID> entityGetIdFunction() { return XxxEntity::getId; }

@Override
public boolean isEntityReadDenied(XxxEntity entity, EntitySecureFindServiceImpl.ReadPermissionCheckMode readPermissionCheckMode) {
    // typical: domain check via the entity's domain id; open entities return false
    return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
}

@Override
public boolean validateEntity(XxxEntity entity, EntityValidateMode entityValidateMode) {
    // use logErrorAndReturnFalse(...) for collectable errors; throw ServiceException for hard stops
    ...
}
```

Notes:

- `isEntityReadDenied` is invoked by every `findEntitySafe`/`findEntitiesSafe` — keep it cheap
  (no DB queries); heavy checks belong in `validateEntity`.
- When using `validateEntitiesAndThrow` on batches, override `validateEntities(Collection, mode)`
  to validate the whole batch at once instead of inheriting the per-item loop.
- If `isEntityReadDenied` / `validateEntity(afterRead)` needs a `@Transient` runtime leg of the entity
  itself, do **not** rely on the per-entity `load*` call alone — override `beforeReadChecks`
  to resolve it with one bulk load per batch (see Load methods below).

## What you get for free

| API | Behavior |
|---|---|
| `findEntitySafe(UUID)` / `findEntitySafe(String key)` | Cache-aware, permission-checked, validated; **throws** on miss |
| `findEntitySafeUncached(...)` | Same but bypasses the cache |
| `findEntityPublic(...)` | Skips the read-permission check (public endpoints only — think twice) |
| `findEntitiesSafe(Collection<UUID>)` | Bulk load into a `Kit` — always use this instead of looping `findEntitySafe` |
| `saveSafe(T)` / `saveSafe(Collection<T>)` | Validate + save + cache-evict |
| `updateSafe(T, ChangesHelper)` / `updateSafe(ChangesHelperMulti)` | Validate + save **only if `hasChanges()`** (per-entry); writes the entity update log |
| `deleteSafe(UUID)` / `deleteSafe(Collection<UUID>)` | Validate + delete |

### Caching

`getCacheSupportType()` (default `NONE`):

- `REQUEST` — cached in `EntityRequestCacheHolder` for the current request/transaction. Right for
  hot lookup entities (dictionaries, statuses).
- `GLOBAL` — cached in the shared `CacheManager` under the entity-class cache name. Reserve for
  small, rarely-changing, heavily-read entities.
- Cache keys include the domain scope — never cache cross-domain.

## Load methods

Full style guide: [../conventions/load_method_pattern.md](../conventions/load_method_pattern.md).
The base class provides the machinery; the conventions doc defines the shape. Key points:

- **`load*` methods live on the parent entity's own service** (`TwinService.loadHead`, not
  `HeadService.loadForTwins`), come in single-entity + collection overloads, and the collection
  overload is the one real implementation.
- The 4-arg template `load(srcCollection, getGroupingId, getGroupingEntity, setGroupingEntity)`
  is the standard engine: it filters out entities whose target is already loaded (by id),
  dedups target ids, runs **one** `findEntitiesSafe`, and sets the transient field.
- `load(srcCollection, LoadedField...)` — several transient fields **of the same target type** in
  a single query.
- `loadKit(...)` — one-to-many: loads children and groups them into a `Kit` per parent.
- `loadStart` / `loadFinish` / `loadError` — the `LoadState` recursion guard
  (`NOT_LOADED → LOADING → LOADED | LOAD_ERROR`); use for chains that can recurse (e.g. head →
  twin → head). A loader that can be re-entered while `LOADING` must no-op.
- `loadUnsafe(src, getId, get, set)` — the same engine on `findEntitiesUnsafe` (no read check, no
  validation) for system paths without an `ApiUser`: scheduler threads, `@Async` jobs,
  `SchedulerTaskRunner.afterCollect`. There `AuthService.getApiUser()` returns a request-scoped
  proxy that throws `ScopeNotActiveException` (a `RuntimeException` — not caught by
  `catch (ServiceException)`) on the first domain-bound entity; domain-less entities do not trigger
  it, so the bug is data-dependent. Never call it from request-handling code. Precedents:
  `HistoryService.loadTwinUnsafe`, `HistoryNotificationTaskService.loadHistory`,
  `AttachmentDeleteTaskService.loadStorageUnsafe`.
- `beforeReadChecks(Kit<T, UUID>, ReadPermissionCheckMode)` — protected batch hook called once per
  `findEntities` batch (for cached services: for the cache misses only), after the bulk fetch and
  before the per-entity checks; default no-op (TWINS-969). Override it when `isEntityReadDenied` /
  `validateEntity(afterRead)` needs a `@Transient` leg — one bulk load per batch instead of N+1
  (`AttachmentService`, `PermissionService`, `SpaceRoleService`). The base class does **not** call the
  hook for `ReadPermissionCheckMode.none` (`findEntitiesUnsafe` passes it: no ApiUser on scheduler threads,
  a secure load would throw `ScopeNotActiveException`) — the guard lives at the call site, once, so an
  override performs its secure bulk load without repeating it.
  `beforeValidateEntities(Collection, mode)` is the save-path hook of `validateEntities`;
  `findEntities` does not call it.

## Batch write idiom (mandatory)

`create*` / `update*` methods accept `List<...>` of **domain objects** (never single items,
never DTOs) and are `@Transactional(rollbackFor = Throwable.class)`. Single-item convenience
wrappers delegate to the batch method, not vice versa.

Canonical update — `TwinClassFieldService.updateFields`:

```java
@Transactional(rollbackFor = Throwable.class)
public List<XxxEntity> updateXxxs(List<XxxUpdate> updates) throws ServiceException {
    if (CollectionUtils.isEmpty(updates)) {
        return Collections.emptyList();
    }
    Kit<XxxEntity, UUID> dbKit = findEntitiesSafe(updates.stream().map(XxxUpdate::getId).toList());
    ChangesHelperMulti<XxxEntity> changes = new ChangesHelperMulti<>();
    for (XxxUpdate update : updates) {                 // iterate the INPUT list: stable order, explicit error on unknown id
        XxxEntity dbEntity = dbKit.get(update.getId());
        ChangesHelper changesHelper = new ChangesHelper();
        updateEntityFieldByEntity(update.getName(), dbEntity,
                XxxEntity::getNameI18nId, XxxEntity::setNameI18nId,
                XxxEntity.Fields.nameI18nId, changesHelper);
        ...
        if (changesHelper.hasChanges()) {
            // audit "now" fields (updatedBy / updatedAt) are set HERE, inside the guard —
            // an entity with no real changes must not get a fresh audit stamp
            changes.add(dbEntity, changesHelper);
            // cacheEvictCollector / historyCollector entries are also added here
        }
    }
    updateSafe(changes);                               // validates + saves changed entries only, one batch
    return dbKit.getList();
}
```

Rules:

- **Never `dbEntity.setX(update.getX())` directly** — that bypasses change tracking, the entity
  update log, and the `hasChanges` skip.
- Always pass the Lombok `@FieldNameConstants` constant (`XxxEntity.Fields.name`) — never a
  string literal.
- Return the **dbKit entities** (the persisted state), not the input objects.

### The `updateEntityField*` family

All of them call `changesHelper.isChanged(field, dbValue, newValue)` internally and only `set`
when the value actually differs:

| Helper | Use |
|---|---|
| `updateEntityFieldByEntity(updateEntity, dbEntity, getter, setter, Fields.x, changesHelper)` | Copy a field from an update-carrier object; `UuidUtils.NULLIFY_MARKER` means "set null" (explicit nullify) |
| `updateEntityFieldByValue(newValue, dbEntity, getter, setter, Fields.x, changesHelper)` | Set an explicit value |
| `updateEntityFieldByValueIfNotNull(newValue, ...)` | PATCH semantics: `null` = leave unchanged |
| `updateEntityFeaturerField(dbEntity, newFeaturerId, newParams, getId, setId, getParams, setParams, Fields.xFeaturerId, Fields.xParams, ExpectedFeaturer.class, changesHelper)` | Featurer id + params pair; null/0 id = params-only update; validates via `featurerService.checkValid`; retains encrypted param values |
| `validateAndPrepareFeaturer(featurerId, params, ExpectedFeaturer.class)` | Create paths: validate id + fill defaults |
| `i18nService.updateI18nFieldForEntity(...)` | i18n fields inside create/update flows — see [../conventions/domain_save_envelope.md](../conventions/domain_save_envelope.md) |

## Reference implementations

- `TwinClassFieldService.updateFields` — the canonical batch update idiom (kit →
  `ChangesHelperMulti` → per-item helper calls → guarded `changes.add` → `updateSafe`).
- `TwinClassFieldValidatorService` — compact full CRUD with a featurer field and i18n fields.
