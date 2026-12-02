package org.twins.core.service.twin;

import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.StringUtils;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.JsonUtils;
import org.cambium.common.util.UuidUtils;
import org.cambium.featurer.FeaturerService;
import org.springframework.beans.factory.support.ScopeNotActiveException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperList;
import org.twins.core.featurer.fieldtyper.storage.*;
import org.twins.core.featurer.fieldtyper.value.*;
import org.twins.core.service.SystemIdLookup;
import org.twins.core.service.datalist.DataListOptionService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.core.service.twinstatus.TwinStatusService;
import org.twins.core.service.user.UserService;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static org.twins.core.featurer.fieldtyper.FieldTyperList.LIST_SPLITTER;

/**
 * Twin field VALUE access and groupability — the contract behind twin grouping. The pre-search
 * groupability check, the string parser, the single read point for group keys (cached in
 * twin.baseFieldValuesKit) and the bulk materialization of id-only reference values — one engine
 * for both reference kinds: the multi-id {@link FieldValueReference} of the parse path and the
 * single-id {@link FieldValueReferenceSingle} of the group-key path. The rest of the field-value
 * machinery (createFieldValue / deserializeValue, still on TwinService) migrates here over time.
 */
@Service
@RequiredArgsConstructor
public class TwinFieldService {
    // createFieldValue / deserializeValue / wrapField until the value plumbing migrates here fully
    private final TwinService twinService;
    private final TemporalIdContext temporalIdContext;
    private final FeaturerService featurerService;
    private final UserService userService;
    private final TwinStatusService twinStatusService;
    private final TwinClassService twinClassService;
    private final DataListOptionService dataListOptionService;
    private final TwinClassFieldService twinClassFieldService;

    /**
     * Whether the field may serve as a group level — checked before the search runs, so a bad level
     * fails cheaply instead of mid-assembly. A base field needs {@link TwinEntity.BasicField#isGroupable()}
     * (column-backed or kit-backed); a kit-backed one's values deserialize from the twin kit into
     * FieldValueSelect, so it groups exactly like a dynamic select field: extractKeys splits it
     * into per-option keys; dynamic fields need a storage from the same acceptance set as the
     * count/v1 countGroup contract (link, datalist, simple, decimal, boolean, timestamp).
     */
    public void checkGroupable(TwinClassFieldEntity field) throws ServiceException {
        if (SystemIdLookup.isSystemField(field.getId())) {
            TwinEntity.BasicField basicField = TwinEntity.BasicField.convertOrNull(field.getId());
            if (basicField == null || !basicField.isGroupable()) {
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                        "Field " + field.getId() + " is not groupable");
            }
            return;
        }
        FieldTyper fieldTyper = featurerService.getFeaturer(field.getFieldTyperFeaturerId(), FieldTyper.class);
        TwinFieldStorage storage = fieldTyper.getStorage(field);
        if (!(storage instanceof TwinFieldStorageLink
                || storage instanceof TwinFieldStorageDatalist
                || storage instanceof TwinFieldStorageTimestamp //not sure that grouping with seconds is good idea
                || storage instanceof TwinFieldStorageBoolean
                || storage instanceof TwinFieldStorageDecimal
                || storage instanceof TwinFieldStorageSimple)) {
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                    "{} is not countable", field.logNormal());
        }
    }

    /**
     * The current value of one field on one twin — the single read point for twin grouping
     * (TwinGroupLevel.extractKeys). A dynamic field reads twin.fieldValuesKit (filled by
     * TwinService.loadFieldsValues); an absent value comes back as an undefined value of the field's
     * type, never null, so the group key type survives even without a value. A kit-backed base field
     * (tags, markers) delegates to its typer over the twin kit. A column-backed base field lives in
     * a twin column instead: an entity already attached to the twin (EAGER association or a filled
     * transient relation — ownerUser, twinStatus, twinClass, assignerUser, createdByUser, headTwin)
     * becomes the concrete single value at once; a bare id becomes an id-only
     * {@link FieldValueReferenceSingle} for {@link #materializeFieldValues(Collection, Collection)} to resolve.
     * Every base-field value is computed once and cached in twin.baseFieldValuesKit, so repeated
     * reads return the same instance.
     */
    public FieldValue getFieldValue(TwinEntity twin, TwinClassFieldEntity field) throws ServiceException {
        TwinEntity.BasicField basicField = TwinEntity.BasicField.convertOrNull(field.getId());
        if (basicField == null) {
            FieldValue value = twin.getFieldValuesKit() == null ? null : twin.getFieldValuesKit().get(field.getId());
            return value != null ? value : twinService.createFieldValue(field);
        }
        // base fields (column-backed or kit-backed) are cached on the twin, like fieldValuesKit:
        // a repeated read of the same field returns the same FieldValue instance. The cache
        // reflects the twin state at first read and is dropped by the reset* methods.
        Kit<FieldValue, UUID> kit = twin.getBaseFieldValuesKit();
        if (kit != null) {
            FieldValue cached = kit.get(field.getId());
            if (cached != null) {
                return cached;
            }
        }
        FieldValue value = computeBaseValue(twin, field, basicField);
        if (kit == null) {
            kit = new Kit<>(FieldValue::getTwinClassFieldId);
            twin.setBaseFieldValuesKit(kit);
        }
        kit.add(value);
        return value;
    }

    /**
     * Single-value resolve by design: a one-off call for one field (filler params, service code) costs one
     * query per referenced type — N = 1, not an N+1 loop. Batch callers (REST reverse mapping) must use
     * parseFieldValue + materializeFieldValues to keep the whole batch at one query per entity type.
     */
    public FieldValue createFieldValue(UUID twinClassFieldEntityId, String value) throws ServiceException {
        return createFieldValue(twinClassFieldService.findEntitySafe(twinClassFieldEntityId), value);
    }

    public FieldValue createFieldValue(TwinClassFieldEntity twinClassFieldEntity, String value) throws ServiceException {
        return materializeFieldValue(parseFieldValue(twinClassFieldEntity, value));
    }

    // value types whose string form is a list of entity ids — parsed into FieldValueReference, never into id-only stub entities
    private static final Set<Class<? extends FieldValue>> REFERENCE_VALUE_TYPES = Set.of(
            FieldValueLink.class, FieldValueUser.class, FieldValueTwinClassList.class);

    /**
     * Parses a string field value WITHOUT loading the referenced entities: reference types (link, user, twin
     * class list) with ids come back as {@link FieldValueReference} — a pure id carrier with no entity accessors.
     * A null or empty reference is born already cleared: there are no ids to load, and a carrier left in place
     * survives materialize and fails the serialize cast. Simple types are returned fully parsed. Callers
     * iterating a batch must finish with {@link #materializeFieldValues(List)} over the whole batch before
     * using the values.
     */
    public FieldValue parseFieldValue(TwinClassFieldEntity twinClassFieldEntity, String value) throws ServiceException {
        Class<? extends FieldValue> valueType = twinClassFieldService.fieldValueType(twinClassFieldEntity);
        if (REFERENCE_VALUE_TYPES.contains(valueType)) {
            List<UUID> ids = parseReferenceUuidList(twinClassFieldEntity, value);
            if (ids.isEmpty())
                return twinService.createFieldValue(twinClassFieldEntity).clear();
            return new FieldValueReference(twinClassFieldEntity, valueType, ids);
        }
        var fieldValue = twinService.createFieldValue(twinClassFieldEntity);
        setFieldValue(fieldValue, value);
        return fieldValue;
    }

    private List<UUID> parseReferenceUuidList(TwinClassFieldEntity twinClassFieldEntity, String value) throws ServiceException {
        if (value == null)
            return new ArrayList<>(); // null input clears the value, mirroring the old setFieldValue(null) -> clear()
        List<UUID> ids = new ArrayList<>();
        for (String id : value.split(LIST_SPLITTER)) {
            if (StringUtils.isEmpty(id))
                continue;
            UUID uuid;
            try {
                uuid = UUID.fromString(id);
            } catch (Exception e) {
                throw new ServiceException(ErrorCodeTwins.UUID_UNKNOWN, twinClassFieldEntity.logShort() + " incorrect reference UUID[" + id + "]");
            }
            if (UuidUtils.isNullifyMarker(uuid))
                return new ArrayList<>(); // nullify marker clears the whole value, mirroring FieldValueCollection.add
            ids.add(uuid);
        }
        return ids;
    }

    public void setFieldValue(FieldValue fieldValue, String value) throws ServiceException {
        if (value == null) {
            fieldValue.clear();
            return;
        }
        if (fieldValue instanceof FieldValueText fieldValueText)
            fieldValueText.setValue(value);
        if (fieldValue instanceof FieldValueColorHEX fieldValueColorHEX)
            fieldValueColorHEX.setValue(value);
        if (fieldValue instanceof FieldValueDate fieldValueDate)
            fieldValueDate.setDate(value);
        if (fieldValue instanceof FieldValueBoolean fieldValueBoolean)
            fieldValueBoolean.setValue(Boolean.parseBoolean(value));
        if (fieldValue instanceof FieldValueAttachment fieldValueAttachment) {
            // Parse the value as JSON to extract name and base64Content
            // For simplicity, we'll assume the value is in the format "name:base64Content"
            if (value != null && value.contains(":")) {
                String[] parts = value.split(":", 2);
                fieldValueAttachment.setName(parts[0]);
                fieldValueAttachment.setBase64Content(value);
            } else {
                fieldValueAttachment.setName("data");
                fieldValueAttachment.setBase64Content(value);
            }
        }
        // reference types (link, user, twin class list) are parsed by parseFieldValue into FieldValueReference
        // and materialized by materializeFieldValues — never as id-only stub entities here;
        // select stays on this legacy path: its resolution needs featurer params (dataListId, supportCustomValue)
        if (fieldValue instanceof FieldValueSelect fieldValueSelect) {
            for (String dataListOption : value.split(LIST_SPLITTER)) {
                if (StringUtils.isEmpty(dataListOption)) continue;
                DataListOptionEntity dataListOptionEntity = new DataListOptionEntity();
                if (UuidUtils.isUUID(dataListOption)) {
                    dataListOptionEntity.setId(UUID.fromString(dataListOption));
                } else if (dataListOption.startsWith(FieldTyperList.EXTERNAL_ID_PREFIX)) {
                    dataListOptionEntity.setExternalId(StringUtils.substringAfter(dataListOption, FieldTyperList.EXTERNAL_ID_PREFIX));
                } else {
                    dataListOptionEntity.setOption(dataListOption);
                }
                fieldValueSelect.add(dataListOptionEntity);
            }
        }
        if (fieldValue instanceof FieldValueI18n fieldValueI18n) {
            Map<Locale, String> translations = JsonUtils.jsonToTranslationsMap(value);
            if (translations == null) {
                throw new ServiceException(
                        ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT,
                        fieldValueI18n.getTwinClassField().logShort() + " can't deserialize i18n");
            }
            fieldValueI18n.setTranslations(translations);
        }
    }

    public FieldValue materializeFieldValue(FieldValue fieldValue) throws ServiceException {
        return materializeFieldValues(new ArrayList<>(List.of(fieldValue))).getFirst();
    }

    /**
     * Bulk-replaces reference entries ({@link FieldValueReference} and {@link FieldValueReferenceSingle}
     * alike) with concrete values carrying LOADED entities — the second, batch-level phase of the
     * parse/materialize split. One query per entity type for the whole batch (no N+1); a missing
     * referenced id fails fast here instead of surfacing later in serialize.
     * <p>
     * Mutates the given list IN PLACE (references are swapped for concrete values — a FieldValueReference
     * cannot become a FieldValueLink, the entry itself is replaced) and returns the same list, so the call
     * composes. The list must be mutable.
     */
    public List<FieldValue> materializeFieldValues(List<FieldValue> values) throws ServiceException {
        if (values == null || values.isEmpty())
            return values;
        Map<FieldValue, FieldValue> materialized = materializeReferences(values);
        if (materialized.isEmpty())
            return values;
        for (int i = 0; i < values.size(); i++) {
            FieldValue concrete = materialized.get(values.get(i));
            if (concrete != null)
                values.set(i, concrete);
        }
        return values;
    }

    /**
     * Grouped variant for batch flows (e.g. every TwinCreate of a mapped batch, each with its own fields kit):
     * the SAME single bulk load shared across all groups — one query per entity type for the whole batch,
     * with the in-place replacement applied per group.
     */
    public void materializeFieldValueGroups(Collection<Map<UUID, FieldValue>> fieldGroups) throws ServiceException {
        List<FieldValue> allValues = new ArrayList<>();
        for (Map<UUID, FieldValue> group : fieldGroups)
            if (MapUtils.isNotEmpty(group))
                allValues.addAll(group.values());
        Map<FieldValue, FieldValue> materialized = materializeReferences(allValues);
        if (materialized.isEmpty())
            return;
        for (Map<UUID, FieldValue> group : fieldGroups) {
            if (MapUtils.isEmpty(group))
                continue;
            for (Map.Entry<UUID, FieldValue> entry : group.entrySet()) {
                FieldValue concrete = materialized.get(entry.getValue());
                if (concrete != null)
                    group.put(entry.getKey(), concrete);
            }
        }
    }

    /**
     * Warms {@link #getFieldValue} for the given fields on the whole batch and bulk-materializes the
     * references that warm produced — the one-call entry for readers that need concrete values for a KNOWN
     * set of fields out of a twin batch (twin grouping warms the level fields this way before assembly).
     * Only the requested fields are resolved and swapped; the rest of the kits stays untouched.
     * fieldValuesKit and baseFieldValuesKit are covered alike, because a reference is a reference no matter
     * which field kind produced it (a base field is just a TwinClassField whose value lives outside the
     * twin_field_* tables). Runs on the same engine as the parse-path materialization: one query per entity
     * type for the whole batch, no N+1. For swapped base-field values the twin relations (assignerUser,
     * twinStatus, …) are backfilled from the materialized entities when they were not attached — the service
     * owns that backfill, the FieldValue classes stay twin-agnostic. A missed or read-denied entity means
     * broken data and fails the call (findEntitiesSafe).
     */
    public void materializeFieldValues(Collection<TwinEntity> twins, Collection<TwinClassFieldEntity> fields) throws ServiceException {
        List<FieldValue> values = new ArrayList<>();
        for (TwinEntity twin : twins)
            for (TwinClassFieldEntity field : fields)
                values.add(getFieldValue(twin, field));
        Map<FieldValue, FieldValue> materialized = materializeReferences(values);
        if (materialized.isEmpty())
            return;
        for (TwinEntity twin : twins) {
            Kit<FieldValue, UUID> fieldsKit = swapReferences(twin.getFieldValuesKit(), materialized);
            if (fieldsKit != null)
                twin.setFieldValuesKit(fieldsKit);
            Kit<FieldValue, UUID> baseKit = swapReferences(twin.getBaseFieldValuesKit(), materialized);
            if (baseKit != null) {
                twin.setBaseFieldValuesKit(baseKit);
                backfillBaseRelations(twin, baseKit);
            }
        }
    }

    /**
     * The single engine behind every materialize* entry: collects the referenced ids per entity type from
     * both reference kinds, loads each type in ONE bulk query (twins batch-aware via
     * {@link #resolveTwinReferences} — no query and no permission check for the not-yet-persisted twins
     * of the current create batch) and returns the reference → concrete value map (identity-keyed).
     * The concrete value inherits the reference's userProvided flag.
     */
    private Map<FieldValue, FieldValue> materializeReferences(Collection<FieldValue> values) throws ServiceException {
        LoadedReferences loaded = loadReferences(values);
        if (loaded == EMPTY_REFERENCES)
            return Map.of();
        Map<FieldValue, FieldValue> materialized = new IdentityHashMap<>();
        for (FieldValue value : values) {
            if (value instanceof FieldValueReference reference)
                materialized.put(value, buildReferencedValue(reference, loaded).setUserProvided(reference.isUserProvided()));
            else if (value instanceof FieldValueReferenceSingle reference)
                materialized.put(value, buildReferencedValue(reference, loaded).setUserProvided(reference.isUserProvided()));
        }
        return materialized;
    }

    /**
     * Batch-aware resolution of twin references behind the materialize engine: ids generated for the
     * not-yet-persisted twins of the current create batch ({@link TemporalIdContext}) resolve to the batch
     * entities themselves — no DB hit, no permission check (the entity does not exist yet), creation order
     * is handled by extractDependencies; everything else loads strictly ({@code findEntitiesSafe}:
     * ifMissedThrows + read permission check).
     */
    public Map<UUID, TwinEntity> resolveTwinReferences(Collection<UUID> ids) throws ServiceException {
        Map<UUID, TwinEntity> batchTwins = currentBatchTwins();
        Map<UUID, TwinEntity> result = new HashMap<>();
        Set<UUID> toLoad = new LinkedHashSet<>();
        for (UUID id : ids) {
            if (id == null)
                continue;
            TwinEntity batchTwin = batchTwins.get(id);
            if (batchTwin != null)
                result.put(id, batchTwin);
            else
                toLoad.add(id);
        }
        if (!toLoad.isEmpty())
            result.putAll(twinService.findEntitiesSafe(toLoad).getMap());
        return result;
    }

    // no active web-request scope (e.g. a background flow) — no create batch, nothing batch-internal to resolve
    private Map<UUID, TwinEntity> currentBatchTwins() {
        try {
            return temporalIdContext.getBatchTwinsById();
        } catch (ScopeNotActiveException e) {
            return Map.of();
        }
    }

    private record LoadedReferences(Map<UUID, TwinEntity> twins, Map<UUID, UserEntity> users,
                                    Map<UUID, TwinClassEntity> twinClasses, Map<UUID, TwinStatusEntity> statuses,
                                    Map<UUID, DataListOptionEntity> options) {
    }

    private static final LoadedReferences EMPTY_REFERENCES = new LoadedReferences(Map.of(), Map.of(), Map.of(), Map.of(), Map.of());

    private LoadedReferences loadReferences(Collection<FieldValue> values) throws ServiceException {
        Set<UUID> twinIds = new LinkedHashSet<>();
        Set<UUID> userIds = new LinkedHashSet<>();
        Set<UUID> twinClassIds = new LinkedHashSet<>();
        Set<UUID> statusIds = new LinkedHashSet<>();
        Set<UUID> optionIds = new LinkedHashSet<>();
        for (FieldValue value : values) {
            if (value instanceof FieldValueReference reference && reference.getIds() != null) {
                Class<? extends FieldValue> valueType = reference.getValueType();
                if (valueType == FieldValueLink.class)
                    twinIds.addAll(reference.getIds());
                else if (valueType == FieldValueUser.class)
                    userIds.addAll(reference.getIds());
                else if (valueType == FieldValueTwinClassList.class)
                    twinClassIds.addAll(reference.getIds());
                else
                    throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION, valueType + " is not a reference value type");
            } else if (value instanceof FieldValueReferenceSingle reference && reference.getId() != null) {
                Class<? extends FieldValue> valueType = reference.getValueType();
                if (valueType == FieldValueLinkSingle.class)
                    twinIds.add(reference.getId());
                else if (valueType == FieldValueUserSingle.class)
                    userIds.add(reference.getId());
                else if (valueType == FieldValueTwinClassSingle.class)
                    twinClassIds.add(reference.getId());
                else if (valueType == FieldValueStatus.class)
                    statusIds.add(reference.getId());
                else if (valueType == FieldValueSelectSingle.class)
                    optionIds.add(reference.getId());
                else
                    throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION, valueType + " is not a reference value type");
            }
        }
        if (twinIds.isEmpty() && userIds.isEmpty() && twinClassIds.isEmpty() && statusIds.isEmpty() && optionIds.isEmpty())
            return EMPTY_REFERENCES;
        return new LoadedReferences(
                twinIds.isEmpty() ? Map.of() : resolveTwinReferences(twinIds),
                userIds.isEmpty() ? Map.of() : userService.findEntitiesSafe(userIds).getMap(),
                twinClassIds.isEmpty() ? Map.of() : twinClassService.findEntitiesSafe(twinClassIds).getMap(),
                statusIds.isEmpty() ? Map.of() : twinStatusService.findEntitiesSafe(statusIds).getMap(),
                optionIds.isEmpty() ? Map.of() : dataListOptionService.findEntitiesSafe(optionIds).getMap());
    }

    private FieldValue buildReferencedValue(FieldValueReference reference, LoadedReferences loaded) throws ServiceException {
        Class<? extends FieldValue> valueType = reference.getValueType();
        List<UUID> ids = reference.getIds();
        if (valueType == FieldValueLink.class)
            return fill(new FieldValueLink(reference.getTwinClassField()), ids, loaded.twins(), FieldValueLink::add);
        if (valueType == FieldValueUser.class)
            return fill(new FieldValueUser(reference.getTwinClassField()), ids, loaded.users(), FieldValueUser::add);
        if (valueType == FieldValueTwinClassList.class)
            return fill(new FieldValueTwinClassList(reference.getTwinClassField()), ids, loaded.twinClasses(), FieldValueTwinClassList::add);
        throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION, valueType + " is not a reference value type");
    }

    // the single-id sibling: builds the concrete single (an empty one when the reference holds no id)
    private FieldValue buildReferencedValue(FieldValueReferenceSingle reference, LoadedReferences loaded) {
        TwinClassFieldEntity field = reference.getTwinClassField();
        Class<? extends FieldValue> type = reference.getValueType();
        UUID id = reference.getId();
        if (type == FieldValueUserSingle.class)
            return new FieldValueUserSingle(field).setValue(id == null ? null : (UserEntity) loaded.users().get(id));
        if (type == FieldValueStatus.class)
            return new FieldValueStatus(field).setValue(id == null ? null : (TwinStatusEntity) loaded.statuses().get(id));
        if (type == FieldValueTwinClassSingle.class)
            return new FieldValueTwinClassSingle(field).setValue(id == null ? null : (TwinClassEntity) loaded.twinClasses().get(id));
        if (type == FieldValueLinkSingle.class)
            return new FieldValueLinkSingle(field).setValue(id == null ? null : (TwinEntity) loaded.twins().get(id));
        if (type == FieldValueSelectSingle.class)
            return new FieldValueSelectSingle(field).setValue(id == null ? null : (DataListOptionEntity) loaded.options().get(id));
        throw new IllegalStateException("Unsupported reference value type " + type);
    }

    // null ids = UNDEFINED, empty ids = CLEARED, otherwise each loaded entity is added by id.
    // FieldValueCollection and FieldValueCollectionImmutable share the add/clear shape but not the hierarchy — hence the adder.
    private <V extends FieldValue, T> V fill(V value, List<UUID> ids, Map<UUID, T> loaded, BiConsumer<V, T> adder) {
        if (ids == null)
            return value;
        if (ids.isEmpty()) {
            value.clear();
            return value;
        }
        for (UUID id : ids)
            adder.accept(value, loaded.get(id));
        return value;
    }

    // Rebuilds the kit with the materialized value in place of every resolved reference. Returns null
    // when the kit holds none — the caller then keeps the original instance untouched.
    private static Kit<FieldValue, UUID> swapReferences(Kit<FieldValue, UUID> kit, Map<FieldValue, FieldValue> materialized) {
        if (kit == null)
            return null;
        boolean dirty = false;
        Kit<FieldValue, UUID> swapped = new Kit<>(FieldValue::getTwinClassFieldId);
        for (FieldValue value : kit.getCollection()) {
            FieldValue concrete = materialized.get(value);
            if (concrete != null) {
                swapped.add(concrete);
                dirty = true;
            } else {
                swapped.add(value);
            }
        }
        return dirty ? swapped : null;
    }

    /**
     * Mirrors the materialized base-field values into the twin's relations (ownerUser, assignerUser,
     * createdByUser, twinStatus, twinClass, headTwin) when those were not attached before — the
     * same entities the mapper would otherwise have to resolve again. Runs on the service side:
     * FieldValue classes never reference the owning twin.
     */
    private static void backfillBaseRelations(TwinEntity twin, Kit<FieldValue, UUID> baseKit) {
        for (FieldValue value : baseKit.getCollection()) {
            TwinEntity.BasicField basicField = TwinEntity.BasicField.convertOrNull(value.getTwinClassFieldId());
            if (basicField == null) {
                continue;
            }
            switch (basicField) {
                case OWNER_USER_ID:
                    if (twin.getOwnerUser() == null && value instanceof FieldValueUserSingle single && single.getValue() != null) {
                        twin.setOwnerUser(single.getValue());
                    }
                    break;
                case ASSIGNEE_USER_ID:
                    if (twin.getAssignerUser() == null && value instanceof FieldValueUserSingle single && single.getValue() != null) {
                        twin.setAssignerUser(single.getValue());
                    }
                    break;
                case CREATOR_USER_ID:
                    if (twin.getCreatedByUser() == null && value instanceof FieldValueUserSingle single && single.getValue() != null) {
                        twin.setCreatedByUser(single.getValue());
                    }
                    break;
                case TWIN_STATUS_ID:
                    if (twin.getTwinStatus() == null && value instanceof FieldValueStatus single && single.getValue() != null) {
                        twin.setTwinStatus(single.getValue());
                    }
                    break;
                case TWIN_CLASS_ID:
                    if (twin.getTwinClass() == null && value instanceof FieldValueTwinClassSingle single && single.getValue() != null) {
                        twin.setTwinClass(single.getValue());
                    }
                    break;
                case HEAD_TWIN_ID:
                    if (twin.getHeadTwin() == null && value instanceof FieldValueLinkSingle single && single.getValue() != null) {
                        twin.setHeadTwin(single.getValue());
                    }
                    break;
                default:
                    // the rest (flavor and the scalar column fields) has no twin relation to fill
            }
        }
    }

    private FieldValue computeBaseValue(TwinEntity twin, TwinClassFieldEntity field, TwinEntity.BasicField basicField) throws ServiceException {
        if (!basicField.isTwinColumn()) {
            // kit-backed base field (tags, markers): the typer deserializes a FieldValueSelect
            // from the (bulk-preloaded) twinTagKit / twinMarkerKit
            return twinService.deserializeValue(twinService.wrapField(twin, field));
        }
        if (!basicField.isGroupable()) {
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                    "Field " + field.getId() + " is not groupable");
        }
        switch (basicField) {
            case OWNER_USER_ID:
                return basicKeyValue(field, FieldValueUserSingle::new, twin.getOwnerUser(), twin.getOwnerUserId());
            case ASSIGNEE_USER_ID:
                return basicKeyValue(field, FieldValueUserSingle::new, twin.getAssignerUser(), twin.getAssignerUserId());
            case CREATOR_USER_ID:
                return basicKeyValue(field, FieldValueUserSingle::new, twin.getCreatedByUser(), twin.getCreatedByUserId());
            case TWIN_STATUS_ID:
                return basicKeyValue(field, FieldValueStatus::new, twin.getTwinStatus(), twin.getTwinStatusId());
            case TWIN_CLASS_ID:
                return basicKeyValue(field, FieldValueTwinClassSingle::new, twin.getTwinClass(), twin.getTwinClassId());
            case HEAD_TWIN_ID:
                return basicKeyValue(field, FieldValueLinkSingle::new, twin.getHeadTwin(), twin.getHeadTwinId());
            // flavor has no entity relation on the twin: always an id-only reference
            case FLAVOR_DATA_LIST_OPTION_ID:
                return basicKeyValue(field, FieldValueSelectSingle::new, null, twin.getFlavorDataListOptionId());
            default:
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                        "Field " + field.getId() + " is not groupable");
        }
    }

    private static <E, V extends FieldValueItem<E>> FieldValue basicKeyValue(
            TwinClassFieldEntity field, Function<TwinClassFieldEntity, V> newValue, E entity, UUID id) {
        V empty = newValue.apply(field);
        if (entity != null) {
            return empty.setValue(entity);
        }
        if (id == null) {
            return empty;
        }
        return new FieldValueReferenceSingle(field, empty.getClass(), id);
    }
}
