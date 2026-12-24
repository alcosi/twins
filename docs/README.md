# Twins Docs — Start Here

Routing index for developers and AI agents. **Read this file first**, then open **only** the
documents matching your task — each convention doc is self-contained and ends with
checklists / critical rules that encode past review findings.

## Folder Structure

| Folder | Contents |
|---|---|
| `conventions/` | Mandatory how-to-write-code rules (entities, DTOs, mappers, load methods, migrations) |
| `architecture/` | How subsystems are designed (service base classes, search/count/group, sorting, export, duplicate, configured search, featurers, faces, REST design) |
| `flow/` | Step-by-step workflows (API creation, entity change propagation, face component config changes, API/DTO changes → JIRA + FE handoff) |
| `glossary.md`, `glossary/` | Domain entity reference |

## Project Overview

Twins is a Spring Boot 3.5 application (Java 21 with `--enable-preview`) backed by PostgreSQL,
using Undertow as the web server. It is a multi-tenant entity management system with domain
isolation, a featurer-based extension system, and REST / gRPC / GraphQL APIs.

## Repository Layout

| Path | Purpose |
|---|---|
| `core/` | Single Gradle module (artifact `twins-core`), main class `org.twins.core.Application` |
| `core/src/main/java/org/twins/core/` | Main backend code |
| `core/src/main/java/org/twins/face/` | TwinFaces (UI config) backend — mirrors the core layered structure |
| `core/src/main/resources/db/migration/` | Applied Flyway migrations (`V1.x.y.z__TICKET_description.sql`) |
| `core/src/main/resources/db/migration_backlog/` | **New migrations go here** — moved to `migration/` manually at release |
| `docs/` | Conventions & architecture docs (this index) |
| `ai/` | Agent working area, documents of the branches in progress: `plans/` (`<JIRA-KEY>-plan.md`), `review/` (`<JIRA-KEY>-review.md`), `handoff/` (`<JIRA-KEY>-handoff.md`); `archive/` keeps the documents of finished branches — start with the [index](../ai/README.md) |

## Build & Test

Requires JDK 21 (Gradle fails on newer JDKs — point `JAVA_HOME` at a JDK 21).

```bash
./gradlew build                          # build; add -Pprofile=dev to select application-<profile>.properties
./gradlew test                           # all tests (JUnit 5 + Spring Boot Test + Testcontainers/PostgreSQL)
./gradlew test --tests "org.twins.core.service.twin.TwinActionServiceCheckAllowedTest"              # one class
./gradlew test --tests "org.twins.core.service.twin.TwinActionServiceCheckAllowedTest.testMethod"   # one method
./gradlew generateRelatedObjectsDTO      # codegen: related-objects DTOs
./gradlew generateInitRelatedObjectsDTO  # codegen: init related-objects DTOs
./gradlew generateTypeScriptDTOsTask     # codegen: TypeScript DTOs
./gradlew :core:buildDockerImage         # Docker image
```

Profiles: `dev`, `devlocal`, `localhost`, `onsdev2`, `onstest`, `stage` —
properties in `core/src/main/resources/application-<profile>.properties`.
Test files live in `core/src/test/java/`; integration tests spin up PostgreSQL via Testcontainers.

## Architecture in 60 Seconds

```
controller/rest/{priv,pub,auth}  →  service/{domain}/  →  dao/{domain}/  →  PostgreSQL
        ↓                                ↓                     ↑
      dto/rest/{domain}            mappers/rest/{domain}   JPA entities
```

| Package (`org.twins.core`) | Purpose |
|---|---|
| `controller/rest/priv/` `pub/` `auth/` | Authenticated / public / auth endpoints; controllers extend `ApiController` |
| `service/{domain}/` | Business logic; services extend `EntitySecureFindServiceImpl<T>` |
| `dao/{domain}/` | JPA entities + Spring Data repositories (`CrudRepository` + `JpaSpecificationExecutor`) |
| `dao/specifications/{domain}/` | JPA Criteria API specifications |
| `dto/rest/{domain}/` | Request/response DTOs (never depend on entities) |
| `mappers/rest/{domain}/` | DTO ↔ entity mappers (extend `RestSimpleDTOMapper`, two-way, mode-aware) |
| `domain/{domain}/` | Domain model objects (not JPA entities) |
| `featurer/` | Pluggable strategy system extending `FeaturerTwins` → see [architecture/featurer_architecture.md](architecture/featurer_architecture.md) |
| `config/` | Spring configuration (JPA, caching, Jackson, async, …) |

- **Cambium framework** (`org.cambium.*`): internal base classes — `EntitySecureFindService`,
  `Featurer`, `Kit` (collection utils), `ServiceException`. Entity scanning covers both
  `org.twins.core.dao` and `org.cambium.*`.
- **Security**: `AuthService` holds a thread-local `ApiUser` (domain + business account);
  read checks via `isEntityReadDenied()` override; multi-tenant isolation at the service layer.
- **gRPC/GraphQL**: protobuf stubs under `controller/proto/`, `dto/proto/`; resolvers under `controller/graphql/`.

## Golden Rules (always apply)

1. **Entity FK = up to three fields**: raw `someId` + `someSpecOnly` relation (query construction only)
   + `@Transient some` (runtime, bulk-loaded by services). Never use `@ManyToOne` for runtime
   navigation. Exception: `domain_id` gets no relation fields at all.
   → [conventions/entity_code_convention.md](conventions/entity_code_convention.md)
2. **Bulk over loops — N+1 is a defect.** `@Transient` fields are loaded by `load*` methods
   placed on the parent entity's own service. → [conventions/load_method_pattern.md](conventions/load_method_pattern.md)
3. **Mappers orchestrate, never load.** Every load is a one-line service call; loads happen in
   both `map()` and `beforeCollectionConversion()`; composition via `@MapperModeBinding` /
   `@MapperModePointerBinding` and `postpone()` for related objects.
   → [conventions/mapper_code_convention.md](conventions/mapper_code_convention.md)
4. **DTOs never depend on entities** and carry no business logic; suffixes `RqDTO` / `RsDTO`;
   create and update DTOs are self-contained (no shared `SaveDTO` base).
   → [conventions/dto_code_convention.md](conventions/dto_code_convention.md)
5. **Response composition via show modes** (`show<Name>` MapperMode params, default = first
   constant), not boolean include-flags. → [architecture/rest_api.md](architecture/rest_api.md)
6. **Services** extend `EntitySecureFindServiceImpl<T>` overriding `entityRepository()`,
   `entityGetIdFunction()`, `isEntityReadDenied()`, `validateEntity()`; write operations are
   `@Transactional(rollbackFor = Throwable.class)`.
   → [architecture/service_architecture.md](architecture/service_architecture.md)
7. **Batch-first APIs**: create/update accept lists. `/count` = one number; `/group` = grouped
   rows (created only for low-cardinality groupable fields); both are siblings of `/search`,
   never nested under it. → [flow/api_create_flow.md](flow/api_create_flow.md), [architecture/api_counting_architecture.md](architecture/api_counting_architecture.md)
8. **Sorting**: per-entity enum in `enums/sort/` (names only) + switch in the SearchService;
   sort fields live in `SearchRqDTO`, not in `SearchDTO`.
   → [architecture/api_sorting_architecture.md](architecture/api_sorting_architecture.md)
9. **New Flyway migrations go to `db/migration_backlog/`**; FKs inline in `CREATE TABLE`
   (not `ALTER TABLE`); `IF NOT EXISTS`; no `public.` schema qualifier; index every FK column.
10. **i18n in create/update flows**: use a domain save envelope, never a `@Transient` carrier
    field on the entity. → [conventions/domain_save_envelope.md](conventions/domain_save_envelope.md)
11. **Entities**: package `org.twins.core.dao.<domain>`, explicit `@Column(name = "snake_case")`,
    Lombok `@Data` + `@Accessors(chain = true)` + `@FieldNameConstants`.
12. **Logging**: `entity.logShort()` / `logNormal()` / `logDetailed()` — not `easyLog(Level.X)`.

## Task Routing — which doc to read

| Task / keywords | Primary doc | Also relevant |
|---|---|---|
| New service: base-class choice & contract (CRUD / search / configured search / duplicate / export) | [architecture/service_architecture.md](architecture/service_architecture.md) | [conventions/load_method_pattern.md](conventions/load_method_pattern.md) |
| New settings CRUD + search API — steps: confirm scope → files → controllers → services | [flow/api_create_flow.md](flow/api_create_flow.md) | [conventions/dto_code_convention.md](conventions/dto_code_convention.md) |
| Entity: new FK / relation / `@Transient` field / `@ManyToOne` question, Lombok on entities | [conventions/entity_code_convention.md](conventions/entity_code_convention.md) | [conventions/load_method_pattern.md](conventions/load_method_pattern.md) |
| N+1, loading related data, new `load*` method, `LoadState` | [conventions/load_method_pattern.md](conventions/load_method_pattern.md) | [conventions/entity_code_convention.md](conventions/entity_code_convention.md) |
| DTO naming, hierarchy, bean validation, Rq/Rs shapes | [conventions/dto_code_convention.md](conventions/dto_code_convention.md) | [flow/api_create_flow.md](flow/api_create_flow.md) |
| Mapper: new mapper, modes, `postpone` / relatedObjects, child collections | [conventions/mapper_code_convention.md](conventions/mapper_code_convention.md) | [architecture/rest_api.md](architecture/rest_api.md) |
| Search sorting: add a sort field, i18n sorting, `enums.sort` | [architecture/api_sorting_architecture.md](architecture/api_sorting_architecture.md) | [architecture/service_search_architecture.md](architecture/service_search_architecture.md); [flow/api_create_flow.md](flow/api_create_flow.md) |
| Total count (`/count`) or grouped counts (`/group`) API | [architecture/api_counting_architecture.md](architecture/api_counting_architecture.md) | [architecture/service_search_architecture.md](architecture/service_search_architecture.md); [flow/api_create_flow.md](flow/api_create_flow.md) |
| Configured search (`searchId`, `_search_predicate` tables, Finder/Sorter featurers) | [architecture/configured_search_architecture.md](architecture/configured_search_architecture.md) | [architecture/service_configured_search_architecture.md](architecture/service_configured_search_architecture.md); [architecture/featurer_architecture.md](architecture/featurer_architecture.md) |
| New featurer type/implementation, featurer params, batch processing | [architecture/featurer_architecture.md](architecture/featurer_architecture.md) | [conventions/load_method_pattern.md](conventions/load_method_pattern.md) |
| SQL export API (`/export/sql`, file download) | [architecture/api_export_architecture.md](architecture/api_export_architecture.md) | [architecture/service_export_architecture.md](architecture/service_export_architecture.md); [flow/api_create_flow.md](flow/api_create_flow.md) |
| Duplicate / clone entity API (`EntityDuplicateService`) | [architecture/api_duplicate_architecture.md](architecture/api_duplicate_architecture.md) | [architecture/service_duplicate_architecture.md](architecture/service_duplicate_architecture.md) |
| DB trigger / trigger function in a migration (wrapper functions, `IMMUTABLE`) | [conventions/db_trigger_functions_convention.md](conventions/db_trigger_functions_convention.md) | — |
| API versioning, smart endpoints, showModes, lazyRelations | [architecture/rest_api.md](architecture/rest_api.md) | [conventions/mapper_code_convention.md](conventions/mapper_code_convention.md) |
| Create/update an entity with i18n fields | [conventions/domain_save_envelope.md](conventions/domain_save_envelope.md) | [conventions/entity_code_convention.md](conventions/entity_code_convention.md) §6 |
| TwinFaces backend: face components (NB/PG/BC/WT…), face config, variants, pointed configs | [architecture/twinfaces_core_architecture.md](architecture/twinfaces_core_architecture.md) | [conventions/mapper_code_convention.md](conventions/mapper_code_convention.md) |
| Face component: change its config structure (add / split / re-parent config tables, add a column, add a show mode) | [flow/face_change_flow.md](flow/face_change_flow.md) | [architecture/twinfaces_core_architecture.md](architecture/twinfaces_core_architecture.md); [flow/api_or_dto_changes_flow.md](flow/api_or_dto_changes_flow.md) after the change |
| Configure a page widget, table, detail form, create form, or filter form | [flow/face_widget_form_flow.md](flow/face_widget_form_flow.md) | [architecture/twinfaces_core_architecture.md](architecture/twinfaces_core_architecture.md); [architecture/configured_search_architecture.md](architecture/configured_search_architecture.md) |
| TWINFACES JIRA UI-element design system (UI element / UI pointer links) | [conventions/ui_element_design_system.md](conventions/ui_element_design_system.md) | [architecture/twinfaces_core_architecture.md](architecture/twinfaces_core_architecture.md) |
| New permission, `@ProtectedBy`, `*_MANAGE` semantics, system user group grants (DOMAIN_ADMIN / viewer) | [conventions/permission_convention.md](conventions/permission_convention.md) | [architecture/service_architecture.md](architecture/service_architecture.md) |
| Domain concepts & entity reference (Twin, TwinClass, Twinflow, …) | [glossary.md](glossary.md) | `glossary/entities/<entity>.md` |
| Domain ↔ BusinessAccount ↔ User relationship model | [architecture/domain_business_account_user.md](architecture/domain_business_account_user.md) | [glossary.md](glossary.md) |
| Entity field added/removed/renamed — propagation through layers | [flow/entity_changes_flow.md](flow/entity_changes_flow.md) | [conventions/entity_code_convention.md](conventions/entity_code_convention.md) |
| BE contract change done → JIRA UI elements + FE handoff | [flow/api_or_dto_changes_flow.md](flow/api_or_dto_changes_flow.md) | [conventions/ui_element_design_system.md](conventions/ui_element_design_system.md) |

## Routing by Layer — which convention applies to the files you touch

Whenever you **create or edit** code in a layer, the linked convention is mandatory — even if
the change is small (a one-field DTO addition must still follow `dto_code_convention.md`).

| Layer / files being changed | Must follow | Also check |
|---|---|---|
| `controller/rest/**` — new/changed endpoints | [flow/api_create_flow.md](flow/api_create_flow.md) (endpoint set, permissions, templates) | [architecture/rest_api.md](architecture/rest_api.md); [flow/api_or_dto_changes_flow.md](flow/api_or_dto_changes_flow.md) after the change |
| `dto/**` — any DTO (also `org.twins.face.dto/**`) | [conventions/dto_code_convention.md](conventions/dto_code_convention.md) | [architecture/rest_api.md](architecture/rest_api.md); [flow/api_or_dto_changes_flow.md](flow/api_or_dto_changes_flow.md) after the change |
| `mappers/rest/**` — any mapper, modes, related objects | [conventions/mapper_code_convention.md](conventions/mapper_code_convention.md) — §2 tells the core and the FaceConfig mapper families apart | [conventions/load_method_pattern.md](conventions/load_method_pattern.md) |
| `service/**` — CRUD/search services, `load*` methods | [architecture/service_architecture.md](architecture/service_architecture.md) (base-class routing), [conventions/load_method_pattern.md](conventions/load_method_pattern.md) | [flow/api_create_flow.md](flow/api_create_flow.md) §4; [conventions/domain_save_envelope.md](conventions/domain_save_envelope.md) for i18n create/update |
| `dao/**` — entities, repositories | [conventions/entity_code_convention.md](conventions/entity_code_convention.md) | [conventions/load_method_pattern.md](conventions/load_method_pattern.md); [flow/entity_changes_flow.md](flow/entity_changes_flow.md) for field add/remove/rename |
| `dao/specifications/**` — Criteria API specs | [architecture/api_sorting_architecture.md](architecture/api_sorting_architecture.md) (`CommonSpecification`) | [architecture/api_counting_architecture.md](architecture/api_counting_architecture.md) |
| `domain/**` — domain objects (searches, envelopes, duplicates) | [conventions/domain_save_envelope.md](conventions/domain_save_envelope.md) | [architecture/api_duplicate_architecture.md](architecture/api_duplicate_architecture.md) |
| `featurer/**` — featurer types/implementations | [architecture/featurer_architecture.md](architecture/featurer_architecture.md) | — |
| `service/permission/**`, `enums/consts/SystemIds.java`, `bootstrap/**` — permissions, grants, system entities | [conventions/permission_convention.md](conventions/permission_convention.md) | — |
| `db/migration_backlog/**` — SQL migrations | Golden rule #9 (above) | [conventions/db_trigger_functions_convention.md](conventions/db_trigger_functions_convention.md) for triggers |
| `org.twins.face.**` — TwinFaces backend | [flow/face_change_flow.md](flow/face_change_flow.md) for a config-structure change, otherwise [architecture/twinfaces_core_architecture.md](architecture/twinfaces_core_architecture.md); FaceConfig mappers (`FaceConfig…Mapper`) — [conventions/mapper_code_convention.md](conventions/mapper_code_convention.md) §2 | mapper / DTO / entity conventions apply unchanged — see the row of the layer being changed (`dao` / `service` / `dto` / `mappers`) |
| Domain face rows: widget columns, detail forms, create forms, filter forms | [flow/face_widget_form_flow.md](flow/face_widget_form_flow.md) | [architecture/twinfaces_core_architecture.md](architecture/twinfaces_core_architecture.md) |
| JIRA `TWINFACES` issues — UI design system | [conventions/ui_element_design_system.md](conventions/ui_element_design_system.md) | — |

Task routing (above) answers "what am I building"; this table answers "which files am I
touching". When both apply, the union of the docs applies.

## Glossary

- [glossary.md](glossary.md) — all core entities: table name, JPA class, key fields, relationships.
- `glossary/entities/<entity>.md` — one page per entity: `twin`, `twin-class`, `twin-class-field`,
  `twin-field`, `twin-status`, `twin-link`, `twinflow`, `twinflow-transition`, `data-list`,
  `domain`, `i18n`, `permission`, `user`.

## Working Agreements for Agents

- Documentation and code comments are written in English.
- For a multi-area task: read the primary doc fully; open "also relevant" docs only where the
  primary doc delegates to them.
- Do not copy legacy patterns that docs mark as exceptions kept for backward compatibility.
- Entity field changes follow [flow/entity_changes_flow.md](flow/entity_changes_flow.md): a
  removal/rename propagates up to the DTO level; an addition is propagated only after user
  confirmation.
- After a BE change that affects the frontend-visible REST contract (endpoints, DTOs, show
  modes), follow the delivery flow: offer JIRA UI elements, then the FE handoff file →
  [flow/api_or_dto_changes_flow.md](flow/api_or_dto_changes_flow.md).
- After changing code covered by a convention doc, update that doc in the same change.
- Before designing a feature or reviewing a branch, look up prior work in the [AI index](../ai/README.md)
  (branches in progress). For a finished branch, its row in the
  [archive index](../ai/archive/README.md) is usually enough.
- Documents under `ai/` are named `<JIRA-KEY>-plan.md`, `<JIRA-KEY>-review.md` or `<JIRA-KEY>-handoff.md`
  and live in `ai/plans/`, `ai/review/`, `ai/handoff/` respectively; a repeated document of the same ticket
  gets a number (`TWINS-840-review-2.md`). The name is mandatory; `./gradlew checkDocLinks` reports a mismatch
  and is not part of `build`. Add a row for every new document to the [AI index](../ai/README.md).
- When the work on a branch is finished (merged), move its documents to `ai/archive/` and their rows to
  `ai/archive/README.md`. Documents are not deleted — only a superseded version of a document is.
- Leave `ai/archive/` alone by default: open or search it only to understand why an older change was
  made, and start from its row in the archive index.
