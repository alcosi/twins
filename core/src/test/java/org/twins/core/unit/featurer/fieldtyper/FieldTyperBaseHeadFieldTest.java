package org.twins.core.featurer.fieldtyper;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.LTreeUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.TwinField;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptorLinkHead;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.fieldtyper.value.FieldValueLinkSingle;
import org.twins.core.service.twin.TwinService;

import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.twins.core.enums.consts.SystemIds.TwinClassField.Base.HEAD_ID;

class FieldTyperBaseHeadFieldTest extends BaseUnitTest {

    private final FieldTyperBaseHeadField fieldTyper = new FieldTyperBaseHeadField();

    @Mock
    private TwinService twinService;

    @BeforeEach
    void setUp() {
        fieldTyper.twinService = twinService;
    }

    private TwinField twinField(TwinEntity twin, TwinClassFieldEntity classField) {
        return new TwinField(twin, classField);
    }

    @Nested
    class DeserializeValue {

        @Test
        void deserializeValue_returnsHeadTwin() throws ServiceException {
            // Intended: BaseHead reads twin.getHeadTwin() into a single-link field value.
            var headTwin = new TwinEntity().setId(UUID.randomUUID());
            var twin = new TwinEntity().setId(UUID.randomUUID()).setHeadTwin(headTwin);
            var classField = new TwinClassFieldEntity().setId(UUID.randomUUID());

            FieldValueLinkSingle result = fieldTyper.deserializeValue(new Properties(), twinField(twin, classField));

            assertSame(headTwin, result.getValue());
        }

        @Test
        void deserializeValue_noHead_returnsNull() throws ServiceException {
            // Intended: a twin with no head yields a present field value whose value is null.
            var twin = new TwinEntity().setId(UUID.randomUUID());
            var classField = new TwinClassFieldEntity().setId(UUID.randomUUID());

            FieldValueLinkSingle result = fieldTyper.deserializeValue(new Properties(), twinField(twin, classField));

            assertNull(result.getValue());
        }
    }

    @Nested
    class SetFieldValue {

        @Test
        void setFieldValue_setsHeadTwin() throws ServiceException {
            // Intended: BaseHead keeps the value on the twin — its head; the base value cache built by an earlier read is dropped.
            var headTwin = new TwinEntity().setId(UUID.randomUUID());
            headTwin.setHierarchyTree(LTreeUtils.convertToLTreeFormat(headTwin.getId()));
            var twin = new TwinEntity().setId(UUID.randomUUID())
                    .setTwinClass(new TwinClassEntity().setId(UUID.randomUUID()).setHeadTwinClassId(UUID.randomUUID()));
            var classField = new TwinClassFieldEntity().setId(HEAD_ID);
            twin.setBaseFieldValuesKit(new Kit<>(FieldValue::getTwinClassFieldId));

            fieldTyper.setFieldValue(twin, new FieldValueLinkSingle(classField).setValue(headTwin));

            assertSame(headTwin, twin.getHeadTwin());
            assertEquals(headTwin.getId(), twin.getHeadTwinId());
            assertNull(twin.getBaseFieldValuesKit());
        }

        @Test
        void setFieldValue_classWithoutHeadClass_throwsAndLeavesTheTwinWithoutHead() {
            // Intended: a class without a head class forbids heads — the value is rejected and nothing is put on the twin.
            var headTwin = new TwinEntity().setId(UUID.randomUUID());
            var twin = new TwinEntity().setId(UUID.randomUUID()).setTwinClass(new TwinClassEntity().setId(UUID.randomUUID()));
            var classField = new TwinClassFieldEntity().setId(HEAD_ID);

            var ex = assertThrows(ServiceException.class,
                    () -> fieldTyper.setFieldValue(twin, new FieldValueLinkSingle(classField).setValue(headTwin)));

            assertEquals(ErrorCodeTwins.HEAD_TWIN_ID_NOT_ALLOWED.getCode(), ex.getErrorCode());
            assertNull(twin.getHeadTwin());
            assertNull(twin.getHeadTwinId());
        }

        @Test
        void setFieldValue_noHeadTwin_throws() {
            // Intended: a value without a head twin is rejected — there is nothing to put on the twin.
            var twin = new TwinEntity().setId(UUID.randomUUID());
            var classField = new TwinClassFieldEntity().setId(HEAD_ID);

            var ex = assertThrows(ServiceException.class,
                    () -> fieldTyper.setFieldValue(twin, new FieldValueLinkSingle(classField)));

            assertEquals(ErrorCodeTwins.CONFIGURATION_IS_INVALID.getCode(), ex.getErrorCode());
            assertNull(twin.getHeadTwin());
        }
    }

    @Nested
    class GetFieldDescriptor {

        @Test
        void getFieldDescriptor_returnsLinkHeadDescriptor() throws ServiceException {
            // Intended: BaseHead uses a link/head descriptor (it points at the head twin).
            var classField = new TwinClassFieldEntity();

            var descriptor = fieldTyper.getFieldDescriptor(classField, new Properties());

            assertInstanceOf(FieldDescriptorLinkHead.class, descriptor);
        }
    }
}
