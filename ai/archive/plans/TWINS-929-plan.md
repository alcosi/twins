# Lookuper navigation stages — unified batch twin navigation

Date: 2026-09-28. Branch: TWINS-929 (uncommitted change-set of the filler/lookuper batch epic).

## Problem

Batch twin navigation was spread over four different contracts: `beforeLookup` hooks, the 4-hook
`FieldLookuperLinkedTwinByField` base (linkedTwin / preloadLinkedTwins / readSource / lookupFieldValueOrNull),
the single-hook `FieldLookuperLinkedTwinByLink`, and the `lookupFieldValueOrNull` template of the
Nearest family. Every one of them is the same invariant in disguise.

## Model (user's formulation)

Navigation everywhere goes in STAGES; each stage = two steps:
1. bulk-load something for the whole batch frontier,
2. run over the loaded data per item (isolated) and take the twins for the next stage.

Moving along the chain of stages, the lookuper reads the field from the last stage's output.

```
stage   = load(frontier)   — ONE bulk query per stage per batch
          next(twin, ctx)  — isolated in-memory transition, may throw to fail the item

lookuper = startTwin(item)   — isolated entry point (may throw)
           stages            — a chain of stages (params of the concrete lookuper)
           read(item, twin)  — final field read, isolated, null → UNDEFINED value
```

The ENGINE (once, in `FieldLookuperNavigated`):

```
frontier = { item -> startTwin(item) }                     // isolated
for stage in stages:
    stage.load(frontier.values())                          // bulk
    frontier = { item -> stage.next(twin, ctx) }           // isolated
twinService.loadTwinFields(frontier.values(), field)       // terminal bulk — the engine itself
for (item, twin): read(item, twin, field) ?? undefined     // isolated
```

## Reusable stages (cover all existing navigation)

| Stage | load (bulk) | next (in-memory) |
|---|---|---|
| `headHop()` | `loadHead(frontier)` | `getHeadTwin()` + null → structural throw |
| `linkFieldHop(id)` | `loadTwinFields(frontier)` | `getFreshestValue → getSingleLinkedTwinSafe` |
| `valuesLinkFieldHop(id)` | `loadFieldsValues(frontier)` | `kit.get(id) → getSingleLinkedTwinSafe` |
| `forwardLinkHop(id)` | `loadTwinLinks + loadDstTwin(matched)` | `grouped(id).first → dstTwin` |

## Mapping of the existing lookuper family

| Lookuper | start | stages | read |
|---|---|---|---|
| FromItemOutputLinkedTwinHeadTwinFields | item twin | linkField, head | freshest (default) |
| FromItemOutputHeadTwinLinkedTwinFields | item twin | head, linkField | default |
| FromItemOutputLinkedTwinFields | item twin | linkField | default |
| FromContextTwinLinkedTwinByFieldDbFields | contextTwin | valuesLinkField | db |
| FromContextTwinLinkedTwinByLinkDbFields | contextTwin | forwardLink | db |
| FromContextTwinHeadTwinDbFields / FromItemOutputHeadTwinFields | item twin | head | db / freshest |
| FromContextTwinDbFields, FromItemOutputFields, … | context/item twin | [] | db / freshest |
| map-based (FromContextFields, *Uncommited*, FieldsOnly) | null | [] | own read from map |

## Replaces / keeps

- DELETED: FieldLookuperLinkedTwinByField, FieldLookuperLinkedTwinByLink, all beforeLookup hooks of the linked family.
- KEPT: LookupResult, the undefined-value contract, FieldLookuperLinked interface (UUID signature) →
  fillers untouched.
- Per-item isolation uniform along the whole chain; any stage failure lands in failures().

## Phases

- **Phase A (DONE 2026-09-29)**: NavigationStage (top-level, stages as parameterized immutable values
  with static named factories) + the engine in `FieldLookuperNavigated`; the 5 linked concretes
  migrated (one-line chains); the two old linked bases deleted; fillers untouched.
- **Phase B (DONE 2026-09-30, then ROLLED BACK 2026-10-05)**: the 12 Nearest concretes were moved
  onto the engine — and rolled back after user review: the stage vocabulary LIES for the non-navigating
  readers (fallback chains like FromContextTwinFields got a fake "startTwin"; map-based reads needed
  null-ceremony). Uniformity of mechanism lost to clarity of meaning.

## Final architecture (post-rollback)

TWO contracts, each honest to its family:
- `FieldLookuperNearest` — the two-hook read template for the 12 nearest lookuper:
  `lookupFieldValueOrNull(item, field)` = the whole per-item logic, optional `beforeLookup(batch, field)`
  bulk; the template adds per-item isolation + the null→undefined conversion.
- `FieldLookuperNavigated` + `NavigationStage` — true navigation, the 5 linked lookuper only:
  `startTwin` (abstract again) → stage chain → `beforeRead` bulk → `read`. The head hop stage is used
  inside linked chains; the head-based nearest lookuper use their own beforeLookup bulk.
