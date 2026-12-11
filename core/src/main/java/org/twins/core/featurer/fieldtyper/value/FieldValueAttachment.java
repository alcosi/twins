package org.twins.core.featurer.fieldtyper.value;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

/**
 * Marker value for field-scoped attachments edited through the attachment API
 * (not through the fields payload). Visible in twin fieldsMap so clients can read
 * {@code editable}; payload stays empty because binary content lives in twin_attachment.
 */
@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class FieldValueAttachment extends FieldValue {

    public FieldValueAttachment(TwinClassFieldEntity twinClassField) {
        super(twinClassField);
    }

    @Override
    public FieldValue newInstance(TwinClassFieldEntity newTwinClassFieldEntity) {
        return new FieldValueAttachment(newTwinClassFieldEntity);
    }

    @Override
    public boolean hasValue(String value) {
        return false;
    }

    @Override
    public void copyValueTo(FieldValue dst) {
    }

    @Override
    public FieldValueAttachment undefine() {
        return this;
    }

    @Override
    public boolean isUndefined() {
        return true;
    }

    @Override
    public FieldValueAttachment clear() {
        return this;
    }

    @Override
    public boolean isCleared() {
        return false;
    }
}
