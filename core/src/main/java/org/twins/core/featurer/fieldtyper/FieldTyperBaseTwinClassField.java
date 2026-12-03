package org.twins.core.featurer.fieldtyper;

import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.TwinField;
import org.twins.core.domain.search.TwinFieldSearchNotImplemented;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptorImmutable;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageTwin;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.fieldtyper.value.FieldValueTwinClassSingle;

import java.util.Properties;

@Component
@Featurer(id = FeaturerTwins.ID_1328,
        name = "BaseTwinClass",
        description = "Field typer for base twin-class twin field")
public class FieldTyperBaseTwinClassField extends FieldTyperImmutable<FieldDescriptorImmutable, FieldValueTwinClassSingle, TwinFieldStorageTwin, TwinFieldSearchNotImplemented> {

    @Override
    public FieldDescriptorImmutable getFieldDescriptor(TwinClassFieldEntity twinClassFieldEntity, Properties properties) {
        return new FieldDescriptorImmutable();
    }

    @Override
    protected FieldValueTwinClassSingle deserializeValue(Properties properties, TwinField twinField) throws ServiceException {
        TwinEntity twin = twinField.getTwin();
        return new FieldValueTwinClassSingle(twinField.getTwinClassField()).setValue(twin.getTwinClass());
    }

    /**
     * No-load read for twin grouping: an attached class becomes the value at once, a bare column
     * id becomes an id-only reference for the caller to bulk-materialize.
     */
    @Override
    public FieldValue groupValue(TwinEntity twin, TwinClassFieldEntity twinClassField) {
        return entityOrReference(twinClassField, FieldValueTwinClassSingle::new, twin.getTwinClass(), twin.getTwinClassId());
    }
}
