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
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageTwinFlavor;
import org.twins.core.featurer.fieldtyper.value.FieldValueSelectSingle;

import java.util.Properties;

/**
 * Typer of the base flavor field (twin.flavor_data_list_option_id). Historically the flavor system
 * row was wired to FieldTyperBaseHeadField (1323), which reads the head twin — wrong for a data
 * list option column. This typer owns the flavor value: a single {@link FieldValueSelectSingle}
 * over the transient twin.flavorDataListOption.
 */
@Component
@Featurer(id = FeaturerTwins.ID_1359,
        name = "BaseFlavor",
        description = "Field typer for base flavor twin field")
public class FieldTyperBaseFlavorField extends FieldTyperImmutable<FieldDescriptorImmutable, FieldValueSelectSingle, TwinFieldStorageTwinFlavor, TwinFieldSearchNotImplemented> {

    @Override
    public FieldDescriptorImmutable getFieldDescriptor(TwinClassFieldEntity twinClassFieldEntity, Properties properties) {
        return new FieldDescriptorImmutable();
    }

    @Override
    protected FieldValueSelectSingle deserializeValue(Properties properties, TwinField twinField) throws ServiceException {
        TwinEntity twin = twinField.getTwin();
        twinService.loadFlavorDataListOption(twin);
        return new FieldValueSelectSingle(twinField.getTwinClassField()).setValue(twin.getFlavorDataListOption());
    }

    /**
     * The flavor lives on the twin itself (the data list option and its id), not in the field values kit.
     */
    @Override
    public void setFieldValue(TwinEntity twin, FieldValueSelectSingle value) throws ServiceException {
        twin.setFlavorDataListOption(value.getValue());
        twin.setFlavorDataListOptionId(value.getValue() != null ? value.getValue().getId() : null);
        twin.setBaseFieldValuesKit(null); // a value cached by an earlier read reflects the twin without this value
    }
}
