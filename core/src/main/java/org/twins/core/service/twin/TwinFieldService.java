package org.twins.core.service.twin;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.featurer.FeaturerService;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorage;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.fieldtyper.value.FieldValueLinkSingle;

import java.util.UUID;

/**
 * Twin field VALUE access and groupability — the contract behind twin grouping. Today it is the
 * pre-search groupability check plus the single read point for group keys; the rest of the
 * field-value machinery (parseFieldValue / materializeFieldValues / createFieldValue, still on
 * TwinService) migrates here over time.
 */
@Service
@RequiredArgsConstructor
public class TwinFieldService {
    // createFieldValue until the value plumbing migrates here
    private final TwinService twinService;
    private final FeaturerService featurerService;

    /**
     * Whether the field may serve as a group level — checked before the search runs, so a bad level
     * fails cheaply instead of mid-assembly. One uniform rule for base and dynamic fields alike:
     * the field typer's storage must provide a group expression
     * ({@link TwinFieldStorage#countGroup} != null). Base fields are backed by the metadata of
     * TwinFieldStorageTwin / TwinFieldStorageTag / TwinFieldStorageMarker; dynamic fields by their
     * own storages (link, datalist, simple, decimal, boolean, timestamp). Multi-value fields
     * (link, datalist, user) split into single keys in
     * {@link org.twins.core.domain.twin.TwinGroupLevel#extractKeys}, so they stay groupable.
     */
    public void checkGroupable(TwinClassFieldEntity field) throws ServiceException {
        FieldTyper fieldTyper = featurerService.getFeaturer(field.getFieldTyperFeaturerId(), FieldTyper.class);
        if (fieldTyper.getStorage(field).countGroup(field) == null) {
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                    "Field " + field.getId() + " is not groupable");
        }
    }

    /**
     * The current value of one field on one twin — the single read point for twin grouping
     * (TwinGroupLevel.extractKeys). A dynamic field reads twin.fieldValuesKit when the canonical
     * store is loaded (TwinService.loadFieldsValues), and otherwise delegates to the typer's
     * deserializeValue, which reads the field's own storage slice — bulk-filled for the whole batch
     * by TwinService.loadFields (TwinGroupedSearchService), so no N+1; an absent value comes back as
     * an undefined value of the field's type, never null, so the group key type survives even without
     * a value. A base field delegates to its field typer's deserializeValue over a wrapped TwinField:
     * a kit-backed one (tags, markers) deserializes from the (bulk-preloaded) twin kit into a
     * FieldValueSelect, so it groups exactly like a dynamic select field; a column-backed one reads
     * the twin relation (ownerUser, twinStatus, twinClass, assignerUser, createdByUser, headTwin,
     * flavorDataListOption), loading it on demand — a no-op when the caller bulk-preloaded the relation.
     * Every base-field value is computed once and cached in twin.baseFieldValuesKit, so repeated
     * reads return the same instance.
     */
    public FieldValue getFieldValue(TwinEntity twin, TwinClassFieldEntity field) throws ServiceException {
        if (field.isBaseField()) {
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
            FieldTyper fieldTyper = featurerService.getFeaturer(field.getFieldTyperFeaturerId(), FieldTyper.class);
            FieldValue value = fieldTyper.deserializeValue(twinService.wrapField(twin, field));
            if (kit == null) {
                kit = new Kit<>(FieldValue::getTwinClassFieldId);
                twin.setBaseFieldValuesKit(kit);
            }
            kit.add(value);
            return value;

        } else {
            // the canonical store wins when it is loaded (TwinService.loadFieldsValues);
            // otherwise the value comes from the typer's deserializeValue over the field's own
            // storage slice (TwinService.loadFields bulk-fills it for the whole batch — the
            // per-twin lazy storage.load fallback lives in FieldTyper.deserializeValue)
            if (twin.getFieldValuesKit() != null) {
                FieldValue value = twin.getFieldValuesKit().get(field.getId());
                return value != null ? value : twinService.createFieldValue(field);
            }
            FieldTyper fieldTyper = featurerService.getFeaturer(field.getFieldTyperFeaturerId(), FieldTyper.class);
            return fieldTyper.deserializeValue(twinService.wrapField(twin, field));
        }
    }

    /**
     * The write counterpart of {@link #getFieldValue}: stores one field value on the twin. A dynamic field
     * value goes into the twin's field values kit (created on demand) — the in-memory store the read path
     * serves it from; a base field value is applied to the twin itself (today the head:
     * {@code TwinHeadService.setHead}, with the base value cache dropped — the value cached by an earlier
     * read reflects the twin without the head and must not shadow the new one). Other base fields are
     * rejected: no flow produces their values through this method yet — extend the base branch here when
     * one does.
     */
    public void setFieldValue(TwinEntity twin, FieldValue value) throws ServiceException {
        TwinClassFieldEntity field = value.getTwinClassField();
        if (!field.isBaseField()) {
            if (twin.getFieldValuesKit() == null)
                twin.setFieldValuesKit(new Kit<>(FieldValue::getTwinClassFieldId));
            twin.getFieldValuesKit().add(value);
            return;
        }
        if (SystemIds.TwinClassField.Base.HEAD_ID.equals(field.getId())
                && value instanceof FieldValueLinkSingle linkValue && linkValue.getValue() != null) {
            TwinHeadService.setHead(twin, linkValue.getValue());
            twin.setBaseFieldValuesKit(null);
            return;
        }
        throw new ServiceException(ErrorCodeTwins.CONFIGURATION_IS_INVALID,
                "base field values are not writable this way: " + field.logNormal());
    }
}
