# Service Layer Architecture — Start Here

Routing index for the **base service classes** of the Twins backend. Pick the base class for
your task, then open the linked doc for the contract (required overrides, hooks, reference
implementation, critical rules).

## Base class map

```
EntitySecureFindServiceImpl<T>                  org.cambium.service — CRUD/find/cache/load/validate base (~98 direct descendants)
└── TwinsEntitySecureFindService<T>             org.twins.core.service — + domain-scoped findByKey (~22 descendants)
EntitySearchService<S, E, SF, GF>               org.twins.core.service — free search / count / group (~41 descendants)
ConfiguredSearchService<S, P, R, E, SF, GF>     org.twins.core.service — configured search (extends EntitySecureFindServiceImpl<S>, 7 descendants)
EntityDuplicateService<D, E, P>                 org.twins.core.service — two-phase duplicate engine (13 descendants)
EntityExportService<E>                          org.twins.core.service — SQL export (17 descendants)
```

## Which base class for your service

| You need… | Base class | Doc |
|---|---|---|
| CRUD + find for an entity | `EntitySecureFindServiceImpl<T>` | [service_secure_find_architecture.md](service_secure_find_architecture.md) |
| …and the entity has a domain-scoped business `key` | `TwinsEntitySecureFindService<T>` | [service_secure_find_architecture.md](service_secure_find_architecture.md) |
| Free search / count / group over an entity | `EntitySearchService<S, E, SF, GF>` | [service_search_architecture.md](service_search_architecture.md) |
| Configured search (`searchId` + predicates + sorter featurer) | `ConfiguredSearchService<S, P, R, E, SF, GF>` | [service_configured_search_architecture.md](service_configured_search_architecture.md) |
| Duplicate / clone API | `EntityDuplicateService<D, E, P>` | [service_duplicate_architecture.md](service_duplicate_architecture.md) |
| SQL export API | `EntityExportService<E>` | [service_export_architecture.md](service_export_architecture.md) |

## Structural conventions (all services)

- **CRUD service and search service are separate classes** — `XxxService` (extends
  `EntitySecureFindServiceImpl`) and `XxxSearchService` (extends `EntitySearchService`) live
  side by side in `service/{domain}/`; controllers inject both.
- Class shape: `@Service` + `@Slf4j` + `@RequiredArgsConstructor` +
  `@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2000, level = WARNING)`.
- Write operations are **batch-first** (accept `List<...>`) and annotated
  `@Transactional(rollbackFor = Throwable.class)`.
- Services never see REST DTOs — input arrives as domain objects (`domain/{domain}/`,
  see [../conventions/domain_save_envelope.md](../conventions/domain_save_envelope.md)).
- Cross-service dependencies that can cycle are injected with `@Lazy`.
- Bulk over loops — N+1 is a defect (see [../conventions/load_method_pattern.md](../conventions/load_method_pattern.md)).

## API-side companion docs

The service docs above cover the **base class contracts**. For the API layer built on top:

- [../flow/api_create_flow.md](../flow/api_create_flow.md) — full creation flow (endpoints, files, templates)
- [api_sorting_architecture.md](api_sorting_architecture.md) — dynamic sorting
- [api_counting_architecture.md](api_counting_architecture.md) — count/group endpoints
- [configured_search_architecture.md](configured_search_architecture.md) — configured search data model
- [api_duplicate_architecture.md](api_duplicate_architecture.md) — duplicate API (DTOs, controllers)
- [api_export_architecture.md](api_export_architecture.md) — export API (DTOs, controllers)
