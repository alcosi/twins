package org.twins.core.unit.service.twin;

import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.FeaturerService;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseFlavorField;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseHeadField;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseIdField;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseStatusField;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseTwinClassField;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseUserField;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.fieldtyper.value.FieldValueId;
import org.twins.core.featurer.fieldtyper.value.FieldValueLinkSingle;
import org.twins.core.featurer.fieldtyper.value.FieldValueSelectSingle;
import org.twins.core.featurer.fieldtyper.value.FieldValueStatus;
import org.twins.core.featurer.fieldtyper.value.FieldValueTwinClassSingle;
import org.twins.core.featurer.fieldtyper.value.FieldValueUserSingle;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * TwinService.createFieldValue: the single-valued value types of the base field typers (head, flavor,
 * assignee / owner, status, twin class, id) are created like the collection types — the initializers of
 * create form presets start from them. They are created in memory only: a client string of such a type is
 * still rejected, the string parser has no reader for them.
 */
class TwinServiceCreateFieldValueTest extends BaseUnitTest {

    private static final int TYPER_FEATURER_ID = 9900;

    @Mock
    private FeaturerService featurerService;

    @Mock
    private TwinClassFieldService twinClassFieldService;

    @InjectMocks
    private TwinService twinService;

    @Test
    void headFieldGetsItsSingleLinkValue() throws Exception {
        // Intended: the RootTwin initializer of a create form head row starts from a FieldValueLinkSingle.
        assertCreatesUndefinedValue(new FieldTyperBaseHeadField(), FieldValueLinkSingle.class);
    }

    @Test
    void flavorFieldGetsItsSingleOptionValue() throws Exception {
        assertCreatesUndefinedValue(new FieldTyperBaseFlavorField(), FieldValueSelectSingle.class);
    }

    @Test
    void userFieldGetsItsSingleUserValue() throws Exception {
        assertCreatesUndefinedValue(new FieldTyperBaseUserField(), FieldValueUserSingle.class);
    }

    @Test
    void statusFieldGetsItsStatusValue() throws Exception {
        assertCreatesUndefinedValue(new FieldTyperBaseStatusField(), FieldValueStatus.class);
    }

    @Test
    void twinClassFieldGetsItsSingleTwinClassValue() throws Exception {
        assertCreatesUndefinedValue(new FieldTyperBaseTwinClassField(), FieldValueTwinClassSingle.class);
    }

    @Test
    void idFieldGetsItsIdValue() throws Exception {
        assertCreatesUndefinedValue(new FieldTyperBaseIdField(), FieldValueId.class);
    }

    @Test
    void singleValuedTypeIsStillRejectedAsAClientString() throws Exception {
        // Intended: no reader turns a string into a single-valued reference — it must not come back as an undefined value.
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID()).setFieldTyperFeaturerId(TYPER_FEATURER_ID);
        when(twinClassFieldService.fieldValueType(field)).thenReturn(FieldValueLinkSingle.class);

        assertThrows(ServiceException.class, () -> twinService.parseFieldValue(field, UUID.randomUUID().toString()));
    }

    private void assertCreatesUndefinedValue(FieldTyper<?, ?, ?, ?> typer, Class<? extends FieldValue> valueType) throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID()).setFieldTyperFeaturerId(TYPER_FEATURER_ID);
        when(featurerService.getFeaturer(TYPER_FEATURER_ID, FieldTyper.class)).thenReturn(typer);

        FieldValue value = twinService.createFieldValue(field);

        assertInstanceOf(valueType, value);
        assertTrue(value.isUndefined());
        assertSame(field, value.getTwinClassField());
    }
}
