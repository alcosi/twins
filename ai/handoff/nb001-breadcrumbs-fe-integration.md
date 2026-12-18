# NB001 breadcrumbs — FE integration guide

Release: `TWINS-961`. This guide explains how the FE renders **breadcrumbs and the active menu item** after the BC001 component was merged into the NB001 navbar. The FE never used the old BC001 API, so there is no legacy breadcrumbs code to migrate — this is a **new feature integration**, plus a set of renames to apply.

Wiki references (Russian): [NB001](https://alcosi.atlassian.net/wiki/spaces/Twins/pages/2418802947/NB001+domain+navigation+bar) · [Routing](https://alcosi.atlassian.net/wiki/spaces/Twins/pages/2448752650/Routing) · [TwinFaces](https://alcosi.atlassian.net/wiki/spaces/Twins/pages/321060865/TwinFaces) · contract reference: `ai/handoff/nb001-breadcrumbs-fe-migration.md`.

---

## 1. The one conceptual change: navbar moved from domain level to twin level

Before TWINS-961 the navbar was a purely domain-level thing: the FE read `DomainViewDTOv1.navbarFaceId` once per domain and fetched the navbar config without any twin context. Breadcrumbs, had they existed, would have needed a separate per-twin face (`breadCrumbsFaceId` on the twin).

Now there is a **single twin-level `navbarFaceId`** with the resolution chain:

```
twin.navbarFaceId → twinClass.navbarFaceId → twinClass.inheritedNavbarFaceId (extends hierarchy) → domain.navbarFaceId
```

What this means for the FE:

- **Read `navbarFaceId` from the twin DTO** (`TwinRsDTOv2.twin.navbarFaceId` in `/private/twin/{twinId}/v2` and `/private/twin_by_alias/{twinAlias}/v2`), not from the domain DTO, whenever a twin context exists. The backend already applies the whole fallback chain — the field is always populated.
- `DomainViewDTOv1.navbarFaceId` still exists but is only the **domain default** (the last link of the chain). Use it only where there is no twin at all (e.g. a domain home screen without twin context).
- Because the navbar is twin-level, different twins/classes can render different navbar variants, and the same endpoint resolves breadcrumbs and the active menu item for the current twin (§3).

Renamed on the wire (breaking, regenerate DTOs — the backend ignores unknown JSON fields, so a stale client would silently send dead filters instead of failing):

| Before | After |
|---|---|
| `TwinBaseDTOv1.breadCrumbsFaceId` | `TwinBaseDTOv1.navbarFaceId` |
| `TwinClassDTOv1.breadCrumbsFaceId` | `TwinClassDTOv1.navbarFaceId` (same for `TwinClassGroupDTOv1`, `TwinClassSearchDTOv1`) |
| `GET /private/face/bc001/{faceId}/v1` | **removed** — breadcrumbs come from NB001 |

## 2. Page load: one call, not two

On a twin page (any route variant — see §5), after resolving the current twin:

```
GET /private/face/nb001/{twin.navbarFaceId}/v1?twinId={twin.id}&showFaceNB001BreadcrumbsCollectionMode=SHOW
```

Response: `{ navbar: { ... }, relatedObjects: {...} }`.

- Call NB001 **exactly once per page, always with `twinId`**. `twinId` also drives navbar variant selection and per-menu-item visibility, so a second "menu-only" call without `twinId` is not just wasteful — it can return a different config.
- `showFaceNB001BreadcrumbsCollectionMode=SHOW` is **required** — without it the breadcrumbs block is never mapped, even when `twinId` is given.
- Without `twinId` (allowed, e.g. pure domain screens): no `breadcrumbs`, no `activeMenuItemId`, and rule-based navbar variants are treated as unsuitable (fail-closed — you get the rule-less variant or `FACE_NO_CONFIG_IS_SUITABLE`).

## 3. Rendering breadcrumbs

`navbar.breadcrumbs` is an array, present only when a breadcrumbs variant applies to the current twin (absent otherwise — hide the trail, do not render an empty widget). Items are sorted by `order`; render them in the given order, no client-side sorting.

| Field | Type | Rendering rule |
|---|---|---|
| `twinId` | uuid \| null | The twin to navigate to on click (already resolved server-side via the item's twin pointer). **`null` = pointer resolved to nothing → render as plain text, no link.** |
| `label` | string | Already final: derived from the target twin by a stringifier featurer (e.g. its `name` or alias) when configured, otherwise the static i18n label. **Never recompute or re-translate on the FE.** |
| `iconUrl` | string (url) | Item icon (may be relative — resolve against the resource base URL as elsewhere). |
| `id`, `order` | uuid, int | Config identity + position (use `id` as React key). |

The current twin itself is **not** part of the trail — append it client-side if the design shows the current page as the last (non-clickable) crumb.

Breadcrumb twins need **no extra loading**: `twinId` + `label` + `iconUrl` are enough to render. Load the full twin only when the user actually navigates (§5).

## 4. Active menu item

`navbar.activeMenuItemId` tells which `userAreaMenuItems` entry is "current" for this twin (it is the menu item owning the resolved breadcrumbs variant; present only together with `breadcrumbs`).

- `activeMenuItemId` set → highlight that item (and expand its ancestors if your menu is collapsible).
- `activeMenuItemId` is `null`/absent → **fallback**: find the menu item whose `targetTwinId` equals the current twin's id or any `breadcrumbs[].twinId`. No match → highlight nothing.

## 5. Routing integration

Breadcrumbs and menu clicks navigate to twins; the URL for a twin is built by the FE routing rules (full flow: [Routing](https://alcosi.atlassian.net/wiki/spaces/Twins/pages/2448752650/Routing)):

| Context | URL | Twin resolution API |
|---|---|---|
| user area, by id | `/browse/{twinId}` | `GET /private/twin/{twinId}/v2` |
| user area, by alias | `/browse/{twinAlias}` | `GET /private/twin_by_alias/{twinAlias}/v2` |
| user area, short route (PAGE-class twins only) | `/{pageAlias}` (e.g. `/all-tasks`) | `GET /private/twin_by_alias/{twinAlias}/v2` |
| admin area | `/core/twin/{twinId}` or `/core/twin/{twinAlias}` | same two APIs |

Link building for a target twin (menu item `targetTwinId`, breadcrumb `twinId`):

1. PAGE-class twin with an alias → user area short route `/{alias}`;
2. otherwise → `/browse/{alias}` when a readable alias exists, else `/browse/{twinId}`;
3. admin area → always `/core/twin/{twinId|twinAlias}` (no short route).

Choosing the form needs the target twin's class and alias; they come from the twin DTO (fetch `GET /private/twin/{twinId}/v2` if you only have the id).

Loose coupling, kept intentionally:

- the twin data API knows nothing about faces; it returns `pageFaceId`/`navbarFaceId` and that's all;
- face endpoints know nothing about URLs — they take `faceId` + optional `twinId`;
- URL parsing, link building and menu highlighting live entirely on the FE. Keep it that way: do not ask the backend to "resolve a route" or to return URLs.

## 6. Integration checklist

- [ ] Regenerate API types; apply the `breadCrumbsFaceId` → `navbarFaceId` renames (twin, twin class DTOs, twin class search).
- [ ] Read `navbarFaceId` from the twin DTO on twin pages (domain DTO only as no-twin fallback).
- [ ] Single NB001 call per page with `twinId` + `showFaceNB001BreadcrumbsCollectionMode=SHOW`.
- [ ] Render `breadcrumbs[]` when present (order as given; `twinId = null` → text without link; `label` as-is).
- [ ] Highlight menu item by `activeMenuItemId`; fallback to `targetTwinId` matching against current twin / breadcrumbs twin ids.
- [ ] Route clicks per §5 (short route only for PAGE-class twins; admin area `/core/twin/...`).
- [ ] Remove any BC001 remnants (there was no FE usage — verified; delete dead code if found).

## 7. Notes for admin tooling (MANAGED mode only)

Config UIs can additionally receive raw config fields: menu items — `faceNB001Id`, `iconResourceId`; breadcrumbs items — `faceNB001BreadcrumbsId`, `targetTwinPointerId` (+ related object `targetTwinPointer`), `iconResourceId`, `labelI18nId`, `stringifierFeaturerId`, `stringifierParams`. Stringifier featurers (type 63): `6301` Null (forces i18n fallback), `6302` Name, `6303` Alias (`aliasType`: `D`, `C`, `B`, `S`, `T`, `K`). These never appear in the regular DETAILED mode the portal runs in.
