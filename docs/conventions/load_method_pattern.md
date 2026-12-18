# Load Method Pattern

A pattern for batch loading `@Transient` fields in JPA entities. It solves the N+1 query problem when working with related data that is not loaded through standard JPA mechanisms (lazy relations, JOIN FETCH, etc.).

## Related documents
* entity_code_convention.md

## Problem Overview

An entity has an `@Transient` field that is populated manually from a separate query. If a separate query is executed for each entity in a collection, this results in N+1. Load methods solve this with a single batch query for the entire collection.

## Pattern Structure

Each `load*` method consists of three phases:

```
1. Filtering (needLoad)   →  determine which entities need data
2. Batch query            →  fetch all data with a single SQL query
3. Assignment             →  distribute results across entities
```

### Mandatory Rules

* The method accepts `Collection<E>` (single-element overloads exist via `Collections.singletonList`)
* Filtering: an entity is skipped if the `@Transient` field is already not `null`
* Early return when the `needLoad` collection is empty
* Results are grouped by owner entity ID using `KitGrouped`
* Exception: `domain_id` (tenant scoping) never gets a load method — no `@Transient domain` field exists on entities (see entity_code_convention.md §3.4)

## Implementation Variants

### Variant A: Delegation to base `EntitySecureFindServiceImpl.load()`

Used for loading a single related entity by FK (ManyToOne). The base class already contains the template.

```java
// DomainBusinessAccountService
public void loadTwinflowSchema(Collection<DomainBusinessAccountEntity> srcCollection) throws ServiceException {
    twinflowSchemaService.load(
        srcCollection,
        DomainBusinessAccountEntity::getTwinflowSchemaId,   // FK id getter (grouping key)
        DomainBusinessAccountEntity::getTwinflowSchema,     // @Transient field getter (null = not loaded)
        DomainBusinessAccountEntity::setTwinflowSchema      // setter
    );
}
```

The four arguments are `(srcCollection, getGroupingId, getGroupingEntity, setGroupingEntity)` — there is no
"source id" argument, the FK getter is the grouping key.

**What the base `load()` does** (`EntitySecureFindServiceImpl`):

1. Returns for an empty source, or for a single-element source whose field is already set (shortcut)
2. Reuses entities that are already loaded: every source with a non-null field goes into a local map by FK id
3. Collects the sources with a null field and a non-null FK id (`needLoad`) plus their distinct ids
4. Runs **one** `findEntitiesSafe(ids)` — a secure read: read-permission check + validation of the loaded
   entities (`loadUnsafe` runs `findEntitiesUnsafe` instead — see Variant A-unsafe)
5. Sets the loaded entity on each `needLoad` source; a dangling FK id throws `UUID_UNKNOWN` (`ServiceException`)

### Variant A-unsafe: `loadUnsafe()` for threads without an ApiUser

Same four arguments, but the loaded entities come from `findEntitiesUnsafe`: no read-permission check, no
validation. Use it only where the secure path cannot run — scheduler threads, `@Async` jobs, task-claim
hooks. There is no request scope there, so `AuthService.getApiUser()` returns a request-scoped `ApiUser`
proxy and the first call on it throws `ScopeNotActiveException` (a `RuntimeException`, **not** a
`ServiceException`). The failure is data-dependent: `isDomainAccessDenied` short-circuits for a `null` domain
id, so the secure load keeps working until the first domain-bound entity arrives. Isolation must be
guaranteed by other means (the row was created by the system, chunking by domain, …).

```java
// AttachmentDeleteTaskService — called from SchedulerAttachmentDeleteTaskRunner.afterCollect
public void loadStorageUnsafe(Collection<AttachmentDeleteTaskEntity> srcCollection) throws ServiceException {
    storageService.loadUnsafe(srcCollection,
        AttachmentDeleteTaskEntity::getStorageId,
        AttachmentDeleteTaskEntity::getStorage,
        AttachmentDeleteTaskEntity::setStorage);
}
```

Rules:

* Name it `load{Field}Unsafe`, place it next to the safe `load{Field}` on the parent entity's service
* The per-task / request path keeps the safe load — that is where the isolation check belongs
* Never call it from request-handling code that runs inside a domain — the only request-thread exception is a
  public cross-domain API (next section)
* Cover the call site with a test on a real Spring context with a registered `request` scope and a
  domain-bound entity (`SchedulerAttachmentDeleteTaskRunnerScopeTest`) — a mocked service cannot see this
  class of bug, and a domain-less fixture does not trigger it

Both base forms have an unsafe twin: the four-argument one above and the multi-field
`loadUnsafe(src, LoadedField...)` (one read for all fields of all sources).

### Variant A-unsafe on public cross-domain APIs

A public endpoint that must work **without** a `DomainId` header — or for a domain other than the caller's —
has no domain to compare against: `isDomainAccessDenied` gets `null` from `ApiUser.getDomainId()` and denies
every domain-bound entity, failing the whole response. There the unsafe load is the correct tool on a request
thread too: the read decision is made elsewhere, by a public flag of the endpoint's own contract.

* Precedents: `ResourceService.loadStorage` (download guarded by `resource.public` in `findPublicResource`),
  `DomainService.loadStorages`, `DomainService.loadIconResources` (consumer: the public domain search / view).
* Test it with a **real** target service and an `ApiUser` without a domain
  (`DomainServiceLoadIconResourcesTest`) — a mocked target service cannot see the read check.
* Watch for this class of bug when a `@ManyToOne(LAZY)` leg is migrated to a load method: a lazy proxy is never
  `null`, so a former hand-rolled loader (`if (getIcon() == null) needLoad.add(...)`) never reached its secure
  find and the domain check never ran. The migrated load runs it for the first time.

### Variant B: Manual load with aggregation (count, sum, etc.)

Used for calculated values that do not exist as a separate entity.

```java
// DomainBusinessAccountService.loadUserCount()
public void loadUserCount(Collection<DomainBusinessAccountEntity> srcCollection) throws ServiceException {
    var needLoad = getNeedLoad(srcCollection, DomainBusinessAccountEntity::getUsersCount);
    if (MapUtils.isEmpty(needLoad))
        return;
    List<EntryCount> entryCounts = domainBusinessAccountUserService.getUsersCount(needLoad.keySet());
    for (EntryCount entryCount : entryCounts) {
        needLoad.get(entryCount.id()).setUsersCount(entryCount.count());
    }
}
```

* Instead of `findEntitiesSafe()` — a custom aggregating query (GROUP BY + COUNT)
* Result is a list of `EntryCount(id, count)`, not entities
* `getNeedLoad()` — helper that filters by `null` value of the loaded field with domain validation

### Variant C: Manual load for a non-UUID primary key

The base `load()` is keyed by `UUID`. When the target entity has another PK type (e.g. `I18nLocaleEntity` —
the locale tag), write the three phases by hand, keeping the same contract (null = not loaded, one batch
query, assignment per source):

```java
// DomainLocaleService.loadI18nLocale()
public void loadI18nLocale(Collection<DomainLocaleEntity> srcCollection) throws ServiceException {
    Set<String> localeTags = srcCollection.stream().map(el -> el.getLocale().toLanguageTag()).collect(Collectors.toSet());
    Map<String, I18nLocaleEntity> localeEntityMap = StreamSupport.stream(i18nLocaleRepository.findAllById(localeTags).spliterator(), false)
            .collect(Collectors.toMap(I18nLocaleEntity::getLocale, Function.identity()));
    for (DomainLocaleEntity src : srcCollection) {
        if (src.getI18nLocale() != null) // already loaded
            continue;
        I18nLocaleEntity localeEntity = localeEntityMap.get(src.getLocale().toLanguageTag());
        if (localeEntity == null)
            throw new ServiceException(ErrorCodeTwins.DOMAIN_LOCALE_INACTIVE, src.logShort() + " references unknown i18n locale");
        src.setI18nLocale(localeEntity);
    }
}
```

### Variant D: Load with KitGrouped (one-to-many)

Used for loading collections of related entities (one-to-many). Delegates to `EntitySecureFindServiceImpl.loadKit()`.

```java
// AttachmentService.loadAttachments()
public void loadAttachments(Collection<TwinEntity> twinEntityList) {
    loadKit(
        twinEntityList,
        TwinEntity::getId,                          // source entity ID getter
        TwinEntity::getAttachmentKit,               // @Transient field getter (null = not loaded)
        twinAttachmentRepository::findByTwinIdIn,   // batch query (Set<UUID> → Collection<R>)
        TwinAttachmentEntity::getId,                // result entity ID getter
        TwinAttachmentEntity::getTwinId,            // result entity FK to source
        TwinEntity::setAttachmentKit);              // setter
}
```

**What `loadKit()` does** (`EntitySecureFindServiceImpl`):

1. Builds `Kit<S, UUID> needLoad` — filters entities where @Transient field is null
2. Calls `queryFunction.apply(needLoad.getIdSet())` — single batch query
3. Wraps results into `KitGrouped<R, UUID, UUID>` — groups by FK to source
4. For each source: if data exists → `new Kit<>(groupedList, resultGetId)`, else → `Kit.emptyKit()`

**With element transformation** (when result entities need mapping before storing):

```java
// TwinTagService.loadTags()
public void loadTags(Collection<TwinEntity> twinEntityList) {
    loadKit(
        twinEntityList,
        TwinEntity::getId,
        TwinEntity::getTwinTagKit,
        twinTagRepository::findByTwinIdIn,
        TwinTagEntity::getId,
        TwinTagEntity::getTwinId,
        (twin, kit) -> twin.setTwinTagKit(kit.isEmpty()
            ? Kit.emptyKit()
            : new Kit<>(kit.getList().stream().map(TwinTagEntity::getTagDataListOption).toList(), DataListOptionEntity::getId)));
}
```

**With KitGrouped result** (when result needs secondary grouping — cannot use `loadKit`, write manually):

```java
// TwinFieldAttributeService.loadAttributes()
public void loadAttributes(Collection<TwinEntity> twinEntityList) {
    Kit<TwinEntity, UUID> needLoad = new Kit<>(TwinEntity::getId);
    for (TwinEntity twinEntity : twinEntityList) {
        if (twinEntity.getTwinFieldAttributeKit() == null)
            needLoad.add(twinEntity);
    }
    if (needLoad.isEmpty())
        return;
    KitGrouped<TwinFieldAttributeEntity, UUID, UUID> attributes = new KitGrouped<>(
        twinFieldAttributeRepository.findByTwinIdIn(needLoad.getIdSet()),
        TwinFieldAttributeEntity::getId,
        TwinFieldAttributeEntity::getTwinId);
    for (TwinEntity twinEntity : needLoad) {
        if (attributes.containsGroupedKey(twinEntity.getId()))
            twinEntity.setTwinFieldAttributeKit(new KitGrouped<>(
                attributes.getGrouped(twinEntity.getId()),
                TwinFieldAttributeEntity::getId,
                TwinFieldAttributeEntity::getTwinClassFieldId));
        else
            twinEntity.setTwinFieldAttributeKit(KitGrouped.EMPTY);
    }
}
```

**Key points:**

* `loadKit()` handles the full cycle: filter → query → group → assign
* No extra allocations — Kit is created only when data exists, otherwise `Kit.emptyKit()` singleton is used
* Use custom setter lambda when transformation is needed (e.g., extracting nested objects)
* When result needs `KitGrouped` (not `Kit`), write the pattern manually

## Load State Management (LoadState)

For complex load operations that may be called recursively or may fail, `LoadState` is used:

```java
public enum LoadState {
    NOT_LOADED,   // data has not been requested yet
    LOADING,      // loading in progress (recursion protection)
    LOADED,       // data loaded
    LOAD_ERROR    // loading failed
}
```

**Lifecycle:**

```java
public void loadMarkers(Collection<TwinEntity> twinEntityList) throws ServiceException {
    List<TwinEntity> twinsToLoad = loadStart(twinEntityList, TwinEntity::getMarkersLoadState, TwinEntity::setMarkersLoadState);
    if (twinsToLoad.isEmpty()) return;
    try {
        loadStaticMarkers(twinsToLoad);
        twinClassDynamicMarkerService.loadDynamicMarkers(twinsToLoad);
        loadFinish(twinsToLoad, TwinEntity::setMarkersLoadState);
    } catch (ServiceException e) {
        loadError(twinsToLoad, TwinEntity::setMarkersLoadState);
        throw e;
    }
}
```

**Methods from `EntitySecureFindServiceImpl`:**

* `loadStart(collection, stateGetter, stateSetter)` — filters `NOT_LOADED`, sets `LOADING`, throws `RECURSIVE_LOAD_DETECTED` if already `LOADING`
* `loadFinish(collection, stateSetter)` — sets `LOADED`
* `loadError(collection, stateSetter)` — sets `LOAD_ERROR`

## When to Use LoadState

| Situation                                  | LoadState Required?             |
| ------------------------------------------ | ------------------------------- |
| Simple FK loading (Variant A / A-unsafe)   | No — `null` check is sufficient |
| Aggregation (Variant B)                    | No — `null` check is sufficient |
| Non-UUID PK loading (Variant C)            | No — `null` check is sufficient |
| Collection loading (Variant D)             | No — `null` check is sufficient |
| Recursive loading (dependent load methods) | Yes — recursion protection      |
| Composite loading from multiple sources    | Yes — state atomicity           |

## Summary Table of Variants

| Variant   | Scenario                                                     | Key Tools                                  | Example                                              |
| --------- | ------------------------------------------------------------ | ------------------------------------------ | ---------------------------------------------------- |
| A         | ManyToOne by FK                                              | `EntitySecureFindServiceImpl.load()`       | `loadTwinflowSchema`, `loadTwinClassSchema`           |
| A-unsafe  | ManyToOne by FK on a thread without an ApiUser, or on a public cross-domain API | `EntitySecureFindServiceImpl.loadUnsafe()` | `loadStorageUnsafe`, `loadTwinUnsafe`, `loadIconResources` |
| B         | Aggregation (count/sum)                                      | `getNeedLoad()`, aggregating SQL           | `loadUserCount`, `loadTwinCount`                     |
| C         | Non-UUID PK (manual)                                         | repository `findAllById` + map             | `loadI18nLocale`                                     |
| D         | One-to-many                                                  | `Kit`, `KitGrouped`                        | `loadAttributes`, `loadTags`, `loadMarkers`          |
| hook      | `@Transient` leg needed by the entity's own read check / validation | `beforeReadChecks`                   | `AttachmentService`, `PermissionService`, `SpaceRoleService` |

## Naming Conventions

* `load{FieldName}` — load a single field (for example, `loadTags`, `loadTwinflowSchema`)
* `load{FieldName}(E entity)` — overload for a single element, delegates to `load{FieldName}(Collection<E>)`
* Always provide an overload for `Collection` — single-element version should use `Collections.singletonList()`

## Load Method Placement

Load methods are placed in the service that **owns the entity being loaded into** (i.e., the service managing the parent entity that holds the `@Transient` runtime field), not in the service of the related (target) entity. The method delegates to the target entity's service via `.load()` / `.loadKit()` from `EntitySecureFindServiceImpl`.

**Why:** mappers and other consumers call a single method on the parent service — `twinClassService.loadPermissions(...)` — instead of weaving together calls to `permissionService.load(...)`, `userService.load(...)`, etc. themselves. Keeping the orchestrator on the parent service keeps mapper code thin, and the parent service is the natural place that knows which runtime fields a parent entity needs.

The target service still provides the generic `.load()` / `.loadKit()` helper — it does not need to know anything about the parent entity.

**Example:**
```
TwinClassEntity (parent)
  ├── viewPermission, createPermission    → TwinClassService.loadPermissions()
  │                                         (delegates to permissionService.load(...))
  ├── twinClassSchema, twinflowSchema     → TwinClassService.loadSchemas()
  └── ...

DomainBusinessAccountEntity (parent)
  ├── twinflowSchema                     → DomainBusinessAccountService.loadTwinflowSchema()
  ├── twinClassSchema                    → DomainBusinessAccountService.loadTwinClassSchema()
  ├── permissionSchema                   → DomainBusinessAccountService.loadPermissionSchema()
  ├── notificationSchema                 → DomainBusinessAccountService.loadNotificationSchema()
  └── tier                               → DomainBusinessAccountService.loadTier()

The parent service's load method calls the target service's `.load()` under the hood:

  TwinClassService.loadPermissions(twinClasses):
      permissionService.load(twinClasses,
          new LoadedField<>(TwinClassEntity::getViewPermissionId,
                            TwinClassEntity::getViewPermission,
                            TwinClassEntity::setViewPermission),
          new LoadedField<>(TwinClassEntity::getCreatePermissionId,
                            TwinClassEntity::getCreatePermission,
                            TwinClassEntity::setCreatePermission));
```

**When the parent entity has no service of its own**, the load method can live on the target service as a fallback. The method then takes the parent entity collection and uses its FK/runtime getters and setter. This is a pragmatic deviation — prefer creating or using the parent service when possible.

## Read-Path Batch Hook: `beforeReadChecks`

When the entity's **own** `isEntityReadDenied` / `validateEntity(afterRead)` needs a `@Transient` leg that used
to be fetched EAGER, a per-entity `load{Field}(entity)` inside those methods turns every list read into N+1
(`findEntitiesSafe` → per entity → one query). Override the batch hook instead: `EntitySecureFindServiceImpl`
calls it **once** for the whole loaded batch, right after the bulk fetch and before the per-entity loop
(added on main by TWINS-969; first override: `AttachmentService`).

```java
// PermissionService
@Override
protected void beforeReadChecks(Kit<PermissionEntity, UUID> entities, EntitySmartService.ReadPermissionCheckMode permissionCheckMode) throws ServiceException {
    loadPermissionGroup(entities.getCollection()); // ONE bulk query; no-op for already loaded groups
}
```

Contract:

* Declared in `EntitySecureFindServiceImpl` as
  `protected void beforeReadChecks(Kit<T, UUID> entities, ReadPermissionCheckMode permissionCheckMode) throws ServiceException`;
  default no-op. Called from `findEntities` — the single bulk find behind `findEntitiesSafe` (for cached
  services: for the cache misses only) — after `findByIdIn` and before the per-entity loop.
* **Not called for `ReadPermissionCheckMode.none`.** The base class guards it once, at the call site: no
  per-entity check follows in this mode, and `findEntitiesUnsafe` (behind `loadUnsafe`) passes exactly `none`.
  That is what makes an override's secure load safe: on a scheduler / background thread there is no ApiUser,
  and a secure load there throws `ScopeNotActiveException` (see "Scheduler Threads" below). **An override must
  not repeat the `none` guard** — it is dead code in a child.
* It also runs for an empty batch (nothing loaded) and before denied entities are removed: an override must
  tolerate an empty kit and must not assume that every entity of the kit survives the checks. It never sees a
  partial batch in the `ifMissedThrows` mode — the throw happens in `findByIdIn`, before the hook.
* The single-entity path (`findEntity` → `checkResult`) has no hook: keep the per-entity `load{Field}(entity)`
  in `isEntityReadDenied` / `validateEntity` as the fallback. It costs no SQL after the batch load — the base
  `load()` returns before any query when the field is already set.
* No null / empty guards are needed when the override just delegates to the base `load(...)`: that returns
  early for a null or empty collection, and the batch comes from the bulk find, so it has no null elements.
* Hook exceptions propagate as-is: a `ServiceException` fails the whole read, same as a validation failure.
* `beforeValidateEntities(Collection, mode)` is a different hook: it belongs to the save path
  (`validateEntities`) and is not called by `findEntities`.

Reference implementations: `AttachmentService`, `PermissionService`, `SpaceRoleService`. Tests:
`EntitySecureFindServiceImplBeforeReadChecksTest` (hook contract), `BeforeReadChecksBatchLoadTest` (consumers).

## Scheduler Threads: Only Unsafe Loads

`SchedulerTaskRunner.afterCollect` and any other code running on the scheduler thread has no request scope and
no thread-local `ApiUser` (the task gets its own ApiUser later, on the task thread). Rules:

* Load with `loadUnsafe` / `findEntitiesUnsafe` only (Variant A-unsafe). A safe load does not fail fast on every
  row: it keeps working while the entities are domain-less and starts throwing `ScopeNotActiveException` on
  the first domain-bound one — that is not a `ServiceException`, so a `catch (ServiceException)` fallback does
  not catch it and the whole claim is rolled back (tasks stay `NEED_START` forever).
* Per-entity business problems (`ServiceException`, e.g. a dangling FK) — log and degrade: the task fails on
  its own with a proper status. Anything else — let it propagate and roll the claim back (retried on the next
  tick).
* The per-task path runs with the ApiUser set and keeps the safe load.

Precedents: `HistoryService.loadTwinUnsafe`, `HistoryNotificationTaskService.loadHistory`,
`AttachmentDeleteTaskService.loadStorageUnsafe`.

## Examples in the Codebase

| Service                               | Method                                                                | Variant       |
| ------------------------------------- | --------------------------------------------------------------------- | ------------- |
| `DomainBusinessAccountService`        | `loadTwinflowSchema`, `loadTwinClassSchema`, `loadNotificationSchema` | A             |
| `DomainBusinessAccountService`        | `loadUserCount`, `loadTwinCount`                                      | B             |
| `TwinTagService`                      | `loadTags`                                                            | D             |
| `AttachmentService`                   | `loadAttachments`                                                     | D             |
| `CommentService`                      | `loadAttachments`                                                     | D             |
| `TwinFieldAttributeService`           | `loadAttributes`, `loadFieldAttributes`                               | D             |
| `TwinMarkerService`                   | `loadMarkers`                                                         | D + LoadState |
| `CommentActionService`                | `loadCommentActions`, `loadClassCommentActions*`                      | D + cascading |
| `HistoryNotificationRecipientService` | `loadCreatedByUser`                                                   | A             |
| `SpaceRoleService`                    | `loadTwinClass`, `loadBusinessAccount`                                | A             |
| `PermissionService`                   | `loadPermissionGroup`                                                 | A             |
| `DomainLocaleService`                 | `loadI18nLocale`                                                      | C             |
| `AttachmentDeleteTaskService`         | `loadStorage`                                                         | A             |
| `AttachmentDeleteTaskService`         | `loadStorageUnsafe`                                                   | A-unsafe      |
| `HistoryService`                      | `loadTwinUnsafe`                                                      | A-unsafe      |
| `HistoryNotificationTaskService`      | `loadHistory`                                                         | A-unsafe      |
| `DomainService`                       | `loadIconResources` (public domain API, no `DomainId` header)         | A-unsafe      |
| `AttachmentService`                   | `beforeReadChecks` (batch pre-load of `twin`)                          | hook          |
| `PermissionService`                   | `beforeReadChecks` (batch pre-load of `permissionGroup`)              | hook          |
| `SpaceRoleService`                    | `beforeReadChecks` (batch pre-load of `twinClass`)                    | hook          |
| `FactoryMultiplierService`            | `loadFactoryMultipliers`, `loadFactoryMultiplierFilters`              | D             |
| `FactoryPipelineService`              | `loadFactoryPipelines`                                                | D             |
| `FactoryPipelineStepService`          | `loadFactoryPipelineSteps`                                            | D             |
| `FactoryBranchService`                | `loadFactoryBranches`                                                 | D             |
| `FactoryEraserService`                | `loadFactoryErasers`                                                  | D             |
| `FactoryTriggerService`               | `loadFactoryTriggers`                                                 | D             |
