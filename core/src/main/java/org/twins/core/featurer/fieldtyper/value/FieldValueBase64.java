package org.twins.core.featurer.fieldtyper.value;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

import java.util.Objects;

@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class FieldValueBase64 extends FieldValueStated {
    private String name;
    private String base64Content;

    public FieldValueBase64(TwinClassFieldEntity twinClassField) {
        super(twinClassField);
    }

    @Override
    public FieldValueBase64 newInstance(TwinClassFieldEntity newTwinClassFieldEntity) {
        return new FieldValueBase64(newTwinClassFieldEntity);
    }

    @Override
    public boolean hasValue(String value) {
        return Objects.equals(base64Content, value);
    }

    @Override
    public void copyValueTo(FieldValueStated dst) {
        var dstValue = (FieldValueBase64) dst;
        dstValue.name = name;
        dstValue.base64Content = base64Content;
    }

    @Override
    public void onUndefine() {
        name = null;
        base64Content = null;
    }

    @Override
    public void onClear() {
        name = null;
        base64Content = null;
    }
}
