# DTO Code Convention

## 1. General Rules

All DTO classes must follow consistent naming and structure conventions.

* All DTOs must be located in packages under `org/twins/core/dto/**`; faces UI-config DTOs live under `org/twins/face/dto/**` (e.g. `org.twins.face.dto.rest.widget.wt004`) — both layouts follow this convention
* DTOs **must not** contain business logic
* DTOs **must not** depend on Entity classes
* DTOs **must not** expose `domainId` (see 1.2)
* Every parent-entity reference is a raw FK field annotated `@RelatedObject` (see 1.3)
* DTOs are used exclusively for data transfer between layers and/or external interfaces

### 1.1 DTO Suffixes

The following mandatory suffixes are used:

* `RqDTO` — DTO for **requests**
* `RsDTO` — DTO for **responses**

Examples:

* `ResourceCreateRqDTO`
* `ResourceSearchRsDTO`

### 1.2 No `domainId`

DTOs **must not** declare or expose `domainId` — not in response DTOs, not in request DTOs, not top-level, not nested.

* Domain scoping is a server-side concern: the domain of every operation is derived from the authenticated context, never from client input. Clients do not address domains by raw id.
* When a response genuinely needs to distinguish system (global, `domain_id IS NULL`) rows from domain-scoped rows, express it with an explicit boolean field (e.g. `global`), not with a nullable `domainId`.
* Legacy DTOs still carrying `domainId` (`UserAddDTOv1`, `UserToDomainAddDTOv1`, `SchedulerDTOv1`, `*SchemaDTOv1`, `FactoryGroupDTOv1`) are pending migration — never copy the pattern into new DTOs. Removing the field from a legacy DTO is a contract change: do it as a dedicated cleanup, never silently alongside feature work (same rule as §2.4 schema renames).

### 1.3 Parent References — `@RelatedObject` on FK Fields

Every FK field referencing a parent (or any related) business entity is declared as a **raw id field annotated `@RelatedObject`** — never as an inlined nested DTO:

```java
@Schema(description = "twin class id", example = DTOExamples.TWIN_CLASS_ID)
@RelatedObject(type = TwinClassDTOv1.class, name = "twinClass")
public UUID twinClassId;
```

Rules:

* `type` — the DTO class of the referenced entity (`TwinClassDTOv1.class`); `name` — singular role name of the relation (`"twinClass"`, `"headClass"`, `"permission"`).
* Response DTOs only. In request DTOs (Create/Update) a parent FK id stays a plain `@NotNull` field — `@RelatedObject` marks fields the related-objects envelope resolves in responses.
* The owning DTO keeps only the raw FK id (`UUID`, or `Set<UUID>` / `List<UUID>` for multi-references, each with its own plural `name`). The related entity's DTO is delivered through the related-objects envelope, not nested in the owning DTO.
* On the mapper side every such field must be **postponed** via the related mapper — see [`mapper_code_convention.md`](mapper_code_convention.md) §6. Declaring `@RelatedObject` without a matching `postpone()` (or vice versa) is a defect.
* Applies to `GroupDTOv1` subclasses the same way (see §5.2).

---

## 2. DTO Inheritance Hierarchy

The DTO hierarchy is built around an abstract business entity (for example, `Resource`).

### 2.1 Base DTOs

| DTO                 | Purpose                                        |
| ------------------- | ---------------------------------------------- |
| `ResourceDTO`       | Resource representation                        |
| `ResourceCreateDTO` | Creating a new resource (self-contained)       |
| `ResourceUpdateDTO` | Updating an existing resource (self-contained) |
| `ResourceSearchDTO` | Search parameters                              |
| `ResourceGroupDTO`  | Group result with groupable fields             |

---

### 2.2 DTOs for Create and Update Operations

Create and update DTOs are **self-contained**: each declares all of its own fields. There is **no shared `SaveDTO` base class**.

Rationale: required-ness diverges between the two operations. A field that is mandatory at create (a parent reference, a business key) is usually optional at update (`null` = do not change, PATCH semantics). A shared base class cannot express this — validation constraints on shared fields leak into both operations. Duplicating field declarations in `ResourceCreateDTO` and `ResourceUpdateDTO` is deliberate and accepted.

#### Create

```java
@Schema(name = "ResourceCreateV1")
public class ResourceCreateDTO {

    @NotNull
    @Schema(description = "Parent resource id. Immutable after creation")
    public UUID parentResourceId;      // required at create only

    @NotBlank
    @Schema(description = "Unique business key")
    public String key;                 // required at create only

    @Schema(description = "Name translations")
    public I18nSaveDTOv1 nameI18n;     // optional
}
```

#### Update

```java
@Schema(name = "ResourceUpdateV1")
public class ResourceUpdateDTO {

    @NotNull
    @Schema(description = "Resource id")
    public UUID id;                    // always required

    @Schema(description = "Business key. null = do not change")
    public String key;                 // optional (PATCH semantics)
}
```

Rules:

* The identifier (`id`) **must** be present only in update DTOs, annotated `@NotNull`
* Bean validation on required create fields: `@NotNull` (UUID, enum, object), `@NotBlank` (String that must not be empty), `@NotEmpty` (collection)
* Update DTOs carry no required-constraints except `id` — update is partial, `null` field = do not change
* Nested value structures (e.g. `I18nSaveDTOv1`) are shared value objects, not operation DTOs — this rule does not apply to them

### 2.3 Bean Validation Rules

* DTO constraints express **structural** requiredness only (missing id, missing parent reference, blank key). Domain validation (uniqueness, existence, business rules, field-type checks) stays in the service layer and keeps returning domain `ErrorCode`s
* `@Valid` on `@RequestBody` validates only the top-level object. Every nested object or collection field that contains constrained DTOs **must** carry `@Valid` on the field itself, otherwise the constraints are silently not enforced (e.g. `List<TwinCreateDTOv1> twins` in a batch Rq wrapper)
* **Validate endpoints do not get `@Valid`**. Endpoints like `/private/twin/validate/v1` or `/private/attachment/validate_cud/v1` exist to report validation problems in the response body with HTTP 200 — a `@Valid` on the request would reject the request with 400 before the validating logic runs, defeating their purpose
* Multipart endpoints that read the DTO via `ApiController.mapRequest(bytes, clazz)` bypass bean validation entirely — validation for those paths must be added programmatically (`Validator.validate`) or left to the service layer
* Mandatory `nameI18n` fields in Create DTOs are annotated `@NotNull @I18nHasTranslation` (custom constraint, `org.twins.core.dto.rest.i18n`): the object must be present **and** carry at least one non-blank translation (`translationInCurrentLocale` or a non-blank value in `translations`). `descriptionI18n` stays fully optional — do not put `@Valid`/constraints on it

### 2.4 Legacy "Save" Naming in v1 API

All former `*SaveRqDTOv1` base classes (`Permission`, `TwinClass`, `TwinClassField`, `Twinflow`, `TwinStatus`, `DataList`, `DataListOption`, `Factory`, `FactoryBranch` families) have been **migrated to self-contained Create/Update Rq DTOs** and deleted, together with their `*SaveDTOReverseMapper`s. All nine v1 create endpoints (live and `@Deprecated`) received `@Valid` + create-only constraints (`key @NotBlank`, `nameI18n`/`optionI18n` `@NotNull @I18nHasTranslation`); update endpoints stay constraint-free (PATCH semantics, ids from path).

What remains is legacy **naming only**:

* `*SaveRsDTOv1` response classes (`TwinSaveRsV1`, `PermissionSaveRsDTOv1`, `TierSaveRsDTOv1`, etc.) — responses named after the "save" operation; renaming them changes OpenAPI schema names, do it as a dedicated cleanup after confirming no client generates code from v1 schemas
* Nested value objects (`I18nSaveDTOv1`, `DataListAttributeSaveDTOv1`) follow rule 2.2 — their `Save` naming is legacy too; same cleanup applies

Rules:

* Renaming a schema (request or response) is a contract change for codegen consumers of the v1 API — never do it silently alongside feature work
* New DTOs **must not** use `Save` in operation DTO names — only `Create`/`Update` suffixes

---

## 3. Request DTOs

### 3.1 General Rules

* All request DTOs **must inherit** from the base class `Request`
* Request DTOs use the `RqDTO` suffix

### 3.2 Examples

#### Resource Creation

```java
public class ResourceCreateRqDTO extends Request {
    public List<ResourceCreateDTO> resources;
}
```

#### Resource Update

```java
public class ResourceUpdateRqDTO extends Request {
    public List<ResourceUpdateDTO> resources;
}
```

#### Resource Search

```java
public class ResourceSearchRqDTO extends Request {
    public ResourceSearchDTO search;

    @Schema(description = "Sort field. Default: createdAt")
    public ResourceSortField sortField;

    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
```

**Sort fields** (`sortField`, `sortDirection`) are placed at the `SearchRqDTO` level, **not inside** `SearchDTO`. This allows reusing `SearchDTO` in other APIs (e.g., grouping) where sorting is not needed.

- `sortField` — enum from the `enums.sort` package (e.g., `ResourceSortField`). Swagger automatically renders a dropdown with values. Jackson deserializes the enum from JSON; invalid values result in a 400 error.
- `sortDirection` — enum `SortDirection` (`ASC` / `DESC`).
- Both fields are optional. Defaults are set in the domain Search Object (`sortField = ResourceSortField.createdAt`, `sortDirection = SortDirection.ASC`).

The flat pair above expresses **single-field** sorting. Endpoints supporting **multi-field** sorting (configured searches, `twin search v4`) carry a `List<XSortDTOv1> sorts` instead — see 3.3.

### 3.3 Configured Search Request DTOs

Configured search endpoints (`POST /private/<entity>/search/{searchId}/v1`) take a request DTO extending the shared abstract base `SearchConfiguredRqDTOv1`:

```java
// org.twins.core.dto.rest.SearchConfiguredRqDTOv1
@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "SearchConfiguredRqV1")
public abstract class SearchConfiguredRqDTOv1 extends Request {
    @Schema(description = "Search named params values")
    public Map<String, String> params;
}
```

Per-entity request DTO:

```java
@Schema(name = "ResourceSearchConfiguredRqV1")
public class ResourceSearchConfiguredRqDTOv1 extends SearchConfiguredRqDTOv1 {
    @Schema(description = "search narrow")
    public ResourceSearchDTOv1 narrow;

    @Valid
    @Size(max = 2)
    @Schema(description = "Sort rules. Max 2 fields; list order defines precedence. Default: createdAt ASC")
    public List<ResourceSortDTOv1> sorts;
}
```

Rules:

* Extends `SearchConfiguredRqDTOv1`, **not** `Request` directly — `params` comes from the shared base
* `narrow` reuses the same `ResourceSearchDTOv1` as the free search API (search criteria without sort)
* `sorts` is optional, capped at 2 entries (`@Size(max = 2)`) — a deliberate contract limit on sort complexity; `@Valid` cascades validation into list items. The configured pipeline applies them with precedence: client sorts > configured sorter (unless `force_sorting`) > pagination query sort > entity default (see [configured_search_architecture.md](../architecture/configured_search_architecture.md))
* The controller `@RequestBody` parameter **must** carry `@Valid`, otherwise `@Size`/`@NotNull` inside the body silently do not fire (see 2.3)
* The shared base holds **no** sort list — sort field types differ per entity, and a generic base (`SearchConfiguredRqDTOv1<S>`) is forbidden: the JavaParser-based TS DTO generator cannot resolve type variables (see 8.3)

#### `SortDTOv1` — Sort Base Class

All multi-field sort DTOs extend the shared abstract base:

```java
// org.twins.core.dto.rest.SortDTOv1
@Data
@Accessors(chain = true)
@Schema(name = "SortV1")
public abstract class SortDTOv1 {
    @Schema(description = "Sort direction: ASC or DESC. Default: ASC")
    public SortDirection sortDirection;
}
```

Per-entity subclass pins its own sort selector:

```java
@Schema(name = "ResourceSortV1")
public class ResourceSortDTOv1 extends SortDTOv1 {
    @NotNull
    @Schema(description = "Sort field. Default: createdAt")
    public ResourceSortField sortField;
}
```

Rules:

* The sort selector lives in the subclass and is `@NotNull`: either an entity `XSortField` enum from `enums.sort` (`CommentSortDTOv1.sortField`) or an entity-specific reference (`TwinSortDTOv1.twinClassFieldId`) when sorting is not enum-driven
* `sortDirection` stays in the base — it is uniform across all entities; `null` means the entity default direction
* One sort DTO per entity: class `<Entity>SortDTOv1`, schema `<Entity>SortV1`
* `@EqualsAndHashCode(callSuper = true)` on every DTO subclass in an inheritance hierarchy — Lombok's default `callSuper = false` silently drops base fields from equality

---

## 4. Response DTOs

### 4.1 General Rules

* All response DTOs use the `RsDTO` suffix
* All response DTOs **must inherit** from:

  * `Response`, or
  * `ResponseRelatedObjectsDTOv1`

---

### 4.2 Response for Create and Update Operations

Common response DTO for create and update operations:

```java
public class ResourceListRsDTO extends Response {
    public List<ResourceDTO> resources;
}
```

---

### 4.3 Search Response

Search response DTO **inherits** from `ResourceListRsDTO` and additionally contains pagination information.

```java
public class ResourceSearchRsDTO extends ResourceListRsDTO {
    public PaginationDTOv1 pagination;
}
```

---

## 5. Group and Count API DTOs

The endpoint taxonomy distinguishes two sibling APIs (see [api_counting_architecture.md](../architecture/api_counting_architecture.md)):

* **Group API** (`/group`) — returns the number of records grouped by one or more fields (sortable, paginated rows)
* **Count API** (`/count`) — returns the total number of records (a single scalar, no sort)

**Naming exception — permission domain.** The Group API DTOs for permissions are named `PermissionGrouping*` (`PermissionGroupingDTOv1`, `PermissionGroupingRqDTOv1`, `PermissionGroupingRsDTOv1`) instead of `PermissionGroup*`, because the `PermissionGroup*` names are already taken by the permission-group entity DTOs (`PermissionGroupDTOv1`, `PermissionGroupSearchRqDTOv1`, …) — a real domain object predating the taxonomy. The group-field enum is still `PermissionGroupField` (in `enums.sort`), matching the convention.

### 5.1 `GroupDTOv1` — Base Class

```java
// org.twins.core.dto.rest.GroupDTOv1
@Data
@Accessors(chain = true)
@Schema(name = "GroupDTOv1")
public class GroupDTOv1 {
    @Schema(description = "count of records in this group")
    public Long count;
}
```

Minimal base class with only `count`. Every domain group DTO inherits from it.

### 5.2 Domain Group DTO — Explicit Groupable Fields

```java
@Schema(name = "ResourceGroupV1")
public class ResourceGroupDTOv1 extends GroupDTOv1 {
    @Schema(description = "user id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = UserDTOv1.class, name = "user")
    public UUID userId;

    @Schema(description = "business account id", example = DTOExamples.UUID_ID)
    @RelatedObject(type = BusinessAccountDTOv1.class, name = "businessAccount")
    public UUID businessAccountId;
}
```

Rules:
* Extends `GroupDTOv1` — **not** the entity DTO (e.g., not `ResourceDTOv1`)
* Each groupable field is declared explicitly as a simple type (`UUID`, enum, etc.)
* `@RelatedObject` annotations enable related-object enrichment (resolve `userId` → user details)
* Only the fields requested in `groupFields` are populated; absent fields remain `null`

### 5.3 Group Request DTO

```java
@Schema(name = "ResourceGroupRqV1")
public class ResourceGroupRqDTOv1 extends Request {
    @Schema(description = "search params")
    public ResourceSearchDTO search;

    @Schema(description = "Group by fields")
    public Set<ResourceGroupField> groupFields;

    @Schema(description = "Group row sort key. Default: COUNT")
    public GroupSort sort;

    @Schema(description = "Group row sort direction. Default: DESC")
    public SortDirection sortDirection;
}
```

* Reuses the same `ResourceSearchDTO` from the search API (search criteria without sort)
* `groupFields` — `Set<enum>`, Swagger renders a dropdown. Enum is in `enums.sort` package
* `sort` — optional shared `GroupSort` enum (`VALUE`/`COUNT`, in `enums.sort`). A group row exposes only two sortable columns — the group value(s) and the count — so no per-entity group sort enum exists
* `sortDirection` — optional standard `SortDirection` enum (`ASC`/`DESC`), same as the search API; defaults to `DESC`

### 5.4 Group Response DTO

```java
@Schema(name = "ResourceGroupRsV1")
public class ResourceGroupRsDTOv1 extends ResponseGroupDTOv1 {
    @Schema(description = "count results grouped by requested fields")
    public List<ResourceGroupDTOv1> groups;
}
```

Extends `ResponseGroupDTOv1` (which adds `PaginationDTOv1` over `ResponseRelatedObjectsDTOv1`) — enables related-object enrichment for group field values and pagination metadata.

### 5.5 Count Request/Response DTOs (total)

```java
@Schema(name = "ResourceCountRqV1")
public class ResourceCountRqDTOv1 extends Request {
    @Schema(description = "search params")
    public ResourceSearchDTO search;
}

@Schema(name = "ResourceCountRsV1")
public class ResourceCountRsDTOv1 extends Response {
    @Schema(description = "total records matching the search")
    public Long count;
}
```

* `Count*` names are reserved for the **total** count API — never use them for grouped results
* No `groupFields`, no `sorts`, no pagination — the response is a single number
* The configured variant (`/count/{searchId}`) has its own request DTO `{Entity}CountConfiguredRqDTOv1 extends SearchConfiguredRqDTOv1 { narrow }` — never reuse `{Entity}SearchConfiguredRqDTOv1` for count: its `sorts` field would advertise sorting that a scalar count ignores. Response is the same `{Entity}CountRsDTOv1`

---

## 6. Export API DTOs

Export APIs produce a downloadable SQL file (`text/sql`), not a JSON response. They use only a **request DTO** — no response DTO is needed.

### 6.1 Export Request DTO

```java
@Schema(name = "ResourceExportSqlRqV1")
public class ResourceExportSqlRqDTOv1 extends Request {
    @Schema(description = "resource ids to export SQL for")
    public Set<UUID> resourceIds;

    // Optional flags for child entities
    @Schema(description = "include sub-resources in export")
    public boolean includeSubResources = false;
}
```

Rules:
* Extends `Request` — standard request DTO base class
* Contains `Set<UUID>` of entity IDs to export
* Optional boolean flags control which child entities to include (default `false` — opt-in)
* No response DTO — the controller returns `ResponseEntity<byte[]>` with `Content-Disposition: attachment`

### 6.2 No Export Response DTO

Export endpoints return raw bytes, not JSON:
Do not create `ResourceExportSqlRsDTOv1`. The response is a file download.

---

## 7. Duplicate API DTOs

Duplicate APIs create deep copies of entities with a new key, optionally cascading to child entities. They use a **request DTO with a list of duplicate operations** and **reuse the existing entity list response DTO** — no dedicated duplicate response DTO is needed.

### 7.1 Duplicate Item DTO

```java
@Schema(name = "ResourceDuplicateV1")
public class ResourceDuplicateDTOv1 {
    @Schema(description = "original resource id")
    public UUID originalResourceId;

    @Schema(description = "new resource key", example = "RESOURCE_COPY")
    public String newKey;

    @Schema(description = "[optional] duplicate child entities")
    public boolean duplicateChildren = false;
}
```

Rules:
* Does **not** extend any base DTO — plain POJO with `@Data`, `@Accessors(chain = true)`
* Contains: original entity ID (`UUID`), new key (`String`), optional boolean flags for child duplication
* Boolean flags default to `false` (child duplication is opt-in)
* For entities that can be copied to a different parent (e.g., status to another class), include an optional `newParentId` (`UUID`) field

### 7.2 Duplicate Request DTO

```java
@Schema(name = "ResourceDuplicateRqV1")
public class ResourceDuplicateRqDTOv1 extends Request {
    @Schema(description = "duplicates list")
    public List<ResourceDuplicateDTOv1> duplicates;
}
```

* Extends `Request`
* Contains `List<ResourceDuplicateDTOv1>` — supports batch duplication

### 7.3 Domain Duplicate Object

```java
// domain/resource/ResourceDuplicate.java
@Data
@Accessors(chain = true)
public class ResourceDuplicate {
    // From DTO (set by reverse mapper)
    private UUID originalResourceId;
    private String newKey;
    private boolean duplicateChildren = false;

    // Resolved by service
    private UUID newResourceId;
    private ResourceEntity originalResource;
    private ResourceEntity newResource;
}
```

* Located in `domain/{domain}/` package
* Two groups of fields: **from DTO** (raw input) and **resolved by service** (entity references)
* The reverse mapper sets only DTO fields; the service fills in entity references via `load()`

### 7.4 No Duplicate Response DTO

Duplicate endpoints reuse the existing `{Entity}ListRsDTOv1`. Do not create `ResourceDuplicateRsDTOv1`.

---

## 8. Additional Conventions

* DTOs should be as flat as possible
* Nested DTOs are allowed only when there is a clear business necessity
* Collections in DTOs are always initialized at the service level
* Nullable fields must be explicitly documented via `@Schema`

### 8.1 Field spacing

Annotations that belong to a field stay on consecutive lines directly above that field: `@Schema`, `@RelatedObject`, `@JsonFormat`, `@Valid`, bean-validation (`@NotNull`, `@NotBlank`, `@NotEmpty`). No blank line between those annotations and the field.

One blank line separates fields.

```java
@Schema(description = "uploader user id", example = DTOExamples.USER_ID)
@RelatedObject(type = UserDTOv1.class, name = "uploadedByUser")
public UUID uploadedByUserId;

@Schema(description = "original file name")
public String originalFileName;
```

### 8.2 Schema name

`@Schema(name = ...)` on a DTO class ends with `V1`. Drop the `DTO` token from the class name and keep the version: class `ResourceSearchRqDTOv1` → schema `ResourceSearchRqV1`, class `ResourceDTOv1` → schema `ResourceV1`. A name without `V1` (`Resource`, `ResourceSearch`) is invalid.

### 8.3 No Generic DTOs

DTO classes **must not** declare type variables (`class SearchConfiguredRqDTOv1<S> { List<S> sorts; }`). The TS DTO generator (`generateTypeScriptDTOsTask`, JavaParser-based) cannot resolve generic type variables and would emit broken TypeScript. Share common fields via a non-generic abstract base class; each subclass declares its own concrete-typed fields (see `SortDTOv1` / `SearchConfiguredRqDTOv1` in 3.3).
