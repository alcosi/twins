package org.twins.core.featurer.fieldtyper;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.TwinChangesCollector;
import org.twins.core.domain.TwinField;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.value.FieldValueAttachment;

import java.util.Properties;


@Component
@RequiredArgsConstructor
@Featurer(id = FeaturerTwins.ID_1316,
        name = "Attachment simple",
        description = "Allow the field to have an attachment")
public class FieldTyperAttachmentSimple extends FieldTyperAttachment<FieldValueAttachment> {
    @Deprecated
    @Override
    protected void serializeValue(Properties properties, TwinEntity twin, FieldValueAttachment value, TwinChangesCollector twinChangesCollector) throws ServiceException {
    }

    @Override
    public boolean canSerialize(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        return false;
    }

    /**
     * Not immutable: the value (field attachments) is edited through the attachment api,
     * so editability is computed from the class-scoped edit permission + action validation rules like for
     * any editable field. canSerialize stays false - the fields api still can not carry
     * this value.
     */
    @Override
    public boolean isImmutable(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        return false;
    }

    @Deprecated
    @Override
    protected FieldValueAttachment deserializeValue(Properties properties, TwinField twinField) {
        return new FieldValueAttachment(twinField.getTwinClassField());
    }
}
