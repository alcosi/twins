# TWINS-942 — Resource UI elements handoff (TWINFACES)

## Status

EXECUTED 2026-12-05. All 11 JIRA issues created (see §4 key map), wired per §4 link plan,
placeholders replaced with real smartlinks, container TWINFACES-1108 description updated.
All backend gaps are closed: replace / view / delete endpoints are DONE (§2), and the
storage picker API is DONE (§2 — merged to main as `e8cf03389`, PR #1127).

JIRA auth for the Atlassian MCP is done (cloud: `alcosi.atlassian.net`, project `TWINFACES`).
Follow `docs/conventions/ui_element_design_system.md` strictly: ADF descriptions with `inlineCard`
nodes, link directions (part `uses` → container; destination `points to` → source),
container description tables must be updated when linking new parts into them.

## 1. Backend context (all merged to main — resource APIs via #1106, storage APIs via #1127)

| Endpoint | Permission | Notes |
|---|---|---|
| `POST /private/resource/create/v1` | `RESOURCE_CREATE` | multipart files and/or external `storageLink` + optional `title` + `isPublic` |
| `GET /private/resource/{resourceId}/v1` | `RESOURCE_MANAGE` or `RESOURCE_VIEW` | fetch one resource |
| `PUT /private/resource/v1` | `RESOURCE_UPDATE` | batch: list of `{id, originalFileName?, isPublic?, storageLink?}` (null keeps current). File replace: multipart variant, `storageLink = "multipart://<part>"` or external uri; old file is deleted from storage; name follows the new file unless set |
| `DELETE /private/resource/{resourceId}/v1` | `RESOURCE_MANAGE` or `RESOURCE_DELETE` | deletes the row and the stored file |
| `POST /private/resource/search/v1` | `RESOURCE_MANAGE` or `RESOURCE_VIEW` | pagination + sort + filter |
| `POST /private/resource/count/v1` | `RESOURCE_MANAGE` or `RESOURCE_VIEW` | grouping by `uploadedByUserId`, `storageId`, `isPublic` |
| `GET /public/resource/{id}/v1` | none (public) | serves only resources with `public = true`, 404 otherwise |

- DTO fields: `id`, `originalFileName`, `sizeInBytes`, `createdAt`, `storageId` (+`storage`), `uploadedByUserId` (+`user`), `storageLink` (download URL), `isPublic`.
- Filter fields (`ResourceSearchV1`): `idList`, `originalFileNameLikeList`, `uploadedByUserIdList`, `storageIdList`, `storageFileKeyLikeList`, `sizeInBytes` (LongRange), `createdAt` (DataTimeRange), `isPublic` (Ternary) + exclude twins.
- Sort fields: `originalFileName`, `sizeInBytes`, `createdAt`, `uploadedByUserName`.
- Group fields: `uploadedByUserId`, `storageId`, `isPublic`.
- Permissions created by migration: `RESOURCE_MANAGE/CREATE/VIEW/UPDATE/DELETE`.

## 2. Backend gaps (all closed)

- ~~**File replace on view page**~~ — **DONE**: multipart variant of `PUT /private/resource/v1`,
  item `storageLink = "multipart://<part>"` replaces the stored file (keeps resource id,
  old file dropped from storage).
- ~~**`GET /private/resource/{id}/v1`**~~ — **DONE**: `ResourceViewController` (MANAGE or VIEW).
- ~~**Delete**~~ — **DONE**: `DELETE /private/resource/{resourceId}/v1` (MANAGE or DELETE),
  deletes the row and the stored file.
- ~~**Storage picker API**~~ — **DONE** (merged to main 2026-12-05 as `e8cf03389`, PR #1127):
  | Endpoint | Permission | Notes |
  |---|---|---|
  | `POST /private/storage/v1` | `STORAGE_CREATE` | batch create: `description` + `storagerFeaturerId` + `storagerParams` |
  | `PUT /private/storage/v1` | `STORAGE_UPDATE` | batch update: `{id, description?, storagerParams?}` (null keeps current) |
  | `POST /private/storage/search/v1` | `STORAGE_MANAGE` or `STORAGE_VIEW` | pagination + sort (`description`, `createdAt`, `updatedAt`) + filter |
  | `POST /private/storage/count/v1` | `STORAGE_MANAGE` or `STORAGE_VIEW` | total count by search criteria |
  | `POST /private/storage/group/v1` | `STORAGE_MANAGE` or `STORAGE_VIEW` | grouping by `storagerFeaturerId` |

  Filter fields (`StorageSearchV1`): `idList`, `descriptionLikeList`, `storagerFeaturerIdList`,
  `createdAt`, `updatedAt` (both DataTimeRange) + exclude twins.
  New permissions (`STORAGE_MANAGE/CREATE/VIEW/UPDATE`, backlog migration) — no DELETE yet
  (no delete endpoint; add the permission together with it).

## 3. Verified existing TWINFACES elements (reuse, do NOT create)

| Key | Element |
|---|---|
| TWINFACES-200 | `[smart link] id` |
| TWINFACES-68 | `[smart link] user` |
| TWINFACES-640 | `[smart link] storage` (already exists!) |
| TWINFACES-150 | `[input field] uuids (multi)` |
| TWINFACES-276 | `[input field] text field` |
| TWINFACES-153 | `[input field] user (multi)` |
| TWINFACES-408 | `[input field] number range` |
| TWINFACES-402 | `[input field] date range` |
| TWINFACES-424 | `[input field] url` |
| TWINFACES-278 | `[input field] toggle` (verified 2026-12-04 — editable boolean for tab #7) |
| TWINFACES-911 | `[input field] checkbox` (verified 2026-12-04 — public flag in modal #9) |
| TWINFACES-431 | `[input field] image upload` (image-only — does NOT replace the generic file picker #2) |
| TWINFACES-1108 | `[menu] misc` (holds `[menu item] featurer`; resources goes here) |
| TWINFACES-152 | `[input field] triple flag` (3-state checkbox: enabled/disabled/unknown — covers the `Ternary isPublic` filter: yes/no/any) |

No `resource` UI elements exist yet (verified by JQL, 2026-11-10).

## 4. Creation plan — 11 new issues, bottom-up — EXECUTED 2026-12-05

All: project `TWINFACES`, issue type `UI element` (id `11063`), status `Not implemented`.

Key map (created 2026-12-05, parents verified):

| # | Key | Summary | Parent |
|---|---|---|---|
| 1 | TWINFACES-1136 | `[input field] storage (multi)` | 140 |
| 2 | TWINFACES-1137 | `[input field] file (multi)` | 140 |
| 3 | TWINFACES-1138 | `[smart link] resource` | 57 |
| 4 | TWINFACES-1139 | `[table filter] resource` | 139 |
| 5 | TWINFACES-1140 | `[table] resources` | 137 |
| 6 | TWINFACES-1141 | `[page] resource list` | 136 |
| 7 | TWINFACES-1142 | `[page] resource [tab] general` | 138 |
| 8 | TWINFACES-1143 | `[page] resource` | 136 |
| 9 | TWINFACES-1144 | `[modal] resource create` | 212 |
| 10 | TWINFACES-1145 | `[action menu] resource` | 909 |
| 11 | TWINFACES-1146 | `[menu item] resources` | 340 |

Original plan (content per issue):

| # | Summary | Parent Epic | Description content |
|---|---|---|---|
| 1 | `[input field] storage (multi)` | 140 (input field) | Multi-select of storages. Options endpoint ready: `POST /private/storage/search/v1` |
| 2 | `[input field] file (multi)` | 140 | Multi file picker (any file type, not only images; 431 is image-only) |
| 3 | `[smart link] resource` | 57 (smart link) | Text for link: `originalFileName`. Points to: `[page] resource` (#8). Tooltip: Id, Original file name, Size, Created at |
| 4 | `[table filter] resource` | 139 (filter) | Rows: Id → 150, Original file name → 276, Uploaded by → 153, Storage → #1 (API: `/private/storage/search/v1`), Size in bytes → 408, Created at → 402, Is public → **152** (triple flag: enabled/disabled/unknown = yes/no/any). API: `/private/resource/search/v1` |
| 5 | `[table] resources` | 137 (table) | Columns: Id → 200 (no sort) · File name (sort `originalFileName`) · Size (sort `sizeInBytes`) · Uploaded by → 68 (sort `uploadedByUserName`, group `uploadedByUserId`) · Storage → 640 (group `storageId`) · Public (group `isPublic`, no sort) · Created at (sort `createdAt`) · Download (plain link from `storageLink`). API: `/private/resource/search/v1`, group counts: `/private/resource/count/v1`. Table filter → #4 |
| 6 | `[page] resource list` | 136 (page) | Holds table #5 |
| 7 | `[page] resource [tab] general` | 138 (tab) | Fields: Id · Original file name → 276 (editable) · Public flag → **278** (editable) — both saved via batch `PUT /private/resource/v1` · Size · Storage → 640 · Uploaded by → 68 · Created at · Download link · **Replace file → #2** (multipart `PUT /private/resource/v1` with `storageLink = "multipart://file"` — API ready). |
| 8 | `[page] resource` | 136 (page) | View page of one resource, holds tab #7. `API endpoint: /private/resource/{id}/v1` — ready |
| 9 | `[modal] resource create` | 212 (forms) | Fields: Files → #2, Title override → 276, External link → 424, Public flag → **911** (default on). API: `/private/resource/create/v1` |
| 10 | `[action menu] resource` | 909 (action menu) | Rows: Download (via `storageLink`) · Delete — API ready: `DELETE /private/resource/{resourceId}/v1` |
| 11 | `[menu item] resources` | 340 (menu item) | `show only if RESOURCE_MANAGE or RESOURCE_VIEW permission present for user` |

### Formal links (mind direction!)

`UI element` (uses — part is OUTWARD):
- #1 → #4; existing 150, 276, 153, 408, 402 → #4
- #3, 200, 68, 640 → #5 (columns); #4 → #5; #10 → #5
- #5 → #6; #9 → #6 (upload modal rendered from list page)
- #2, 276, 424, **911** → #9
- #7 → #8 (tab uses its page); #2, 276, **278**, 640, 68 → #7 (fields incl. replace-file input)
- #11 → **TWINFACES-1108** (menu item uses its menu `[menu] misc`)

`UI pointer` (points to — DESTINATION is outward):
- #8 → #3 (smart link opens the view page)
- #8 → #5 (table row opens the view page)
- #6 → #11 (menu item opens the list page)

Container-side description updates (mandatory, rebuild FULL ADF):
- TWINFACES-1108 `[menu] misc` — add `Resources | <smartlink #11>` row to Items table.

## 5. Execution notes

- Create in order 1→11 so every link target exists at wiring time.
- Descriptions: ADF only, `inlineCard` for every issue URL, first table row = `tableHeader`,
  no `strikeThrough` marks (rejected by JIRA Cloud).
- After creation: replace any text placeholders in descriptions with real smartlinks
  (never guess keys upfront).
- Sibling code work on TWINS-942 branch already done: `ResourceEntity` migrated to the
  load-method pattern (`storage`/`uploadedByUser` transient + `storageSpecOnly`/`uploadedByUserSpecOnly`,
  sort spec `uploadedByUserName` uses `Fields.uploadedByUserSpecOnly`, `loadStorage` early-return style).
- Storage API (2026-12-04): `StorageSearchService` + 5 controllers under `priv/storage`,
  `STORAGE_*` permissions (SystemIds slot `0063`), `StorageRepository` fixed to
  `JpaSpecificationExecutor<StorageEntity>` (was `ResourceEntity` — copy-paste bug).

## 6. Follow-ups (2026-12-07)

**Sort fields — DONE (staged, uncommitted).** `ResourceSortField` extended with
`storageName` (join via `ResourceEntity.Fields.storageSpecOnly` → `StorageEntity.Fields.description`)
and `isPublic`; cases added to `ResourceSearchService.createSortSpecification`.
API contract extends automatically (`ResourceSearchRqDTOv1.sortField` uses the enum directly).
TWINFACES-1140 table description should be mirrored: Sort = `storageName` on Storage column,
`isPublic` on Public column (pending — apply together with FE handoff).

**Incorrect link on TWINFACES-1138 (pending manual deletion).** Link id `71481`
(`[smart link] resource` → uses → `[table] resources`) is wrong: no column of TWINFACES-1140
uses the resource smart link (navigation is via Id column TWINFACES-200 + row-click pointer).
No `deleteIssueLink` in Atlassian MCP — delete manually in JIRA UI. The UI pointer
(pointed from TWINFACES-1143) matches the canonical pattern (TWINFACES-982) and is correct.
Correct `uses` targets for TWINFACES-1138 come from the DB mapping below.

**DB scan — 17 `*_resource_id` columns and their UI element candidates:**

| DB table | Columns | Candidate TWINFACES elements |
|---|---|---|
| `twin_class` | `icon_dark_resource_id`, `icon_light_resource_id` | `[table] classes` (148) — Icon dark/light columns → smart link 1138; `[modal] class create` (233) — replace Logo URL by two single-upload inputs (backend DONE — see below); `[page] class [tab] general` (163) — display icons → 1138; `[modal] class duplicate` (908) — same inputs |
| `twin_status` | `icon_dark_resource_id`, `icon_light_resource_id` | `[table] statuses` (189) — icon columns → 1138; `[modal] status create` (236) — icon upload inputs (backend ALREADY wired); `[page] status [tab] general` (169) — display → 1138 |
| `domain` | `icon_dark_resource_id`, `icon_light_resource_id` | `[page] domain [tab] general` (528, Blocked), `[page] domain create` (444) |
| `face_*` (10 tables: `face_bc001_item`, `face_navbar_nb001` ×2, `face_navbar_nb001_menu_item`, `face_pg002_tab`, `face_tc001`, `face_tw005_button`, `face_tw007`, `face_wt002_button`, `face_wt003`) | `icon_resource_id` etc. | face-admin screens; separate discussion |

Notes:
- No separate `icon` input UI element needed — TWINFACES-431 `[input field] image upload`
  is the atom. Description updated 2026-12-07: added `crop (select visible area before upload)`
  to the feature list + a note that it is used for twin class / twin status icons via multipart
  links. Status left at `Up to date` (transition to `Has changes` was not applied — decide manually).
- **Backend for icon uploads — DONE (staged, uncommitted, compiles).** Both sides now accept
  per-item `iconLightLink`/`iconDarkLink` (`multipart://<part_name>` links resolved via
  `MultipartFileUtils.resolveMultipartFile`), and both save flows are aggregate-based:
  - Save aggregates carry the icons: `TwinClassSave` (base of `TwinClassCreate`/`TwinClassUpdate`)
    and the new `TwinStatusSave` hold `FileData iconLight`/`iconDark` alongside
    `nameI18n`/`descriptionI18n`. Service signatures are aggregate-only
    (`createInDomainClass(List<TwinClassCreate>)`, `updateTwinClasses(List<TwinClassUpdate>)`,
    `createStatus(TwinStatusSave)`/`createStatuses(List<TwinStatusSave>)`,
    `updateStatus`/`updateStatuses`); controllers resolve links and set FileData on the save
    objects. The previous parallel-lists API (5 aligned lists on the status path) is gone.
  - `twin_class` multipart v2 endpoints: strictly per-item `multipart://` links. The legacy
    batch-shared `iconLight`/`iconDark` parts fallback was REMOVED after the panel review
    (FE confirmed it is unused; the fallback also carried a shared-`InputStream` defect —
    see ai/archive/review/TWINS-962-review.md).
  - Fixed a copy-paste bug in `TwinClassService.updateTwinClassIcons`: the iconDark branch set
    the LIGHT icon fields (`setIconLightResourceId/Resource`), so a dark-only update overwrote
    light and left dark unchanged.
  - `TwinStatusBatchAtomicityIntegrationTest` updated to the aggregate API (both batch tests green
    at compile; run with the final test pass).
  - External (non-multipart) links are ignored in icon fields for both class and status —
    the UI proposal replaces Logo URL inputs with upload inputs anyway.

**JIRA wiring for class/status icons — DONE 2026-12-07.** Descriptions updated (markdown,
plain issue keys) and formal `UI element` links created (part = outward → container = inward,
per `docs/conventions/ui_element_design_system.md` §4.1):

| Container | Description change | Links created |
|---|---|---|
| TWINFACES-233 `[modal] class create` | `Logo URL → 276` row replaced by `Icon light` / `Icon dark` rows (→ TWINFACES-431, saved via multipart `POST /private/twin_class/v2` with `iconLightLink`/`iconDarkLink` = `multipart://<part_name>`) | 431 → 233 |
| TWINFACES-236 `[modal] status create` | same replacement, `POST /private/twin_status/v2` | 431 → 236 |
| TWINFACES-163 `[page] class [tab] general` | `Icon light` / `Icon dark` rows added (view → TWINFACES-1138, edit → TWINFACES-431, multipart `PUT /private/twin_class/v2`) | 431 → 163, 1138 → 163 |
| TWINFACES-169 `[page] status [tab] general` | same two rows, `PUT /private/twin_status/v2` | 431 → 169, 1138 → 169 |

- Link type name for the MCP is **`UI element`** (not `uses`) — a `type: "uses"` call fails
  with "No issue link type with name 'uses' found".
- Status: all four containers (233/236/163/169) are now `Has changes` — 233/236/163
  transitioned 2026-12-07 per user request (transition id `21`); 169 was already there.
  TWINFACES-431 stays `Up to date`.
- Still open from the DB scan: `[modal] class duplicate` (908) icon inputs, `[table] classes`
  (148) / `[table] statuses` (189) icon columns → 1138, domain (528/444) and face_* icons.

**Smartlink repair + tables 148/189 — 2026-12-08.**

- **ADF repair (user-reported regression).** The 2026-12-07 description edits of 233/236/163/169
  were sent as markdown with plain issue keys, which stripped EVERY `inlineCard` smartlink in those
  descriptions to bare text (the exact failure `docs/conventions/ui_element_design_system.md` §5 warns about).
  All four were rebuilt with full ADF and verified in the rendered output — smartlinks are clickable
  again. TWINFACES-163 took 3 attempts because of a recurring `<` → `\u0003c` escape typo inside
  the multipart code strings; durable lesson: write literal `<`/`>` characters in ADF JSON text
  (valid in JSON), never unicode escapes.
- **TWINFACES-148 `[table] classes` / TWINFACES-189 `[table] statuses`.** The `Logo` column row
  (empty UI element cell) was replaced by two rows: `Icon light` / `Icon dark` → TWINFACES-1138
  (Sort/Group empty), plus a **planned** note: the DTOs currently expose only `iconLight`/`iconDark`
  URL strings; BE will expose the icon resources in MANAGED mode (see contract below). All other
  rows and footer links preserved verbatim from the previous ADF. Formal links created
  (`UI element` type, part = outward): 1138 → 148, 1138 → 189. Transitions: 148 → `Has changes`
  (id `21`) DONE; 189 transition was denied by the permission classifier — do it manually in JIRA UI.
- **TWINFACES-1140 sort mirror — closed without edit.** Sort cells `storageName` (Storage column)
  and `isPublic` (Public column) were already present from the 2026-12-07 edit; status already
  `Has changes`.
- **TWINFACES-908 `[modal] class duplicate` — skipped per user decision.** Duplicate copies the
  icons from the source class (`TwinClassDuplicateService` copies all four icon fields), so no icon
  inputs are needed in the modal.
- **Icon resources contract (Option B, user constraint).** BE exposes the icon resources as related
  objects on the class/status DTOs — populated ONLY in MANAGED mapper mode; DETAILED mode keeps
  returning the plain `iconLight`/`iconDark` URL strings. This is the FE-facing contract behind the
  1138 smart link columns (148/189) and view cells (163/169).
  **Backend — DONE 2026-12-08 (uncommitted, compiles).** `TwinClassDTOv1`/`TwinStatusDTOv1` gained
  `iconLightResourceId`/`iconDarkResourceId` (`@RelatedObject(ResourceDTOv1.class)`); set and
  postponed ONLY in MANAGED mode via new pointers `ResourceMode.TwinClass2ResourceMode` /
  `ResourceMode.TwinStatus2ResourceMode` (same fork pattern as face icon resources, TWINS-951).
  `StatusMode.MANAGED` constant added (status mapper had only DETAILED/SHORT) — including all 11
  StatusMode pointer enums, so nested status requests (e.g. `showTwinClass2StatusMode=MANAGED`)
  can reach the MANAGED branch. New
  `ResourceService.loadStatusIconResources` (single + bulk) wired into the status mapper's `map` and
  `beforeCollectionConversion` — this also fixes the latent N+1 lazy fetch on status endpoints.
  Class side was already bulk-loaded (`loadIconResources`).
- Still open: manual deletion of wrong link `71481` (1138 → 1140) in JIRA UI; domain (528/444) and
  face_* icons — separate discussion.
