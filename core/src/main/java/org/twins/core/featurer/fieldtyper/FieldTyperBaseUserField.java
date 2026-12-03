package org.twins.core.featurer.fieldtyper;

import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.TwinChangesCollector;
import org.twins.core.domain.TwinField;
import org.twins.core.domain.search.TwinFieldSearchNotImplemented;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptorUser;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageTwin;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.fieldtyper.value.FieldValueUserSingle;

import java.util.Properties;
import java.util.UUID;

@Component
@Featurer(id = FeaturerTwins.ID_1322,
        name = "BaseUser",
        description = "Field typer for base user twin fields (creator, assignee. owner)")
public class FieldTyperBaseUserField extends FieldTyper<FieldDescriptorUser, FieldValueUserSingle, TwinFieldStorageTwin, TwinFieldSearchNotImplemented> {

    @Override
    public FieldDescriptorUser getFieldDescriptor(TwinClassFieldEntity twinClassFieldEntity, Properties properties) {
        return new FieldDescriptorUser()
                .multiple(false);
    }

    @Override
    protected void serializeValue(Properties properties, TwinEntity twin, FieldValueUserSingle value, TwinChangesCollector twinChangesCollector) throws ServiceException {
        UUID fieldId = value.getTwinClassField().getId();
        if (fieldId.equals(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID)) {
            twin.setAssignerUser(value.getValue());
            twin.setAssignerUserId(value.getValue() != null ? value.getValue().getId() : null);
        } else if (fieldId.equals(SystemIds.TwinClassField.Base.OWNER_USER_ID)) {
            twin.setOwnerUser(value.getValue());
            twin.setOwnerUserId(value.getValue() != null ? value.getValue().getId() : null);
        } else if (fieldId.equals(SystemIds.TwinClassField.Base.CREATOR_USER_ID)) {
            throw new ServiceException(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE, value.getTwinClassField().logShort() + " can not be changed by field typer");
        } else {
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT,
                    "Field [" + value.getTwinClassField().logShort() + "] is not a supported base field for " + twin.logNormal());
        }
    }

    @Override
    protected FieldValueUserSingle deserializeValue(Properties properties, TwinField twinField) throws ServiceException {
        TwinEntity twin = twinField.getTwin();
        UUID fieldId = twinField.getTwinClassField().getId();
        twinService.loadUser(twin);
        if (fieldId.equals(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID)) {
            return new FieldValueUserSingle(twinField.getTwinClassField()).setValue(twin.getAssignerUser());
        } else if (fieldId.equals(SystemIds.TwinClassField.Base.CREATOR_USER_ID)) {
            return new FieldValueUserSingle(twinField.getTwinClassField()).setValue(twin.getCreatedByUser());
        } else if (fieldId.equals(SystemIds.TwinClassField.Base.OWNER_USER_ID)) {
            return new FieldValueUserSingle(twinField.getTwinClassField()).setValue(twin.getOwnerUser());
        }
        throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT,
                "Field [" + twinField.getTwinClassField().logShort() + "] is not a supported base field for " + twin.logNormal());
    }

    /**
     * No-load read for twin grouping: unlike deserializeValue it never calls twinService.loadUser
     * (a per-twin query) — an attached user entity becomes the value at once, a bare column id
     * becomes an id-only reference for the caller to bulk-materialize.
     */
    @Override
    public FieldValue groupValue(TwinEntity twin, TwinClassFieldEntity twinClassField) throws ServiceException {
        UUID fieldId = twinClassField.getId();
        if (fieldId.equals(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID)) {
            return entityOrReference(twinClassField, FieldValueUserSingle::new, twin.getAssignerUser(), twin.getAssignerUserId());
        } else if (fieldId.equals(SystemIds.TwinClassField.Base.CREATOR_USER_ID)) {
            return entityOrReference(twinClassField, FieldValueUserSingle::new, twin.getCreatedByUser(), twin.getCreatedByUserId());
        } else if (fieldId.equals(SystemIds.TwinClassField.Base.OWNER_USER_ID)) {
            return entityOrReference(twinClassField, FieldValueUserSingle::new, twin.getOwnerUser(), twin.getOwnerUserId());
        }
        throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT,
                "Field [" + twinClassField.logShort() + "] is not a supported base field for " + twin.logNormal());
    }
}
