package org.twins.core.featurer.fieldtyper;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.fieldtyper.value.FieldValueSelectSingle;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.twins.core.enums.consts.SystemIds.TwinClassField.Base.FLAVOR_ID;

class FieldTyperBaseFlavorFieldTest extends BaseUnitTest {

    private final FieldTyperBaseFlavorField fieldTyper = new FieldTyperBaseFlavorField();

    @Nested
    class SetFieldValue {

        @Test
        void setFieldValue_setsFlavorOptionAndId() throws ServiceException {
            // Intended: BaseFlavor keeps the value on the twin — the data list option and its id; the base value cache built by an earlier read is dropped.
            var option = new DataListOptionEntity().setId(UUID.randomUUID());
            var twin = new TwinEntity().setId(UUID.randomUUID());
            var classField = new TwinClassFieldEntity().setId(FLAVOR_ID);
            twin.setBaseFieldValuesKit(new Kit<>(FieldValue::getTwinClassFieldId));

            fieldTyper.setFieldValue(twin, new FieldValueSelectSingle(classField).setValue(option));

            assertSame(option, twin.getFlavorDataListOption());
            assertEquals(option.getId(), twin.getFlavorDataListOptionId());
            assertNull(twin.getBaseFieldValuesKit());
        }
    }
}
