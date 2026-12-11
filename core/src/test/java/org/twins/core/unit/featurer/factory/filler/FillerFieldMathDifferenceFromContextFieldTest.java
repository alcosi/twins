package org.twins.core.unit.featurer.factory.filler;

import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.factory.FactoryItem;
import org.twins.core.domain.twinoperation.TwinCreate;
import org.twins.core.domain.twinoperation.TwinUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.factory.filler.FillerFieldMathDifferenceFromContextField;
import org.twins.core.featurer.factory.lookuper.FieldLookuperFromItemOutputFieldsAndDbTwinFields;
import org.twins.core.featurer.factory.lookuper.FieldLookuperFromItemOutputUncommitedFields;
import org.twins.core.featurer.factory.lookuper.FieldLookupers;
import org.twins.core.featurer.fieldtyper.value.FieldValueText;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FillerFieldMathDifferenceFromContextFieldTest extends BaseUnitTest {

    @Mock
    private TwinService twinService;

    @Mock
    private TwinClassFieldService twinClassFieldService;

    private FillerFieldMathDifferenceFromContextField filler;

    private static final UUID MINUEND_FIELD_ID = UUID.randomUUID(); // on output
    private static final UUID SUBTRAHEND_FIELD_ID = UUID.randomUUID(); // from context

    @BeforeEach
    void setUp() {
        filler = new FillerFieldMathDifferenceFromContextField(twinService, twinClassFieldService);
    }

    private Properties props(boolean allowNegative) {
        var p = new Properties();
        p.setProperty("minuendTwinClassFieldId", MINUEND_FIELD_ID.toString());
        p.setProperty("subtrahendTwinClassFieldId", SUBTRAHEND_FIELD_ID.toString());
        p.setProperty("allowNegativeResult", Boolean.toString(allowNegative));
        return p;
    }

    private FactoryItem buildFactoryItem(FieldValueText minuendOnOutput) {
        var twinClass = new TwinClassEntity().setId(UUID.randomUUID());
        var twin = new TwinEntity().setTwinClass(twinClass);
        var output = new TwinCreate();
        output.setTwinEntity(twin);
        if (minuendOnOutput != null) {
            output.addField(minuendOnOutput);
        }
        return new FactoryItem().setOutput(output);
    }

    private TwinClassFieldEntity field(UUID id) {
        return new TwinClassFieldEntity().setId(id).setTwinClassId(UUID.randomUUID());
    }

    @Nested
    class Fill {

        @Test
        void fill_subtractsContextSubtrahendFromOutputMinuend_writesToOutput() throws ServiceException {
            // NAME promises: DIFFERENCE = OUTPUT's minuend - CONTEXT's subtrahend, written into the MINUEND field.
            var minuend = new FieldValueText(field(MINUEND_FIELD_ID)).setValue("10");
            var factoryItem = buildFactoryItem(minuend);
            var subtrahend = new FieldValueText(field(SUBTRAHEND_FIELD_ID)).setValue("3");

            filler.fill(props(false), factoryItem, null, subtrahend);

            FieldValueText result = (FieldValueText) factoryItem.getOutput().getField(MINUEND_FIELD_ID);
            assertEquals(new BigDecimal("7"), new BigDecimal(result.getValue()));
        }

        @Test
        void fill_negativeDifferenceNotAllowed_throwsStepError() throws ServiceException {
            var minuend = new FieldValueText(field(MINUEND_FIELD_ID)).setValue("3");
            var factoryItem = buildFactoryItem(minuend);
            var subtrahend = new FieldValueText(field(SUBTRAHEND_FIELD_ID)).setValue("10");

            var ex = assertThrows(ServiceException.class,
                    () -> filler.fill(props(false), factoryItem, null, subtrahend));
            assertEquals(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR.getCode(), ex.getErrorCode());
        }

        @Test
        void fill_negativeDifferenceAllowed_writesNegativeResult() throws ServiceException {
            var minuend = new FieldValueText(field(MINUEND_FIELD_ID)).setValue("3");
            var factoryItem = buildFactoryItem(minuend);
            var subtrahend = new FieldValueText(field(SUBTRAHEND_FIELD_ID)).setValue("10");

            filler.fill(props(true), factoryItem, null, subtrahend);

            FieldValueText result = (FieldValueText) factoryItem.getOutput().getField(MINUEND_FIELD_ID);
            assertEquals(new BigDecimal("-7"), new BigDecimal(result.getValue()));
        }

        @Test
        void fill_subtrahendNotTextField_throwsStepError() throws ServiceException {
            var minuend = new FieldValueText(field(MINUEND_FIELD_ID)).setValue("10");
            var factoryItem = buildFactoryItem(minuend);
            var nonText = new org.twins.core.featurer.fieldtyper.value.FieldValueUser(field(SUBTRAHEND_FIELD_ID));

            var ex = assertThrows(ServiceException.class,
                    () -> filler.fill(props(false), factoryItem, null, nonText));
            assertEquals(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR.getCode(), ex.getErrorCode());
        }

        @Test
        void fill_minuendMissingOnCreate_throwsStepError() throws ServiceException {
            var factoryItem = buildFactoryItem(null);
            var subtrahend = new FieldValueText(field(SUBTRAHEND_FIELD_ID)).setValue("3");

            var ex = assertThrows(ServiceException.class,
                    () -> filler.fill(props(false), factoryItem, null, subtrahend));
            assertEquals(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR.getCode(), ex.getErrorCode());
        }

        @Test
        void fill_minuendNotTextField_throwsStepError() throws ServiceException {
            var nonTextMinuend = new org.twins.core.featurer.fieldtyper.value.FieldValueUser(field(MINUEND_FIELD_ID));
            var factoryItem = buildFactoryItem(null);
            factoryItem.getOutput().addField(nonTextMinuend);
            var subtrahend = new FieldValueText(field(SUBTRAHEND_FIELD_ID)).setValue("3");

            var ex = assertThrows(ServiceException.class,
                    () -> filler.fill(props(false), factoryItem, null, subtrahend));
            assertEquals(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR.getCode(), ex.getErrorCode());
        }
    }

    /**
     * Twin-update path: the minuend current value resolves through minuendLookuper — its own param,
     * independent of the subtrahend's fieldLookuper (doc backlog/152 §4; twins-wr V1.4.393.06 relies
     * on the FeaturerService default merge = fromItemOutputFieldsAndDbTwinFields).
     */
    @Nested
    class Update {

        private FieldLookuperFromItemOutputFieldsAndDbTwinFields dbTwinLookuper;
        private FieldLookuperFromItemOutputUncommitedFields uncommitedLookuper;
        private FieldLookupers fieldLookupers;

        @BeforeEach
        void wireLookupers() throws Exception {
            dbTwinLookuper = new FieldLookuperFromItemOutputFieldsAndDbTwinFields();
            setField(dbTwinLookuper, "twinService", twinService);
            uncommitedLookuper = new FieldLookuperFromItemOutputUncommitedFields();
            fieldLookupers = Mockito.mock(FieldLookupers.class);
            setField(filler, "fieldLookupers", fieldLookupers);
        }

        private Properties propsWithMinuendLookuper(String minuendLookuper) {
            var p = props(false);
            p.setProperty("minuendLookuper", minuendLookuper);
            return p;
        }

        private TwinUpdate updateOperation(TwinEntity dbTwin) {
            var update = new TwinUpdate();
            update.setTwinEntity(new TwinEntity().setId(UUID.randomUUID())); // REST-update stub: id only
            update.setDbTwinEntity(dbTwin);
            return update;
        }

        @Test
        void fill_update_minuendFromOperationWins_dbNotRead() throws Exception {
            var dbTwin = Mockito.mock(TwinEntity.class);
            var output = updateOperation(dbTwin);
            output.addField(new FieldValueText(field(MINUEND_FIELD_ID)).setValue("10"));
            var factoryItem = new FactoryItem().setOutput(output);
            var subtrahend = new FieldValueText(field(SUBTRAHEND_FIELD_ID)).setValue("3");
            var fieldEntity = field(MINUEND_FIELD_ID);
            when(twinClassFieldService.findEntitySafe(MINUEND_FIELD_ID)).thenReturn(fieldEntity);
            when(fieldLookupers.getNearestByType(FieldLookupers.Type.fromItemOutputFieldsAndDbTwinFields)).thenReturn(dbTwinLookuper);

            filler.fill(propsWithMinuendLookuper("fromItemOutputFieldsAndDbTwinFields"), factoryItem, null, subtrahend);

            var result = (FieldValueText) factoryItem.getOutput().getField(MINUEND_FIELD_ID);
            assertEquals(new BigDecimal("7"), new BigDecimal(result.getValue()));
            verify(twinService, never()).getTwinFieldValue(any(TwinEntity.class), any(TwinClassFieldEntity.class));
        }

        @Test
        void fill_update_minuendFallsBackToDbTwin_notUpdateStub() throws Exception {
            var dbTwin = Mockito.mock(TwinEntity.class);
            var output = updateOperation(dbTwin); // no minuend in the operation
            var factoryItem = new FactoryItem().setOutput(output);
            var subtrahend = new FieldValueText(field(SUBTRAHEND_FIELD_ID)).setValue("3");
            var fieldEntity = field(MINUEND_FIELD_ID);
            when(twinClassFieldService.findEntitySafe(MINUEND_FIELD_ID)).thenReturn(fieldEntity);
            when(fieldLookupers.getNearestByType(FieldLookupers.Type.fromItemOutputFieldsAndDbTwinFields)).thenReturn(dbTwinLookuper);
            when(twinService.getTwinFieldValue(dbTwin, fieldEntity)).thenReturn(new FieldValueText(fieldEntity).setValue("10"));

            filler.fill(propsWithMinuendLookuper("fromItemOutputFieldsAndDbTwinFields"), factoryItem, null, subtrahend);

            var result = (FieldValueText) factoryItem.getOutput().getField(MINUEND_FIELD_ID);
            assertEquals(new BigDecimal("7"), new BigDecimal(result.getValue()));
            verify(twinService).getTwinFieldValue(dbTwin, fieldEntity);
        }

        @Test
        void fill_update_minuendFromDb_clonesBeforeWrite_keepsCachedDbValue() throws Exception {
            var dbTwin = Mockito.mock(TwinEntity.class);
            var output = updateOperation(dbTwin);
            var factoryItem = new FactoryItem().setOutput(output);
            var subtrahend = new FieldValueText(field(SUBTRAHEND_FIELD_ID)).setValue("3");
            var fieldEntity = field(MINUEND_FIELD_ID);
            var cachedDbValue = new FieldValueText(fieldEntity).setValue("10"); // as if from fieldValuesKit
            when(twinClassFieldService.findEntitySafe(MINUEND_FIELD_ID)).thenReturn(fieldEntity);
            when(fieldLookupers.getNearestByType(FieldLookupers.Type.fromItemOutputFieldsAndDbTwinFields)).thenReturn(dbTwinLookuper);
            when(twinService.getTwinFieldValue(dbTwin, fieldEntity)).thenReturn(cachedDbValue);

            filler.fill(propsWithMinuendLookuper("fromItemOutputFieldsAndDbTwinFields"), factoryItem, null, subtrahend);

            var result = (FieldValueText) factoryItem.getOutput().getField(MINUEND_FIELD_ID);
            assertEquals(new BigDecimal("7"), new BigDecimal(result.getValue()));
            assertEquals("10", cachedDbValue.getValue()); // kit entry must stay for dropUnchangedFields
            assertNotSame(cachedDbValue, result);
        }

        @Test
        void fill_update_minuendLookuperIndependentOfFieldLookuper() throws Exception {
            var dbTwin = Mockito.mock(TwinEntity.class);
            var output = updateOperation(dbTwin);
            var factoryItem = new FactoryItem().setOutput(output);
            var subtrahend = new FieldValueText(field(SUBTRAHEND_FIELD_ID)).setValue("3");
            var fieldEntity = field(MINUEND_FIELD_ID);
            when(twinClassFieldService.findEntitySafe(MINUEND_FIELD_ID)).thenReturn(fieldEntity);
            when(fieldLookupers.getNearestByType(FieldLookupers.Type.fromItemOutputFieldsAndDbTwinFields)).thenReturn(dbTwinLookuper);
            when(twinService.getTwinFieldValue(dbTwin, fieldEntity)).thenReturn(new FieldValueText(fieldEntity).setValue("10"));
            var p = propsWithMinuendLookuper("fromItemOutputFieldsAndDbTwinFields");
            p.setProperty("fieldLookuper", "fromItemOutputUncommitedFields"); // must not affect the minuend branch

            filler.fill(p, factoryItem, null, subtrahend);

            var result = (FieldValueText) factoryItem.getOutput().getField(MINUEND_FIELD_ID);
            assertEquals(new BigDecimal("7"), new BigDecimal(result.getValue()));
        }

        @Test
        void fill_update_minuendUndetectableWithOperationOnlyLookuper() throws Exception {
            var output = updateOperation(Mockito.mock(TwinEntity.class));
            var factoryItem = new FactoryItem().setOutput(output);
            var subtrahend = new FieldValueText(field(SUBTRAHEND_FIELD_ID)).setValue("3");
            var fieldEntity = field(MINUEND_FIELD_ID);
            when(twinClassFieldService.findEntitySafe(MINUEND_FIELD_ID)).thenReturn(fieldEntity);
            when(fieldLookupers.getNearestByType(FieldLookupers.Type.fromItemOutputUncommitedFields)).thenReturn(uncommitedLookuper);

            var ex = assertThrows(ServiceException.class,
                    () -> filler.fill(propsWithMinuendLookuper("fromItemOutputUncommitedFields"), factoryItem, null, subtrahend));
            assertTrue(ex.getMessage().contains("can not be detected")); // why the default matters: 393.06-as-written would hit this
        }
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        var field = findField(target.getClass(), fieldName); // fields live in the abstract bases (FieldLookuper / Filler)
        field.setAccessible(true);
        field.set(target, value);
    }

    private Field findField(Class<?> clazz, String fieldName) {
        while (clazz != null) {
            try {
                return clazz.getDeclaredField(fieldName);
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            }
        }
        throw new RuntimeException("Field not found: " + fieldName);
    }
}
