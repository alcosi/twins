# Expert Panel Review: TWINS-850

**Date**: 2026-06-08
**Branch**: TWINS-850 → main
**Review rounds**: 2 (initial + re-review after fixes)

## Panel

| Expert | Role | Focus |
|--------|------|-------|
| Алексей «Навигатор» | Модератор | Facilitation, synthesis |
| Марина «Скальпель» | Critic / Devil's Advocate | Pre-Mortem, hidden assumptions |
| Игорь «Телескоп» | System Analyst | ATAM, NFR, dependencies |
| Дмитрий «Бин» | Java/Spring Boot | Code quality, JPA, patterns |
| Олег «Замок» | Security Architect | STRIDE, OWASP, Zero Trust |
| Тимур «Индекс» | Data Engineer/DBA | SQL, migrations, data integrity |

## Summary of Changes

TWINS-850 migrates permission model from inline `editPermissionId`/`deletePermissionId` fields on `TwinClassEntity` to a centralized `TwinActionPermission` table, using `TwinActionService` for permission checks.

### Changed Files (committed + uncommitted)

1. **TwinClassEntity.java** — `@Deprecated` on `editPermissionId`, `deletePermissionId`
2. **ErrorCodeTwins.java** — `TWIN_UPDATE_ACCESS_DENIED(11803)` + `TWIN_DELETE_ACCESS_DENIED(11804)` merged into `TWIN_ACTION_ACCESS_DENIED(11803, FORBIDDEN)`. `BUSINESS_ACCOUNT_INVALID(12202)` removed.
3. **TwinActionService.java** — `logNormal()` → `logShort()` in `checkAllowed()`
4. **TwinService.java** — Rewritten `checkDeletePermission()`, `checkUpdatePermission()`, new `checkCrossBusinessAccountAccess()`, batch versions
5. **TwinEraserService.java** — varargs → Collection, batch permission checks
6. **DraftService.java** — varargs → Collection for `draftErase()`
7. **V1.4.xx.01__TWINS-850_migrate_edit_delete_permissions.sql** — Data migration + UNIQUE index

---

## Review Round 1 — Initial Findings (5 experts)

### P0 BLOCKER #1 (FIXED): Migration in backlog = Security Regression

Migration in `migration_backlog/` = not executed by Flyway = all actions allowed.

**Status**: ✅ FIXED — migration moved at deploy time by process.

### P0 BLOCKER #2 (FIXED): Duplicate Error Code 12202

`BUSINESS_ACCOUNT_INVALID(12202)` duplicated `BUSINESS_ACCOUNT_USER_ALREADY_EXISTS(12202)`.

**Status**: ✅ FIXED — `BUSINESS_ACCOUNT_INVALID` removed. Cross-BA violation now throws `TWIN_ACTION_ACCESS_DENIED(11803, FORBIDDEN)`.

### P1 HIGH #3 (NOT ADDRESSED): Deprecated Fields Still Writable

`TwinClassService.java` lines 608-610 still writes to deprecated fields via API. Data drift after migration.

**Status**: ⚠️ Not addressed in this PR. Accepted as follow-up.

### P1 HIGH #4 (FIXED): HTTP Status Regression

Old: HTTP 400 BAD_REQUEST. Fixed: `TWIN_ACTION_ACCESS_DENIED` → `HttpStatus.FORBIDDEN`.

**Status**: ✅ FIXED.

### P1 HIGH #5 (NOT ADDRESSED): No Tests

No tests for `checkCrossBusinessAccountAccess()`, batch permission methods.

**Status**: ⚠️ Not addressed. Accepted as follow-up.

### P2 Issues (FIXED in Round 2)

| # | Issue | Status |
|---|-------|--------|
| N+1 in TwinEraserService | ✅ Fixed — batch `checkDeletePermission(Collection)` + `checkAllowed(Collection)` |
| No UNIQUE on `(twin_class_id, twin_action_id)` | ✅ Fixed — added unique index in migration |
| `ON CONFLICT DO NOTHING` | ✅ OK — Flyway prevents re-runs, no data drift scenario |

---

## Review Round 2 — Re-review After Fixes (3 experts: Марина, Дмитрий, Тимур)

### P0 BLOCKER (NEW): NPE in `checkUpdatePermissionBatch`

**File**: `TwinService.java`, `checkUpdatePermissionBatch` method

```java
public void checkUpdatePermissionBatch(Collection<TwinUpdate> twinCollection) throws ServiceException {
    List<TwinEntity> needCheckTwins = null;
    for (var twinUpdate : twinCollection) {
        if (!twinUpdate.isChanged() || !twinUpdate.isCheckEditPermission())
            continue;
        if (needCheckTwins == null) {
            needCheckTwins = new ArrayList<>();
        }
        needCheckTwins.add(twinUpdate.getTwinEntity());
        twinUpdate.setCheckEditPermission(false);
    }
    checkUpdatePermission(needCheckTwins);  // ← NULL if no twin passed filter!
}
```

If all twins have `isChanged() == false` or `isCheckEditPermission() == false`, `needCheckTwins` stays `null`. Then `checkUpdatePermission(null)` → `for (var twinEntity : null)` → **NPE** when user does NOT have `DOMAIN_TWINS_CREATE_ANY`.

**Fix** (one line):
```java
if (needCheckTwins != null)
    checkUpdatePermission(needCheckTwins);
```

**Status**: ❌ Must fix before merge.

### P2 MEDIUM: Error Code Message Mismatch

`TWIN_ACTION_ACCESS_DENIED(11803, "Twin can't be updated by current user")` — message says "updated" but is used for both update and delete (via `checkCrossBusinessAccountAccess`).

**Fix**: Change message to neutral: `"Twin action access denied for current user"`.

### P2 MEDIUM: Error Code 11804 Removed — Breaking Change

`TWIN_DELETE_ACCESS_DENIED(11804)` removed. Clients checking code 11804 will never receive it.

**Mitigation**: Verify with frontend team. If they only check HTTP status (403), no impact.

### P3 LOW: `checkDeletePermission(TwinEntity)` Doesn't Delegate to Collection

Unlike `checkUpdatePermission(TwinEntity)` which wraps in `singletonList` and delegates to collection version, `checkDeletePermission(TwinEntity)` stays as standalone. Results in single-entity `loadActions()` instead of batch.

**Mitigation**: Non-critical. Single-entity path is only used for single twin operations where N+1 doesn't apply.

### P3 INFO: `DOMAIN_TWINS_CREATE_ANY` Bypass Asymmetry

`checkUpdatePermission` has `DOMAIN_TWINS_CREATE_ANY` bypass, `checkDeletePermission` does not. This is **pre-existing behavior**, not introduced by this PR. Documented for awareness.

### Migration Assessment (Тимур)

- ✅ UNIQUE index on `(twin_class_id, twin_action_id)` — safe, btree prefix covers single-column lookup
- ✅ No duplicate data risk — no API/UI to create `twin_action_permission` records
- ✅ `ON CONFLICT DO NOTHING` — OK, Flyway prevents re-runs
- ✅ UUID generation correct and collision-safe
- 📝 TODO: Migrate CREATE permission in future PR

---

## Verdict (Round 2)

**CONDITIONALLY READY TO MERGE** — 1 new blocker to fix (NPE, 1 line).

### Must Fix Before Merge
1. Add null guard in `checkUpdatePermissionBatch`: `if (needCheckTwins != null) checkUpdatePermission(needCheckTwins);`

### Recommended (Can Follow Up)
2. Change `TWIN_ACTION_ACCESS_DENIED` message to neutral
3. Verify frontend doesn't depend on error code 11804
4. Add tests for batch permission methods and `checkCrossBusinessAccountAccess`
5. Plan removal of write-path for deprecated fields from `TwinClassService`

## Expert Final Positions

**Марина «Скальпель»**: "Значительно лучше. Один NPE-баг — фикс в одну строку. После исправления — merge. Асимметрия bypass — legacy, документировать."

**Дмитрий «Бин»**: "NPE — реальный баг, но тривиальный фикс. Остальное — P2/P3. После null guard — можно мёржить. Error code 11804 — проверить с фронтендом."

**Тимур «Индекс»**: "Миграция корректна. UNIQUE index безопасен. Дублей не будет. Merge после NPE-фикса."
