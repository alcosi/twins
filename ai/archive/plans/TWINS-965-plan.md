# Worklog API Plan

Time logging on twins (business objects). Based on `docs/flow/api_create_flow.md` with the Comment API as the closest living template.

## Decisions (locked)

| # | Decision |
|---|---|
| 1 | Table `twin_work` is **dropped and recreated as `worklog`** (init-created, never shipped, empty — no rename/alter/backfill needed); Java: `TwinWorkEntity` → `WorklogEntity` |
| 2 | Columns: `user_id` (NOT NULL), `description` (nullable text), `changed_at` (nullable timestamp), `logged_at` as `date DEFAULT CURRENT_DATE` |
| 3 | `author_user_id` = who entered the log (server-set, always current user, immutable). `user_id` = for whom time is logged (client-optional, defaults to current user). `logged_at` = business date the work was done (DTO-provided, defaults to today) vs `changed_at` = server-managed modification timestamp |
| 4 | Logging for another user (create or reassign) requires `WORKLOG_MANAGE` (administration convention) **or** the new `WORKLOG_ADD_ALIEN` twin action **explicitly configured and passed** on the twin's class — deny-by-default via `TwinAction.defaultAllow=false` (migration `.05`); `WORKLOG_ADD` twin action (renamed from `TIME_TRACK`, migration `.03`) is checked for the **performer** (current user) |
| 5 | Group API v1 = count-only per `api_starter.md`; SUM(minutes) is a follow-up (requires group infra extension) |
| 6 | URL prefix `/private/worklog/...` |
| 7 | Scope: Create / Update / Delete / View / Search / Count / Group (7 endpoints) + **configured-search variants** `/search/{searchId}/v1`, `/count/{searchId}/v1`, `/group/{searchId}/v1` (added 2026-12-10 per `configured_search_architecture.md`, migration `.06`). No SQL export in v1 |
| 8 | `twin.worklog_total` BIGINT — trigger-maintained SUM of `worklog.minutes_spent` (wrapper-functions pattern per `docs/conventions/db_trigger_functions_convention.md`: dedicated recount procedure + 3 wrappers); fires on INSERT/DELETE and on UPDATE OF `minutes_spent`, `twin_id` (incl. move between twins). App reads it via `TwinEntity.worklogTotal` (`insertable/updatable = false`) |
| 9 | Per-twin-class worklog action machinery, comment-style (`twin_comment_action*` analog): `worklog_action` dictionary (EDIT, DELETE only) + `worklog_action_self` restrictions + `worklog_action_alien_permission` + `worklog_action_alien_validator_rule` (wired into `twin_validator_set.usage_count` triggers). `WorklogActionService` mirrors `CommentActionService`; only semantic difference: owner = `authorUserId`. **`WORKLOG_MANAGE` does NOT bypass** the action machinery — it only gates create-for-another-user / userId reassignment |
| 10 | `TwinAction.defaultAllow` enum flag (default true). `false` → deny-by-default, wired into `TwinActionService.loadActions`: for a twin class with NO explicit config (no `twin_action_permission`/`twin_action_validator_rule` row, inherited counts) the action is silently restricted (null reason — no config row to take `action_restriction_reason_id` from); configured + passed → granted; configured + failed → denied WITH the row's reason. `WORKLOG_ADD_ALIEN` is the first such action. Standard `checkAllowed`/`twin.actions`/DTO action lists all respect the flag automatically |

## 1. Migration (new files in `db/migration_backlog/`)

File `.01` — table itself:

```sql
-- twin_work is init-created, never shipped and empty — drop instead of rename/alter
DROP TABLE IF EXISTS twin_work;

CREATE TABLE IF NOT EXISTS worklog
(
    id             uuid                     NOT NULL,
    twin_id        uuid                     NOT NULL,
    user_id        uuid                     NOT NULL,
    author_user_id uuid                     NOT NULL,
    logged_at      date DEFAULT CURRENT_DATE,
    minutes_spent  integer                  NOT NULL,
    description    text,
    changed_at     timestamp without time zone,
    CONSTRAINT worklog_pk PRIMARY KEY (id),
    -- same cascade as twin_comment: deleting a twin removes its time logs
    CONSTRAINT worklog_twin_id_fk FOREIGN KEY (twin_id) REFERENCES twin (id) ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT worklog_user_id_fk FOREIGN KEY (user_id) REFERENCES "user" (id) ON UPDATE CASCADE,
    CONSTRAINT worklog_author_user_id_fk FOREIGN KEY (author_user_id) REFERENCES "user" (id) ON UPDATE CASCADE
);

CREATE INDEX IF NOT EXISTS worklog_twin_id_index ON worklog (twin_id);
CREATE INDEX IF NOT EXISTS worklog_user_id_index ON worklog (user_id);
CREATE INDEX IF NOT EXISTS worklog_author_user_id_index ON worklog (author_user_id);
```

File `.02` — `twin.worklog_total` materialization (wrapper-functions pattern per `docs/conventions/db_trigger_functions_convention.md`):

```sql
ALTER TABLE twin ADD COLUMN IF NOT EXISTS worklog_total BIGINT NOT NULL DEFAULT 0;

-- dedicated procedure, recounts one twin from scratch (self-healing)
CREATE OR REPLACE FUNCTION twin_worklog_total_update(p_twin_id UUID) RETURNS VOID AS $$ ... $$ LANGUAGE plpgsql;

-- one wrapper per operation: worklog_after_{insert|update|delete}_wrapper + matching _trigger
-- update trigger: AFTER UPDATE OF minutes_spent, twin_id (description/logged_at edits skip the recount)
-- update wrapper also recalcs OLD.twin_id when the row moved to another twin
```

Java: `TwinEntity.worklogTotal` (`Long`, `@Column(insertable = false, updatable = false)`) next to `headHierarchyCounterDirectChildren`. Exposed as `TwinBaseDTOv1.worklogTotal` in `TwinBaseRestDTOMapper` **DETAILED mode only** (SHORT stays lean).

File `.03` — twin action rename `TIME_TRACK` → `WORKLOG_ADD` (single UPDATE on `twin_action`, all 5 FK refs cascade) + i18n metadata (`twin.actions.worklog_add`, "Worklog add").

File `.04` — worklog action tables (decision #9): `worklog_action` dictionary (EDIT/DELETE), `worklog_action_self`, `worklog_action_alien_permission`, `worklog_action_alien_validator_rule` + 3 usage-counter triggers on the validator-rule table (`twin_validator_set_usage_adjust`, V1.4.350.02 pattern; no backfill — new table is empty).

File `.05` — new twin action `WORKLOG_ADD_ALIEN` (decision #4): row in `twin_action` + i18n (`twin.actions.worklog_add_alien`, slot `...0012-...0055` — the 0012 block is shared with `SystemIds.I18n` Java bootstrap constants, 048-054 are occupied by glossary/status/field rows, so 055 is the next free). The SQL only registers the action; deny-by-default enforcement is app-side via `TwinAction.defaultAllow=false` (decision #10).

File `.06` — configured search (added 2026-12-10, per `docs/architecture/configured_search_architecture.md` recipe, twin_comment template): `worklog_search` (sorter block: `worklog_sorter_featurer_id` DEFAULT 1401) + `worklog_search_predicate` tables, featurer types 12/14 (`WorklogFinder`/`WorklogSorter` — reuses freed low slots: 12 long-vacant, 14 ex WidgetAccessor whose package was dropped; dangling featurer row 1401 taken over with `class` reset, 1402-1404 left for the widget cleanup ticket) + stub featurers 1201/1401, UNLIMITED row `...0014-...000000000008` (`SystemIds.WorklogSearch.UNLIMITED`). Java: `WorklogSearchEntity`/`WorklogSearchPredicateEntity` (+repos), `featurer/worklog/{finder,sorter}`, `WorklogSearchConfigService extends ConfiguredSearchService`, `WorklogSearch implements ConfiguredSearchHolder` (`configuredSearch` + `emptySearch`), `WorklogSortDTOv1` + `WorklogSortDTOReverseMapper`, 3 configured Rq DTOs, 3 controller endpoints. Base-class extension: `DateRange` narrowing branch in `ConfiguredSearchService.fieldNarrowingFor` + `RangeUtils.narrowDateRange` (the worklog `loggedAt` filter type was new to the scanner).

## 2. DAO changes

- Move `dao/twin/TwinWorkEntity` → `dao/worklog/WorklogEntity`, `TwinWorkRepository` → `WorklogRepository`.
- Entity: add `@FieldNameConstants`, `@Accessors(chain = true)`; three FK triples per §5 convention:
  - `twinId` → `twinSpecOnly` + `@Transient twin`
  - `userId` → `userSpecOnly` + `@Transient user`
  - `authorUserId` → `authorUserSpecOnly` + `@Transient authorUser`
- New fields: `description`, `changedAt`.

## 3. Permissions & bootstrap

- `SystemIds.Permission.Worklog`: MANAGE / CREATE / VIEW / UPDATE / DELETE (next free `00000000-0000-0004-XXXX-*` block).
- `Permissions` enum: `WORKLOG_MANAGE`, `WORKLOG_CREATE`, `WORKLOG_VIEW`, `WORKLOG_UPDATE`, `WORKLOG_DELETE`.
- `SystemEntityBootstrapData`: 5 `SystemPermission` entries with i18n.
- `ApiTag.WORKLOG`. Error codes in `ErrorCodeTwins` only if a specific message is needed (reuse generic otherwise).

## 4. Endpoints

| Operation | Method | URL | Guard |
|---|---|---|---|
| Create (batch) | POST | `/private/worklog/v1` | `WORKLOG_CREATE` + `WORKLOG_ADD` per twin |
| Update (batch) | PUT | `/private/worklog/v1` | `WORKLOG_UPDATE` + self/alien rule |
| Delete (batch) | POST | `/private/worklog/delete/v1` | `WORKLOG_DELETE` + self/alien rule |
| View (single) | GET | `/private/worklog/{worklogId}/v1` | `WORKLOG_MANAGE` or `WORKLOG_VIEW` |
| Search | POST | `/private/worklog/search/v1` | `WORKLOG_MANAGE` or `WORKLOG_VIEW` |
| Search by configured id | POST | `/private/worklog/search/{searchId}/v1` | `WORKLOG_MANAGE` or `WORKLOG_VIEW` |
| Count | POST | `/private/worklog/count/v1` | `WORKLOG_MANAGE` or `WORKLOG_VIEW` |
| Count by configured id | POST | `/private/worklog/count/{searchId}/v1` | `WORKLOG_MANAGE` or `WORKLOG_VIEW` |
| Group | POST | `/private/worklog/group/v1` | `WORKLOG_MANAGE` or `WORKLOG_VIEW` |
| Group by configured id | POST | `/private/worklog/group/{searchId}/v1` | `WORKLOG_MANAGE` or `WORKLOG_VIEW` |

Controllers split per operation under `controller/rest/priv/worklog/`, following `api_starter.md` §3 templates.

## 5. Service layer

### `WorklogService extends TwinsEntitySecureFindService<WorklogEntity>`

- `createWorklogs(List<WorklogEntity>)` — **batch** (timesheet scenario: one call logs to many twins):
  1. Collect `twinId`s → `twinService.findEntitiesSafe()` (one batch load)
  2. `twinActionService.checkAllowed(twins, TwinAction.WORKLOG_ADD)` — existing batch overload, groups by class (same as `AttachmentService` for `ATTACHMENT_ADD`)
  3. `authorUserId` = `apiUser.getUserId()` always (never from client)
  4. `userId == null` → current user; `userId != current` (alien) → `checkAlienLoggingAllowed`: validate target users exist (`userService.findEntitiesSafe`), then `WORKLOG_MANAGE` short-circuit, else `twinActionService.checkAllowed(alienTwins, WORKLOG_ADD_ALIEN)` — deny-by-default via `defaultAllow=false` (decisions #4, #10)
  5. `loggedAt` default `today()`; `minutesSpent > 0` in `validateEntity`
- `updateWorklogs(List<WorklogEntity>)` — batch load by ids; self/alien rule (below); `ChangesHelper`; `changedAt = now()` on change; changing `userId` to another user → same `checkAlienLoggingAllowed` (MANAGE or `WORKLOG_ADD_ALIEN` on the entry's twin). `authorUserId` is immutable.
- `deleteWorklogs(Set<UUID>)` — batch; same self/alien rule.
- **Self/alien rule** (update/delete): enforced via `WorklogActionService.checkAllowed(entities, EDIT/DELETE)` — comment-style machinery (decision #9). Owner = author (`authorUserId`), not `user_id`. Self actions minus `worklog_action_self` restrictions, alien actions per `worklog_action_alien_permission` / `worklog_action_alien_validator_rule` (default on empty config: own entries editable, alien — not). Available actions exposed as `WorklogDTOv1.worklogActions` (mode `WorklogActionMode`).
- `isEntityReadDenied` → `false` (comment pattern; search enforces twin access, see below).
- Load methods: `loadUser`, `loadAuthorUser`, `loadTwin` — Variant A via `userService.load` / `twinService.load` (see `docs/conventions/load_method_pattern.md`). Plus `loadUsers` — batches `user`+`authorUser` via one `userService.load(src, LoadedField...)` call; mappers prefer it when both relations are needed.

### `WorklogSearchService extends EntitySearchService<WorklogSearch, WorklogEntity, WorklogSortField, WorklogGroupField>`

- **Mandatory**: `twinAccessSpecificationFactory.checkTwinAccess(apiUser, WorklogEntity.Fields.twinSpecOnly)` — `worklog` has no `domain_id`; isolation only via twin access (same as `CommentSearchService`).
- Filters: `idList/Exclude`, `twinIdList/Exclude`, `userIdList/Exclude`, `authorUserIdList/Exclude`, `descriptionLikeList/NotLike`, `loggedAt` (`DataDateRange` — new date-only counterpart of `DataTimeRange`: cambium class + `DataDateRangeDTOv1` + reverse mapper + `checkFieldLocalDateBetween` in `CommonSpecification`), `changedAt` (DataTimeRange), `minutesSpent` (`IntegerRange` — existing type + `IntegerRangeDTOv1` + reverse mapper).
- Sort fields: `loggedAt` (default), `changedAt`, `minutesSpent`, `userName` (join), `authorUserName` (join), `twinName` (join).
- Group fields: `twinId`, `userId`, `authorUserId`. Count-only (decision #5).

## 6. DTOs (`dto/rest/worklog/`)

- `WorklogDTOv1`: id, twinId, userId, authorUserId, loggedAt, minutesSpent, description, changedAt; `user`/`authorUser`/`twin` exposed via `@RelatedObject` + show modes only.
- `WorklogCreateDTOv1`: `twinId` @NotNull, `minutesSpent` @NotNull, `loggedAt`?, `description`?, `userId`?
- `WorklogUpdateDTOv1`: `id` @NotNull + all nullable (null = no change)
- `WorklogSearchDTOv1` (no sort fields), `WorklogGroupDTOv1 extends GroupDTOv1`
- Rq: Create/Update (List, `@Valid` cascade), Delete (`Set<UUID>`), Search (search + sortField + sortDirection), Count (search only), Group (search + groupFields + `GroupSort` + `SortDirection`)
- Rs: `WorklogListRsDTOv1`, `WorklogSearchRsDTOv1` (+pagination), `WorklogViewRsDTOv1`, `WorklogCountRsDTOv1` (Long count), `WorklogGroupRsDTOv1 extends ResponseGroupDTOv1`

## 7. Mappers (`mappers/rest/worklog/`)

- `WorklogRestDTOMapper` — `WorklogMode` SHORT/DETAILED; pointer modes `Worklog2UserMode` (covers both `user` and `authorUser`) + `Worklog2TwinMode`; `postpone` into relatedObjects; `beforeCollectionConversion` batch-loads.
- `WorklogCreateRestDTOReverseMapper`, `WorklogUpdateRestDTOReverseMapper` — DTO → entity (comment pattern, no separate domain command objects).
- `WorklogSearchDTOReverseMapper` — incl. `IntegerRangeDTOReverseMapper` for `minutesSpent`.
- `WorklogGroupRestDTOMapper` — conditional mapping by requested groupFields.
- Domain: `domain/search/WorklogSearch extends EntitySearch<WorklogEntity>` with `@SearchFilter` annotations.

## 8. Files (~30)

- Migration: 1 (backlog)
- DAO: `WorklogEntity`, `WorklogRepository` (moved/renamed)
- Services: `WorklogService`, `WorklogSearchService`
- Domain: `WorklogSearch`
- Enums: `WorklogSortField`, `WorklogGroupField`
- DTOs: 5 + 6 Rq + 5 Rs
- Mappers: 5
- Controllers: 7
- Bootstrap/config touchpoints: `SystemIds`, `Permissions`, `SystemEntityBootstrapData`, `ApiTag`

## 9. Tests

- Unit: self/alien rule (update/delete) via `WorklogActionService`; alien `userId` on create/reassign (denied when neither MANAGE nor `WORKLOG_ADD_ALIEN`, granted by either; MANAGE short-circuits the action check); `WORKLOG_ADD` denial propagates from `TwinActionService.checkAllowed`; deny-by-default composition (silent restriction / configured+passed / configured+failed-with-reason) in `TwinActionServiceDefaultAllowTest` against the real `loadActions`.
- Follow comment test patterns; integration tests only if requested.

## 10. Follow-ups (out of scope)

- SUM(minutes_spent) in Group API — needs group infra (GroupQueryExecutor) extension.
- SQL export endpoint.
