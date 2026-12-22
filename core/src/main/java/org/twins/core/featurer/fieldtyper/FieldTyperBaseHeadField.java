package org.twins.core.featurer.fieldtyper;

import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.TwinField;
import org.twins.core.domain.search.TwinFieldSearchNotImplemented;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptorLinkHead;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageTwinHead;
import org.twins.core.featurer.fieldtyper.value.FieldValueLinkSingle;
import org.twins.core.service.twin.TwinHeadService;

import java.util.Properties;

@Component
@Featurer(id = FeaturerTwins.ID_1323,
        name = "BaseHead",
        description = "Field typer for base head twin field")
public class FieldTyperBaseHeadField extends FieldTyperImmutable<FieldDescriptorLinkHead, FieldValueLinkSingle, TwinFieldStorageTwinHead, TwinFieldSearchNotImplemented> {

    @Override
    public FieldDescriptorLinkHead getFieldDescriptor(TwinClassFieldEntity twinClassFieldEntity, Properties properties) {
        return new FieldDescriptorLinkHead();
    }

    @Override
    protected FieldValueLinkSingle deserializeValue(Properties properties, TwinField twinField) throws ServiceException {
        TwinEntity twin = twinField.getTwin();
        twinService.loadHead(twin);
        return new FieldValueLinkSingle(twinField.getTwinClassField()).setValue(twin.getHeadTwin());
    }

    /**
     * The head of the twin — it lives on the twin itself, not in the field values kit. A value without a head
     * twin is rejected: there is nothing to put on the twin. The twin's class must allow a head
     * ({@link TwinHeadService#setHeadSafe}): a class without a head class forbids heads.
     */
    @Override
    public void setFieldValue(TwinEntity twin, FieldValueLinkSingle value) throws ServiceException {
        if (value.getValue() == null) {
            super.setFieldValue(twin, value); // rejects the value of a base field
            return;
        }
        TwinHeadService.setHeadSafe(twin, value.getValue());
        twin.setBaseFieldValuesKit(null); // a value cached by an earlier read reflects the twin without this head
    }
}
