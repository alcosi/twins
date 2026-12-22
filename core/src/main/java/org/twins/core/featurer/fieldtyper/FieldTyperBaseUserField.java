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
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageTwinUser;
import org.twins.core.featurer.fieldtyper.value.FieldValueUserSingle;

import java.util.Properties;
import java.util.UUID;

@Component
@Featurer(id = FeaturerTwins.ID_1322,
        name = "BaseUser",
        description = "Field typer for base user twin fields (creator, assignee. owner)")
public class FieldTyperBaseUserField extends FieldTyper<FieldDescriptorUser, FieldValueUserSingle, TwinFieldStorageTwinUser, TwinFieldSearchNotImplemented> {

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

    /**
     * The assignee and the owner live on the twin itself (the user and its id), not in the field values kit.
     * The creator is set by the system on create — its value is rejected.
     */
    @Override
    public void setFieldValue(TwinEntity twin, FieldValueUserSingle value) throws ServiceException {
        UUID fieldId = value.getTwinClassField().getId();
        if (fieldId.equals(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID)) {
            twin.setAssignerUser(value.getValue());
            twin.setAssignerUserId(value.getValue() != null ? value.getValue().getId() : null);
        } else if (fieldId.equals(SystemIds.TwinClassField.Base.OWNER_USER_ID)) {
            twin.setOwnerUser(value.getValue());
            twin.setOwnerUserId(value.getValue() != null ? value.getValue().getId() : null);
        } else {
            super.setFieldValue(twin, value); // rejects the value of a base field
            return;
        }
        twin.setBaseFieldValuesKit(null); // a value cached by an earlier read reflects the twin without this value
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
}
