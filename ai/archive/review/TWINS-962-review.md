# PR-TWINS-962 — Expert Panel Code Review

**Branch:** `TWINS-962` → `main`
**Commit:** `09a6d665b` — "TWINS-962: [refactor] class/status APIs to accept new icon resources"
**Scope:** `git diff main...HEAD` — 13 files, +161/−109
**Date:** 2026-12-07
**Verdict: MERGE WITH MUST-FIX (5/5)**

---

## 1. Panel

| Expert | Role | Focus |
|---|---|---|
| Алексей «Навигатор» | Moderator (core) | Facilitation, tension mapping, synthesis |
| Марина «Скальпель» | Critic / Devil's Advocate (core) | Corner cases, pre-mortem, steel-manning |
| Игорь «Телескоп» | System Analyst (core) | Dependencies, API compat, tech debt, ATAM |
| Дмитрий «Бин» | Java / Spring Boot | Transactions, Lombok, exceptions, contracts |
| Олег «Замок» | Security (OWASP) | Multipart upload, authz, XSS, DoS |
| Виктор «Секундомер» | Performance | N+1, memory, streams, caches, sort joins |

Diff exported to `Temp/twins962_review_diff.txt` (666 lines) as the shared review input.

## 2. What the branch does (neutral)

1. `TwinClassCreateDTOv1`/`TwinClassUpdateDTOv1` += `iconLightLink`/`iconDarkLink` (`multipart://<part_name>` links) — mirrors the pre-existing twin_status contract.
2. New `TwinStatusSave` aggregate (entity + nameI18n + descriptionI18n + `FileData` icons), `TwinClassSave` += the same `FileData` fields. Service APIs are aggregate-only; the parallel-lists API (5 aligned lists on the status path) removed.
3. Multipart `/private/twin_class/v2` create/update rewritten from fixed shared `@RequestPart iconLight/iconDark` to `MultipartHttpServletRequest` + `collectFiles` + per-item `resolveMultipartFile`, with fallback to legacy shared parts.
4. Copy-paste bug fixed in `TwinClassService.updateTwinClassIcons`: the iconDark branch wrote LIGHT fields.
5. `ResourceSortField` += `storageName` (LEFT join via `storageSpecOnly` → `StorageEntity.description`) and `isPublic`.
6. `TwinStatusBatchAtomicityIntegrationTest` migrated to the aggregate API.

## 3. Round 1 — independent positions (summary)

### Марина «Скальпель» — merge with must-fix
- **#1 MAJOR must-fix**: shared `FileData` (single `InputStream`) distributed to all batch items without own link; storager reads AND closes the stream on item 1 → item 2+ fails (local: `ServiceException`, batch rollback; S3: likely silent 0-byte files). The new `@Operation` summary documents exactly this broken path.
- **#2 MAJOR must-fix**: null `twinClassCreates` → NPE → 500 (regression: old code delegated to service where `isEmpty` → 200 empty). Class RQ v2 has no `@NotEmpty`/`@Size` while `TwinStatusCreateRqDTOv1` has `@NotEmpty @Size(max=50)`.
- **#3 MAJOR-low**: parallel-index across filtering `convertCollection` (skips nulls) → icon misassignment or 500.
- #4 OpenAPI regression (parts hidden behind `@Schema(hidden)`), #5 case-bug in `resolveMultipartFile` (cambium), #6 `storageName`→`description` naming, #7 orphan files on outer rollback, #8 silent ignore of non-multipart links, #9 duplicate `setHeadTwinClassId` in mapper V2 (pre-existing), #10 no tests for the new behavior incl. the dark-icon fix.
- Pre-Mortem: (1) day-one incident "batch of 5 classes with a shared icon fails on class 2"; (2) 500 on omitted `twinClassCreates` from a generated client; (3) icon of class A lands on class B, discovered 3 weeks later, no errors in logs.
- Steel-man against the refactor: "fixed `@RequestPart` was self-documenting in Swagger; per-item machinery added without a single test" — direction is right (per-item is the only scalable contract), execution needs must-fixes.

### Игорь «Телескоп» — merge with must-fix
- Dependency map clean: all changed signatures are consumed only by the 4 controllers + migrated test; no gRPC/GraphQL/draft overlap; `createStatus(TwinClassEntity, String, String)` overload untouched (TwinClassService:410).
- **MAJOR-1** = same shared-stream defect (must-fix + integration test). **MAJOR-2**: orphan files in storage when the outer batch transaction rolls back (pre-existing, systemic — needs reaper or tx-synchronization).
- MINOR-1 OpenAPI regression; MINOR-2 layer asymmetry (class path: mapper builds the aggregate; status path: controller assembles manually); MINOR-3 case-bug; MINOR-4 `storageName` naming; MINOR-5 silent ignore of external links; MINOR-6 no icon-delete semantics (null = keep).
- Notes self-invocation atomicity of `createStatuses` rests on the inner `@Transactional` being silently ignored — only the integration test guards it.
- Tech debt killed: 5-parallel-lists API, dark→light bug, sort gap. Added: legacy fallback without deprecation plan; pattern not extended to domain/face_* icons (1-2 days + separate wave). Must-fix package estimate: ~4 hours.

### Дмитрий «Бин» — merge with must-fix
- **#1 MAJOR must-fix** = same shared-stream defect; verified `StoragerLocalStatic.addFileInternal:79` closes the stream (try-with-resources). Fix: per-item resolve (fresh stream per consumer) or buffer once → `ByteArrayInputStream`.
- #2 index-alignment (null-skip in `convertCollection`), #3 untyped error on the shared path (`convert` → checked IOException → generic 500 vs typed `MULTIPART_FILE_IS_NOT_PRESENTED` on the per-item path), #4 silent ignore of non-multipart links, #5 Lombok exposure of `FileData` (InputStream) in `@Data` equals/hashCode/toString — latent trap (`@EqualsAndHashCode.Exclude` + `@ToString.Exclude`), #6 `storageName` contract naming.
- Verified: `@SneakyThrows` removal is legal (`mapRequest` throws unchecked); `convert(null)` → null; sort join is LEFT to-one (COUNT safe); deleted overloads have no remaining callers; transactional annotations in place; atomicity test migrated.

### Олег «Замок» — merge with must-fix
- Clean: `@ProtectedBy` in place; domainId only from `ApiUser` (tenant isolation clean); `multipart://` resolves strictly within the same request (no SSRF); UUID-based storage keys (path traversal closed); Tika content sniffing; `@Loggable` off on multipart; orphan cleanup on inner save failure.
- **MAJOR #1**: stored XSS via public SVG served INLINE with file-derived content-type (`/public/resource/{id}/v1`); default allowlist permits SVG; branch widens the surface to TWIN_CLASS_CREATE/UPDATE. Root is pre-existing (TWINS-960/status path) — fix in the base (`ResourceService`/serving): code-level MIME floor image/* minus SVG, `X-Content-Type-Options: nosniff` / `Content-Disposition: attachment` / CSP sandbox. **Must-fix before release, not necessarily in this PR.**
- **MAJOR #2**: implicit `RESOURCE_CREATE` bypass (resource created as side effect of class/status permission). Position: by-design (icons must be public for `<img>`) + MIME floor, but the decision must be EXPLICIT (javadoc).
- **MAJOR #3**: DoS surface — 100MB/500MB multipart limits + unbounded batch + single transaction. Mitigation: `@Size` on batch lists; platform-level limits review.
- MINOR: unsanitized `originalFileName` stored and echoed in DTO/UI; ETag discloses `storageFileKey`; case-bug in `resolveMultipartFile`; orphaned old resources on icon update; user input echoed in error message.

### Виктор «Секундомер» — merge with must-fix
- Scale baseline: design-time/admin API, batches 1–20 (worst ~100), icons ≤1MB per storager config, multipart parts go to temp files not heap. NOT a hot path.
- **P1 BLOCKER** = same shared-stream defect (100% failure on documented feature, batch >1). Fix (a) per-item fresh stream — few lines; (b) dedup single resource — better perf but shared-ownership semantics. Question: is the shared fallback needed at all?
- P2 MINOR: per-icon `addResource` N+1 (storage SELECT per icon — `StorageService` cache=NONE); batch pattern `ResourceService.createResources` exists (TWINS-960) as the reference. MINOR at current scale; upgrade if import batches of hundreds are confirmed.
- P3 MINOR: status saved twice when icons present (processIcons after save). P4 MINOR: `evictClassesCache` + ltree per item (pre-existing). P5 MINOR: orphan files on outer rollback; old resource not deleted on icon update. P6: against an `isPublic` index (academic at this scale).
- Confirmed correct: end-to-end streaming (no full-file buffering), `@Loggable` off, bulk `findEntitiesSafe` + single cache-evict collector in `updateTwinClasses`, dark→light fix.

## 4. Round 2 — clash of positions

### T1. Severity of the shared-stream defect: BLOCKER vs MAJOR
Виктор (BLOCKER: 100% failure on the documented path) vs Марина/Игорь/Дмитрий (MAJOR must-fix). **Resolved: terminological** — all agree it must be fixed before merge; fix is ~3 lines. Victor's BLOCKER recorded as the upper-bound severity.

### T2. DoS limits: Олег (MAJOR) vs Виктор (LOW)
Олег: 100/500MB + unbounded batch = heap/lock exhaustion by an authorized user. Виктор: admin API, tiny icons, temp-file storage, storager 1MB cap — platform topic, not this branch. Марина's compromise already exists in the codebase: status-RQ has `@Size(max=50)`. **Consensus: `@NotEmpty @Size(max=50)` + `@NotNull` elements on both class RQ v2 lists (must-fix); global 100/500MB limits — platform follow-up.**

### T3. Legacy shared fallback: fix or delete?
Виктор/Игорь: deleting is cheaper than fixing. Марина: this is the path FE uses today; wire-compat with the old fixed-`@RequestPart` contract. **Consensus: fix now (cheaper than coordinating a breaking change); deprecation/delete decision — open question to FE, recorded as follow-up.**

### T4. Fix shape: (a) per-item fresh stream vs (b) dedup single resource
Виктор proposed (b) for perf; Дмитрий/Игорь objected on ownership semantics (future icon-delete flow; resourceId uniqueness per class). **Consensus 5/5: (a) — `resolveMultipartFile("multipart://iconLight"/"iconDark", filesMap)` inside the loop; shared variables removed.** Side benefit: per-item path yields typed `MULTIPART_FILE_IS_NOT_PRESENTED` instead of generic 500 (Дмитрий #3 resolved for free).

### T5. SVG/XSS MIME-floor (Олег): merge-blocking?
Олег himself classifies it as fixable in a follow-up **before release** (root pre-exists in TWINS-960 serving). Дмитрий: fix at the base, not locally. **Consensus: not merge-blocking; mandatory pre-release platform ticket (MIME floor + nosniff/CSP on public serving).**

### T6. Index-misalignment guard (Марина #3)
Марина: strongly advised. Дмитрий: MINOR, cheap insurance. **Consensus: merged into must-fix №2 — `List<@NotNull …>` elements + `@NotEmpty` reject malformed input before conversion.**

## 5. Round 3 — deepening: defaults for out-of-panel facts

1. **Does FE use shared parts for batch >1?** Unknown to the panel. Default: keep + fix the fallback; FE decides deprecation.
2. **Resource-as-side-effect model** (Олег #2): icons must be public for `<img>` — by-design; must be EXPLICIT: javadoc on `saveIconResourceIfExist` (one-liner, in must-fix package).
3. **Tests** (Марина #10): minimal integration test "batch of 2+ classes with shared icon" (would have caught must-fix №1) + regression test for the dark-icon fix → must-fix №3. Broader contract tests (per-item/mixed/null-list/null-element) — follow-up.

## 6. Quality Gates

- [x] All 5 experts spoke
- [x] Марина produced counterarguments (steel-man + 3 pre-mortem scenarios)
- [x] Each expert applied their antipatterns checklist
- [x] Recommendations are concrete (file:line + mitigation)
- [x] Risks have mitigation strategies
- [x] ≥2 external sources with URLs (see §9)
- [x] Disagreements documented (T1–T6; one open: BLOCKER-vs-MAJOR severity label)

## 7. Final synthesis

### Must-fix (before merge, ~4h total)

| # | Finding | Files | Fix |
|---|---|---|---|
| 1 | Shared `InputStream` reused across batch items (found independently by 4/5 experts; externally confirmed single-use semantics) | TwinClassCreateController.java:118-126, TwinClassUpdateController.java:122-130 | Resolve per item inside the loop: `MultipartFileUtils.resolveMultipartFile("multipart://iconLight", filesMap)` / `("multipart://iconDark", …)`; drop the shared variables |
| 2 | Class RQ v2 lists unvalidated: null list → NPE 500 (regression); no batch cap; null elements shift parallel indices | TwinClassCreateRqDTOv2.java:17-19, TwinClassUpdateRqDTOv2 | `@NotEmpty @Size(max = 50)` on the list + `@NotNull` on elements (mirrors `TwinStatusCreateRqDTOv1`) |
| 3 | No test covers the changed behavior | core/src/test/.../integration | Integration test: batch of 2+ classes with a shared `iconLight` part (catches #1) + regression test for the dark-icon fix |
| 4 | Resource creation as side effect is implicit | TwinClassService.saveIconResourceIfExist, TwinStatusService.saveIconResourceIfExist | Javadoc: creating a public resource is by-design for icon flows |

### Follow-ups (after merge)

| Priority | Item | Owner context |
|---|---|---|
| **High (before release)** | Platform MIME floor for icon/public-resource path (image/*, exclude or sanitize SVG) + `X-Content-Type-Options: nosniff` / `Content-Disposition: attachment` / CSP sandbox on `/public/resource` serving | TWINS-960 platform ticket (Олег #1) |
| High | OpenAPI documentation of multipart endpoints (parts hidden behind `@Schema(hidden)`; contract exists only in summary prose) | Игорь MINOR-1 / Марина #4 |
| Medium | Case-sensitivity bug in `MultipartFileUtils.resolveMultipartFile` (`toLowerCase` guard vs case-sensitive `replaceFirst`) — fix in cambium | Олег #6 / Игорь MINOR-3 / Марина #5 |
| Medium | Orphan files in storage on outer transaction rollback (systemic; reaper or tx-synchronization) | Игорь MAJOR-2 / Виктор P5 / Олег #7 / Марина #7 |
| Medium | Delete the old resource when an icon is replaced (update paths) | Олег #7 / Виктор P5 |
| Medium | Explicit 400 on non-multipart scheme in icon links (instead of silent ignore) | Дмитрий #4 / Игорь MINOR-5 / Марина #8 / Олег Q3 |
| Medium | `@EqualsAndHashCode.Exclude` + `@ToString.Exclude` on icon `FileData` fields of save aggregates | Дмитрий #5 |
| Low | Document `ResourceSortField.storageName` = `storage.description` | Дмитрий #6 / Игорь MINOR-4 / Марина #6 |
| Low | Javadoc for the Save-aggregate pattern on `TwinClassSave` icon fields; align status path with class path (mapper builds the aggregate) | Игорь MINOR-2 |
| Low | Deprecation decision for legacy shared parts (question to FE) | Виктор Q2 / Игорь Q1 / Марина Q2 |
| Low | Icon-delete semantics (currently null = keep; no way to unset) | Игорь MINOR-6 |
| Low | Platform review of 100/500MB multipart limits | Олег #3 |
| Low | Per-icon N+1 → generalize `ResourceService.createResources` for icon flows (if batch sizes grow) | Виктор P2 |
| Low | Status double-save when icons present; per-item cache eviction + ltree (pre-existing) | Виктор P3/P4 |
| Low | Duplicate `.setHeadTwinClassId(...)` in `TwinClassCreateRestDTOReverseMapperV2` (pre-existing) | Марина #9 |
| Low | Unsanitized `originalFileName` stored/echoed; ETag discloses `storageFileKey` (pre-existing, TWINS-960) | Олег #4/#5 |

### What the panel confirmed as good (no action)

- Aggregate pattern (`TwinClassSave`/`TwinStatusSave`/`TwinLinkSave`) eliminates the index-misalignment class of the 5-parallel-lists API.
- Dark→light copy-paste fix verified correct (TwinClassService.java:518-535).
- Dependency map fully closed inside the commit; v1 endpoints behaviorally unchanged; no gRPC/GraphQL/draft overlap; wire compatibility of the multipart contract preserved.
- Batch atomicity preserved (outer `@Transactional`) and guarded by the migrated integration test; both single and list overloads `@Transactional` — no self-invocation trap on the class path.
- Security baseline: `@ProtectedBy` present, tenant isolation clean, `multipart://` confined to the request, UUID storage keys, Tika sniffing, `@Loggable` off on multipart, orphan cleanup on inner save failure.
- End-to-end streaming (no full-file buffering); LEFT to-one join sort is COUNT-safe; `ResourceSortField` extension is backward compatible.

### Recorded disagreement

Severity label for must-fix №1: Виктор — BLOCKER; Марина/Игорь/Дмитрий — MAJOR. No impact on actions (fix before merge either way).

## 8. Insights

- The single highest-value find (shared `InputStream`) was discovered **independently by 4 of 5 experts** with three different failure-mode analyses (exception on local storager / silent 0-byte file on S3 / Tika octet-stream rejection) — a strong convergence signal that justified the must-fix classification without debate.
- The branch fixed a real production bug (dark→light) but shipped it without a regression test — the panel's №1 test ask.
- The most strategic open question is not technical but contractual: whether the legacy shared-part fallback should exist at all (FE decision).
- The pre-existing systemic issue worth a platform ticket is orphan storage files on outer transaction rollback (affects all resource-creating batch flows, not only icons).

## 9. Sources

- OWASP File Upload Cheat Sheet — https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html
- Baeldung — Streaming Multipart Data in Spring — https://www.baeldung.com/spring-streaming-multipart-data
- Spring Framework Javadoc — `CommonsMultipartFile.getInputStream()` (single-use stream contract) — https://docs.spring.io/spring-framework/docs/5.0.x/javadoc-api/org/springframework/web/multipart/commons/CommonsMultipartFile.html

All code-level claims were verified directly against the repository (controllers, services, `MultipartFileUtils`, `StoragerLocalStatic`/`StoragerAbstractChecked`, `ResourceService`, mappers, DTOs, test). Experts deliberately skipped web search where repository verification was sufficient; the sources above cover the general practices invoked (file upload security, single-use stream semantics).

---

## 10. Post-review actions (2026-12-07, staged uncommitted)

All four must-fixes **APPLIED**; main+test compile clean; the three new unit test classes pass.

| # | Status | Notes |
|---|---|---|
| 1 | **APPLIED — as REMOVAL, not repair** | The user confirmed FE does not use the legacy shared `iconLight`/`iconDark` parts, so the fallback (and with it the shared-`InputStream` defect) was removed from both class controllers. The multipart contract is now strictly per-item `multipart://` links; `@Operation` summaries updated accordingly. |
| 2 | **APPLIED** | `@NotEmpty @Size(max = 50)` + `List<@NotNull …>` on `TwinClassCreateRqDTOv2.twinClassCreates` and `TwinClassUpdateRqDTOv2.twinClassUpdates` (mirrors `TwinStatusCreateRqDTOv1`). |
| 3 | **APPLIED (adapted)** | With the fallback gone, the "shared icon batch" test became moot. Instead: `TwinClassServiceUpdateIconsTest` (regression for the dark→light fix: dark-only update keeps light untouched; light/dark land on their own fields), `TwinClassCreateControllerIconsTest` and `TwinClassUpdateControllerIconsTest` (two items referencing the same part get independent `FileData` instances; no link → no icon). All green. |
| 4 | **APPLIED** | Javadoc on `saveIconResourceIfExist` in both `TwinClassService` and `TwinStatusService`: public resource creation is a deliberate side effect of the class/status permission (icons must be `<img>`-renderable). |

Follow-ups from §7 remain open (platform MIME floor + nosniff/CSP before release, OpenAPI multipart docs, cambium case-bug, orphan GC, etc.).
