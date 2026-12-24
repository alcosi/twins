# Mapper Code Convention

**Status:** Accepted
**Date:** 2026-11-25
**Updated:** 2026-12-23 — two mapper families, core and FaceConfig (§2)

This document defines how REST DTO mappers (`org.twins.core.mappers.rest`, `org.twins.face.mappers.rest`) are written in Twins: class shape, loading of transient entity fields, mode handling, and related-objects (`postpone`) usage.

There are two families — **core mappers** and **FaceConfig mappers** (§2). The class shape and the loading rules are shared; the role of the show modes is not.

Related documents: [`entity_code_convention.md`](entity_code_convention.md) (entities, SpecOnly/runtime field split), [`load_method_pattern.md`](load_method_pattern.md) (service-side bulk loading), [`dto_code_convention.md`](dto_code_convention.md) (DTO naming).

---

## 1. Core Principle

> A mapper **orchestrates** conversion. It never **loads** data itself.

All data access goes through services, exposed as **one-line calls**. If the call you need does not exist, add a load method to the service that owns the entity holding the `@Transient` field — do not inline loading machinery in the mapper.

---

## 2. Two Families: Core Mappers and FaceConfig Mappers

Both families have the same class shape (§3) and the same loading rules (§4–§10). They differ in what the show modes are for.

| | Core mapper | FaceConfig mapper |
|---|---|---|
| Where, how named | `org.twins.core.mappers.rest.**` — `<Entity>RestDTOMapper` | `org.twins.face.mappers.rest.**` — `FaceConfig<Component>[<Part>]Mapper` |
| Source | an entity, most often a cached one (a cacheable entity carries no request-dependent data) | the config of the level resolved for the request: a `FaceConfigVariant` wrapper (`FaceXxxConfig`), a `FaceConfigPointed`, or the entity row itself when the row has no request data of its own |
| Who assembles the source | the mapper, load by load, through the services — gated by the show modes | the owning service, before the mapping: variant rules, recursion, counters, presets, translations |
| Is the contract known in advance? | No — one endpoint serves many needs, the client picks the parts with show modes | Yes — the client renders the whole config of the component |
| Role of the show modes | Optimization of loading: a part the client did not ask for is neither loaded nor mapped | Nothing to optimize — the config arrives assembled. A mode at most controls what goes through `relatedObjects` (a related face, a twin class field, an icon) |
| Nested elements | not embedded: flat ids + `relatedObjects` (`postpone()`) | embedded: the children, the widgets and the fields come INSIDE the config |
| What the mapper does | copies fields, loads by the modes, postpones | copies fields and loads the entity relations it reads — nothing else |

The same list of widgets, in both styles:

```java
// core style (and the face mappers before the migration): the mapper loads and filters, gated by a collection mode
if (mapperContext.hasModeButNot(WidgetCollectionMode.HIDE)) {
    widgetService.loadWidgets(src);
    dst.setWidgets(widgetMapper.convertCollection(widgetService.filterVariants(src.getWidgets()), mapperContext));
}

// FaceConfig style (PG002): the service has already put the valid rows into the config — always rendered, no gate
dst.setWidgets(faceConfigPG002WidgetMapper.convertCollection(src.getWidgets(), mapperContext));
```

Rules for a FaceConfig mapper:

- **No evaluation in the mapper.** No variant filtering, no recursion, no counters, no `get…Configs` call: the config arrives ready. When a mapping needs something request-dependent, the service entry of the level (`getConfig(faceId, twinId)`, `getTabConfigs(page)`, …) resolves it into the config.
- **One private `loadRelations(collection, mapperContext)`** holds the entity relations the mapping reads. It is called from `map()` (single path) and from `beforeCollectionConversion` (collection path) — the two paths of §5.
- **Modes control related objects only.** A `…2{Target}Mode` decides whether a related object is added and how detailed it is (`hasModeButNot(X.HIDE)` → `load` → `postpone`). There is no detail mode and no collection mode: the config is rendered the same way on every request. A detail level (`FaceMode` `SHORT` / `DETAILED` / `MANAGED`) is a tool of core and admin mappers, and the endpoint of a rendered config does not accept it (PG002 blocks it — `@MapperContextBinding(…, block = FaceMode.class)`; WT001 has no mapper field that would register it). When a base mapper still reads `FaceMode` (the face part of a DTO goes through `FaceRestDTOMapper`), the FaceConfig mapper passes it a fork with the single level: `mapperContext.fork().setMode(FaceMode.DETAILED)`.
- **The DTO is a rendering DTO.** It carries what the client renders. Config-management data — the validator rules of the variants, the raw configuration of the forms (the root flag, the chain binding ids, the initializer featurer and its params) and the like — does not belong to it, not even as a related object: the admin DTOs will carry it.
- **A row without request data of its own** (a widget slot, a button) stays a plain entity inside the config of its owner. It gets a wrapper class only when request data of its own appears.
- **Admin mappers are another family.** Config-management mappers (all variants of a cached config row, to edit them) will need the core-style show modes. When they appear, they follow the core rules and get their own name — not `FaceConfig…Mapper` — and never share a class with a rendering mapper.

The two base mappers shared by the face mappers keep their names: `FaceRestDTOMapper` (the cached `FaceEntity` with `FaceMode` — a core-style mapper; a FaceConfig mapper passes it a fork with the single detail level, see below) and the pointed-widget base `FaceConfigPointedMapper` (the face part, `pointedTwinId` and the pointed twin as a related object — every WT* mapper inherits it).

Every root mapper (a page, a navbar, a standalone widget config) extends `FaceConfigRootMapper` and overrides the `mapRoot` hook with its own fields — `map()` in the base maps the shared face part first; every WT* mapper extends `FaceConfigPointedMapper` (which fills `mapRoot` with the pointed part and delegates the rest to the `mapWidget` hook).

State (2026-12-23): every face level follows these rules — PG002 and WT001 first, then PG001, TC001, WT002–WT011 and NB001 the same day. All detail and collection modes are gone from the face endpoints (`showFaceMode` is not accepted anywhere; the mode parameters that remain only decide which related objects are added), the validator-rule fields and the raw admin configuration are gone from the rendering DTOs, and the shared pointed part of every widget DTO is carried by the `FaceConfigPointedMapper` base. History: `ai/plans/face-config-migration.md`.

---

## 3. Class Shape

The shape is the same for both families (§2). The example shows a FaceConfig mapper; a core mapper is named `<Entity>RestDTOMapper` and sits in `org.twins.core.mappers.rest`.

```java
@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = {FacePG001Modes.FacePG001WidgetCollectionMode.class})
public class FaceConfigPG001Mapper extends RestSimpleDTOMapper<FacePG001Entity, FacePG001DTOv1> {

    protected final FaceRestDTOMapper faceRestDTOMapper;                 // nested mapper
    protected final FacePG001Service facePG001Service;                   // service owning the SRC entity
    protected final FacePG001WidgetService facePG001WidgetService;       // service owning child entities

    @MapperModePointerBinding(modes = FacePG001Modes.FacePG001Widget2FaceMode.class)
    protected final FaceConfigPG001WidgetMapper faceConfigPG001WidgetMapper;

    @Override
    public void map(FacePG001Entity src, FacePG001DTOv1 dst, MapperContext mapperContext) throws Exception { ... }

    @Override
    public void beforeCollectionConversion(Collection<FacePG001Entity> srcCollection, MapperContext mapperContext) throws Exception { ... }
}
```

- `@Component` + `@RequiredArgsConstructor` — mappers are Spring beans, dependencies via `final` fields.
- Extends `RestSimpleDTOMapper<SRC, DST>` — never hand-rolled converter classes. A face config mapper (its SRC is
  a config wrapper) extends `FaceConfigMapper<Config, DTO, Entity>` instead: the base carries the collection
  helper (`configs()`); the `faceContext()` fork of the face part and `mapFace` live in `FaceConfigRootMapper`, the pointed part in `FaceConfigPointedMapper`. The DTO is the **second**
  type parameter deliberately: the `RestSimpleDTOMapper` reflection constructor reads the DTO class from position
  `[1]` of the immediate generic superclass — every layer between a concrete mapper and it (e.g.
  `FaceConfigRootMapper`) must keep the DTO there.
- A mapper whose config row owns the rendered face itself (a `FaceRootEntity`: page, navbar, standalone widget
  config) extends `FaceConfigRootMapper<Config, DTO, Entity>` instead: the base loads the config's face row (in
  one batch for a collection conversion), maps the face part of the DTO and then calls the abstract `mapRoot`
  hook — the subclass maps only its own fields there. The base's dependencies are field-injected
  (`@Autowired`, like in `FaceVariantsService`) — Lombok's `@RequiredArgsConstructor` cannot chain a
  parameterized super constructor, so constructor injection there would force manual constructors in every
  subclass.
- A pointed widget mapper (every WT*) extends `FaceConfigPointedMapper<Config, DTO, Entity>` (which fills the
  `mapRoot` hook with the pointed twin part and delegates the rest to the `mapWidget` hook) — the subclass maps
  only its widget fields in `mapWidget`.
- `@MapperModeBinding` — for collection/property modes this mapper reacts to (`hasModeButNot`).
- `@MapperModePointerBinding` — for modes of **postponed** relations (related objects); placed on the nested mapper field used for the postpone.
- Inject the service that **owns the source entity** (and services owning its child collections). Never inject repositories.

---

## 4. Loading `@Transient` Fields — the One-Line Rule

Entities carry runtime relations as `@Transient` fields, bulk-loaded by services (see `entity_code_convention.md` §2). In a mapper every such load is a **single call to the parent entity's own service**:

```java
facePG001Service.loadFace(src);                    // loads src.face
faceTC001Service.loadIconResources(srcCollection); // loads iconResource of every element
faceService.loadFace(faceConfigRootPointed);                 // loads faceConfigRootPointed.config.face
faceService.loadTwin(faceConfigRootPointed);                 // loads faceConfigRootPointed.targetTwin
```

### 4.1 Forbidden — inline load machinery

Never write the load delegation itself in a mapper:

```java
// FORBIDDEN in mappers:
faceService.load(Collections.singletonList(src.getConfig()),
        FacePointedEntity::getFaceId,
        FacePointedEntity::getFace,
        FacePointedEntity::setFace);
```

If no suitable one-line method exists, add it to the **service that owns the entity holding the `@Transient` field** (see `load_method_pattern.md` — Variant A delegates to `EntitySecureFindServiceImpl.load`, exactly like the snippet above, but *inside the service*). For generic wrappers (`FaceConfigPointed<E>`) the method lives next to its peers — e.g. `FaceService.loadFace(FaceRootEntity)` beside `FaceService.loadTwin(FaceConfigPointed)`.

### 4.2 Load placement checklist

| Who holds the `@Transient` field | Who exposes the load method | Mapper calls |
| -------------------------------- | --------------------------- | ------------ |
| The mapped entity itself (`src.face`) | Its own service (`FacePG001Service`) | `facePG001Service.loadFace(src)` |
| A child collection element (`FaceNB001BreadcrumbsItemEntity.iconResource`) | Its own service (`FaceNB001BreadcrumbsItemService`) | `faceNB001BreadcrumbsItemService.loadIconResources(items)` |
| A generic wrapper (`FaceConfigPointed.configEntity.face`, `FaceConfigPointed.targetTwin`) | The wrapper's service (`FaceService`) | `faceService.loadFace(src.getConfigEntity())` |

### 4.3 Null-FK safety

The base `EntitySecureFindServiceImpl.load` skips elements whose FK id is null and whose field is already set — so load calls are unconditional; do not wrap them in `if (src.getXxxId() != null)`.

---

## 5. `map()` vs `beforeCollectionConversion()` — Load in BOTH

`RestSimpleDTOMapper` has two conversion paths:

- `convert(src)` — **single** object: calls only `map()`. `beforeCollectionConversion()` is **NOT** invoked.
- `convertCollection(srcList)` — **bulk**: calls `beforeCollectionConversion()` once, then `map()` per element.

Therefore every load must happen **twice** — singleton form in `map()`, bulk form in `beforeCollectionConversion()`:

```java
@Override
public void map(FacePG001Entity src, FacePG001DTOv1 dst, MapperContext mapperContext) throws Exception {
    facePG001Service.loadFace(src);                       // single path
    faceRestDTOMapper.map(src.getFace(), dst, mapperContext);
    ...
}

@Override
public void beforeCollectionConversion(Collection<FacePG001Entity> srcCollection, MapperContext mapperContext) throws Exception {
    super.beforeCollectionConversion(srcCollection, mapperContext);   // always first
    facePG001Service.loadFace(srcCollection);                         // bulk path
    if (mapperContext.hasModeButNot(FacePG001Modes.FacePG001WidgetCollectionMode.HIDE)) {
        facePG001WidgetService.loadWidgets(srcCollection);
    }
}
```

Rules:

- Always call `super.beforeCollectionConversion(...)` **first**.
- In `beforeCollectionConversion` prefer **bulk** loads over per-element loops — one service call per relation kind for the whole collection.
- Mode-gated loads must use the same condition in both paths.
- The service `load(...)` skips already-loaded fields, so the per-element call in `map()` is a no-op on the bulk path — keep it anyway for the single path.

### 5.1 Delegating to nested mappers

The WT* mappers inherit the shared face and pointed parts from `FaceConfigPointedMapper` — `mapWidget` maps only the widget's own fields, and `super.beforeCollectionConversion` already batch-loads the faces and the pointed twins, so an own override stays only for the widget's own loads:

```java
@Override
public void beforeCollectionConversion(Collection<FaceWT003Config> srcCollection, MapperContext mapperContext) throws Exception {
    super.beforeCollectionConversion(srcCollection, mapperContext); // faces + pointed twins in bulk
    faceWT003Service.loadIconResources(configs(srcCollection));     // the widget's own loads
}
```

---

## 6. Mode Handling

Two complementary mechanisms:

```java
switch (mapperContext.getModeOrUse(FaceMode.SHORT)) {   // primary detail switch
    case SHORT -> dst.setTitle(I18nCacheHolder.addId(src.getTitleI18nId()));
    case DETAILED -> dst
            .setStyleClasses(StringUtils.splitToSet(src.getStyleClasses(), " "))
            .setTitle(I18nCacheHolder.addId(src.getTitleI18nId()));
}

if (mapperContext.hasModeButNot(FacePG001Modes.FacePG001WidgetCollectionMode.HIDE)) {  // optional parts
    facePG001WidgetService.loadWidgets(src);
    dst.setWidgets(faceConfigPG001WidgetMapper.convertCollection(facePG001WidgetService.filterVariants(src.getWidgets()), mapperContext));
}
```

- `getModeOrUse(Default)` — exactly one mode active; drives the SHORT/DETAILED switch.
- `hasModeButNot(X.HIDE)` — optional relation/collection; gates both the load and the DTO assignment.
- Never check modes with string comparisons or raw `contains`.

What a mode may gate depends on the family (§2): in a core mapper it gates the loads; in a FaceConfig mapper it gates the related objects only.

---

## 7. Related Objects — `postpone()`

Related entities are **not** mapped inline. They are postponed into `MapperContext` related objects with a pointed fork:

```java
if (mapperContext.hasModeButNot(FaceMode.ModalFace2FaceMode.HIDE)) {
    faceWT001Service.loadModalFaces(config);              // load BEFORE postpone
    faceRestDTOMapper.postpone(config.getModalFace(), mapperContext.forkOnPoint(FaceMode.ModalFace2FaceMode.SHORT));
    dst.setModalFaceId(config.getModalFaceId());          // DTO carries the raw FK id
}
```

Rules:

- **Load before postpone** — the postponed object must be fully loaded (its own `@Transient` fields are resolved later by its own mapper, but the reference itself must exist).
- Always `forkOnPoint(SomeMode.SHORT)` — the related object is converted later with its own mode fork; never pass the current `mapperContext` directly.
- The DTO gets the **raw FK id** (`setModalFaceId`), never the nested DTO inline.
- Postponed entities MUST implement `Identifiable<ID>` — `MapperContext.addRelatedObject` silently drops non-`Identifiable` objects ("can not be stored in mapperContext"). See `entity_code_convention.md` §15.

---

## 8. Child Collections

The kit is loaded by the parent's service, filtered, and converted in one flow:

```java
facePG001WidgetService.loadWidgets(src);
dst.setWidgets(faceConfigPG001WidgetMapper.convertCollection(facePG001WidgetService.filterVariants(src.getWidgets()), mapperContext));
```

- `loadXxx(src)` — kit load (Variant D of `load_method_pattern.md`).
- `filterVariants(...)` — strips variants not applicable to the current context (optionally with a sort key extractor).
- `convertCollection(...)` — never loop `convert(...)` manually.

In a FaceConfig mapper the collection arrives inside the config — already loaded, filtered and resolved by the
service — so only the last step stays in the mapper (§2):

```java
dst.setTabs(faceConfigPG002TabMapper.convertCollection(src.getTabs(), mapperContext));
```

---

## 9. Common Value Mappings

```java
// i18n: DTO carries the raw i18n id; translation is resolved by the cache holder
.setTitle(I18nCacheHolder.addId(src.getTitleI18nId()))

// with entity fallback (label overrides the field's own name i18n)
.setLabel(I18nCacheHolder.addId(src.getLabelI18nId() != null ? src.getLabelI18nId() : src.getTwinClassField().getNameI18nId()))

// resources: URI from the loaded ResourceEntity (load via service first)
.setIconResourceId(src.getIconResourceId())

// style classes: space-separated string -> Set<String>
.setStyleClasses(StringUtils.splitToSet(src.getStyleClasses(), " "))
```

Entities never carry `@ManyToOne` i18n relations (`entity_code_convention.md` §6.5) — mappers always work with the raw `xxxI18nId`. If a fallback dereferences a transient relation (`src.getTwinClassField().getNameI18nId()`), the relation must be loaded unconditionally in both conversion paths.

---

## 10. What a Mapper Must NOT Do

- Access repositories or build queries.
- Contain business logic, permission checks, or validation (service layer).
- Touch `*SpecOnly` relation fields (`entity_code_convention.md` §9.2).
- Traverse a `@Transient` relation that was not loaded on this path (NPE / lazy-load risk).
- Inline load machinery — see §4.1.
- Map related entities inline into the DTO — use `postpone()` (§7).
- Loop `convert(...)` for collections — use `convertCollection(...)` (§8).
- Load anything in controllers — loads happen here, in the mapper layer (controller stays thin).
- Evaluate anything request-dependent in a FaceConfig mapper (filtering, recursion, counters, a `get…Configs` call) — the service assembles the config first (§2).

---

## 11. Checklist for a New Mapper

1. Family chosen (§2): core — `<Entity>RestDTOMapper` under `org.twins.core.mappers.rest`; or a face config rendered by the client — `FaceConfig<Component>[<Part>]Mapper` under `org.twins.face.mappers.rest`.
2. `@Component @RequiredArgsConstructor`, extends `RestSimpleDTOMapper<SRC, DST>` — or `FaceConfigMapper<Config, DTO, Entity>` when the SRC is a face config wrapper, `FaceConfigRootMapper<Config, DTO, Entity>` when the config row owns the rendered face (`org.twins.core.mappers.rest.face`).
3. Mode annotations: `@MapperModeBinding` on the class, `@MapperModePointerBinding` on nested mapper fields used for postpone.
4. Every `@Transient` field you dereference is loaded via a **one-line** service call — in `map()` **and** in `beforeCollectionConversion()`.
5. `super.beforeCollectionConversion(...)` is the first statement; nested mappers' `beforeCollectionConversion` delegated.
6. Optional parts gated by `hasModeButNot(...)` identically in both paths.
7. Related entities postponed with `forkOnPoint(...)`; DTO gets the raw FK id; postponed entity implements `Identifiable`.
8. Child collections: core mapper — `loadXxx` → `filterVariants` → `convertCollection`; FaceConfig mapper — the collection is inside the config, `convertCollection` only, and no evaluation anywhere in the mapper.
9. i18n via `I18nCacheHolder.addId(...)`; a resource ships as its id plus a related object
   (`resourceRestDTOMapper.postpone(...)` behind the resource show mode) — no resource urls in the face DTOs.
10. No repositories, no SpecOnly access, no business logic.
