# Permission Convention — bootstrap, not migrations; MANAGE semantics

How system permissions and system user group grants are managed, and what a `*_MANAGE`
permission means. Read this before adding a permission, editing `@ProtectedBy`, or touching
grant data.

## Permission model in 60 seconds

| Table | Role |
|---|---|
| `permission_group` | Grouping of permissions. `domain_id IS NULL` → global (platform) group; `domain_id` set → customer-owned group |
| `permission` | One permission row; `key` (e.g. `TWIN_CLASS_CREATE`) is what code checks |
| `permission_grant_global` | "Group X has permission P" — schema-independent, the only grant table used for system groups |
| `permission_mater_global` | Materialization maintained by DB row triggers on `permission_grant_global` (`grants_count`); `permissions_get()` returns only rows with `grants_count > 0` |

Code side:

- `SystemIds.Permission.*` — UUID constants; **single source of truth for permission IDs**.
- `Permissions` enum (`service/permission/Permissions.java`) — wraps UUID + permission group ID;
  the enum constant name is the permission `key` used in `@ProtectedBy`.
- `@ProtectedBy({Permissions.A, Permissions.B})` on a controller / mapper mode — enforced by
  `ProtectedByAspect`. **OR semantics**: `anyOf() default true`, the user needs *any one* of the
  listed permissions. Missing permission → `DOMAIN_PERMISSION_DENIED`.

## Rule 1 — a system permission goes to bootstrap, NOT to a migration

`SystemEntityBootstrapRunner` (fires on `ApplicationReadyEvent`, `@Order(10)`) calls
`SystemEntityBootstrapService.bootstrap()`, which in order:

1. `bootstrapSystemPermissions()` — upserts the global permission group
   (`TWINS_GLOBAL_PERMISSIONS`) and every `SystemPermission` from
   `SystemEntityBootstrapData.SYSTEM_PERMISSIONS`, including name/description i18n.
2. `bootstrapSystemUserGroups()` — upserts the system user groups (`DOMAIN_ADMIN`,
   `DOMAIN_ADMIN_VIEWER`) and their i18n.
3. `bootstrapSystemUserGroupPermissions()` — **reconciles** the `permission_grant_global` rows
   of the system user groups to the set computed **purely in code** (`SYSTEM_USER_GROUPS` grant
   rules applied to `SYSTEM_PERMISSIONS`): inserts missing grants, deletes stale ones. No DB
   permission lookup — every id and key lives in code.

### Adding a new system permission — checklist

1. Add the UUID constant to `SystemIds.Permission.<Domain>` (pick the next free block — grep
   the file first; never invent arbitrary UUIDs).
2. Add the enum constant to `Permissions` (name = final `key`, e.g. `TWIN_CLASS_FIELD_MANAGE`).
3. Add a `SystemPermission` entry to `SystemEntityBootstrapData.SYSTEM_PERMISSIONS`
   (name/description i18n IDs from the `00000000-0000-0000-0012-*` range — next free pair).
4. Annotate endpoints/modes with `@ProtectedBy(Permissions.YOUR_PERMISSION)`.
5. **No Flyway migration.** The permission row, its i18n, and the grants to system groups all
   appear at the next application start.

A grant migration for a system group is never needed: adding the permission to the `Permissions`
enum automatically grants it to `DOMAIN_ADMIN` (all global permissions) and, if its key ends
with `_VIEW`, to `DOMAIN_ADMIN_VIEWER` on the next restart.

### Why bootstrap replaced migrations

The historical workflow (TWINS-314/TWINS-372) generated one big SQL migration from the
`Permissions` enum (`GenerateMigrationForPermissions`, e.g. `V1.3.372.01__TWINS-372…sql`) that
inserted permissions *and* granted them to the admin group. This drifted repeatedly:
follow-up migrations forgot to grant new permissions to `DOMAIN_ADMIN`
(V1.4.236/237 "missed admin permissions"), the viewer group ended up with 0 grants or with
erroneous MANAGE grants (V1.4.267.01) in some environments. Replace-semantics bootstrap makes
code the single source of truth and heals drifted databases at startup.

## Rule 2 — what a `*_MANAGE` permission is

`X_MANAGE` = **full administrative access to section X**. It is not a CRUD action; it is the
"you may administer this whole section" flag that always implies read access, and on some
endpoints it also authorizes mutations.

### Why MANAGE exists at all

Action permissions answer *"what may I do with an entity?"*; MANAGE answers *"is this my
section to administer?"* — a second, coarser axis of granularity. Three live jobs:

1. **Distinguish "administers" from "views" on the same endpoint.** The read pair
   `{X_MANAGE, X_VIEW}` (OR) admits two different roles: a narrow reader and a section
   administrator who may not hold `X_VIEW` at all. The pair guarantees an administrator
   always sees the section they administer.
2. **Admin-only output composition — `MANAGED` mapper modes.** The `MANAGED` enum constant
   (detail level above `DETAILED`, exposing technical/config fields) is annotated with
   `@ProtectedBy(X_MANAGE)` directly on the mode — e.g. `TwinClassMode.MANAGED`,
   `TwinClassFieldMode`, `LinkMode`, `TransitionMode`, `FaceMode`. Same endpoint, same data:
   a reader gets `DETAILED`, a section administrator gets `MANAGED`. This is the strongest
   remaining purpose — no other permission expresses "these fields are for whoever configures
   this".
3. **Administrative operations that are not CRUD of the section entity** — e.g.
   `SpaceRoleUserManageController` / `SpaceRoleUserOverrideController` are gated by
   `SPACE_ROLE_MANAGE` alone: they are assignment operations with no action permission of
   their own.

Historically (TWINS-372) MANAGE was also a master key: one grant unlocked all CRUD of a
section, so an "admin of section X" role needed one permission instead of 5–8. TWINS-768
deliberately removed it from mutations — with `{MANAGE, DELETE}` you cannot answer "who can
delete?" without resolving every MANAGE holder, which kills permission auditing. What survives
from the master-key idea is only the implied read access (item 1); the last `{MANAGE, action}`
endpoint pairs were removed in 2026-12, so today MANAGE never authorizes a mutation.

### The rule (established in TWINS-372, refined in TWINS-768)

`@ProtectedBy` is OR-semantics, so MANAGE was originally paired into every endpoint of a
section — including mutations:

```java
// TWINS-372 original: read and mutating endpoints alike
@ProtectedBy({Permissions.TWIN_CLASS_MANAGE, Permissions.TWIN_CLASS_VIEW})    // read
@ProtectedBy({Permissions.TWIN_CLASS_MANAGE, Permissions.TWIN_CLASS_CREATE}) // create
```

The TWINS-768 refactoring removed MANAGE from ordinary mutations — a concrete action
permission alone is now enough:

```java
// Current convention for NEW endpoints:
@ProtectedBy({Permissions.TWIN_CLASS_MANAGE, Permissions.TWIN_CLASS_VIEW})  // read: {MANAGE, VIEW}
@ProtectedBy(Permissions.TWIN_CLASS_CREATE)                                 // mutation: action only
```

So today:

| Endpoint kind | Annotation |
|---|---|
| Read (search/get/count/export) | `@ProtectedBy({X_MANAGE, X_VIEW})` |
| Mutating (create/update/delete/perform/validate) | `@ProtectedBy(X_CREATE / X_UPDATE / X_DELETE / …)` — never MANAGE |

No mutating endpoint carries MANAGE — the last legacy `{MANAGE, action}` pairs (TWIN_TRIGGER,
TRANSITION perform/draft, ATTACHMENT validate, FACTORY, RESOURCE delete) were removed in
2026-12. Do not reintroduce them: mixing MANAGE into action gates is what made permission
auditing impossible before TWINS-768.

`@ProtectedBy` also guards mapper modes (e.g. `TwinClassMode` is `@ProtectedBy(TWIN_CLASS_MANAGE)`)
— same OR semantics apply there.

### Consequences

- **Never grant MANAGE to a view-only profile.** MANAGE is an *administration* permission: it
  unlocks `MANAGED` output modes (technical/config fields) and administrative operations. A
  view-only profile must not administer — that is why `DOMAIN_ADMIN_VIEWER`'s `VIEW_ONLY` grant
  rule can never include a `*_MANAGE` key.
- **MANAGE without VIEW is pointless** for reads — the convention is to always pair
  `{X_MANAGE, X_VIEW}`, so MANAGE holders see the section.
- **Key naming is load-bearing**: the `VIEW_ONLY` grant rule admits keys ending with `_VIEW`
  (plus explicit extras in `VIEW_ONLY_EXTRA_PERMISSION_KEYS`). Never name a mutating
  permission with a `_VIEW` suffix, and never rename a permission key in a way that flips its
  read/mutating classification without checking `SystemUserGroupGrantRule`.

## Field edit permission is class-scoped (TWINS-992)

The permission required to **edit a field's value** lives in `twin_class_field_permission`
(`twin_class_id` + `twin_class_field_id` + `edit_permission_id`), NOT on the field row. Reason: an
inherited field is a single `twin_class_field` row shared by the whole class subtree (base fields are
the GLOBAL_ANCESTOR extreme — one row for every class), so a per-class value has no place on the row.
The former `twin_class_field.edit_permission_id` column is dropped; do not re-add it.

- Resolution walks the extends chain, **nearest class with a row wins**; a row on
  GLOBAL_ANCESTOR is the global default.
- A row with **NULL `edit_permission_id` = explicitly no gate** — a child class can relax an
  ancestor restriction. No row anywhere → no permission requirement.
- Base-field edit rules work the same way: `twin_class_field_action_validation_rule` gained
  `twin_class_id` (NOT NULL, backfilled with the field's own class) with the same nearest-class-wins
  resolution, so `name` can be editable while `description` is not, per class.
- The twin-level `EDIT` action stays the common gate: class-level EDIT denied → every field (base and
  regular) is non-editable, nothing is computed per field; the `actions.EDIT` flag shown to the FE is
  derived — present iff at least one field is editable.
- The same mechanisms gate the same things they always did (field values via `isFieldImmutable`,
  field-scoped attachments via `checkFieldFieldEditable`).
- Configuration is SQL-only for now (no CRUD API for the two tables); `view_permission_id` stays a
  column on the field — only the EDIT side moved. Details: `ai/plans/TWINS-992-plan.md`.

## System user groups

| Group | ID | Grant rule |
|---|---|---|
| `DOMAIN_ADMIN` (Domain super admin) | `00000000-0000-0000-0006-000000000001` | `ALL_PERMISSIONS` — every global (domain-less) permission except `DENY_ALL`. The domain creator is auto-joined (`DomainService.createDomain`) |
| `DOMAIN_ADMIN_VIEWER` (Domain admin viewer) | `00000000-0000-0000-0006-000000000003` | `VIEW_ONLY` — keys ending `_VIEW` + `VIEW_ONLY_EXTRA_PERMISSION_KEYS` (currently `DOMAIN_TWINS_VIEW_ALL`) |

- Managed groups are listed in `SystemIds.UserGroup.ALL_SYSTEM_USER_GROUPS_SET` — currently the
  two above. `…0002` was a deleted duplicate; `…0004` (Sales) is a business group, **not**
  bootstrap-managed.
- Grants use **diff semantics computed from code**: the canonical set is derived from
  `SYSTEM_PERMISSIONS` (no DB permission lookup); at startup missing grants are inserted and
  stale ones deleted. An unchanged set leaves `permission_grant_global` — and the
  `permission_mater_global` materialization fed by its row triggers — completely untouched.
  Manually added grants, duplicate pairs, and grants of orphaned DB permissions do not survive
  a restart — code is the single source of truth.
- Scope = `SYSTEM_PERMISSIONS` (platform permissions of the global permission group) only.
  Customer permissions in domain-owned groups (e.g. WNR `TOOL_*`, `SUPPLY_*`) are never
  auto-granted to system groups.

## Critical rules (checklist)

- [ ] New permission → `SystemIds.Permission` + `Permissions` enum + `SYSTEM_PERMISSIONS`
      entry. **No migration, no grant SQL.**
- [ ] i18n UUIDs for permission name/description come from the `0012-*` system range.
- [ ] Read endpoint → `{X_MANAGE, X_VIEW}`; mutating endpoint → action permission alone.
- [ ] Do not add new `{MANAGE, action}` pairs; do not copy the legacy ones.
- [ ] Never grant `*_MANAGE` (or any non-`_VIEW` key) to a view-only group; extend
      `VIEW_ONLY_EXTRA_PERMISSION_KEYS` only with genuinely read-only permissions.
- [ ] `@ProtectedBy` is OR — listing two permissions never means "both required".
- [ ] Field edit permission → a `twin_class_field_permission` row (class-scoped, nearest class wins),
      never a column on `twin_class_field` — the column is gone (TWINS-992).
