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
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageMarker;
import org.twins.core.featurer.fieldtyper.value.FieldValueSelect;

import java.util.Properties;

@Component
@Featurer(id = FeaturerTwins.ID_1331,
        name = "BaseMarkers",
        description = "Field typer for base markers twin field")
public class FieldTyperBaseMarkerField extends FieldTyperImmutable<FieldDescriptorImmutable, FieldValueSelect, TwinFieldStorageMarker, TwinFieldSearchNotImplemented> {

    @Override
    public FieldDescriptorImmutable getFieldDescriptor(TwinClassFieldEntity twinClassFieldEntity, Properties properties) {
        return new FieldDescriptorImmutable();
    }

    @Override
    protected FieldValueSelect deserializeValue(Properties properties, TwinField twinField) throws ServiceException {
        TwinEntity twin = twinField.getTwin();
        var ret = new FieldValueSelect(twinField.getTwinClassField());
        ret.setItems(twin.getTwinMarkerKit().getList());
        return ret;
    }
    /**
     * The tag/marker kit is bulk-preloaded by the caller through this typer's storage
     * (storage.load over the whole twin batch), so the deserialize read below stays query-free
     * per twin; the public deserializeValue still self-heals a single unloaded twin.
     */
    @Override
    public FieldValueSelect groupValue(TwinEntity twin, TwinClassFieldEntity twinClassField) throws ServiceException {
        return deserializeValue(twinService.wrapField(twin, twinClassField));
    }
}
