package org.twins.core.featurer.fieldtyper;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.TwinField;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptorText;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.fieldtyper.value.FieldValueText;

import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.twins.core.enums.consts.SystemIds.TwinClassField.Base.*;

class FieldTyperBaseTextFieldTest extends BaseUnitTest {

    private final FieldTyperBaseTextField fieldTyper = new FieldTyperBaseTextField();

    private TwinField twinField(TwinEntity twin, TwinClassFieldEntity classField) {
        return new TwinField(twin, classField);
    }

    @Nested
    class DeserializeValue {

        @Test
        void deserializeValue_nameField_returnsTwinName() throws ServiceException {
            // Intended: the NAME system field reads twin.getName().
            var twin = new TwinEntity().setId(UUID.randomUUID()).setName("alpha");
            var classField = new TwinClassFieldEntity().setId(NAME);

            FieldValueText result = fieldTyper.deserializeValue(new Properties(), twinField(twin, classField));

            assertEquals("alpha", result.getValue());
        }

        @Test
        void deserializeValue_descriptionField_returnsTwinDescription() throws ServiceException {
            // Intended: the DESCRIPTION system field reads twin.getDescription().
            var twin = new TwinEntity().setId(UUID.randomUUID()).setDescription("desc");
            var classField = new TwinClassFieldEntity().setId(DESCRIPTION);

            FieldValueText result = fieldTyper.deserializeValue(new Properties(), twinField(twin, classField));

            assertEquals("desc", result.getValue());
        }

        @Test
        void deserializeValue_externalIdField_returnsTwinExternalId() throws ServiceException {
            // Intended: the EXTERNAL_ID system field reads twin.getExternalId().
            var twin = new TwinEntity().setId(UUID.randomUUID()).setExternalId("ext-1");
            var classField = new TwinClassFieldEntity().setId(EXTERNAL_ID);

            FieldValueText result = fieldTyper.deserializeValue(new Properties(), twinField(twin, classField));

            assertEquals("ext-1", result.getValue());
        }

        @Test
        void deserializeValue_unknownField_throws() {
            // Intended: only NAME/DESCRIPTION/EXTERNAL_ID are supported; anything else is incorrect.
            var twin = new TwinEntity().setId(UUID.randomUUID());
            var classField = new TwinClassFieldEntity().setId(UUID.randomUUID());

            var ex = assertThrows(ServiceException.class,
                    () -> fieldTyper.deserializeValue(new Properties(), twinField(twin, classField)));

            assertEquals(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT.getCode(), ex.getErrorCode());
        }
    }

    @Nested
    class SetFieldValue {

        @Test
        void setFieldValue_nameField_setsTwinName() throws ServiceException {
            // Intended: the NAME system field is kept in twin.name; the base value cache built by an earlier read is dropped.
            var twin = new TwinEntity().setId(UUID.randomUUID());
            var classField = new TwinClassFieldEntity().setId(NAME);
            twin.setBaseFieldValuesKit(new Kit<>(FieldValue::getTwinClassFieldId));

            fieldTyper.setFieldValue(twin, new FieldValueText(classField).setValue("alpha"));

            assertEquals("alpha", twin.getName());
            assertNull(twin.getBaseFieldValuesKit());
        }

        @Test
        void setFieldValue_descriptionField_setsTwinDescription() throws ServiceException {
            // Intended: the DESCRIPTION system field is kept in twin.description.
            var twin = new TwinEntity().setId(UUID.randomUUID());
            var classField = new TwinClassFieldEntity().setId(DESCRIPTION);

            fieldTyper.setFieldValue(twin, new FieldValueText(classField).setValue("desc"));

            assertEquals("desc", twin.getDescription());
        }

        @Test
        void setFieldValue_externalIdField_setsTwinExternalId() throws ServiceException {
            // Intended: the EXTERNAL_ID system field is kept in twin.externalId.
            var twin = new TwinEntity().setId(UUID.randomUUID());
            var classField = new TwinClassFieldEntity().setId(EXTERNAL_ID);

            fieldTyper.setFieldValue(twin, new FieldValueText(classField).setValue("ext-1"));

            assertEquals("ext-1", twin.getExternalId());
        }

        @Test
        void setFieldValue_unknownField_throws() {
            // Intended: only NAME/DESCRIPTION/EXTERNAL_ID are supported; anything else is incorrect.
            var twin = new TwinEntity().setId(UUID.randomUUID());
            var classField = new TwinClassFieldEntity().setId(UUID.randomUUID());

            var ex = assertThrows(ServiceException.class,
                    () -> fieldTyper.setFieldValue(twin, new FieldValueText(classField).setValue("alpha")));

            assertEquals(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT.getCode(), ex.getErrorCode());
            assertNull(twin.getName());
        }
    }

    @Nested
    class GetFieldDescriptor {

        @Test
        void getFieldDescriptor_returnsTextDescriptor() throws ServiceException {
            // Intended: BaseText exposes a text descriptor.
            var classField = new TwinClassFieldEntity();

            var descriptor = fieldTyper.getFieldDescriptor(classField, new Properties());

            assertInstanceOf(FieldDescriptorText.class, descriptor);
        }
    }
}
