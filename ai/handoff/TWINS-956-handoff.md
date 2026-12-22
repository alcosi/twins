# Count & Group API — FE migration guide

Branch: `TWINS-956`. This release splits the old "count" endpoints into two clearly named APIs:

| Endpoint | Meaning | Sortable |
|---|---|---|
| `POST /private/{entity}/count/v1` | **Total** count (single scalar) | no |
| `POST /private/{entity}/count/v2` | Total count — *twin only* | no |
| `POST /private/{entity}/count/{searchId}/v1` | Total count by saved search | no |
| `POST /private/{entity}/group/v1` | **Grouped** counts (rows of group value(s) + count) | yes |
| `POST /private/{entity}/group/{searchId}/v1` | Grouped counts by saved search | yes |

The grouped-count endpoints were **renamed to `/group`**, and `/count` now means a single total number. Only the twin grouped endpoint had known FE usage, so it alone is **kept, deprecated** (see §1); every other old grouped endpoint was renamed outright.

---

## 1. Backward compatibility: the twin endpoint keeps working

`POST /private/twin/count/v1` (`twinCountV1`) keeps its URL, operationId and the old grouped payload (response field `counts`). It is marked `deprecated: true` in swagger and will be removed in a future release — migrate at your own pace, but before that cleanup:

* grouped rows → `POST /private/twin/group/v1` (`twinGroupV1`)
* total → `POST /private/twin/count/v2` (`twinCountV2`)

Wire-compat notes:

* The legacy response rows are the same group-row schema used by `/group` (`TwinGroupV1`) — only the wrapper field name `counts` (vs `groups`) differs. JSON is identical to what the old endpoint returned, including pagination metadata.
* The legacy request takes `TwinSearchExtendedV2` as `search` (V1 minus `sorts`); a stale payload still sending `sorts` is accepted — unknown JSON fields are ignored by the backend.
* The legacy endpoint gained one new constraint: `groupFields` accepts at most 2 fields (see §6).

---

## 2. Renamed endpoints: grouped count → `/group` (37)

Old call `POST {old path}` → new call `POST {new path}` (operationId in parentheses).

| # | Domain | Old | New |
|---|---|---|---|
| 1 | action_restriction_reason | `/private/action_restriction_reason/count/v1` (`actionRestrictionReasonCountV1`) | `/private/action_restriction_reason/group/v1` (`actionRestrictionReasonGroupV1`) |
| 2 | attachment | `/private/attachment/count/v1` (`attachmentCountV1`) | `/private/attachment/group/v1` (`attachmentGroupV1`) |
| 3 | comment | `/private/comment/count/v1` (`commentCountV1`) | `/private/comment/group/v1` (`commentGroupV1`) |
| 4 | data_list | `/private/data_list/count/v1` (`dataListCountV1`) | `/private/data_list/group/v1` (`dataListGroupV1`) |
| 5 | data_list_option | `/private/data_list_option/count/v1` (`dataListOptionCountV1`) | `/private/data_list_option/group/v1` (`dataListOptionGroupV1`) |
| 6 | data_list_option_projection | `/private/data_list_option_projection/count/v1` (`dataListOptionProjectionCountV1`) | `/private/data_list_option_projection/group/v1` (`dataListOptionProjectionGroupV1`) |
| 7 | data_list_subset | `/private/data_list_subset/count/v1` (`dataListSubsetCountV1`) | `/private/data_list_subset/group/v1` (`dataListSubsetGroupV1`) |
| 8 | domain/business_account | `/private/domain/business_account/count/v1` (`domainBusinessAccountCountV1`) | `/private/domain/business_account/group/v1` (`domainBusinessAccountGroupV1`) |
| 9 | domain/business_account_user | `/private/domain/business_account_user/count/v1` (`domainBusinessAccountUserCountV1`) | `/private/domain/business_account_user/group/v1` (`domainBusinessAccountUserGroupV1`) |
| 10 | factory_branch | `/private/factory_branch/count/v1` (`factoryBranchCountV1`) | `/private/factory_branch/group/v1` (`factoryBranchGroupV1`) |
| 11 | factory_condition | `/private/factory_condition/count/v1` (`factoryConditionCountV1`) | `/private/factory_condition/group/v1` (`factoryConditionGroupV1`) |
| 12 | factory_condition_set | `/private/factory_condition_set/count/v1` (`factoryConditionSetCountV1`) | `/private/factory_condition_set/group/v1` (`factoryConditionSetGroupV1`) |
| 13 | factory | `/private/factory/count/v1` (`factoryCountV1`) | `/private/factory/group/v1` (`factoryGroupV1`) |
| 14 | factory_eraser | `/private/factory_eraser/count/v1` (`factoryEraserCountV1`) | `/private/factory_eraser/group/v1` (`factoryEraserGroupV1`) |
| 15 | factory_multiplier | `/private/factory_multiplier/count/v1` (`factoryMultiplierCountV1`) | `/private/factory_multiplier/group/v1` (`factoryMultiplierGroupV1`) |
| 16 | factory_multiplier_filter | `/private/factory_multiplier_filter/count/v1` (`factoryMultiplierFilterCountV1`) | `/private/factory_multiplier_filter/group/v1` (`factoryMultiplierFilterGroupV1`) |
| 17 | factory_pipeline | `/private/factory_pipeline/count/v1` (`factoryPipelineCountV1`) | `/private/factory_pipeline/group/v1` (`factoryPipelineGroupV1`) |
| 18 | factory_pipeline_step | `/private/factory_pipeline_step/count/v1` (`factoryPipelineStepCountV1`) | `/private/factory_pipeline_step/group/v1` (`factoryPipelineStepGroupV1`) |
| 19 | twin_factory/trigger | `/private/twin_factory/trigger/count/v1` (`twinFactoryTriggerCountV1`) | `/private/twin_factory/trigger/group/v1` (`twinFactoryTriggerGroupV1`) |
| 20 | featurer | `/private/featurer/count/v1` (`featurerCountV1`) | `/private/featurer/group/v1` (`featurerGroupV1`) |
| 21 | link | `/private/link/count/v1` (`linkCountV1`) | `/private/link/group/v1` (`linkGroupV1`) |
| 22 | permission | `/private/permission/count/v1` (`permissionCountV1`) | `/private/permission/group/v1` (`permissionGroupV1`) |
| 23 | resource | `/private/resource/count/v1` (`resourceCountV1`) | `/private/resource/group/v1` (`resourceGroupV1`) |
| 24 | space_role | `/private/space_role/count/v1` (`spaceRoleCountV1`) | `/private/space_role/group/v1` (`spaceRoleGroupV1`) |
| 25 | twin_trigger | `/private/twin_trigger/count/v1` (`twinTriggerCountV1`) | `/private/twin_trigger/group/v1` (`twinTriggerGroupV1`) |
| 26 | twin_trigger_task | `/private/twin_trigger_task/count/v1` (`twinTriggerTaskCountV1`) | `/private/twin_trigger_task/group/v1` (`twinTriggerTaskGroupV1`) |
| 27 | twin_class | `/private/twin_class/count/v1` (`twinClassCountV1`) | `/private/twin_class/group/v1` (`twinClassGroupV1`) |
| 28 | twin_class_fields | `/private/twin_class_fields/count/v1` (`twinClassFieldCountV1`) | `/private/twin_class_fields/group/v1` (`twinClassFieldGroupV1`) |
| 29 | twinflow/factory | `/private/twinflow/factory/count/v1` (`twinflowFactoryCountV1`) | `/private/twinflow/factory/group/v1` (`twinflowFactoryGroupV1`) |
| 30 | twin_status | `/private/twin_status/count/v1` (`twinStatusCountV1`) | `/private/twin_status/group/v1` (`twinStatusGroupV1`) |
| 31 | twin_status/trigger | `/private/twin_status/trigger/count/v1` (`twinStatusTriggerCountV1`) | `/private/twin_status/trigger/group/v1` (`twinStatusTriggerGroupV1`) |
| 32 | twin_validator | `/private/twin_validator/count/v1` (`twinValidatorCountV1`) | `/private/twin_validator/group/v1` (`twinValidatorGroupV1`) |
| 33 | twin_validator_set | `/private/twin_validator_set/count/v1` (`twinValidatorSetCountV1`) | `/private/twin_validator_set/group/v1` (`twinValidatorSetGroupV1`) |
| 34 | twin ⚠️ | `/private/twin/count/v1` (`twinCountV1`) — still works, deprecated (§1) | `/private/twin/group/v1` (`twinGroupV1`) |
| 35 | twin_link | `/private/twin_link/search/count/v1` (`twinLinkCountV1`) | `/private/twin_link/group/v1` (`twinLinkGroupV1`) |
| 36 | twin_class_field_validator | `/private/twin_class_field_validator/search/count/v1` (`twinClassFieldValidatorCountV1`) | `/private/twin_class_field_validator/group/v1` (`twinClassFieldValidatorGroupV1`) |
| 37 | twin_pointer | `/private/twin_pointer/search/count/v1` (`twinPointerCountV1`) | `/private/twin_pointer/group/v1` (`twinPointerGroupV1`) |

⚠️ = endpoint kept for backward compatibility, see §1. Rows 35–37 also fix an anti-pattern: the grouped endpoint used to live under `/search/count/v1`.

Rows without ⚠️ are **breaking renames**: the old URL stops working. These endpoints shipped recently and have no known FE consumers (permission and twin_factory/trigger included — only twin got the backward-compat treatment, §1).

---

## 3. Renamed DTOs (swagger schema names, as imported in TS)

Per renamed domain:

| Old schema | New schema | Notes |
|---|---|---|
| `{Entity}CountRqV1` | `{Entity}GroupRqV1` | gains optional `sort` + `sortDirection` (see §6) |
| `{Entity}CountV1` | `{Entity}GroupV1` | single group row: explicit group fields + `count` |
| `{Entity}CountRsV1` | `{Entity}GroupRsV1` | response field renamed: `counts` → `groups` |

Exceptions:

| Old schema | New schema | Where |
|---|---|---|
| `PermissionCountRqV1` | `PermissionGroupingRqV1` | `/private/permission/group/v1` request |
| `PermissionCountV1` | `PermissionGroupingV1` | permission group row |
| `PermissionCountRsV1` | `PermissionGroupingRsV1` | `/private/permission/group/v1` response |
| `TwinSearchConfiguredRqV1` | `TwinCountConfiguredRqV1` | `/private/twin/count/{searchId}/v1` request — the `sorts` field is gone; `narrow` is now `TwinSearchExtendedV2` |
| `TwinCountBySearchRsV1` | `TwinCountRsV2` | `/private/twin/count/{searchId}/v1` response |

Shared base schemas (rarely referenced directly by FE): `CountDTOv1` → `GroupDTOv1`, `ResponseCountV1` → `ResponseGroupV1`.

### 3.1 Deprecated legacy DTOs (kept for the twin compat endpoint)

| Legacy schema (deprecated) | Endpoint | Replacement |
|---|---|---|
| `TwinCountRqV1` / `TwinCountRsV1` | `/private/twin/count/v1` | `TwinGroupRqV1` / `TwinGroupRsV1` (grouped) or `TwinCountRqV2` / `TwinCountRsV2` (total) |

The legacy response keeps the `counts` field; its rows are the same group-row schema as `/group` (`TwinGroupV1`).

### 3.2 New v2 DTOs (total count for twin)

| Schema | Endpoint |
|---|---|
| `TwinCountRqV2` / `TwinCountRsV2` | `/private/twin/count/v2` |

Same shape as every other total-count pair: request `{ "search": {…} }`, response `{ "count": number }`.

---

## 4. New endpoints: total count `/count` (41)

All return `{ "count": number }`; request is `{ "search": {…} }` (the same search DTO as the entity's `/search`, without row sort fields). Schema pattern: `{Entity}CountRqV1` → `{Entity}CountRsV1`.

| Domain | Path | operationId |
|---|---|---|
| action_restriction_reason | `/private/action_restriction_reason/count/v1` | `actionRestrictionReasonCountV1` |
| attachment | `/private/attachment/count/v1` | `attachmentCountV1` |
| attachment_restriction | `/private/attachment_restriction/count/v1` | `attachmentRestrictionCountV1` |
| comment | `/private/comment/count/v1` | `commentCountV1` |
| data_list | `/private/data_list/count/v1` | `dataListCountV1` |
| data_list_option | `/private/data_list_option/count/v1` | `dataListOptionCountV1` |
| data_list_option_projection | `/private/data_list_option_projection/count/v1` | `dataListOptionProjectionCountV1` |
| data_list_subset | `/private/data_list_subset/count/v1` | `dataListSubsetCountV1` |
| domain/business_account | `/private/domain/business_account/count/v1` | `domainBusinessAccountCountV1` |
| domain/business_account_user | `/private/domain/business_account_user/count/v1` | `domainBusinessAccountUserCountV1` |
| factory_branch | `/private/factory_branch/count/v1` | `factoryBranchCountV1` |
| factory_condition | `/private/factory_condition/count/v1` | `factoryConditionCountV1` |
| factory_condition_set | `/private/factory_condition_set/count/v1` | `factoryConditionSetCountV1` |
| factory | `/private/factory/count/v1` | `factoryCountV1` |
| factory_eraser | `/private/factory_eraser/count/v1` | `factoryEraserCountV1` |
| factory_multiplier | `/private/factory_multiplier/count/v1` | `factoryMultiplierCountV1` |
| factory_multiplier_filter | `/private/factory_multiplier_filter/count/v1` | `factoryMultiplierFilterCountV1` |
| factory_pipeline | `/private/factory_pipeline/count/v1` | `factoryPipelineCountV1` |
| factory_pipeline_step | `/private/factory_pipeline_step/count/v1` | `factoryPipelineStepCountV1` |
| twin_factory/trigger | `/private/twin_factory/trigger/count/v1` | `twinFactoryTriggerCountV1` |
| featurer | `/private/featurer/count/v1` | `featurerCountV1` |
| featurer_type | `/private/featurer_type/count/v1` | `featurerTypeCountV1` |
| link | `/private/link/count/v1` | `linkCountV1` |
| twin_link | `/private/twin_link/count/v1` | `twinLinkCountV1` |
| permission | `/private/permission/count/v1` | `permissionCountV1` |
| projection_type_group | `/private/projection_type_group/count/v1` | `projectionTypeGroupCountV1` |
| resource | `/private/resource/count/v1` | `resourceCountV1` |
| space_role | `/private/space_role/count/v1` | `spaceRoleCountV1` |
| twin_trigger | `/private/twin_trigger/count/v1` | `twinTriggerCountV1` |
| twin_trigger_task | `/private/twin_trigger_task/count/v1` | `twinTriggerTaskCountV1` |
| twin ⚠️ | `/private/twin/count/v2` | `twinCountV2` |
| twin_class | `/private/twin_class/count/v1` | `twinClassCountV1` |
| twin_class_fields | `/private/twin_class_fields/count/v1` | `twinClassFieldCountV1` |
| twin_class_field_validator | `/private/twin_class_field_validator/count/v1` | `twinClassFieldValidatorCountV1` |
| twinflow/factory | `/private/twinflow/factory/count/v1` | `twinflowFactoryCountV1` |
| twin_pointer | `/private/twin_pointer/count/v1` | `twinPointerCountV1` |
| twin_status | `/private/twin_status/count/v1` | `twinStatusCountV1` |
| twin_status/trigger | `/private/twin_status/trigger/count/v1` | `twinStatusTriggerCountV1` |
| twin_validator | `/private/twin_validator/count/v1` | `twinValidatorCountV1` |
| twin_validator_set | `/private/twin_validator_set/count/v1` | `twinValidatorSetCountV1` |
| user | `/private/user/count/v1` | `userCountV1` |

⚠️ = for twin the total count lives at `/count/v2` — the `/count/v1` URL is taken by the deprecated legacy grouped endpoint (§1); schemas are the v2 pair from §3.2.

Note: for permission and twin_factory/trigger the schema names are reused from the old grouped DTOs (`PermissionCountRqV1`/`PermissionCountRsV1`, `TwinFactoryTriggerCountRqV1`/`TwinFactoryTriggerCountRsV1`) but now carry the total-count payload — the same breaking change as the URL rename; regenerate TS types.

attachment_restriction, featurer_type, projection_type_group and user have a count endpoint but no group endpoint (no low-cardinality group fields exposed).

---

## 5. New endpoints by saved search

### 5.1 Total count `/count/{searchId}/v1` (6)

Request: `{ "params": {…}, "narrow": {…} }` (`{Entity}CountConfiguredRqV1`); response `{ "count": number }`.

| Path | operationId |
|---|---|
| `/private/comment/count/{searchId}/v1` | `commentCountBySearchIdV1` |
| `/private/data_list_option/count/{searchId}/v1` | `dataListOptionCountBySearchIdV1` |
| `/private/twin/count/{searchId}/v1` | `twinCountBySearchIdV1` |
| `/private/twin_class/count/{searchId}/v1` | `twinClassCountBySearchIdV1` |
| `/private/twin_class_fields/count/{searchId}/v1` | `twinClassFieldCountBySearchIdV1` |
| `/private/user/count/{searchId}/v1` | `userCountBySearchIdV1` |

Note: the twin variant kept its path and operationId, but its request `narrow` is now `TwinSearchExtendedV2` (no `sorts`) and the response schema is `TwinCountRsV2` (was `TwinCountBySearchRsV1`).

### 5.2 Grouped counts `/group/{searchId}/v1` (5)

Request: `{ "params": {…}, "narrow": {…}, "groupFields": […], "sort": …, "sortDirection": … }` (`{Entity}GroupConfiguredRqV1`); response same shape as the free `/group` (`{Entity}GroupRsV1`).

| Path | operationId |
|---|---|
| `/private/comment/group/{searchId}/v1` | `commentGroupBySearchIdV1` |
| `/private/data_list_option/group/{searchId}/v1` | `dataListOptionGroupBySearchIdV1` |
| `/private/twin/group/{searchId}/v1` | `twinGroupBySearchIdV1` |
| `/private/twin_class/group/{searchId}/v1` | `twinClassGroupBySearchIdV1` |
| `/private/twin_class_fields/group/{searchId}/v1` | `twinClassFieldGroupBySearchIdV1` |

---

## 6. Group endpoints are now sortable

Both `/group/v1` and `/group/{searchId}/v1` accept two optional request fields (unchanged response shape):

```json
{
  "search": { "…": "…" },
  "groupFields": ["userId", "businessAccountId"],
  "sort": "COUNT",
  "sortDirection": "DESC"
}
```

| Field | Type | Default | Meaning |
|---|---|---|---|
| `sort` | `VALUE` \| `COUNT` | `COUNT` | Sort group rows by group value or by count |
| `sortDirection` | `ASC` \| `DESC` | `DESC` | Same `SortDirection` enum as the search API |

`VALUE` orders by the displayed values (i18n names etc. where the backend provides them), `COUNT` orders by count with group values ASC as tie-breaker. Pagination (`offset`/`limit` query params) works the same as search endpoints.

`groupFields` accepts **at most 2 fields** (server-side `@Size(max = 2)`; more fails validation). Grouping is also capped at 10 000 groups — a request exceeding the cap fails with error `11204` (`GROUP_COUNT_LIMIT_EXCEEDED`); narrow the search criteria or pick lower-cardinality group fields.

---

## 7. Unchanged (legacy, do not migrate)

| Path | operationId | Why |
|---|---|---|
| `/private/twin/search/count/v1` | `twinSearchCountV1` | Batch totals (map frontendId → count), response `TwinSearchBatchRsV1` |
| `/private/twin/search_by_alias/count/v1` | `twinSearchByAliasCountV1` | Same, keyed by search alias |

---

## 8. FE checklist

1. **Twin grouped calls keep working** at the old `/count/v1` URL (§1) — nothing breaks on deploy there. Plan the migration off the deprecated endpoint: grouped rows → `/group/v1`, totals → `/count/v2`.
2. **Migrate grouped calls** for the other domains (permission and twin_factory/trigger included) from the old `/count` URLs to the new `/group` URLs + new operationIds (§2) — these are breaking renames, so coordinate with the backend release.
3. **Rename DTO imports**: `…CountRqV1/…CountV1/…CountRsV1` → `…Group…` (§3); response field `counts` → `groups`. For twin the new total types are the `…V2` pair (§3.2); for permission and trigger the total types reuse the old `…CountRqV1/…CountRsV1` schema names with the new shape (§4).
4. **Regenerate TS types** from swagger (backend task: `./gradlew generateTypeScriptDTOsTask`) and drop stale types (e.g. `TwinCountBySearchRsV1` → `TwinCountRsV2`).
5. Prefer the new light **`/count` endpoints** (§4) where only a total number is needed — no grouping, no pagination payload.
6. Optional: adopt **`sort`/`sortDirection`** on group endpoints and keep `groupFields` to at most 2 fields (§6); handle error `11204` when grouping exceeds the 10 000-group cap.
