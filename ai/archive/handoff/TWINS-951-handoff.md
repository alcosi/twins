# HANDOFF: FaceMode.MANAGED for all FaceDTOs (admin-area raw columns + @RelatedObject)

> Self-contained handoff for a fresh session. The feature was **fully prototyped on WT011** (compile green,
> 2026-11-26), shelved, and **restored into the working tree on 2026-11-29** (reconciled with TWINS-955 — gate
> is declarative now). It ships as a **separate PR covering ALL face DTOs**, not just WT011. The WT011 base
> widget itself is already committed (`f56f7e5a1`).
>
> **STATUS 2026-11-30: rollout COMPLETE, compile + codegen green, all changes staged (not committed).** During
> rollout the per-widget duplication of `twinPointerValidatorRuleId`/`targetTwinPointerId` was **hoisted into
> the shared base** (user decision, 2026-11-29) — see §3.6. Per-component results: §4.1. MANAGED was also added
> to the 6 face pointer enums (§5.1) and face DTOs were brought into the related-objects codegen scope (§4).

## 1. Why (user decision, 2026-11-26)

`FaceDTO*` serves **two** consumers:

1. **FE** building server-driven UI (current use: translated strings, resolved variant tree);
2. **Admin area** where widgets are *configured* — it needs the **raw entity columns** (config FK ids: parent-row
   ids, `twin_pointer_validator_rule_id`, `target_twin_pointer_id`) to edit configs.

Rule: raw columns live in the **same DTO**, but are mapped **only in MANAGED mode**. FK-id fields carry
`@RelatedObject` annotations where the related object actually ships in `relatedObjects`.

## 2. Prototype state — where the code went

- ~~The WT011 prototype was shelved via IntelliJ Shelf~~ **Restored from the shelf into the working tree
  (2026-11-29)** and reconciled with TWINS-955: the manual `permissionService` gate in the root mapper was
  removed — the mode is now gated declaratively by `@ProtectedBy` on the enum constant (see §3.2).
- During the 2026-11-29 rollout the prototype was **refactored to the hoisted design** (§3.6): the common
  pointed-widget fields moved from `FaceWT011DTOv1`/its mapper/service into `FaceWidgetDTOv1`,
  `FaceWidgetRestDTOMapper`, `FaceService` and `FacePointedEntity`. `FaceWT011Service` and the WT011 root DTO
  are back to their committed state; WT011 child DTOs/mappers keep their MANAGED fields.
- Bug found & fixed along the way: `FaceRestDTOMapper` switch had only `DETAILED`/`SHORT` — MANAGED requests
  would lose `id`/`component`. Now `case DETAILED, MANAGED ->`.

## 3. Implementation recipe (exactly as prototyped on WT011)

### 3.1 Global enum (one-time, shared by all faces)

Add `MANAGED(3)` to `org.twins.core.mappers.rest.mappercontext.modes.FaceMode` after `DETAILED(2)`, annotated
`@ProtectedBy(value = Permissions.FACE_MANAGE)` (never first — the first enum constant is the implicit request
default and `MapperModesResolveService` refuses protected defaults), with the contract comment:
*superset of DETAILED for the admin area: raw entity columns (config FK ids) are mapped additionally*.

Safe to add: all existing switches over `FaceMode` are **statement** switches (non-exhaustive is fine — MANAGED
simply maps nothing extra until a mapper opts in). The nested pointer enums (`DomainNavbar2FaceMode`,
`TwinClassPage2FaceMode`, `Twin2FaceMode`, `ModalFace2FaceMode`) switch over their **own** type — unaffected;
they just can't *request* MANAGED until extended (open question §5.1).

### 3.2 Permission gate — declarative (TWINS-955)

**No permission code in mappers.** `@ProtectedBy(value = Permissions.FACE_MANAGE)` on the `FaceMode.MANAGED`
constant is enforced at request-parsing time by `MapperContextHandlerMethodArgumentResolver.checkModePermissions`
(protections are precomputed per mode constant by `MapperModesResolveService.registerModeProtections`, incl. via
pointer chains). Unauthorized `showFaceMode=MANAGED` fails with `SHOW_MODE_ACCESS_DENIED` before any mapper runs —
this holds for both direct widget endpoints and nested faces (page/navbar roots), because the scanner walks
class-level `@MapperModeBinding(modes = FaceMode.class)` on every reachable face mapper.

Rule: annotate the enum constant once; mappers only branch on the mode, never re-check the permission.

### 3.3 DTO raw columns (WT011 prototype field lists)

> Historical (pre-hoisting): the two root-DTO fields below now live in `FaceWidgetDTOv1` (§3.6).

| DTO | Added raw fields (MANAGED-only) |
|---|---|
| ~~`FaceWT011DTOv1`~~ → `FaceWidgetDTOv1` | `twinPointerValidatorRuleId`, `targetTwinPointerId` (+`@RelatedObject(type = TwinPointerDTOv1.class, name = "targetTwinPointer")`) |
| `FaceWT011ColumnDTOv1` | `faceWT011Id`, `twinPointerValidatorRuleId` |
| `FaceWT011SectionDTOv1` | `faceWT011ColumnId`, `twinPointerValidatorRuleId` |
| `FaceWT011RowDTOv1` | `faceWT011SectionId`, `twinPointerValidatorRuleId` |
| `FaceWT011FieldDTOv1` | `faceWT011RowId`, `twinPointerValidatorRuleId`; existing `twinClassFieldId` got `@RelatedObject(type = TwinClassFieldDTOv1.class, name = "twinClassField")` |

- `@Schema` descriptions note *"(mapped only in MANAGED face mode)"*.
- **Never add `*I18nId` fields to face DTOs** — explicit user decision. Face DTOs expose only translated strings
  via `I18nCacheHolder.addId(...)`. The 4 core MANAGED DTOs that do expose i18n ids (`TwinClassDTOv1`,
  `TwinClassFieldDTOv1`, `TwinClassFieldValidatorDTOv1`, `ContextDTOv1`) are **NOT** a template for faces.

### 3.4 @RelatedObject semantics (important)

`org.twins.core.dto.rest.related.RelatedObject` (`type` + `name`) is consumed by the buildSrc
`GenerateRelatedObjectsTask` codegen. Annotate a FK-id field **only when the mapper actually postpones** that
object into `relatedObjects` (`TwinValidatorDTOv1.twinValidatorSetId` precedent) — otherwise the generated
getter is always null and the annotation lies.

- `twinClassFieldId` — already postponed by the field mapper in all non-HIDE modes → annotate.
- `targetTwinPointerId` — prototype postponed it in MANAGED:
  - new `FaceWT011Service.loadTargetTwinPointers(entity)` + `loadTargetTwinPointers(Collection)` delegating to
    the **base** `twinPointerService.load(srcList, FaceWT011Entity::getTargetTwinPointerId,
    FaceWT011Entity::getTargetTwinPointer, FaceWT011Entity::setTargetTwinPointer)` (load* on the PARENT entity's
    service — `docs/conventions/load_method_pattern.md`);
  - mapper: `if (config.getTargetTwinPointer() != null) twinPointerRestDTOMapper.postpone(config.getTargetTwinPointer(), mapperContext);`
    — plain `postpone`, **no `forkOnPoint`**: with `TwinPointerMode` unset the pointer mapper defaults to
    DETAILED and its nested pointer-mode checks (`hasModeButNot`) are false → shallow DTO, no twinClass/user
    loads. `TwinPointerRestDTOMapper` is injected as a plain field (no `@MapperModePointerBinding` needed).
- `twinPointerValidatorRuleId` — **no DTO exists for `TwinPointerValidatorRuleEntity`** → stays a raw UUID,
  no annotation (open question §5.2).

### 3.5 Mapper structure

Root mapper (`FaceWT011RestDTOMapper`):

```java
FaceMode mode = mapperContext.getModeOrUse(FaceMode.SHORT);
switch (mode) {
    case SHORT -> dst.setKey(config.getKey());
    case DETAILED, MANAGED -> {
        // MANAGED is already gated declaratively (@ProtectedBy, §3.2) — no permission code here
        faceWT011Service.loadColumns(config);
        dst.setKey(...).setLabel(...)...;               // full detailed mapping, shared
        if (mode == FaceMode.MANAGED) {
            faceWT011Service.loadTargetTwinPointers(config);
            dst.setTwinPointerValidatorRuleId(...).setTargetTwinPointerId(...);
            // + postpone pointer (§3.4)
        }
    }
}
```

`beforeCollectionConversion`: `mode == DETAILED || mode == MANAGED` → bulk `loadColumns(configs)` (+
`loadTargetTwinPointers(configs)` for MANAGED). No permission check here — `map` throws anyway.

Child mappers (column/section/row/field) read `FaceMode` **directly from the same `mapperContext`** — no
mode-pointer plumbing:

```java
if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED)
    dst.setFaceWT011Id(src.getFaceWT011Id())
       .setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId());
```

### 3.6 Hoisted design (final, user decision 2026-11-29)

Instead of duplicating the two pointed-widget fields in all 11 WT DTOs/mappers, they live once in the base:

- `FacePointedEntity` (interface): `+ getTargetTwinPointer() / setTargetTwinPointer(...)` — covariant setter,
  same pattern as the existing `setFace`. All 11 pointed entities already had the transient field.
- `FaceWidgetDTOv1`: `+ twinPointerValidatorRuleId`, `+ targetTwinPointerId`
  (`@RelatedObject(type = TwinPointerDTOv1.class, name = "targetTwinPointer")`) — inherited by every WT DTO.
- `FaceWidgetRestDTOMapper`: MANAGED branch after the regular mapping —
  `faceService.loadTargetTwinPointers(src)`, set both ids, plain `postpone` of the pointer (§3.4 semantics,
  no `forkOnPoint`); `TwinPointerRestDTOMapper` injected as a plain field. `beforeCollectionConversion`
  bulk-loads pointers for MANAGED.
- `FaceService`: `loadTargetTwinPointers(PointedFace)` / `(Collection)` delegating to the base
  `twinPointerService.load(configs, getTargetTwinPointerId, getTargetTwinPointer, setTargetTwinPointer)`
  (load* on the parent entity's service — `docs/conventions/load_method_pattern.md`).
- `FaceRestDTOMapper`: `case DETAILED, MANAGED ->` (bug fix, §2).

Consequence: widget root mappers only extend their own switches (`case DETAILED ->` →
`case DETAILED, MANAGED ->` + beforeCollection gates) and add widget-specific raw ids; the hoisted pair comes
for free. Non-pointed roots (BC001/TC001/PG001/PG002) carry their own `twinPointerValidatorRuleId`.

Side effect (corrected 2026-11-30 after panel review): `showTwinPointerMode` does **not** become a request
param on face endpoints — the scan logic (`MapperModesResolveService.scanMapper` foundPointer rule) suppresses
`TwinPointerRestDTOMapper`'s class-level `@MapperModeBinding(modes = TwinPointerMode.class)` once a pointer
enum (`TwinPointerMode.FaceWidget2TwinPointerMode`) is discovered from `FaceWidgetRestDTOMapper`. Only
`showFaceWidget2TwinPointerMode` is exposed (plus nested `showTwinPointer2TwinClassMode` /
`showTwinPointer2FeaturerMode` / `showTwinPointer2UserMode` from the recursive scan of the pointer mapper).

## 4. Scope of the separate PR (beyond the WT011 prototype)

One-time global: §3.1. Then per face component (inventory: `docs/architecture/twinfaces_core_architecture.md` §7 —
WT001..WT011, NB001 + menu items, PG001/PG002, QC..., etc.):

1. **DTO**: add raw entity FK columns (parent ids, validator-rule ids, pointer/featurer ids that exist on the
   entity) + `@RelatedObject` per §3.4. No `*I18nId`.
2. **Root mapper**: `DETAILED, MANAGED` shared branch + raw ids + postpones in MANAGED (no permission code — §3.2).
3. **Child mappers**: `FaceMode.MANAGED` check for their raw ids.
4. **New `load*` methods** on the parent entity's service wherever a `@RelatedObject`-annotated FK needs its
   object shipped.

Candidate cross-cutting extra (**implemented 2026-11-30**):
`@RelatedObject(type = TwinDTOv2.class, name = "pointedTwin")` on `FaceWidgetDTOv1.pointedTwinId` —
`FaceWidgetRestDTOMapper` already postpones the pointed twin for every widget; one line benefits all widgets.

Same day additions: `imagesTwinClassFieldId`/`restrictionId` (WT004) and `i18nTwinClassFieldId` (WT005) got
their overdue `@RelatedObject` (the mappers always postponed those objects — the annotations were missed).
WT007 `transitionId` annotation uses `TwinflowTransitionBaseDTOv1`, **not** `TwinTransitionViewDTOv1`: the
codegen validates `type` against the value types of `RelatedObjectsDTOv1` map fields (transition objects live
in `transitionsMap`), and `TwinTransitionViewDTOv1` is not a map key.

**Codegen scope (2026-11-30):** `GenerateRelatedObjectsTask` now scans `src/main/java/org/twins/face/dto/rest`
in addition to `org/twins/core/dto/rest` — face DTOs flow into `build/generated/sources/dto/java/main` (and
from there into the Init/TypeScript tasks, which read that tree). Constraint discovered: the task **fails the
build** on any `@RelatedObject` whose `type` is not a value type of a `RelatedObjectsDTOv1` Map field — only
those types are valid annotation targets. Verified: `generateRelatedObjectsDTO` green, generated face DTOs
carry the getters (`getPointedTwin()`, `getTargetTwinPointer()`, ...); ancestor detection works
(`FaceDTOv1.createdByUserId` carries `@RelatedObject`, so the `relatedObjects` field is generated once on
`FaceDTOv1` and inherited).

### 4.1 Rollout inventory (DONE 2026-11-29, compile green, staged)

Every mapper below: `case DETAILED ->` extended to `case DETAILED, MANAGED ->` where a switch existed, and
`beforeCollectionConversion` gates extended to `DETAILED || MANAGED`. "—" = no change needed.

| Component | MANAGED-only DTO fields added | `@RelatedObject` added | Mappers touched |
|---|---|---|---|
| Base (all pointed WT) | `FaceWidgetDTOv1`: `twinPointerValidatorRuleId`, `targetTwinPointerId` | `targetTwinPointerId` → `TwinPointerDTOv1`; `pointedTwinId` → `TwinDTOv2` | `FaceWidgetRestDTOMapper` (branch + bulk load), `FaceRestDTOMapper` (bug fix) |
| WT001 | root: `contextId`; column: `faceWT001Id`, `twinPointerValidatorRuleId` | `modalFaceId` → `FaceDTOv1`; column `twinClassFieldId` → `TwinClassFieldDTOv1` | root, column |
| WT002 | button: `faceWT002Id`, `twinPointerValidatorRuleId`, `iconResourceId` | button `modalFaceId` → `FaceDTOv1` | root, button |
| WT003 | root: `iconResourceId`, `substitutionFromTwinPointerId`, `titleSubstitutionTwinClassFieldId`, `messageSubstitutionTwinClassFieldId` (all raw, no postpone exists) | — | root |
| WT004 | — (`imagesTwinClassFieldId`, `restrictionId` already exposed) | `imagesTwinClassFieldId` → `TwinClassFieldDTOv1`; `restrictionId` → `AttachmentRestrictionDTOv1` | root (branches only) |
| WT005 | accordion item: `faceWT005Id` (item is not a `FaceVariantEntity` — no rule id) | `i18nTwinClassFieldId` → `TwinClassFieldDTOv1` | root, item |
| WT006 | v2: `twinClassFieldSearchId`, `fieldFilterFeaturerId`, `fieldFilterParams`; v1 (deprecated): branches only | — | v1, v2 |
| WT007 | button: `faceWT007Id`, `twinPointerValidatorRuleId`, `iconResourceId` | button `transitionId` → `TwinflowTransitionBaseDTOv1` (base type — codegen validates against `RelatedObjectsDTOv1` map value types, see §4) | root, button |
| WT008 | — (`twinCommentSearchId` already exposed) | — | — |
| WT009 | action: `id` (was missing entirely — admin needs row identity); `faceWT009Id` was already exposed | — | root, action |
| WT010 | root: `iconResourceId` | — | root |
| WT011 | children: `faceWT011Id`/`faceWT011ColumnId`/`faceWT011SectionId`/`faceWT011RowId` + `twinPointerValidatorRuleId` each; root fields hoisted (§3.6) | field `twinClassFieldId` → `TwinClassFieldDTOv1` | root (simplified), children |
| BC001 | root: `twinPointerValidatorRuleId`; item: `faceBC001Id`, `twinPointerId`, `iconResourceId` | — (item resolves pointer to a twin, never postpones it) | root, item |
| TC001 | root: `twinPointerValidatorRuleId`, `iconResourceId`; option: `faceTC001Id`, `twinPointerValidatorRuleId`, `headTwinPointerId` | — | root, option |
| PG001 | root: `twinPointerValidatorRuleId`; widget: `facePG001Id`, `twinPointerValidatorRuleId` | widget `widgetFaceId` → `FaceDTOv1` | root, widget |
| PG002 | root: `twinPointerValidatorRuleId`; tab: `facePG002Id`, `twinPointerValidatorRuleId`, `iconResourceId`; widget: `facePG002TabId`, `twinPointerValidatorRuleId` | widget `widgetFaceId` → `FaceDTOv1` | root, tab, widget |
| NB001 | root: `adminAreaIconResourceId`, `userAreaIconResourceId`; menu item: `faceId`, `iconResourceId` | menu item `guardedByPermissionId` → `PermissionDTOv1` | root, menu item |

Notes / deliberate non-changes (scope discipline):

- ~~`ResourceEntity` is not postponable~~ — **reversed 2026-11-30** (§4.2): both `ResourceEntity` and
  `TwinPointerValidatorRuleEntity` now implement `Identifiable<UUID>`, are in `MapperContext.RELATED_CLASSES`,
  and ship via relatedObjects.
- No `*I18nId` fields anywhere (§3.3 rule) — NB001 labels/descriptions stay translated-only.
- WT007 button `active` flag and the dead root `searchId` DTO field; PG002 tab dead `icon` field (never mapped);
  NB001 menu item `status` enum (only derived `disabled` exposed) — all observed, **not** touched.
  Correction (panel review 2026-11-30): `FaceTC001Modes` **was** touched — the unreferenced enums
  `FaceTC0012TwinClassFieldMode` / `FaceTC0012TwinClassMode` were deleted and replaced by
  `FaceTC001Option2HeadTwinPointerMode` (grep: zero remaining references; they were never `@MapperModeBinding`-bound,
  so they were never request params — the API contract is unchanged).
- Entity quirk: PG002 widget's parent-FK getter is `getFacePagePG002TabId()` (field naming anomaly); the DTO
  field follows the column name (`facePG002TabId`).

### 4.2 Phase D — rule/pointer/resource via relatedObjects (DONE 2026-11-30, compile + codegen green, staged)

User directive: plain `postpone(entity, mapperContext)` without a pointer enum violates house mapper style;
**all** `twinPointerValidatorRuleId`, pointer-id and `iconResourceId` fields must ship their objects via
relatedObjects.

New infrastructure:

- `TwinPointerValidatorRuleDTOv1` + `TwinPointerValidatorRuleRestDTOMapper`
  (`@MapperModeBinding(TwinPointerValidatorRuleMode)`, DETAILED = id + twinPointerId + twinValidatorSetId;
  nested postpones: `TwinPointerValidatorRule2TwinPointerMode` (LAZY, `loadTwinPointer`) and
  `TwinPointerValidatorRule2TwinValidatorSetMode` (EAGER)).
- `TwinPointerValidatorRuleMode` / `ResourceMode` enums, each hosting a **shared** pointer enum
  (`FaceVariant2TwinPointerValidatorRuleMode`, `FaceVariant2ResourceMode`) — one knob per relation family
  instead of ~17/~9 per-component enums, since the relation semantics are identical everywhere.
  `ResourceMode` is deliberately **not** `@MapperModeBinding`-bound on `ResourceRestDTOMapper` (no
  mode-dependent branches there; it exists as pointer target + registry default `DETAILED`).
- `TwinPointerMode.FaceWidget2TwinPointerMode` (base face widget), `FaceTC001Modes.FaceTC001Option2HeadTwinPointerMode`,
  `FaceBC001Modes.FaceBC001Item2TwinPointerMode`, `FaceWT003Modes.FaceWT0032SubstitutionFromTwinPointerMode`
  (+ 2 substitution twinClassField pointers). All start with `HIDE` → shipment is opt-in via request params
  (`showFaceVariant2TwinPointerValidatorRuleMode`, `showFaceVariant2ResourceMode`, `showFaceWidget2TwinPointerMode`, ...).
- `ResourceEntity` + `TwinPointerValidatorRuleEntity` now `implements Identifiable<UUID>` (required by
  `MapperContext.addRelatedObject`); both added to `RELATED_CLASSES`, `RelatedObjectsDTOv1`
  (`resourceMap`, `twinPointerValidatorRuleMap`), `RelatedObjectsRestDTOConverter` descriptors and
  `EntityRestMapperRegistry` (defaults: DETAILED for both).
- Loaders: `FaceVariantsService.loadTwinPointerValidatorRules` (covers all ~14 variant services),
  `FaceService.loadTwinPointerValidatorRules` (pointed faces), `TwinPointerValidatorRuleService.loadTwinPointer`,
  `FaceTC001OptionService.loadHeadTwinPointers`, `FaceBC001Service.loadItemTwinPointers`,
  `FaceWT003Service.loadSubstitutionFromTwinPointers`, `FacePG002TabService.loadIconResources`.

Mapper changes: `FaceWidgetRestDTOMapper` restyled to house pattern (pointer enums + `forkOnPoint`); the
MANAGED branch in every face mapper with rule/pointer/resource ids now does ids + gated
`load*` + `postpone(..., forkOnPoint(SHORT))`; `beforeCollectionConversion` got matching bulk-load gates.

**Behavior change to flag in the PR:** `targetTwinPointer` object is no longer auto-shipped in MANAGED — it is
now opt-in via `showFaceWidget2TwinPointerMode` (house-style). Same for all rule/resource/pointer objects.

PG002 tab note: the `icon` DTO field is still never mapped (pre-existing gap, NOT fixed); only
`iconResourceId` + relatedObject shipment were added.

## 5. Open questions for the PR

1. ~~**Pointer enums** (`DomainNavbar2FaceMode` etc.): add `MANAGED` constants so *nested* faces can be
   admin-mapped through page/navbar responses?~~ **DONE 2026-11-30**: MANAGED added to all 6 legit pointers
   (`DomainNavbar2FaceMode`, `TwinClassPage2FaceMode`, `Twin2FaceMode`, `ModalFace2FaceMode`,
   `FacePG001Widget2FaceMode`, `FacePG002Widget2FaceMode`). No `@ProtectedBy` on the pointer constants —
   `MapperModesResolveService.collectProtections` inherits the gate from the pointed `FaceMode.MANAGED`;
   `forkOnPoint` already honors request-configured pointer values, so no mapper changes were needed.
   `FaceNB001Modes.FaceNB001MenuItem2PermissionMode` deliberately excluded (see §5.5).
2. ~~**`TwinPointerValidatorRule` DTO**: create one so validator-rule ids can ship as objects with
   `@RelatedObject`, or keep raw UUIDs?~~ **DONE 2026-11-30** (§4.2): DTO + mapper + mode + registry/descriptor
   wiring created; all rule ids ship via relatedObjects behind
   `showFaceVariant2TwinPointerValidatorRuleMode`.
3. **Admin label editing** without i18n ids in DTOs: via translations in `relatedObjects` / dedicated i18n
   endpoints? Out of this PR's scope unless the user says otherwise.
4. **Entry point**: prototype assumes the admin area calls the same `/private/face/**` endpoints with a
   `FaceMode: MANAGED` header. Confirm no dedicated admin endpoints are planned instead.
5. **Flagged, verified 2026-11-29** (NOT fixed — scope discipline): `FaceNB001Modes.
   FaceNB001MenuItem2PermissionMode` is declared `implements MapperModePointer<FaceMode>` while binding a
   `PermissionRestDTOMapper` — `forkOnPoint(...)` feeds a `FaceMode` into the forked context where a permission
   mode is expected. Harmless for MANAGED (`point()` switches over its own constants; MANAGED never flows
   through this pointer), pre-existing. Recommend a separate ticket.

## 6. Verification & process

- Compile: `./gradlew :twins-core:compileJava "-Dorg.gradle.java.home=D:/Program Files/Java/jdk-21"`
  (JDK 21 via org.gradle.java.home; default `java` is 25 and won't build). **Green on 2026-11-30** after the
  full rollout (§4.1) + pointer enums (§5.1), and again after phase D (§4.2) — compile + codegen both green.
  `./gradlew :twins-core:generateRelatedObjectsDTO` green with face DTOs in scope (§4); re-validated after the
  new `@RelatedObject` batch (§4.2). Tests not run per session rules — run `./gradlew test` before the PR if
  needed.
- `git add` done for every changed file; **never commit/push** (CLAUDE.md). All rollout changes are staged.
- No DB changes involved — pure DTO/mapper layer.
- When the PR lands: add one line about `FaceMode: MANAGED` to the WT011 Confluence page (id 2427060233) and to
  `docs/architecture/twinfaces_core_architecture.md` if the doc gains a MANAGED convention section.
