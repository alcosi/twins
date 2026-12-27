# AI Archive — Index

Documents of finished branches (merged into `main`), kept for history: why a change was made and what its
review found.

**Leave this folder alone by default.** Go into it only to understand the reason of an older change, and
start from the row: it is usually enough — the document itself is a 10-120 KB protocol.

- Documents carry the same names as the active ones: `<JIRA-KEY>-plan.md`, `<JIRA-KEY>-review.md`,
  `<JIRA-KEY>-handoff.md`; a repeated document of the same ticket has a number (`-review-2.md`).
  `Former name` is the file name before 2026-12-22 — what git history and older documents quote.
- † marks a ticket taken from the commit that implemented the document's subject; the document names none.
- Archived on 2026-12-22. Paths quoted inside archived documents were rewritten to the archive locations.
- Two applied Flyway migrations still quote pre-archive paths (`ai/plans/field-typer-mater-listeners.md` in
  `V1.4.316.01`, `ai/plans/SORTING-ALL-SEARCH-API.md` in `V1.4.359.01`); migrations are immutable, so those
  comments were left as is.
- `~` in Date marks the file date where the document states none; Size is as of archiving.

## Plans (15)

| Document | Former name | Size | Date | Ticket | Area | Status |
|---|---|---|---|---|---|---|
| `TWINS-816-plan.md` | `Kit-v5-implementation-spec.md` | 20 KB | ~2026-05-19 | TWINS-816 † | `Kit` v5 | Rewrite specification |
| `TWINS-828-plan.md` | `prepareForStore-refactoring.md` | 13 KB | 2026-05-20 | TWINS-828 † | `prepareForStore` in update methods | Analysis |
| `TWINS-697-plan.md` | `PLAN-697-1.md` | 4 KB | ~2026-05-22 | TWINS-697 | `evaluateCondition` → `ConditionEvaluator` refactor | Plan |
| `TWINS-830-plan.md` | `last-activity-at-strategy.md` | 3 KB | ~2026-05-22 | TWINS-830 | `last_activity_at` fill strategy | Proposal |
| `TWINS-868-plan.md` | `field-typer-mater-listeners.md` | 117 KB | 2026-07-06 | TWINS-868 | Recompute of materialized (Mater) fields | Architecture v3 (replaces the two `-old` files) |
| `TWINS-885-plan.md` | `factory-export-upsert-clear-elements.md` | 13 KB | 2026-07-20 | TWINS-885 † | Export upsert (`ON CONFLICT DO UPDATE`) + `clearElements` | Approved plan, saved for implementation |
| `TWINS-831-plan.md` | `SORTING-ALL-SEARCH-API.md` | 79 KB | ~2026-08-17 | TWINS-831 (+880) | Sorting for all search APIs | Implementation progress tracker |
| `TWINS-887-plan.md` | `factory-duplicate-next-factory-cascade.md` | 10 KB | ~2026-08-17 | TWINS-887 † | Factory duplicate: `duplicateNextFactoryCascade`, `duplicateAfterCommitFactory` | Plan |
| `TWINS-929-plan.md` | `lookuper-navigation-stages.md` | 5 KB | 2026-09-28 | TWINS-929 | Lookuper navigation (batch twin navigation) | Design note |
| `TWINS-943-plan.md` | `face-widget-twidget-unification.md` | 17 KB | 2026-11-13 | TWINS-943 (+353, 946, 475) | Face widget / twidget unification | Phases 1-3 DONE; phase 4 dissolved into phase 3 |
| `TWINS-913-plan.md` | `link-twin-class-id.md` | 34 KB | ~2026-12-07 | TWINS-913 † (mirrors TWINS-770) | Relation twin: design + locked decisions | Decisions locked; current state is in relation-twin-handoff.md |
| `TWINS-974-plan.md` | `twin-main-alias.md` | 31 KB | 2026-12-17 | TWINS-974 † | Twin main alias, alias generator featurer, counter snapshot | Implemented as stated (transaction variant A2); the migration still carries a placeholder ticket in its name |
| `TWINS-836-plan.md` | `spec-only-migration-roadmap.md` | 108 KB | 2026-12-18 | TWINS-836 | SpecOnly + load-pattern migration | Roadmap / audit ledger: 80 entities done, 52 legacy fields left |
| `TWINS-975-plan.md` | `wt001-create-forms.md` | 60 KB | 2026-12-20 | TWINS-975 (+972) | Face WT001 create forms | Plan; the chain part is partially superseded — current truth is in the handoffs |
| `TWINS-965-plan.md` | `worklog-api-plan.md` | 15 KB | ~2026-12-21 | TWINS-965 | Worklog API | Locked decisions table; implemented |

## Reviews (46)

| Document | Former name | Size | Date | Ticket | Area | Status |
|---|---|---|---|---|---|---|
| `TWINS-697-review.md` | `PR-865.md` | 25 KB | 2026-04-29 | TWINS-697 | Field rules: `applyRules` | NOT READY to merge |
| `TWINS-757-review.md` | `PR-995.md` | 22 KB | 2026-05-19 | TWINS-757 | Search by i18n name | BLOCKER: search API generates invalid SQL (LIKE on UUID) |
| `TWINS-816-review.md` | `Kit-v1-vs-v5-comparative.md` | 15 KB | 2026-05-19 | TWINS-816 † | `Kit` (collection util): v1 vs v5 | Comparative analysis |
| `TWINS-820-review.md` | `PR-997.md` | 12 KB | 2026-05-20 | TWINS-820 | Filler: custom basic user field | REQUEST CHANGES |
| `TWINS-840-review.md` | `PR-1017.md` | 10 KB | 2026-06-03 | TWINS-840 | Twin class + twin class field sort/group APIs | DO NOT MERGE (3 blocking bugs) |
| `TWINS-840-review-2.md` | `uncommitted-TWINS-840.md` | 11 KB | 2026-06-05 | TWINS-840 | Sort/group APIs: uncommitted changes | DO NOT COMMIT (2 blocking runtime bugs) |
| `TWINS-840-review-3.md` | `uncommitted-TWINS-840-owner-check.md` | 12 KB | 2026-06-05 | TWINS-840 | `checkUpdatePermission` owner check | DO NOT RELEASE TO PROD |
| `TWINS-840-review-4.md` | `commit-7f5a13a2.md` | 19 KB | 2026-06-05 | TWINS-840 | `EntitySearchService` unification | Direction right; production bug confirmed in `mapGroupedField()` |
| `TWINS-850-review-2.md` | `uncommitted-TWINS-850-pagination.md` | 8 KB | 2026-06-08 | TWINS-850 | Pagination for count endpoints | Replace with COUNT subquery |
| `TWINS-850-review.md` | `PR-TWINS-850.md` | 7 KB | 2026-06-08 | TWINS-850 | Migration placement | FIXED (2 rounds: review + re-review) |
| `TWINS-415-review.md` | `PR-1023.md` | 9 KB | 2026-06-10 | TWINS-415 | DBU manage protected APIs | DO NOT MERGE without fixes |
| `TWINS-798-review.md` | `PR-TWINS-798.md` | 18 KB | 2026-06-12 | TWINS-798 | Template Method refactoring | Refactoring good; 1 critical finding (`rollbackFor`) |
| `TWINS-840-review-5.md` | `PR-TWINS-840.md` | 23 KB | 2026-06-15 | TWINS-840 | Comment sort/group APIs | Not mergeable as is: count crash on empty page, LIKE injection |
| `TWINS-854-review.md` | `PR-TWINS-854.md` | 52 KB | 2026-06-28 | TWINS-854 | Glossary as Twins | DO NOT MERGE as is |
| `TWINS-874-review.md` | `PR-TWINS-874.md` | 26 KB | 2026-07-11 | TWINS-874 (+868) | Field typers: `onCleared`, decimal places | BLOCKER: branch does not compile |
| `TWINS-879-review.md` | `PR-1054.md` | 28 KB | 2026-07-17 | TWINS-879 (+661, 735) | Migrations moved to backlog | Merge to backlog OK; promote to `migration/` only after gates |
| `TWINS-886-review.md` | `PR-TWINS-886.md` | 29 KB | 2026-07-20 | TWINS-886 (+879, 688) | Decimal field increments | Blocking: lost update on concurrent writes; silent breaking default |
| `TWINS-882-review.md` | `PR-TWINS-882.md` | 26 KB | 2026-07-21 | TWINS-882 | Factory processor refactoring | Block as is; approve after B1 + B2 + cleanup |
| `TWINS-891-review.md` | `PR-HEAD-FK-ORDERING.md` | 24 KB | 2026-07-22 | TWINS-891 † | `head_twin_id` FK ordering fix | Fix approved; `ALTER CONSTRAINT` migration is a separate task |
| `TWINS-868-review.md` | `uncommitted-TWINS-868-create-action.md` | 11 KB | 2026-07-29 | TWINS-868 (+890) | `twin_class_field_action = CREATE` | Consensus map + prioritized recommendations |
| `TWINS-899-review.md` | `commit-TWINS-899-validator-set-usage-counter.md` | 27 KB | 2026-07-30 | TWINS-899 (+806) | Validator set usage counter | APPROVE with conditions (2 must-fix) |
| `TWINS-901-review.md` | `PR-TWINS-901.md` | 24 KB | 2026-07-30 | TWINS-901 (+900) | Notification `active` flag | DO NOT MERGE as is: 2 blocking defects + 1 feature blocker |
| `TWINS-912-review.md` | `PR-TWINS-912.md` | 21 KB | 2026-08-11 | TWINS-912 | sort/count/load pattern for 6 domains | MERGE WITH CONDITIONS |
| `TWINS-764-review.md` | `uncommitted-twin-validator-crud.md` | 6 KB | ~2026-08-14 | TWINS-764 † | TwinValidator CRUD + mapper renames | Mergeable after 1 mandatory fix |
| `TWINS-913-review.md` | `PR-TWINS-913.md` | 28 KB | 2026-09-02 | TWINS-913 (+912, 665) | Relation twin, isolated copy | Not working on main as committed; findings F1-F10 |
| `TWINS-924-review.md` | `PR-TWINS-924.md` | 21 KB | 2026-09-16 | TWINS-924 (+920) | Field value lookupers: TwinLinkEntity removal | Merge conditions up front: 2 BLOCKERs + MAJORs |
| `TWINS-929-review.md` | `PR-TWINS-929.md` | 31 KB | 2026-10-06 | TWINS-929 (+924, 920) | Filler: batch item processing | DO NOT MERGE as is — merge after 6 point fixes |
| `TWINS-950-review.md` | `PR-TWINS-950.md` | 32 KB | 2026-11-25 | TWINS-950 | AdminArea gate | One merge-blocker (test-compile); architecture approved |
| `TWINS-952-review.md` | `PR-TWINS-952.md` | 38 KB | 2026-11-26 | TWINS-952 | Face WT011 form widget | APPROVE + must-fix docs |
| `TWINS-955-review.md` | `PR-TWINS-955.md` | 32 KB | 2026-11-27 | TWINS-955 | Declarative mode permissions (`@ProtectedBy`) | Merge with fixes (4:1) |
| `TWINS-951-review.md` | `PR-TWINS-951.md` | 35 KB | 2026-11-30 | TWINS-951 (+955) | FaceMode.MANAGED rollout | MERGE, unanimous; follow-ups listed |
| `TWINS-956-review.md` | `PR-TWINS-956.md` | 43 KB | 2026-12-01 | TWINS-956 (+953) | Group/count SQL sorting | Merge with conditions (6/6) |
| `TWINS-957-review.md` | `PR-TWINS-957.md` | 21 KB | 2026-12-01 | TWINS-957 (+665) | Grouping/filter API | No blockers; must-fix list before merge |
| `TWINS-958-review.md` | `PR-TWINS-958.md` | 36 KB | 2026-12-02 | TWINS-958 (+957) | Configured search recipe | No blockers; 3 minor doc fixes |
| `TWINS-959-review.md` | `PR-TWINS-959.md` | 37 KB | 2026-12-02 | TWINS-959 (+949) | Hierarchy path triggers (ltree) | MERGE with must-fixes (4/4) |
| `TWINS-941-review.md` | `PR-TWINS-941.md` | 50 KB | 2026-12-04 | TWINS-941 (+953) | Featurer wiring SQL migration | Merge blocked by infrastructure wiring, not by design |
| `TWINS-960-review.md` | `PR-TWINS-960.md` | 45 KB | 2026-12-04 | TWINS-960 (+942) | Storage APIs | MERGE WITH MUST-FIX (verdict near the end) |
| `TWINS-962-review.md` | `PR-TWINS-962.md` | 20 KB | 2026-12-07 | TWINS-962 (+960) | Resource icon upload | MERGE WITH MUST-FIX (5/5); open before release: MIME floor + nosniff/CSP on `/public/resource` (stored XSS via SVG) |
| `TWINS-961-review.md` | `PR-TWINS-961.md` | 49 KB | 2026-12-08 | TWINS-961 (+930) | Face PG002 tabs, BC001 → NB001 | Merge (squash) after P1 fixes; prod deploy gate |
| `TWINS-945-review.md` | `PR-TWINS-945.md` | 39 KB | 2026-12-10 | TWINS-945 (+930, 916) | System user-group grant bootstrap | Architecture right; runner contract and inventory blockers |
| `TWINS-965-review.md` | `PR-TWINS-965.md` | 29 KB | 2026-12-10 | TWINS-965 | Worklog API | MERGE with must-fixes (doc-level) |
| `TWINS-974-review.md` | `PR-TWINS-974.md` | 36 KB | 2026-12-17 | TWINS-974 | Review of TWINS-974 (twin main alias) | MERGE WITH CONDITIONS: 6 code fixes before merge, ops checklist before release, 12 follow-ups |
| `TWINS-836-review.md` | `PR-TWINS-836.md` | 74 KB | 2026-12-18 | TWINS-836 (+969, 970) | SpecOnly: load-method refactor | BLOCKER in `afterCollect` (5/5); must-fix table and status up front |
| `TWINS-975-review.md` | `PR-TWINS-975.md` | 114 KB | 2026-12-18 | TWINS-975 (+972) | Review of TWINS-975 (WT001 create forms) | DO NOT MERGE AS IS — merge after mandatory fixes: 4 items before merge, migration + FE handoff + smoke before release, 10 follow-ups |
| `TWINS-976-review.md` | `PR-TWINS-976.md` | 16 KB | 2026-12-19 | TWINS-976 | Face PG002 tab nesting + counters | MERGE WITH MUST-FIXES |
| `TWINS-977-review.md` | `PR-TWINS-977.md` | 17 KB | 2026-12-20 | TWINS-977 | Face WT001 cascading filters | MERGE WITH MUST-FIXES (all 3 applied per the document) |

## Handoffs (9)

| Document | Former name | Size | Date | Ticket | Area | Status |
|---|---|---|---|---|---|---|
| `TWINS-830-handoff.md` | `TWINS-830-materialized-dbu.md` | 4 KB | 2026-05-22 | TWINS-830 (+831) | `domain_business_account_user` materialized table | Note |
| `TWINS-913-handoff.md` | `relation-twin-handoff.md` | 15 KB | 2026-09-03 | TWINS-913 † (mirrors TWINS-770) | Relation twin (`relation_twin_class_id`) | Handoff; implemented, rewrite of overloaded parts ordered |
| `TWINS-951-handoff.md` | `face-dto-managed-mode-handoff.md` | 23 KB | 2026-11-30 | TWINS-951 | FaceMode.MANAGED for all FaceDTOs | Handoff; rollout complete (staged as stated) |
| `TWINS-942-handoff.md` | `TWINS-942-resource-ui-elements-handoff.md` | 19 KB | 2026-12-05 | TWINS-942, TWINFACES 1136-1146 | Resource UI elements | Handoff; EXECUTED (11 JIRA issues created and wired) |
| `TWINS-924-handoff.md` | `PR-TWINS-924-description.md` | 3 KB | ~2026-12-07 | TWINS-924 | Field value lookupers: TwinLinkEntity removal | PR description draft (not a review) |
| `TWINS-961-handoff.md` | `nb001-breadcrumbs-fe-integration.md` | 8 KB | 2026-12-11 | TWINS-961 | FE integration: NB001 breadcrumbs | Outdated after the BC001 removal — use the migration guide |
| `TWINS-977-handoff.md` | `TWINS-977-wt001-filter-cascade-handoff.md` | 8 KB | 2026-12-19 | TWINS-977 | Face WT001 cascading filters | Handoff; implemented, not committed (as stated) |
| `TWINS-975-handoff.md` | `TWINS-975-chain-create-form.md` | 10 KB | 2026-12-20 | TWINS-975 | Face WT001 chain create form (v4: FK on the form) | Handoff; committed on the branch as stated |
| `TWINS-975-handoff-2.md` | `TWINS-975-head-via-field-row.md` | 7 KB | 2026-12-21 | TWINS-975 | Face WT001: head via FieldInitializerRootTwin, config wrapper refactor | Second handoff of TWINS-975; the refactor was uncommitted as stated |

## Without a Jira key (1)

A plan that was never taken into a ticket. It keeps its original name.

| Document | Size | Date | Area | Status |
|---|---|---|---|---|
| `ai/archive/plans/validateEntities-batch-refactoring.md` | 13 KB | ~2026-10-24 | `validateEntities` batch (EntitySecureFindService) | Plan, variant B (2 phases) |
