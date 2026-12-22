# PR #1023: "TWINS-415: dbu manage protected APIs" — Expert Panel Review

**Date:** 2026-06-10
**Branch:** TWINS-415 → main
**Changes:** 20 files, +318 / -24
**Mergeable:** True (clean)

## Panel Composition

| Expert | Role | Focus |
|---|---|---|
| Марина «Скальпель» | Critic / Devil's Advocate | Pre-Mortem, corner cases, hidden assumptions |
| Игорь «Телескоп» | System Analyst | Dependencies, NFR, technical debt |
| Дмитрий «Бин» | Java/Spring Architect | Spring patterns, anti-patterns, code quality |
| Олег «Замок» | Security Architect | STRIDE threat model, OWASP, tenant isolation |

---

## Verdict: DO NOT MERGE without fixes

**2 blockers must be resolved before merge. 3 strong recommendations for follow-up.**

---

## Blockers (must fix before merge)

### BLOCKER-1: Missing Flyway migration for BUSINESS_ACCOUNT_USER_* permissions

**Severity:** HIGH (functional — v2 endpoints completely broken)
**Consensus:** ALL 4 experts flagged this

5 new permission constants added to `Permissions.java`:
- `BUSINESS_ACCOUNT_USER_MANAGE` (00000000-0000-0004-0058-000000000001)
- `BUSINESS_ACCOUNT_USER_CREATE` (00000000-0000-0004-0058-000000000002)
- `BUSINESS_ACCOUNT_USER_VIEW` (00000000-0000-0004-0058-000000000003)
- `BUSINESS_ACCOUNT_USER_UPDATE` (00000000-0000-0004-0058-000000000004)
- `BUSINESS_ACCOUNT_USER_DELETE` (00000000-0000-0004-0058-000000000005)

**Problem:** No Flyway migration inserts these UUIDs into the `permission` table. `PermissionService.currentUserHasPermission()` queries permissions from DB by UUID. Without records in `permission` table, `@ProtectedBy` aspect always throws `NO_REQUIRED_PERMISSION`.

**Fix:** Add Flyway migration:
```sql
INSERT INTO permission (id, key, permission_group_id) VALUES
  ('00000000-0000-0004-0058-000000000001', 'BUSINESS_ACCOUNT_USER_MANAGE', '00000000-0000-0000-0005-000000000001'),
  ('00000000-0000-0004-0058-000000000002', 'BUSINESS_ACCOUNT_USER_CREATE', '00000000-0000-0000-0005-000000000001'),
  ('00000000-0000-0004-0058-000000000003', 'BUSINESS_ACCOUNT_USER_VIEW', '00000000-0000-0000-0005-000000000001'),
  ('00000000-0000-0004-0058-000000000004', 'BUSINESS_ACCOUNT_USER_UPDATE', '00000000-0000-0000-0005-000000000001'),
  ('00000000-0000-0004-0058-000000000005', 'BUSINESS_ACCOUNT_USER_DELETE', '00000000-0000-0000-0005-000000000001')
ON CONFLICT (id) DO NOTHING;
```

**Note:** Also need to add permission grants in the relevant permission schema for appropriate roles.

---

### BLOCKER-2: `switchBusinessAccountResolver` bypasses security guard

**Severity:** CRITICAL (security — potential cross-tenant access)
**Consensus:** ALL 4 experts flagged this

**Original code** (`setBusinessAccountResolver`):
```java
// do not change this code, because of security issues
// if the businessAccount is already resolved, changing the resolver should not make any sense
this.businessAccountResolver = businessAccountResolver;
if (NOT_SPECIFIED.equals(this.businessAccountId))
    this.businessAccountId = null;
```

**New code** (`switchBusinessAccountResolver`):
```java
this.businessAccountResolver = businessAccountResolver;
this.businessAccountId = null;   // forcibly resets
this.businessAccount = null;     // forcibly resets
```

**Impact in `BusinessAccountService.addBusinessAccount`:**
- Before: BA resolver set only if BA not yet specified (safe)
- After: BA resolver ALWAYS switched, even if user already in a different BA context
- `checkMembershipMode(false)` disables membership check for the new BA

**Risk:** In a multi-tenant system, this allows a user authenticated in BA-A to switch context to BA-B without proper authorization. Any future developer can call this public method "for convenience."

**Recommended fixes (pick one):**
1. Make `switchBusinessAccountResolver` package-private with explicit Javadoc warning
2. Add authorization check inside the method (verify caller has BA_SWITCH permission)
3. Add WARN-level audit log with requestId, userId, old BA, new BA

---

## Strong Recommendations (fix before merge or immediately after)

### REC-1: URL versioning inconsistency

**Severity:** MEDIUM (API consumer confusion)

V2 methods use `/v1` in URL for domain endpoints:
- `domainBusinessAccountAddV2` → `@PostMapping("/private/domain_business_account/v1")`
- `domainBusinessAccountDeleteV2` → `@DeleteMapping("/private/domain_business_account/{id}/v1")`
- `domainUserAddV2` → `@PostMapping("/private/domain_user/v1")`
- `domainUserDeleteV2` → `@DeleteMapping("/private/domain_user/{userId}/v1")`

Meanwhile BA endpoints correctly use `/v2`:
- `businessAccountDeleteV2` → `@DeleteMapping("/private/business_account/{id}/v2")`

**Fix:** Use consistent versioning. Either add `/v2` to all domain endpoints, or use header-based versioning.

### REC-2: `existsByEmail` case sensitivity

**Severity:** MEDIUM (data integrity)

```java
boolean existsByEmail(String email); // case-sensitive!
```

`'Admin@test.com'` and `'admin@test.com'` are treated as different emails. Race condition possible between `existsByEmail` check and `INSERT`.

**Fix:**
```java
@Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END FROM UserEntity u WHERE LOWER(u.email) = LOWER(:email)")
boolean existsByEmailIgnoreCase(@Param("email") String email);
```
Plus DB constraint: `CREATE UNIQUE INDEX ... ON user_table (LOWER(email))`.

### REC-3: Duplicate `operationId` in Swagger

**Severity:** MEDIUM (broken OpenAPI code generation)

`DomainBusinessAccountDeleteController.domainBusinessAccountDeleteV2` has `operationId = "domainBusinessAccountDeleteV1"` — conflicts with the v1 method.

**Fix:** Change to `domainBusinessAccountDeleteV2`.

---

## Positive Changes (approve as-is)

| Change | Assessment |
|---|---|
| Singleton instances for stateless resolvers | Good — reduces GC pressure, correct pattern |
| Auth token validation in `MainResolverAuthToken` | Good — explicit null check instead of implicit NPE |
| `@ProtectedBy` permission-based authorization | Good direction — proper permission enforcement |
| `@Deprecated` on v1 endpoints | Good — clear deprecation signal |
| Email validation with `EmailValidator` | Good — proper format check |
| Early return for `SaveMode.none` | Acceptable — but document the implicit contract |

---

## Risk Matrix

| Risk | Probability | Impact | Level | Mitigation |
|---|---|---|---|---|
| V2 endpoints always return 403 (no permissions in DB) | **Certain** | High | **BLOCKER** | Add Flyway migration |
| Cross-tenant BA switching via `switchBusinessAccountResolver` | Medium | Critical | **BLOCKER** | Restrict visibility + audit |
| Email case-sensitivity duplicates | Medium | Medium | Medium | `LOWER()` + unique index |
| Race condition on `existsByEmail` | Low | Medium | Low | DB unique constraint catches it |
| API consumer confusion from inconsistent versioning | High | Low | Medium | Unify URL patterns |
| Silent failure if `api.unsecured.enable` not set | Low | Low | Low | Add default value `:false` |
| `addUserSmart` without `@Transactional` | Medium | Medium | Medium | Wrap in transaction |

---

## Questions for Author

1. Is there a Flyway migration for `BUSINESS_ACCOUNT_USER_*` permissions planned in a separate PR/branch?
2. What is the intended lifecycle of `switchBusinessAccountResolver`? Is it meant to be used only in `BusinessAccountService.addBusinessAccount` or broadly?
3. Are there existing clients using v1 endpoints that will break when `apiUnsecured.enable=false` in production?
4. Is the URL pattern `/v1` for v2 domain endpoints intentional (different path structure = different version)?

---

## Sources

- [Spring Framework API Versioning](https://docs.spring.io/spring-framework/reference/web/webmvc-versioning.html)
- [OWASP Multi-Tenant Security Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Multi_Tenant_Security_Cheat_Sheet.html)
- [OWASP A01:2021 — Broken Access Control](https://owasp.org/Top10/2021/A01_2021-Broken_Access_Control/)
- [Spring Method Security — Official Docs](https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html)
- [Vlad Mihalcea: Spring Data Exists Query](https://vladmihalcea.com/spring-data-exists-query/)
- [How to Deprecate a REST API](https://zuplo.com/learning-center/deprecating-rest-apis)
- [API Versioning Strategies Best Practices](https://daily.dev/blog/api-versioning-strategies-best-practices-guide)
- [When Multi-Tenant Isolation Falls Apart](https://mixbanana.medium.com/when-multi-tenant-isolation-completely-falls-apart-2b969110d400)
- [Multi-Tenant Security with Spring Boot](https://www.javacodegeeks.com/2025/05/implementing-multi-tenant-security-with-spring-boot-and-spring-security.html)
