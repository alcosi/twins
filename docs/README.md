# Twins Docs — Start Here

Routing index for developers and AI agents. **Read this file first**, then open **only** the
documents matching your task — each convention doc is self-contained and ends with
checklists / critical rules that encode past review findings.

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
| `ai/` | Agent working area: `plans/` (feature plans), `review/` (PR reviews), `handoff/`, `memory/` |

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
| `featurer/` | Pluggable strategy system extending `FeaturerTwins` → see [featurer_design_pattern.md](featurer_design_pattern.md) |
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
   → [entity_code_convention.md](entity_code_convention.md)
2. **Bulk over loops — N+1 is a defect.** `@Transient` fields are loaded by `load*` methods
   placed on the parent entity's own service. → [load_method_pattern.md](load_method_pattern.md)
3. **Mappers orchestrate, never load.** Every load is a one-line service call; loads happen in
   both `map()` and `beforeCollectionConversion()`; composition via `@MapperModeBinding` /
   `@MapperModePointerBinding` and `postpone()` for related objects.
   → [mapper_code_convention.md](mapper_code_convention.md)
4. **DTOs never depend on entities** and carry no business logic; suffixes `RqDTO` / `RsDTO`;
   create and update DTOs are self-contained (no shared `SaveDTO` base).
   → [dto_code_convention.md](dto_code_convention.md)
5. **Response composition via show modes** (`show<Name>` MapperMode params, default = first
   constant), not boolean include-flags. → [rest_api.md](rest_api.md)
6. **Services** extend `EntitySecureFindServiceImpl<T>` overriding `entityRepository()`,
   `entityGetIdFunction()`, `isEntityReadDenied()`, `validateEntity()`; write operations are
   `@Transactional(rollbackFor = Throwable.class)`.
7. **Batch-first APIs**: create/update accept lists. `/count` = one number; `/group` = grouped
   rows (created only for low-cardinality groupable fields); both are siblings of `/search`,
   never nested under it. → [api_starter.md](api_starter.md), [api_counting_architecture.md](api_counting_architecture.md)
8. **Sorting**: per-entity enum in `enums/sort/` (names only) + switch in the SearchService;
   sort fields live in `SearchRqDTO`, not in `SearchDTO`.
   → [api_sorting_architecture.md](api_sorting_architecture.md)
9. **New Flyway migrations go to `db/migration_backlog/`**; FKs inline in `CREATE TABLE`
   (not `ALTER TABLE`); `IF NOT EXISTS`; no `public.` schema qualifier; index every FK column.
10. **i18n in create/update flows**: use a domain save envelope, never a `@Transient` carrier
    field on the entity. → [domain_save_envelope.md](domain_save_envelope.md)
11. **Entities**: package `org.twins.core.dao.<domain>`, explicit `@Column(name = "snake_case")`,
    Lombok `@Data` + `@Accessors(chain = true)` + `@FieldNameConstants`.
12. **Logging**: `entity.logShort()` / `logNormal()` / `logDetailed()` — not `easyLog(Level.X)`.

## Task Routing — which doc to read

| Task / keywords | Primary doc | Also relevant |
|---|---|---|
| New settings CRUD + search API (endpoints, file list, controller/service templates) | [api_starter.md](api_starter.md) | [dto_code_convention.md](dto_code_convention.md) |
| Entity: new FK / relation / `@Transient` field / `@ManyToOne` question, Lombok on entities | [entity_code_convention.md](entity_code_convention.md) | [load_method_pattern.md](load_method_pattern.md) |
| N+1, loading related data, new `load*` method, `LoadState` | [load_method_pattern.md](load_method_pattern.md) | [entity_code_convention.md](entity_code_convention.md) |
| DTO naming, hierarchy, bean validation, Rq/Rs shapes | [dto_code_convention.md](dto_code_convention.md) | [api_starter.md](api_starter.md) |
| Mapper: new mapper, modes, `postpone` / relatedObjects, child collections | [mapper_code_convention.md](mapper_code_convention.md) | [rest_api.md](rest_api.md) |
| Search sorting: add a sort field, i18n sorting, `enums.sort` | [api_sorting_architecture.md](api_sorting_architecture.md) | [api_starter.md](api_starter.md) |
| Total count (`/count`) or grouped counts (`/group`) API | [api_counting_architecture.md](api_counting_architecture.md) | [api_starter.md](api_starter.md) |
| Configured search (`searchId`, `_search_predicate` tables, Finder/Sorter featurers) | [configured_search_architecture.md](configured_search_architecture.md) | [featurer_design_pattern.md](featurer_design_pattern.md) |
| New featurer type/implementation, featurer params, batch processing | [featurer_design_pattern.md](featurer_design_pattern.md) | [load_method_pattern.md](load_method_pattern.md) |
| SQL export API (`/export/sql`, file download) | [api_export_architecture.md](api_export_architecture.md) | [api_starter.md](api_starter.md) |
| Duplicate / clone entity API (`EntityDuplicateService`) | [api_duplicate_architecture.md](api_duplicate_architecture.md) | — |
| DB trigger / trigger function in a migration (wrapper functions, `IMMUTABLE`) | [db_trigger_functions_convention.md](db_trigger_functions_convention.md) | — |
| API versioning, smart endpoints, showModes, lazyRelations | [rest_api.md](rest_api.md) | [mapper_code_convention.md](mapper_code_convention.md) |
| Create/update an entity with i18n fields | [domain_save_envelope.md](domain_save_envelope.md) | [entity_code_convention.md](entity_code_convention.md) §6 |
| TwinFaces backend: face components (NB/PG/BC/WT…), face config, variants, pointed configs | [twinfaces_core_architecture.md](twinfaces_core_architecture.md) | [mapper_code_convention.md](mapper_code_convention.md) |
| TWINFACES JIRA UI-element design system (UI element / UI pointer links) | [ui_element_design_system.md](ui_element_design_system.md) | [twinfaces_core_architecture.md](twinfaces_core_architecture.md) |
| Domain concepts & entity reference (Twin, TwinClass, Twinflow, …) | [glossary.md](glossary.md) | `glossary/entities/<entity>.md` |
| Domain ↔ BusinessAccount ↔ User relationship model | [domain_business_account_user.md](domain_business_account_user.md) | [glossary.md](glossary.md) |

## Routing by Layer — which convention applies to the files you touch

Whenever you **create or edit** code in a layer, the linked convention is mandatory — even if
the change is small (a one-field DTO addition must still follow `dto_code_convention.md`).

| Layer / files being changed | Must follow | Also check |
|---|---|---|
| `controller/rest/**` — new/changed endpoints | [api_starter.md](api_starter.md) (endpoint set, permissions, templates) | [rest_api.md](rest_api.md) |
| `dto/**` — any DTO (also `org.twins.face.dto/**`) | [dto_code_convention.md](dto_code_convention.md) | [rest_api.md](rest_api.md) |
| `mappers/rest/**` — any mapper, modes, related objects | [mapper_code_convention.md](mapper_code_convention.md) | [load_method_pattern.md](load_method_pattern.md) |
| `service/**` — CRUD/search services, `load*` methods | [load_method_pattern.md](load_method_pattern.md), [api_starter.md](api_starter.md) §4 | [domain_save_envelope.md](domain_save_envelope.md) for i18n create/update |
| `dao/**` — entities, repositories | [entity_code_convention.md](entity_code_convention.md) | [load_method_pattern.md](load_method_pattern.md) |
| `dao/specifications/**` — Criteria API specs | [api_sorting_architecture.md](api_sorting_architecture.md) (`CommonSpecification`) | [api_counting_architecture.md](api_counting_architecture.md) |
| `domain/**` — domain objects (searches, envelopes, duplicates) | [domain_save_envelope.md](domain_save_envelope.md) | [api_duplicate_architecture.md](api_duplicate_architecture.md) |
| `featurer/**` — featurer types/implementations | [featurer_design_pattern.md](featurer_design_pattern.md) | — |
| `db/migration_backlog/**` — SQL migrations | Golden rule #9 (above) | [db_trigger_functions_convention.md](db_trigger_functions_convention.md) for triggers |
| `org.twins.face.**` — TwinFaces backend | [twinfaces_core_architecture.md](twinfaces_core_architecture.md) | mapper/DTO conventions apply unchanged |
| JIRA `TWINFACES` issues — UI design system | [ui_element_design_system.md](ui_element_design_system.md) | — |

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
- After changing code covered by a convention doc, update that doc in the same change.
