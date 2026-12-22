# NB001 navbar & breadcrumbs — FE migration guide

Branch: `TWINS-961`. The standalone **BC001 breadcrumbs component is merged into the NB001 navbar**. BC001 is gone: its tables are dropped (they were empty on every environment — the FE never used BC001), its API is deleted, and breadcrumbs now render inside the NB001 response. The FE switch to NB001 breadcrumbs is already done and confirmed, so this document is the contract reference, not a migration checklist.

> Merge recommendation (from the expert-panel review, `ai/archive/review/TWINS-961-review.md`): **squash** — the branch carries 10 commits with identical messages.

---

## 1. Removed: BC001 API

The whole BC001 surface is deleted — controller, DTOs, mappers, tables:

* `FaceBC001Controller`, `FaceBC001DTOv1`, `FaceBC001ItemDTOv1`, `FaceBC001ViewRsDTOv1`, `FaceBC001Modes`, BC001 item mapper — gone
* DB: `face_bc001`, `face_bc001_item` — dropped by the migration (guarded: the migration fails loudly instead of dropping if any environment still holds BC001 rows, see §6)

Breadcrumbs are only available through NB001 now (below).

## 2. NB001 endpoint

`GET /private/face/nb001/{faceId}/v1?twinId={uuid}` → `FaceNB001ViewRsDTOv1 { navbar: FaceNB001DTOv1, ...related objects }`

| Param | Effect |
|---|---|
| `faceId` (path) | the navbar face |
| `twinId` (query, optional) | current twin context. Enables **breadcrumbs + `activeMenuItemId` resolution** and also selects the navbar variant when several are configured. Without `twinId` no breadcrumbs block is mapped at all, and rule-based variants are treated as unsuitable (fail-closed) |

`FaceNB001DTOv1`:

| Field | Notes |
|---|---|
| `adminAreaLabel`, `adminAreaIcon`, `userAreaLabel`, `userAreaIcon` | DETAILED/MANAGED face modes |
| `adminAreaIconResourceId`, `userAreaIconResourceId` | MANAGED only |
| `userAreaMenuItems: FaceNB001MenuItemDTOv1[]` | menu tree of the resolved navbar variant, per-item visibility filtered by the current twin context |
| `breadcrumbs: FaceNB001BreadcrumbsItemDTOv1[]` | **only when `twinId` is given** and a suitable breadcrumbs variant exists — absent otherwise |
| `activeMenuItemId: UUID` | the menu item the resolved breadcrumbs variant belongs to (only with `breadcrumbs`) |

## 3. Breadcrumbs item DTO (`FaceNB001BreadcrumbsItemDTOv1`)

| Field | Notes |
|---|---|
| `id`, `order` | config identity + position |
| `twinId` / `targetTwinId` | the twin the user navigates to on click, resolved via the item's target twin pointer (`null` if the pointer resolves to nothing — including non-optional pointers that would otherwise throw `POINTER_ON_NULL`; one broken crumb must not fail the whole NB001 response) |
| `label` | **derived**: stringifier featurer result if configured and non-null, otherwise the static i18n label (see §5) |
| `iconUrl` | resolved icon resource URI |
| `faceNB001BreadcrumbsId`, `targetTwinPointerId`, `iconResourceId` | MANAGED face mode only (raw config) |
| `labelI18nId`, `stringifierFeaturerId`, `stringifierParams` | MANAGED face mode only (raw label config, see §5) |

`targetTwinPointer` and `iconResource` are available as related objects under the same-named keys (MANAGED mode).

## 4. Menu items (`FaceNB001MenuItemDTOv1`)

Menu items became first-class variant entities: each navbar variant row owns its own menu tree (`face_nb001_menu_item.face_nb001_id` → variant row, previously `face_id` → face), and each item carries `twin_pointer_validator_rule_id` for per-item visibility against the current twin. Tree shape is unchanged (`children` recursion), plus `counterTwinSearchId`/`counterAggregate`/`counter` (from TWINS-959) and `faceNB001Id`/`iconResourceId` in MANAGED mode.

## 5. Label stringifier (new featurer type)

Breadcrumbs item labels can be derived from the target twin instead of a static i18n string. DB: `face_nb001_breadcrumbs_item.label_i18n_id` (renamed from `label_id`), plus `stringifier_featurer_id` / `stringifier_params`.

New featurer **TYPE_63 `Stringifier`** (twin → string). Implementations:

| ID | Name | Params | Result |
|---|---|---|---|
| 6301 | Null | — | always `null` → forces i18n fallback |
| 6302 | Name | — | `twin.name` |
| 6303 | Alias | `aliasType`: `D`, `C`, `B`, `S`, `T` or `K` | the twin's alias of the given type, `null` if absent |

**Fallback rule (mapper)**: when the item has a stringifier configured and the target twin is resolved, its non-null result wins; otherwise the static i18n label is used. The batch API mirrors `TwinValidator` (bulk loads, no N+1); currently only the single-twin path is used by the mapper.

## 6. Migration & deploy notes

File: `core/src/main/resources/db/migration_backlog/V1.4.xxx.961.01__TWINS-961_face_bc001_to_nb001_breadcrumbs.sql` (user moves it to `db/migration/` manually at version build). One transactional script:

1. **Deploy gate**: drops `face_bc001*` — fails loudly if they are non-empty. Before applying to prod: verify `face_bc001` and `face_bc001_item` are empty (checked locally: 0 rows; prod check is a release step).
2. Restructures `face_nb001` to the common variant layout (own `id` PK + `face_id` FK + `twin_pointer_validator_rule_id`); existing rows keep data and get generated ids.
3. Creates `face_nb001_breadcrumbs` + `face_nb001_breadcrumbs_item` (children of the concrete variant row).
4. Repoints `face_nb001_menu_item.face_id` → `face_nb001_id` with deterministic backfill (1:1 face↔config at that point).
5. Renames `twin`/`twin_class` `bread_crumbs_face_id` → `navbar_face_id` (+ `inherited_*`, indexes and constraint names follow).
6. Recreates all dependent plpgsql functions with the new column names and adds `recalculate_inherited_faces_for_subtree` — fixes the long-standing gap where moving a twin_class subtree left `inherited_*_face_id` pointing at the old chain.

Validated on a scratch copy of the local schema (`pg_dump -s`, catch-up migrations ≥ V1.4.395, then the backlog file): fresh-create path **exit 0**, schema verified (columns/FKs/indexes), re-run after the BC001 drop **exit 0**. The bc001 emptiness guard uses nested IFs (a compound condition would fail at plan time when the table is already gone). Compile green (JDK 21).

## 7. Renamed REST fields: `breadCrumbsFaceId` → `navbarFaceId`

Wire rename, same fallback chain (`twin → twin_class → inherited → domain.navbarFaceId`):

* `TwinBaseDTOv1.navbarFaceId`
* `TwinClassDTOv1.navbarFaceId`, `TwinClassGroupDTOv1`, `TwinClassSearchDTOv1`
* `DomainViewDTOv1` / `DomainUpdateDTOv1`

No `breadCrumbsFaceId` is left anywhere in the codebase.

## 8. Deferred follow-ups (logged in the review protocol)

* Smoke tests for variant resolution (navbar + breadcrumbs) — no coverage yet
* `RESTRICT` on menu-item/breadcrumbs FKs blocks user-facing delete UX for config rows (accepted risk, UX ticket)
* `@RenderedConfig` marker for `activeMenuItemId`
* Face-config cache / query-count budget for the navbar endpoint (performance tickets)
* Historical rename-comment ticket for `V1.4.358.16`

