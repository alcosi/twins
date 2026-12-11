# Entity Changes Flow

**Status:** Accepted
**Date:** 2026-12-09

Workflow for structural changes to a JPA entity (`org.twins.core.dao.**`, `org.twins.face.dao.**`):
a field added, removed, renamed or retyped. The entity change itself follows
[entity_code_convention.md](../conventions/entity_code_convention.md) — this flow governs **propagation** of
the change to the upper layers.

Related documents:

- [entity_code_convention.md](../conventions/entity_code_convention.md) — how entity fields are shaped (FK triple, SpecOnly, i18n)
- [load_method_pattern.md](../conventions/load_method_pattern.md) — `load*` methods that may reference the field
- [mapper_code_convention.md](../conventions/mapper_code_convention.md) — mapper side of the propagation
- [dto_code_convention.md](../conventions/dto_code_convention.md) — DTO side of the propagation
- [api_or_dto_changes_flow.md](api_or_dto_changes_flow.md) — downstream flow, run it when the REST contract changed

---

## 1. Trigger

- A persistent column / FK / relation field was **added**, **removed**, **renamed** or **retyped**
  on an entity.
- Applies equally to `@Transient` runtime fields that feed mappers.

## 2. Common steps (any entity change)

1. Apply the entity change per [entity_code_convention.md](../conventions/entity_code_convention.md)
   (FK = raw id + SpecOnly + `@Transient`, naming, Lombok rules).
2. If the DB schema changed — write the Flyway migration into `db/migration_backlog/`
   (see [README.md](../README.md) golden rule #9).
3. If the entity is documented in the glossary — update `glossary.md` /
   `glossary/entities/<entity>.md` key fields in the same change.

## 3. Field removed / renamed / retyped — propagate up to DTO

A removal or rename is a **breaking change**: it MUST be propagated through every layer above
the entity, in order:

1. **Specifications & search** — criteria builders, `CommonSpecification` calls, `enums/sort`
   whitelist entries and the SearchService sort switch
   (see [api_sorting_architecture.md](../architecture/api_sorting_architecture.md)).
2. **Services** — `load*` methods, `validateEntity()`, update methods, count/group services.
3. **Mappers** — `map()`, `beforeCollectionConversion()`, mode bindings.
4. **DTOs** — remove/rename/retype the field, fix bean validation
   (per [dto_code_convention.md](../conventions/dto_code_convention.md)).
5. **Featurer params / configs** — check Finder/Sorter and other featurers whose DB-stored
   params may reference the field.

> ⚠️ Do not rely on the compiler alone: specifications and sort switches reference fields via
> **string paths** (`"user.name"`), and hstore/JSONB featurer params resolve at runtime.
> Always grep the codebase for the field name — both camelCase and snake_case — before finishing.

## 4. Field added — ask before propagating up

An added field is not automatically API surface. After the entity + migration are done,
**ask the user**:

> Propagate the new field up to the DTO level (mappers + DTOs), or is it internal-only?

- **Yes** → propagate: DTO field ([dto_code_convention.md](../conventions/dto_code_convention.md)), mapper
  mapping ([mapper_code_convention.md](../conventions/mapper_code_convention.md)); if the field is a relation —
  a `load*` method on the parent entity's service ([load_method_pattern.md](../conventions/load_method_pattern.md));
  optionally expose it in search criteria / sort fields.
- **No** → stop at the service/DAO level; do not leak the field into DTOs.

## 5. Contract changed? Run the API/DTO flow

If any step above changed the frontend-visible REST contract (DTO fields, endpoints, show
modes) — execute [api_or_dto_changes_flow.md](api_or_dto_changes_flow.md): offer JIRA UI
elements, then the FE handoff file.

## 6. Agent checklist

1. Entity change follows entity_code_convention.md; migration placed in `db/migration_backlog/`.
2. Removed/renamed field: usages grepped (including string field paths in specifications/sort
   switches and featurer params); propagation completed specifications → services → mappers → DTOs.
3. Added field: the user was asked, and answered, whether to propagate it up to DTO level.
4. Glossary updated if the entity is documented there.
5. Contract changed → [api_or_dto_changes_flow.md](api_or_dto_changes_flow.md) executed
   (or explicitly declined by the user).
