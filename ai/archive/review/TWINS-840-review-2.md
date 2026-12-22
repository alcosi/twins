# Expert Panel Review: TWINS-840 Uncommitted Changes

**Date:** 2026-06-05
**Branch:** TWINS-840
**Files changed:** 48 | +367 / -457 lines
**Task:** Code review of uncommitted changes — will anything break?

---

## Panel Composition

| Expert | Role | Focus |
|--------|------|-------|
| Алексей «Навигатор» | Moderator-Facilitator | Synthesis, tension points |
| Марина «Скальпель» | Devil's Advocate | Critical bugs, edge cases, pre-mortem |
| Игорь «Телескоп» | Systems Analyst | Dependencies, NFR, long-term consequences |
| Дмитрий «Бин» | Java/Spring Boot | JPA, Spring patterns, N+1, correctness |
| Тимур «Индекс» | Data/Database | Indexes, GROUP BY, query plans |
| Олег «Замок» | Security | Authorization, input validation, data exposure |

---

## Executive Summary

**Verdict: DO NOT COMMIT — 2 blocking runtime bugs found.**

Changes introduce new Twin search/count APIs (v4 search, v1 count), refactor search service hierarchy, rename system field constants, and add a BasicField enum. Architecture direction is correct (LoadedField pattern, EntitySearchService, BasicField enum), but two critical bugs make the new endpoints completely non-functional.

---

## BLOCKING ISSUES (must fix before commit)

### P0-1: TwinSortDTOReverseMapperV2 — InstantiationException (endpoint /search/v4 is dead)

**Severity:** CRITICAL | **Found by:** Марина, Дмитрий

**File:** `core/src/main/java/org/twins/core/mappers/rest/twin/TwinSortDTOReverseMapperV2.java`

```java
public class TwinSortDTOReverseMapperV2 extends RestSimpleDTOMapper<List<TwinSortDTOv1>, Map<UUID, SortDirection>> {
```

`RestSimpleDTOMapper.convert()` calls `type.getDeclaredConstructor().newInstance()` where `type = Map.class`. `Map` is an interface — **cannot be instantiated**. Result: `InstantiationException` on every call to `/private/twin/search/v4` with non-null `sorts`.

**Fix:**
```java
@Override
public Map<UUID, SortDirection> convert(List<TwinSortDTOv1> src, MapperContext mapperContext) throws Exception {
    if (src == null) return null;
    Map<UUID, SortDirection> dst = new LinkedHashMap<>();
    map(src, dst, mapperContext);
    return dst;
}
```

---

### P0-2: TwinCountRestDTOMapper.beforeCollectionConversion — NoSuchElementException

**Severity:** HIGH (blocking) | **Found by:** Марина, Дмитрий, Игорь, Тимур

**File:** `core/src/main/java/org/twins/core/mappers/rest/twin/TwinCountRestDTOMapper.java:86`

```java
var someCount = srcCollection.iterator().next();  // Crash on empty collection!
```

When `countByGroupFields()` returns empty list (filter matched no records), `iterator().next()` throws `NoSuchElementException`. Endpoint `/private/twin/count/v1` returns 500 instead of empty response.

**Fix:** Add at the start:
```java
if (srcCollection.isEmpty()) return;
```

---

## HIGH PRIORITY (should fix before commit)

### P1-1: Empty if-block in createSortSpecification — dead code

**Severity:** HIGH | **Found by:** Марина, Игорь, Дмитрий

**File:** `TwinSearchServiceV2.java` lines 120-123

```java
var basicField = TwinEntity.BasicField.convertOrNull(twinClassFieldId);
if (basicField != null) {
    // EMPTY BLOCK — nothing happens
}
```

Variable computed but never used. Below it, a manual if-chain duplicates logic that `BasicField` enum was meant to replace. Incomplete refactoring.

**Fix:** Either complete the refactoring (switch by `basicField`) or remove the empty block.

---

### P1-2: No input validation on new DTOs

**Severity:** HIGH | **Found by:** Олег

Files: `TwinSearchRqDTOv2`, `TwinCountRqDTOv1`

No `@Valid` on `@RequestBody`. No `@Size` on `sorts` (List) or `groupFields` (Set). Attacker with valid credentials can send 10,000 sort fields — each triggers a DB lookup via `findEntitySafe()` — effective DoS.

**Fix:**
```java
@Size(max = 10)
public List<TwinSortDTOv1> sorts;

@Size(max = 5)
public Set<UUID> groupFields;
```
And add `@Valid` to controller `@RequestBody` parameters.

---

### P1-3: Outdated @Schema documentation in TwinCountRqDTOv1

**Severity:** MEDIUM | **Found by:** Марина, Игорь, Дмитрий

**File:** `TwinCountRqDTOv1.java:20`

```java
@Schema(description = "... TWIN_CLASS_FIELD_TWIN_STATUS, TWIN_CLASS_FIELD_TWIN_OWNER_USER, TWIN_CLASS_FIELD_TWIN_CREATOR_USER, TWIN_CLASS_FIELD_TWIN_HEAD")
```

References old constant names (without `_ID` suffix). Appears in Swagger UI and generated TypeScript DTOs.

**Fix:** Update to `TWIN_CLASS_FIELD_TWIN_STATUS_ID`, `TWIN_CLASS_FIELD_TWIN_OWNER_USER_ID`, etc.

---

### P1-4: Inconsistent constant renaming — ASSIGNEE_USER without `_ID` suffix

**Severity:** MEDIUM | **Found by:** Марина, Дмитрий

**File:** `SystemEntityService.java`

Four constants renamed with `_ID` suffix: `OWNER_USER_ID`, `CREATOR_USER_ID`, `HEAD_ID`, `STATUS_ID`. But `TWIN_CLASS_FIELD_TWIN_ASSIGNEE_USER` kept its old name.

**Question to developer:** Is this intentional (assignee field name doesn't end with "id" in the entity — it's `assignerUserId` not `assigneeUserId`) or an oversight?

---

## MEDIUM PRIORITY (can fix in follow-up)

### P2-1: Count API without LIMIT — can return 10k+ groups

**Found by:** Тимур, Олег

`CountQueryExecutor.executeGroupedCount()` has no row limit. If `GROUP BY owner_user_id` on a table with 100k unique users — all 100k rows return to Java memory.

**Recommendation:** Add `query.setMaxResults(10_000)` as a safety ceiling.

### P2-2: Sort logic duplication between TwinSearchServiceV2 and TwinSorterTwinField

**Found by:** Игорь, Дмитрий

Both contain independent if-chains for the same system field UUIDs. Adding a new BasicField requires updating 3+ places: enum, `createSortSpecification`, `TwinSorterTwinField.convertOrNull`.

**Recommendation:** Refactor `createSortSpecification` to use switch by `BasicField` enum.

### P2-3: SearchByAlias.sortFields — dead code

**Found by:** Игорь

Field added to `SearchByAlias` but never mapped or used. No reverse mapper, no usage in search services.

**Recommendation:** Remove or implement.

### P2-4: Double authService.getApiUser() call in delegation

**Found by:** Игорь, Дмитрий

`TwinSearchService.createTwinEntitySearchSpecification()` calls `authService.getApiUser()`, then passes `domainId` and `locale` to `TwinSearchServiceV2.createFilterSpecification()`, which internally calls `authService.getApiUser()` again. Not a bug, but parameters are unused.

### P2-5: CORS wildcard on private endpoints

**Found by:** Олег

`@CrossOrigin(origins = "*")` on `TwinListController`. Enables any website to call `/private/` endpoints.

**Recommendation:** Restrict to specific origins or remove.

### P2-6: Data enumeration via Count API

**Found by:** Олег

GROUP BY `ownerUserId` reveals all users in domain + their entity counts. Any user with `TWIN_VIEW` permission can enumerate.

**Recommendation:** Consider requiring elevated permission for count API, or suppress groups with count < N.

---

## POSITIVE CHANGES

1. **TwinEntity.BasicField enum** — replaced 14 if-blocks in `SystemEntityService.getTwinSystemFieldValue()` with 3 lines. Clean, extensible.
2. **TwinService.loadHead()** via generic `load()` — eliminates code duplication. Semantically equivalent to old `KitGrouped` implementation.
3. **@Getter(AccessLevel.NONE) on SpecOnly fields** — prevents accidental lazy proxy access from business code.
4. **Batch loading in TwinCountRestDTOMapper** — `beforeCollectionConversion` loads related entities in bulk, avoiding N+1.
5. **All FK indexes present** — verified: `twin_class_id`, `twin_status_id`, `head_twin_id`, `owner_user_id`, `assigner_user_id`, `created_by_user_id` all have btree indexes.
6. **Entity mappings correct** after `nameI18n` → `nameI18nSpecOnly` rename — `@JoinColumn(name=)` unchanged, column mapping intact.
7. **No circular dependency** between `TwinSearchService` and `TwinSearchServiceV2`.

---

## Recommended Actions

### Before commit (blocking):
1. Fix P0-1: Override `convert()` in `TwinSortDTOReverseMapperV2` with `new LinkedHashMap<>()`
2. Fix P0-2: Add `isEmpty()` check in `TwinCountRestDTOMapper.beforeCollectionConversion()`
3. Fix P1-1: Remove empty if-block or complete refactoring in `createSortSpecification`

### In same commit (recommended):
4. Fix P1-2: Add `@Size` constraints on DTOs + `@Valid` on controller
5. Fix P1-3: Update @Schema documentation in `TwinCountRqDTOv1`
6. Clarify P1-4: Is `ASSIGNEE_USER` naming intentional?

### Follow-up PR:
7. Add LIMIT protection on Count API
8. Refactor sort logic to use BasicField enum switch
9. Remove dead code (SearchByAlias.sortFields)
10. Restrict CORS origins
11. Add integration tests for new endpoints

---

## Expert Panel Final Positions

**Марина «Скальпель»:** "НЕ коммитить. TwinSortDTOReverseMapperV2 — гарантированный InstantiationException, делает v4 endpoint мёртвым. TwinCountRestDTOMapper — NoSuchElementException при пустом результате. После исправлений P0 — можно коммитить."

**Игорь «Телескоп»:** "APPROVE с условием. Блокирующие: InstantiationException в маппере, NPE guards, пустой if-блок. Положительно: BasicField enum, loadHead refactoring, нет circular dependencies. Желательно: убрать дублирование sort-логики."

**Дмитрий «Бин»:** "НЕ коммитить. Map-как-interface в RestSimpleDTOMapper — классическая ошибка, которую должен поймать review. NoSuchElementException — must fix. После исправлений — архитектурное направление правильное."

**Тимур «Индекс»:** "APPROVE с условием. Индексное покрытие полное, entity mappings корректны. Блокирующее: пустой if-блок (может привести к silent wrong behavior). Рекомендация: hard limit на Count API."

**Олег «Замок»:** "APPROVE с условием. Security: добавить @Valid + @Size на DTOs (DoS risk), ограничить CORS, рассмотреть rate limiting на count API. SQL injection — mitigated через whitelist."

---

*Protocol generated by "Expert Panel" skill*
