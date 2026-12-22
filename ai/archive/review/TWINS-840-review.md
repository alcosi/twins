# Expert Panel Review: PR #1017 — TWINS-840: twin class + twin class field sort/group APIs

**Date:** 2026-06-03
**PR:** https://github.com/alcosi/twins/pull/1017
**Author:** nikitamekh
**Reviewer requested:** blooond
**Files changed:** 31 | +1550 / -535 lines

---

## Panel Composition

| Expert | Role | Focus |
|--------|------|-------|
| Марина «Скальпель» | Devil's Advocate | Critical bugs, hidden assumptions, pre-mortem |
| Игорь «Телескоп» | Systems Analyst | Dependencies, NFR, long-term consequences |
| Дмитрий «Бин» | Java/Spring Boot | JPA mappings, N+1, patterns |
| Тимур «Индекс» | Data/Database | Entity types, GROUP BY, JOIN analysis |
| Виктор «Секундомер» | Performance | JOIN overhead, proxy cost, query optimization |

---

## Executive Summary

**Verdict: DO NOT MERGE — 3 blocking bugs found.**

PR adds sort/count API for TwinClass and TwinClassField with solid architectural direction (LoadedField pattern, EntitySearchService, needLoad optimization). However, it contains three critical bugs that will cause runtime failures in production.

---

## BLOCKING ISSUES (must fix before merge)

### P1: Wrong entity type — DataListEntity instead of PermissionEntity

**Severity:** CRITICAL | **Found by:** Timur, Dmitry, Victor, Marina

**File:** `TwinClassEntity.java` lines 337, 345, 353

```java
// WRONG — DataListEntity instead of PermissionEntity
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "view_permission_id", insertable = false, updatable = false)
private DataListEntity viewPermissionSpecOnly;

@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "edit_permission_id", insertable = false, updatable = false)
private DataListEntity editPermissionSpecOnly;

@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "delete_permission_id", insertable = false, updatable = false)
private DataListEntity deletePermissionSpecOnly;
```

**Why it breaks:** FK `view_permission_id` references `permission(id)`, not `data_list(id)`. Hibernate will JOIN to the wrong table. Sort by `viewPermissionName` will either crash or return incorrect data.

**Correct code** (as in TwinClassFieldEntity):
```java
private PermissionEntity viewPermissionSpecOnly;
private PermissionEntity editPermissionSpecOnly;
private PermissionEntity deletePermissionSpecOnly;
```

**Fix:** Replace `DataListEntity` with `PermissionEntity` for all three fields.

---

### P2: NPE in needLoad() when count without groupFields

**Severity:** CRITICAL | **Found by:** Marina (verified by Navigator)

**File:** `RestSimpleDTOMapper.java` line 130

```java
public static <E, GF> boolean needLoad(..., CountResult<E, GF> countResult, GF... groupField) {
    if (!mapperContext.hasModeButNot(hasModeButNot)) {
        return false;
    }
    for (GF field : groupField) {
        if (countResult.getGroupFields().contains(field)) {  // NPE! groupFields is null
```

**Why it breaks:** When `countByGroupFields()` called with `groupFields == null`, it creates `new CountResult<E, GF>().setCount(total)` — `groupFields` field remains `null`. In `beforeCollectionConversion()`, `needLoad()` is called with this CountResult, causing NPE.

**Fix (option A — defensive):**
```java
if (countResult.getGroupFields() != null && countResult.getGroupFields().contains(field)) {
```

**Fix (option B — initialize in CountResult):**
```java
// In EntitySearchService.countByGroupFields() line 67:
return List.of(new CountResult<E, GF>().setCount(total).setGroupFields(Collections.emptySet()));
```

---

### P3: NoSuchElementException in beforeCollectionConversion on empty result

**Severity:** HIGH (blocking) | **Found by:** Marina, Dmitry, Victor, Igor

**Files:** `TwinClassCountRestDTOMapper.java:104`, `TwinClassFieldCountRestDTOMapper.java:76`, `DomainBusinessAccountCountRestDTOMapper.java:85`, `DomainBusinessAccountUserCountRestDTOMapper.java:47`

```java
var someCount = srcCollection.iterator().next();  // Crash if empty!
```

**Fix:** Add at the start of each `beforeCollectionConversion()`:
```java
if (srcCollection.isEmpty()) return;
```

---

## HIGH PRIORITY (should fix before merge)

### P4: RuntimeException wrapping ServiceException in createFilterSpecification

**Severity:** HIGH | **Found by:** Dmitry, Victor, Igor

**Files:** `TwinClassSearchService.java:73-79`, `TwinClassFieldSearchService.java:79-86`

```java
public Specification<TwinClassEntity> createFilterSpecification(TwinClassSearch search, UUID domainId) {
    Locale locale;
    try {
        locale = authService.getApiUser().getLocale();
    } catch (ServiceException e) {
        throw new RuntimeException(e);  // Breaks ServiceException contract
    }
```

**Recommendation:** Add `throws ServiceException` to `createFilterSpecification()` in `EntitySearchService` interface, or extract locale at the caller level.

---

## MEDIUM PRIORITY (can fix in follow-up)

### P5: @Transient pageFace — potential silent data loss in single-entity requests

**Found by:** Marina

When `TwinClassRestDTOMapper.map()` is called via `convert()` (single entity, not `convertCollection()`), `pageFace` is `null` because `beforeCollectionConversion()` is not invoked. Face silently disappears from response.

**Mitigation:** Add `twinClassService.loadFaces(src)` inline in `map()` when FaceMode is requested and pageFace is null.

### P6: Loss of default sort on deprecated endpoint twinClassSearchV1

**Found by:** Marina

`EntitySearchService.search()` calls `pagination.setSort(null)`, overriding the default sort from `@SimplePaginationParams(sortField = "key")`. Deprecated endpoint returns unordered results.

### P7: No LIMIT on GROUP BY count API

**Found by:** Victor

Count API with GROUP BY on high-cardinality field (e.g., `markerDataListId`) can return thousands of rows without pagination.

### P8: loadFaces() — two separate queries instead of batch

**Found by:** Dmitry

```java
// todo replace with single load
faceService.load(entities, ...pageFace...);
faceService.load(entities, ...breadCrumbsFace...);
```

Should use `faceService.load(entities, new LoadedField<>(...), new LoadedField<>(...))` for a single batch query.

### P9: Duplicate JOIN in I18nSpecification.joinAndSearchByI18NField

**Found by:** Victor

`root.join(fieldName, JoinType.LEFT)` always creates a new join. When both `nameI18nLikeList` and `nameI18nNotLikeList` are set, two identical LEFT JOINs are created. Pre-existing issue, worsened by more i18n fields.

---

## LOW PRIORITY

| Issue | Found by | Description |
|-------|----------|-------------|
| 27 Hibernate proxies per entity | Victor | 19 @ManyToOne in TwinClassEntity + 8 in TwinClassFieldEntity create lazy proxies. Consider `@BatchSize`. |
| SpecOnly convention inconsistency | Igor | `PermissionEntity.nameI18n` not renamed to `nameI18nSpecOnly` |
| Wasted DataList loading in count mapper | Igor | `beforeCollectionConversion` loads marker/tag DataLists, but `map()` has no DataList mapping |
| searchTwinClasses() without pagination | Dmitry | `findAll(Specification)` loads all records without LIMIT |

---

## Positive Changes

1. **LoadedField batch loading pattern** — unified loading via `LoadedField<E,T>` record with varargs. Reduced 4 permission queries to 1. Good architecture.
2. **needLoad() optimization** — skips related object loading when field not in groupFields. Efficient.
3. **Bug fix: editPermissionIdList** — was mapped to `viewPermissionIdList`, now correctly uses `editPermissionIdList`.
4. **I18n spec fix** — `TwinflowEntity.Fields.nameI18n` → `TwinClassEntity.Fields.nameI18nSpecOnly` — correct entity reference.
5. **ConfigService separation** — CRUD operations separated from search services. Clean single-responsibility.
6. **@Getter(AccessLevel.NONE) on SpecOnly** — prevents accidental LAZY proxy access from business logic.
7. **loadMarkerDataList refactored** — uses unified `dataListService.load()` instead of manual KitGrouped.

---

## Recommended Actions

### Before merge (blocking):
1. Fix P1: `DataListEntity` → `PermissionEntity` in TwinClassEntity (3 lines)
2. Fix P2: Add null-guard in `needLoad()` (1 line)
3. Fix P3: Add `isEmpty()` check in 4 mappers (4 lines)

### In same PR (recommended):
4. Fix P4: Remove RuntimeException wrapping

### Follow-up PR:
5. Fix P5-P9
6. Add integration tests for count/sort APIs
7. Add @BatchSize for entity classes

---

## Expert Panel Final Positions

**Марина «Скальпель»**: "НЕ мёржить. Три критических проблемы гарантированно вызовут runtime-ошибки. После исправлений P1-P3 — можно мёржить."

**Игорь «Телескоп»**: "APPROVE с условием. Блокирующие: NPE guards, RuntimeException. Желательные: SpecOnly конвенция, тесты."

**Дмитрий «Бин»**: "НЕ мёржить без исправления критического бага с типами. NPE guard обязателен. LoadedField паттерн — правильный."

**Тимур «Индекс»**: "НЕ мёржить. Типы сущностей — BLOCKER. После исправления — ОК, индексы для GROUP BY уже есть."

**Виктор «Секундомер»**: "Условно положительно. LoadedField — реальное улучшение. Критический баг с типами блокирует."
