# Twin main alias, alias generator featurer and counter snapshot in `twin_alias`

Status: **implemented 2026-12-17** (design agreed the same day, transaction variant **A2**). Deviations from the
original §6.3 wording are marked inline; the migration `V1.4.409.01__TWINS-XXX_nm1_twin_main_alias.sql` is in the
backlog (dry-run on a scratch copy with fixture data passed, including all backfills).
Status: design agreed 2026-12-17 (Nikita), transaction variant **A2**, revised the same day: the domain block is
reserved before the generator. Not implemented.
JIRA ticket: not assigned yet (`TWINS-XXX` below is a placeholder).

## 1. Goal

Give the client one `twin.mainAlias` (returned even in `TwinMode.SHORT`) while `twin_alias` stays the
single source for lookup by alias. Let a twin class plug in its own alias generator. Remove the
embedded `begin; …; commit;` from alias creation so a twin and its aliases are created atomically,
without long locks on the `domain` row during batch creation.

## 2. Agreed decisions

- `twin.main_alias` holds only the alias produced by the twin class's alias generator featurer.
- `twin_class.alias_generator_featurer_id` is mandatory (NOT NULL) + `alias_generator_params` (hstore),
  same shape as `head_hunter_featurer_id` / `head_hunter_featurer_params`. No inheritance through `extends`.
- Default generator picks the main alias: S first for every owner type (only allocated when the twin is inside an
  alias space), then by owner type: DOMAIN → C, else D; DOMAIN_BUSINESS_ACCOUNT → B, else C; DOMAIN_USER → D.
  It copies an existing alias, no extra row.
- A custom generator may produce a new value. It is stored in `twin_alias` as an extra row of a new type `M`
  (`counter` = source number, `domain_id` set, unique within the domain).
- `AliasGenerator` declares abstract `onCreate`, `onClassChange`, `onSpaceChange`.
- Two-step model: counters are allocated as today (D domain, C class, B BA+class, S space — one register per space) and the allocated
  number is stored in the new `twin_alias.counter`. The generator increments nothing: it builds `main_alias`
  from the allocated numbers.
- The generator runs once, before the twin INSERT, and receives every reserved number (Nikita: "доменный блок нужен до
  генератора, чтобы в генератор попали все счетчики"). `main_alias` rides the twin INSERT: no UPDATE after the insert,
  no second generator pass.
- The domain block is reserved in a short separate transaction (`REQUIRES_NEW`) right before the generator, so the
  `domain` row is not locked for the whole creation stage. Class and BA blocks stay in the creation transaction.
- DTO: `aliases` becomes `Collection<TwinAliasDTOv1>` (`type`, `key`, `archived`). Archived rows are loaded and
  returned only through a filter mode. Contract break is accepted (FE does not use aliases yet).
- Search by `mainAlias` is required.
- Moving a twin to another class / alias space is not fixed here (todo comment in `TwinUpdateClassService.changeClassOfTwin`).
- B alias rows must store `domain_id` (bug, see 3.4).
- Spaces are out of scope of this feature (see 8).
- `TwinAliasRepository.findByTwinIdAndType` must not filter `archived`: an alias is unique in its context.

## 3. Current state (verified in code and databases)

1. `TwinAliasService.createAliasesForTwin` creates per owner type: DOMAIN → D, C, S; DOMAIN_BUSINESS_ACCOUNT → D, C, B, K;
   DOMAIN_USER → D, T. Single create calls it as the last step of `TwinService.createTwin(TwinCreate)`; batch calls it
   from `generateTwinAliasesAndMakeCreationResult` in `@Async @Transactional(REQUIRES_NEW) createAliasesForTwins`.
2. Every statement in `TwinAliasRepository` has embedded `begin; …; commit;`. Verified with a JDBC probe (pgjdbc 42.7.14):
   the embedded commit commits the surrounding Spring transaction. Result: a twin and its aliases are committed piecemeal
   (first alias SQL commits the twin, each next alias commits itself). Not atomic.
3. `twin_alias.twin_id` and `twin_alias_type_id` are FKs: alias rows cannot be inserted before the twin row, a new type
   needs a dictionary row.
4. B rows are inserted without `domain_id` (lost in TWINS-109, commit `95a247147`): all 10165 B rows on dev and 1312 of 1767
   locally have it NULL. Unique index `twin_alias_b_k (domain_id, business_account_id, alias_value)` therefore never fires
   for them. No duplicates by `(business_account_id, alias_value)` on local or dev, a backfill is safe.
5. No application code creates `space` rows (0 locally, 0 on dev). The legacy S/K/T SQL looked the space up by
   `space.twin_id = twin.id`, i.e. it only ever aliased a twin that was itself a space (replaced by the
   `alias_space_id` register, see 8).
6. `twin.alias_space_id` is maintained by DB hierarchy functions (`hierarchydetecttree`, `hierarchyupdatetreehard`).
7. DTO: `TwinBaseDTOv1.aliases` is `Set<String>` filled by `TwinAliasRestDTOMapper` through `TwinAliasMode`;
   `TwinAliasArchiveMode` is unused; `TwinAliasDTOv1` is unused.
8. `twin.twinAliases` is a `Kit<TwinAliasEntity, TwinAliasType>` fed by `findAllByTwinId…AndArchivedFalse`; users:
   `StringifierAlias` (by type), `FieldTyperBaseAliasesField` (list), the REST mapper.
9. Fixed 2026-12-17: missing `break` in `createAlias` case `_S` (second alias of type S was created);
   regression test `core/src/test/java/org/twins/core/unit/service/twin/TwinAliasServiceTest.java`.

## 4. Benchmark (why A2)

JDBC replay of the alias SQL on a scratch copy of the local DB (PG 16.2, SSD, commit 0.2–0.35 ms), D/C/B aliases.
Milliseconds, min–median of repetitions.

| Twins in batch | Current | A | A2 |
|---|---|---|---|
| 1 | 2–4 | 2–3 | 2–5 |
| 100 | 194–401 | 51–73 | 25–41 |
| 1000 | 1776–2929 (3000 commits) | 499–724 (1 commit) | 240–398 (1 commit) |

Wait of a competing creator on the `domain` row lock, ms: current ≤ 2.5; A ≈ whole phase (549–718 per 1000 twins);
A2 81–126 per 1000 twins (window = D rows insert + commit).

- A = reserve blocks, insert alias rows, `UPDATE twin SET main_alias`, commit. About 45% of the phase is that UPDATE.
- A2 = reserve class/BA numbers before the twin INSERT, the generator builds `main_alias` from them, the twin row is
  born with `main_alias`, then C/B rows, then the domain block and D rows, commit.
- Final order (6.3) differs from the measured A2 only in *when* the domain block is reserved: before the generator, in
  a separate short transaction. Same statements, not re-measured. Reserving it inside the creation transaction would
  lock `domain` for the whole stage (twin inserts take 3–4 s per 1000), which was rejected.

Context identical in all variants: twin inserts themselves take 3–4 s per 1000 twins
(`twin_after_insert_wrapper` → `update_twin_class_twin_counter` runs `COUNT(*)` per insert) and lock the `twin_class`
row for the whole stage.

## 5. Database (one backlog migration)

File: `core/src/main/resources/db/migration_backlog/V1.4.409.01__TWINS-XXX_nm1_twin_main_alias.sql`.

```sql
alter table twin add column main_alias varchar(255);
alter table twin_alias add column counter integer;
alter table twin_class add column alias_generator_featurer_id integer;
alter table twin_class add column alias_generator_params hstore;

-- featurer registry: next free type on dev is 64, next free id is 6401
insert into featurer_type (id, name, description) values (64, 'AliasGenerator', 'Builds the main alias of a twin from the reserved alias counters');
insert into featurer (id, featurer_type_id, class, name, description)
values (6401, 64, 'org.twins.core.featurer.alias.AliasGeneratorDefault', 'Default alias generator',
        'Main alias = first available system alias by owner type: DOMAIN S,C,D; DOMAIN_BUSINESS_ACCOUNT K,B,C; DOMAIN_USER T,D');

-- snapshot of allocated numbers for existing rows
update twin_alias set counter = nullif(substring(alias_value from '([0-9]+)$'), '')::int where counter is null;

-- B rows get their domain back (TWINS-109 regression)
update twin_alias a set domain_id = tc.domain_id
from twin t join twin_class tc on tc.id = t.twin_class_id
where a.twin_id = t.id and a.twin_alias_type_id = 'B' and a.domain_id is null;

-- dictionary: S re-texted to the single register, T/K retired (rows kept for the FK), new type M
update twin_alias_type set description = 'Space alias: one sequential register per space (space.alias_counter), every twin inside the space gets the next number regardless of the class owner type (unique per domain)' where alias_type_id = 'S';
update twin_alias_type set description = 'Retired: the space alias uses the single S register (row kept for legacy data)' where alias_type_id in ('T', 'K');
insert into twin_alias_type (alias_type_id, description) values ('M', 'Row storing a main alias value produced by the alias generator when it differs from every allocated system alias (uniq per domain, stored together with D/C/S)');

drop index twin_alias_d_c_s;
create unique index twin_alias_d_c_s on twin_alias (domain_id, alias_value) where twin_alias_type_id in ('D', 'C', 'S', 'M');

-- main_alias for existing twins by the default mapping (twins without aliases stay NULL)
update twin t set main_alias = x.alias_value
from twin_class tc
cross join lateral (
    select a.alias_value
    from twin_alias a
    where a.twin_id = t.id and not a.archived
      and a.twin_alias_type_id = any (case tc.twin_class_owner_type_id
                                      when 'domain' then array['S', 'C', 'D']
                                      when 'domainBusinessAccount' then array['K', 'B', 'C']
                                      when 'domainUser' then array['T', 'D'] end)
    order by array_position (case tc.twin_class_owner_type_id
                             when 'domain' then array['S', 'C', 'D']
                             when 'domainBusinessAccount' then array['K', 'B', 'C']
                             when 'domainUser' then array['T', 'D'] end, a.twin_alias_type_id)
    limit 1) x
where tc.id = t.twin_class_id;

update twin_class set alias_generator_featurer_id = 6401 where alias_generator_featurer_id is null;
alter table twin_class alter column alias_generator_featurer_id set not null;

-- base field seed base_main_alias (...019, typer 1329 = FieldTyperBaseMainAlias, sorter 4107);
-- the old base_aliases field (...014, typer was FieldValueAliases) is deleted — the startup bootstrap
-- never deletes stale rows, and its typer id 1329 is now FieldTyperBaseMainAlias
delete from twin_class_field where id = '00000000-0000-0000-0011-000000000014';

-- breadcrumbs stringifier: dedicated StringifierMainAlias instead of StringifierAlias + type M
insert into featurer (id, featurer_type_id, class, name, description)
values (6304, 63, 'org.twins.core.featurer.stringifier.StringifierMainAlias', 'MainAlias', 'Twin main alias (twin.main_alias)');
update face_nb001_breadcrumbs_item set stringifier_featurer_id = 6304, stringifier_params = null
where stringifier_featurer_id = 6303;

-- base_aliases field (...014) retargeted in place to the main alias (typer 1329 keeps its id after the class rename)
update twin_class_field set key = 'base_main_alias', twin_sorter_featurer_id = 4107, field_initializer_featurer_id = 5301
where id = '00000000-0000-0000-0011-000000000014';

-- menu item business key is dropped: FE builds the link from twinDTO.mainAlias of the postponed target twin
alter table face_nb001_menu_item drop column if exists key;
```

Side effects to check when testing: with `domain_id` filled, `twin_alias_b_k` starts to enforce uniqueness for B rows, and
`TwinAliasService.forceDeleteAliasCounters(businessAccountId)` (lookup by domain + BA) now finds B rows too.

## 6. Design

### 6.1 Entities

- `TwinEntity.mainAlias` (`main_alias`), also registered as `TwinEntity.BasicField.MAIN_ALIAS`
  (system field id `00000000-0000-0000-0011-000000000014`, column-backed, sortable, not groupable — like
  `NAME`/`EXTERNAL_ID`). The pre-existing `base_aliases` system field (`…014`, GLOBAL_ANCESTOR, born in TWINS-362)
  is **retargeted in place** instead of delete+insert: key renamed to `base_main_alias`, typer 1329 stays
  (`FieldTyperBaseAliasesField` renamed to `FieldTyperBaseMainAlias`, deserializes `twin.getMainAlias()` as
  `FieldValueText`), twin sorter 4107 as for `base_name`, i18n `…0012-…029/034` re-texted to "Main alias" by the
  startup bootstrap (`SystemEntityBootstrapData`). Rationale: no delete → no FK risk on config tables, no orphan
  i18n rows, the field id keeps its meaning "the alias thing of a twin". The inert `BasicField.ALIAS_SPACE_ID`
  (same `…014`, not groupable/sortable, no usages) is removed to avoid a duplicate-id enum entry;
  `twin.alias_space_id` itself is consumed by the S alias step (see 8).
- `TwinAliasEntity.counter` (`Integer`).
- `TwinAliasEntity implements Identifiable<UUID>` (EntitiesChangesCollector / MapperContext related objects).
- `TwinClassEntity.aliasGeneratorFeaturerId` (`Integer`), `aliasGeneratorParams` (hstore, `PostgreSQLHStoreType`),
  `aliasGeneratorFeaturerSpecOnly` (SpecOnly featurer reference), next to the head hunter fields.
- Counter columns maintained by native SQL become read-only in entities (`insertable = false, updatable = false`):
  `TwinClassEntity.domainAliasCounter`, `SpaceEntity.aliasCounter`, `DomainEntity.aliasCounter`
  if mapped. Otherwise a stale value in the persistence context can overwrite a freshly allocated block on flush.

### 6.2 Featurer

```java
@FeaturerType(id = FeaturerTwins.TYPE_64)
public abstract class AliasGenerator implements Featurer {
    /** @return the main alias, or null when the twin gets no main alias */
    public abstract GeneratedAlias onCreate(AliasContext ctx);
    public abstract GeneratedAlias onClassChange(AliasContext ctx); // declared, not called in this feature
    public abstract GeneratedAlias onSpaceChange(AliasContext ctx); // declared, not called in this feature
}

// value equal to the value of an already allocated type -> just main_alias;
// otherwise a twin_alias row of type M is inserted with counter = the number of counterType
record GeneratedAlias(String value, TwinAliasType counterType)

record ReservedAlias(long number, String value)          // e.g. (224, "TOOL-B224")
record AliasContext(TwinEntity twin, TwinClassEntity twinClass, Map<TwinAliasType, ReservedAlias> allocated,
                    Map<String, String> params)
```

`AliasGeneratorDefault` (id `FeaturerTwins.ID_6401`): returns the first allocated type of S (twin inside an alias
space, every owner type), then DOMAIN → C, D; DOMAIN_BUSINESS_ACCOUNT → B, C; DOMAIN_USER → D. With D/C/B (and S for
twins inside an alias space) reserved before the call it always returns a value in this feature.

### 6.3 Creation flow (A2), all inside the creation transaction

Implemented placement (differs from the wording below): the steps live in `TwinService.saveStageWithAliases(...)`,
called by `createTwin(TwinCreate)` and `createTwins(TwinCreateStage)` — after `createTwins(stage, collector)` prepared
the twins and before `twinChangesService.applyChanges(...)` saves them. `defineMainAliases(stage)` returns the alias
rows, they are inserted by `createAliases(rows, twins)` after `applyChanges` (twin_alias.twin_id is an FK).
The block reservations and the bulk insert went into `TwinAliasCounterDao` (JDBC, `JdbcTemplate` +
`AdvancedEntityManager.insertOnConflictDoNothing`), not into the repository.

In `TwinService.createTwins(TwinCreateStage, collector)`, before `createTwinEntity(stage)`:

1. **Class and BA blocks, creation transaction**: `TwinAliasService.allocateClassAndBusinessAccountNumbers(stage)`:
   one `UPDATE twin_class … RETURNING` per class (`+ n`), one upsert on `twin_business_account_alias_counter`
   per (BA, class) with `RETURNING`. Atomic with the creation: a failed stage rolls them back.
2. **Space block, creation transaction**: one `UPDATE space SET alias_counter … RETURNING` per space referenced by
   `twin.alias_space_id` (step 3 of `defineMainAliases`, single S register per space, owner type does not matter;
   a missing `space` row skips the S aliases). The space row is cold (the row is created together with the space
   twin, see section 8), so it can stay locked in the creation transaction unlike `domain`.
3. **Domain block, separate short transaction**: `TwinAliasService.allocateDomainNumbers(n)`,
   `@Transactional(propagation = REQUIRES_NEW)`, commits at once: one `UPDATE domain SET alias_counter = alias_counter + n
   … RETURNING`. The `domain` row is locked only for this statement plus one commit. The method is called through the
   Spring proxy (it lives in `TwinAliasService`) and needs a second pooled connection for its duration.
4. **Generator, one pass**: `onCreate(ctx)` per twin with all reserved numbers. A non-null result goes to
   `twin.setMainAlias(...)` and rides the twin INSERT.
5. Existing creation logic (inserts twins, fields, factories, links…).
6. `TwinAliasService.createAliases(stage)`: bulk insert D, C, B, S rows (with `counter`, B rows with `domain_id`) and
   `M` rows for custom results that differ from every allocated value.
7. Commit together with the creation transaction. No embedded `begin; …; commit;` anywhere.

A failed alias insert (number reservation or row insertion) fails the creation with `ERROR_TWIN_ALIASES_CREATION`
(10803) instead of a raw `DataIntegrityViolationException`. The message names the twins the DB error points at
(`TwinService.failedAliasTwins`): the twins carrying the alias value or twin id quoted by the error, every twin of
the insert when nothing is quoted.

Why the domain block is not in the creation transaction: it has to be reserved before the generator, i.e. before the
twin INSERTs, and a row lock taken in the creation transaction is held until the stage commits. That would lock `domain`
for 3–4 s per 1000 twins and make every twin creation of the domain wait for a running batch. Price of the separate
transaction: when a stage fails after step 2, its D numbers are skipped (the counter is already committed). Same as
today: the embedded `commit;` of the D statement also survives a failed creation. Uniqueness is not affected.
Alternative if skipped numbers are not acceptable: reserve after the twin INSERTs in the same transaction and set
`main_alias` with an UPDATE (variant A: +0.25–0.3 s per 1000 twins, `domain` locked for the alias phase, 0.55–0.72 s
per 1000).

Bulk inserts: one multi-row `INSERT … SELECT … FROM unnest(...)` per type, or a JDBC batch (the default datasource URL
has `reWriteBatchedInserts=true`).

Code affected: `TwinAliasRepository` (new native queries: block reservation with `RETURNING`, bulk inserts; old per-alias
queries and `createAliasesForTwins` removed), `TwinAliasService` (`createAliasesForTwin` / `createAliasesForTwins`
replaced by the steps above; `loadAliases` loads archived rows too), `TwinService`
(`createTwin(TwinCreate)` builds `TwinCreateResult.twinAliasEntityList` from the in-memory list;
`generateTwinAliasesAndMakeCreationResult` loses the alias call; `createTwinsAsync` keeps its signature).
Other creation paths (`createTwin(TwinCreate, collector)` used by `DraftService`, `createTwin(TwinEntity)`) keep creating
no aliases, as today.

Lock order everywhere: `twin_class` row → BA counter row → `domain` row. The `domain` lock is taken last and only
inside the short transaction, so a creation waiting for a busy `twin_class` row (held by another batch until its commit,
through the insert trigger — existing behaviour) never holds `domain` while it waits. Alias and twin inserts take
`FOR KEY SHARE` on `domain` through their FKs, which does not conflict with the `FOR NO KEY UPDATE` of the reservation.

### 6.4 DTO and mappers

- `TwinAliasDTOv1` → `TwinAliasType type; String key; boolean archived;` (old fields removed).
- `TwinBaseDTOv1`: `Collection<TwinAliasDTOv1> aliases; String mainAlias;`.
- `TwinAliasRestDTOMapper` → a plain entity mapper `RestSimpleDTOMapper<TwinAliasEntity, TwinAliasDTOv1>`
  (`map()` fills type/key/archived, `getObjectCacheId()` = alias id, no `convert()` hijack, no filtering).
  The parent `TwinBaseRestDTOMapper` guards the whole collection with `TwinAliasCollectionMode { HIDE, SHOW }`
  (collection mode pattern: load in `map()` and `beforeCollectionConversion()` under `hasModeButNot(HIDE)`) and
  applies `TwinAliasCollectionFilterArchivedMode` itself with a stream switch right before `convertCollection`
  (the `TwinRestDTOMapperV2` / `TwinClassField` pattern: item filters live in the caller, not in the item mapper).
- `TwinAliasCollectionFilterArchivedMode { ONLY_NOT, ANY, ONLY }` (pattern of `TwinFieldCollectionFilterSystemMode`,
  first constant is the default: archived hidden).
- `mainAlias` is mapped in `TwinMode.SHORT` as well.
- Remove `TwinAliasMode`, `TwinAliasArchiveMode`.
- `twin.twinAliases` becomes a kit keyed by alias id (archived rows duplicate a type); `TwinAliasService.loadAliases`
  is the inherited base `loadKit` (links every row back to the twin). `StringifierAlias` takes non-archived rows only;
  for `aliasType = M` it short-circuits to `twin.getMainAlias()` without loading. Dedicated
  `StringifierMainAlias` (id 6304) reads `twin.main_alias` directly; the migration switches every
  `face_nb001_breadcrumbs_item` from `StringifierAlias` (6303) to it. `FeaturerParamStringTwinsAliasType` accepts M.

### 6.5 Search

`TwinSearch.mainAliasList` / `mainAliasLike` handled in `AbstractTwinEntityBasicSearchSpecification` the same way as
`externalIdList` (`checkFieldLikeIn`).

### 6.6 Twin class API

`aliasGeneratorFeaturerId`, `aliasGeneratorParams` in the twin class create/update DTOs and mappers; the default
generator is set in `TwinClassService` when the id is not provided (same place as the head hunter default);
validation that the featurer is an `AliasGenerator`.

### 6.7 Left as is

- `TwinUpdateClassService.changeClassOfTwin`: todo comment stays, no alias regeneration, no `main_alias` recalculation.
- `onClassChange` / `onSpaceChange`: declared, not wired.

### 6.8 NB001 navigation (FE consumes mainAlias)

FE builds menu/breadcrumbs links from `mainAlias` of the target twin DTO instead of the menu item business key:

- `face_nb001_menu_item.key` is dropped (entity, DTO, repository `…OrderByOrderAscKeyAsc` → `…OrderByOrderAsc`,
  sort tie-break, `validateEntity`, migration `alter table … drop column`).
- Both item mappers postpone the target twin DTO (`TwinRestDTOMapperV2`, the `FaceWidgetRestDTOMapper` pattern):
  new pointer modes `FaceNB001Modes.FaceNB001MenuItem2TwinMode` / `FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinMode`
  (face-module modes live in `FaceNB001Modes`, not in the core `TwinMode`).
  **SHORT is the first constant on purpose** — the request resolver defaults an absent param to the first
  constant, so the twin DTO (with `mainAlias`) rides the response by default; FE opts out with `HIDE`.
  Menu item: bulk `FaceNB001MenuItemService.loadTargetTwins` in `map()`/`beforeCollectionConversion()`.
  Breadcrumbs item: the twin is already resolved per item for the label (`resolveTargetTwinOrNull`), postponed
  directly, no extra load.
- `targetTwinId` in both DTOs is a `@RelatedObject(TwinDTOv2, "targetTwin")`.

## 7. Tests

- Unit (`TwinAliasServiceTest`, rewrite): allocation per owner type (which blocks are reserved, numbers assigned in order);
  the generator receives D, C and B numbers and `main_alias` is set before the twin insert; default generator mapping
  incl. fallbacks; custom generator returning a new value → `M` row with source counter, returning an existing value →
  no extra row.
- Unit (`TwinAliasServiceTest`, S register): `twin.alias_space_id` resolved in memory before the insert (own class
  flag → the twin is a space itself; otherwise the `alias_space_id` of the twin's head from `headTwin` — the creation
  flow loads the head there (`TwinService.setHeadSafe`), the not yet loaded ones come with one `loadHead`; the head
  of a stage twin is never a twin of the same stage, it is a stage dependency of `TwinService.splitOnStages`); a null
  block of `reserveSpaceNumbers` makes the service skip the S aliases (the DAO itself — `jdbcTemplate.query`, empty
  result → null — is plain JDBC against `space` and is not unit-tested).
- Unit (`SpaceServiceTest`): one register row per space twin in the `TwinChangesCollector`, nothing for other twins;
  the key rule (main alias = D/C, D fallback, full id in hex for a twin without aliases, id slices of other twins
  are ignored).
- Unit (`TwinServiceFailedAliasTwinsTest`): the twins named in the 10803 error.
- Mapper tests: `aliases` hidden by default, shown with `SHOW`, archived hidden by default and returned with `ANY` / `ONLY`;
  `mainAlias` present in `SHORT`.
- Search: by `mainAliasList`, by `mainAliasLike`.
- Manual on local DB: single create (D/C/B + `main_alias`), batch of 1000 (one commit of the creation transaction plus
  one short reservation commit per stage, no embedded commits; `pg_locks` shows no `domain` lock during the twin
  inserts), a stage that fails after the reservation (class/BA counters unchanged, D numbers skipped), batch with a
  class using a custom generator, search by alias still resolves through `twin_alias`.
- Migration dry run on a schema+data copy (`pg_dump` → scratch DB, `ON_ERROR_STOP`, single transaction).

## 8. Spaces: single S register (implemented in this feature)

Decision (Nikita, 2026-12-17): the space alias is **one sequential register per space**, the class owner type
of the member twin does not matter. T/K types are retired (the per-owner-type uniqueness scopes made the
legacy two-register split necessary; with a single register the values cannot collide, so the scopes are dead).

- `twin_alias_type` keeps only D/C/B/S/M in the enum; T/K constants are commented out. The dictionary rows
  stay (FK from possible legacy rows) with "retired" descriptions; the `twin_alias_t` index is dropped,
  `twin_alias_b_k` is rebuilt as B-only.
- `space` carries a single counter: `alias_counter` (reanimated; the legacy `domain_alias_counter` seeded it
  before being dropped together with `business_account_alias_counter`). `SpaceEntity` maps `alias_counter` only.
- S numbers are reserved at twin creation (step 3 of `defineMainAliases`, creation transaction, one
  `UPDATE ... RETURNING` per space row) for every twin with a non-null `alias_space_id`, whatever its owner
  type. The space twin itself is not inside its own space and gets no S alias (`alias_space_id == twin.id`
  guard). A dangling `alias_space_id` (no `space` row) skips the S aliases instead of failing the creation.
- S value format is the same as D/C/B: `upper(space.key) + "-S" + number`, e.g. `TWS-S8`. S is domain-scoped
  (`twin_alias_d_c_s`), like D/C/M.
- `AliasGeneratorDefault.preference` puts S first for every owner type: DOMAIN → S, C, D;
  DOMAIN_BUSINESS_ACCOUNT → S, B, C; DOMAIN_USER → S, D.

Space register row (decision of 2026-12-18, after the review of the branch):
- Every space twin (a twin of a class with `alias_space = true`) gets its `space` row **at creation**:
  `SpaceService.createSpaces` runs in `TwinService.saveStageWithAliases` before `applyChanges` and puts the rows
  (`SpaceEntity`, one per space twin) into the same `TwinChangesCollector` as the twins — no JDBC of its own.
  `TwinChangesService.applyChanges` saves them right after the flushed twins (`space.twin_id` is an FK to `twin`),
  before the fields; `alias_counter` is `insertable = false`, so the column takes its DB default (0). For this
  `SpaceEntity implements Identifiable<UUID>` with `id = twin_id` (the id of a space is the id of its twin).
  `createTwins` is the only creation funnel (relation and job twins go through it too). The children of a space
  are always created by a later stage (the head is a stage dependency), so they already find the row when
  reserving S numbers.
  Before this, nothing created `space` rows at all (the table was empty in local and dev, no class had
  `alias_space = true`), which made the S register dead in practice.
- `space.key` (the prefix of the S aliases of the space members) is derived, not administered: the main alias of
  the space twin when it is a domain-unique system alias (D or C), otherwise its D alias — a B alias is unique
  only inside its business account and a custom generator value is not guaranteed unique, while S is unique per
  domain (`twin_alias_d_c_s`). A twin without any alias row (owner type without system aliases) gets the **full id
  in hex** as the key. No slice of the id is unique: v7 ids created in one millisecond share their time prefix and
  seeded id ranges differ in one segment only (checked on real data: the first 12 hex of 11 twins gave 4 duplicate
  `(domain, key)` groups), and two spaces with the same key would produce the same S alias values. With the D/C
  main alias and the D fallback the key is unique in the domain by construction.
- Migration backfill (step 9 of the backlog migration, runs after the `main_alias` backfill): `INSERT INTO space
  (twin_id, key)` for every twin of a class with `alias_space = true` by the same key rule (main alias when it is
  the D or C alias of the twin, else the not archived first D alias, else the full id in hex);
  `alias_counter` takes its default (0) — no S alias could be allocated for a space without a register row;
  `ON CONFLICT (twin_id) DO NOTHING` keeps a row that already exists. Validated on a fixture (8 twins, 5 classes,
  an existing row) and on a real data copy (708 space twins → 708 rows, 0 duplicate keys per domain, rerun
  inserts 0).
- `TwinEntity.aliasSpace` (`@Transient SpaceEntity`) is loaded with the generic
  `TwinService.loadAliasSpace` → `spaceService.load(...)` (Variant A of `load_method_pattern.md`): with the row
  guaranteed at creation, a missing row is a data error and fails like any other dangling reference.
- `reserveSpaceNumbers` still returns null on a missing row (dangling `alias_space_id` of legacy data): S is
  skipped, the rest of the aliases is created.

Still out of scope (space lifecycle, later feature):
- `onSpaceChange` stays declared, not wired (moving a twin into/out of a space does not re-generate yet —
  same as class change, see the todo in `TwinUpdateClassService.changeClassOfTwin`).
- A twin that becomes a space twin later (class change to an `alias_space = true` class) gets no `space` row
  from `changeClassOfTwin` yet; the same for an existing class whose `alias_space` flag is switched on (the
  `hierarchyrecalculatetrigger` recalculates `twin.alias_space_id`, nothing inserts the register rows).

## 9. Defaults taken without an explicit decision

- The domain block is reserved in a separate `REQUIRES_NEW` transaction (keeps the `domain` lock short; D numbers of a
  stage that fails after the reservation are skipped, as today). Alternative: variant A, see 6.3.
- `onClassChange` / `onSpaceChange` are declared but not called in this feature.
- Ticket number: `TWINS-XXX` placeholder in the migration name until a ticket exists.
- The B `domain_id` fix (insert + backfill) ships inside this migration.
