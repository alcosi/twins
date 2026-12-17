package org.twins.core.featurer.fieldtyper;

import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinEntity.BasicField;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.TwinField;
import org.twins.core.domain.search.TwinFieldSearchNotImplemented;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptorImmutable;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageTwin;
import org.twins.core.featurer.fieldtyper.value.FieldValueText;

import java.util.Properties;

/**
 * Field typer of the twin main alias base field ({@link BasicField#MAIN_ALIAS}, {@code twin.main_alias}):
 * the value is the alias built by the twin class alias generator, taken straight from the twin.
 */
@Component
@Featurer(id = FeaturerTwins.ID_1329,
        name = "BaseMainAlias",
        description = "Field typer for the twin main alias base field (twin.main_alias)")
public class FieldTyperBaseMainAlias extends FieldTyperImmutable<FieldDescriptorImmutable, FieldValueText, TwinFieldStorageTwin, TwinFieldSearchNotImplemented> {

    @Override
    public FieldDescriptorImmutable getFieldDescriptor(TwinClassFieldEntity twinClassFieldEntity, Properties properties) {
        return new FieldDescriptorImmutable();
    }

    @Override
    protected FieldValueText deserializeValue(Properties properties, TwinField twinField) throws ServiceException {
        TwinEntity twin = twinField.getTwin();
        return new FieldValueText(twinField.getTwinClassField()).setValue(twin.getMainAlias());
    }
}
