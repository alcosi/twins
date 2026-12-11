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
import org.twins.core.featurer.factory.filler.FillerFieldMathSumFromContextField;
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

class FillerFieldMathSumFromContextFieldTest extends BaseUnitTest {

    @Mock
    private TwinService twinService;

    @Mock
    private TwinClassFieldService twinClassFieldService;

    private FillerFieldMathSumFromContextField filler;

    private static final UUID ADDEND_FIELD_ID = UUID.randomUUID(); // from context
    private static final UUID AUGEND_FIELD_ID = UUID.randomUUID(); // from output

    @BeforeEach
    void setUp() {
        // Math fillers use constructor injection (@RequiredArgsConstructor with final TwinService).
        filler = new FillerFieldMathSumFromContextField(twinService, twinClassFieldService);
    }

    private Properties props(boolean allowNegative) {
        var p = new Properties();
        p.setProperty("addendTwinClassFieldId", ADDEND_FIELD_ID.toString());
        p.setProperty("augendTwinClassFieldId", AUGEND_FIELD_ID.toString());
        p.setProperty("allowNegativeResult", Boolean.toString(allowNegative));
        return p;
    }

    private FactoryItem buildFactoryItem(FieldValueText augendOnOutput) {
        var twinClass = new TwinClassEntity().setId(UUID.randomUUID());
        var twin = new TwinEntity().setTwinClass(twinClass);
        var output = new TwinCreate();
        output.setTwinEntity(twin);
        if (augendOnOutput != null) {
            output.addField(augendOnOutput);
        }
        return new FactoryItem().setOutput(output);
    }

    private TwinClassFieldEntity field(UUID id) {
        return new TwinClassFieldEntity().setId(id).setTwinClassId(UUID.randomUUID());
    }

    @Nested
    class Fill {

        @Test
        void fill_sumsContextAddendWithOutputAugend_writesToOutput() throws ServiceException {
            // NAME promises: SUM = OUTPUT's augend + CONTEXT's addend, written into the AUGEND field on output.
            var augend = new FieldValueText(field(AUGEND_FIELD_ID)).setValue("10");
            var factoryItem = buildFactoryItem(augend);
            var addend = new FieldValueText(field(ADDEND_FIELD_ID)).setValue("5");

            filler.fill(props(false), factoryItem, null, addend);

            FieldValueText result = (FieldValueText) factoryItem.getOutput().getField(AUGEND_FIELD_ID);
            assertEquals(new BigDecimal("15"), new BigDecimal(result.getValue()));
        }

        @Test
        void fill_negativeSumNotAllowed_throwsStepError() throws ServiceException {
            var augend = new FieldValueText(field(AUGEND_FIELD_ID)).setValue("-10");
            var factoryItem = buildFactoryItem(augend);
            var addend = new FieldValueText(field(ADDEND_FIELD_ID)).setValue("5");

            var ex = assertThrows(ServiceException.class,
                    () -> filler.fill(props(false), factoryItem, null, addend));
            assertEquals(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR.getCode(), ex.getErrorCode());
        }

        @Test
        void fill_negativeSumAllowed_writesNegativeResult() throws ServiceException {
            var augend = new FieldValueText(field(AUGEND_FIELD_ID)).setValue("-10");
            var factoryItem = buildFactoryItem(augend);
            var addend = new FieldValueText(field(ADDEND_FIELD_ID)).setValue("5");

            filler.fill(props(true), factoryItem, null, addend);

            FieldValueText result = (FieldValueText) factoryItem.getOutput().getField(AUGEND_FIELD_ID);
            assertEquals(new BigDecimal("-5"), new BigDecimal(result.getValue()));
        }

        @Test
        void fill_addendNotTextField_throwsStepError() throws ServiceException {
            // NAME + contract: both operands must be text-representable numbers.
            var augend = new FieldValueText(field(AUGEND_FIELD_ID)).setValue("10");
            var factoryItem = buildFactoryItem(augend);
            var nonText = new org.twins.core.featurer.fieldtyper.value.FieldValueUser(field(ADDEND_FIELD_ID));

            var ex = assertThrows(ServiceException.class,
                    () -> filler.fill(props(false), factoryItem, null, nonText));
            assertEquals(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR.getCode(), ex.getErrorCode());
        }

        @Test
        void fill_augendMissingOnCreate_throwsStepError() throws ServiceException {
            // On TwinCreate, missing augend on output is an error (cannot sum against unknown value).
            var factoryItem = buildFactoryItem(null);
            var addend = new FieldValueText(field(ADDEND_FIELD_ID)).setValue("5");

            var ex = assertThrows(ServiceException.class,
                    () -> filler.fill(props(false), factoryItem, null, addend));
            assertEquals(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR.getCode(), ex.getErrorCode());
        }

        @Test
        void fill_augendNotTextField_throwsStepError() throws ServiceException {
            // Augend present on output but is not a FieldValueText -> FACTORY_PIPELINE_STEP_ERROR.
            // FieldValueText is the only currently-supported concrete type; place a non-text FieldValue in output.
            var nonTextAugend = new org.twins.core.featurer.fieldtyper.value.FieldValueUser(field(AUGEND_FIELD_ID));
            var factoryItem = buildFactoryItem(null);
            factoryItem.getOutput().addField(nonTextAugend);
            var addend = new FieldValueText(field(ADDEND_FIELD_ID)).setValue("5");

            var ex = assertThrows(ServiceException.class,
                    () -> filler.fill(props(false), factoryItem, null, addend));
            assertEquals(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR.getCode(), ex.getErrorCode());
        }
    }

    /**
     * Twin-update path: the augend current value resolves through augendLookuper — its own param,
     * independent of the addend's fieldLookuper (doc backlog/152 §4; FeaturerService default merge
     * = fromItemOutputFieldsAndDbTwinFields).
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

        private Properties propsWithAugendLookuper(String augendLookuper) {
            var p = props(false);
            p.setProperty("augendLookuper", augendLookuper);
            return p;
        }

        private TwinUpdate updateOperation(TwinEntity dbTwin) {
            var update = new TwinUpdate();
            update.setTwinEntity(new TwinEntity().setId(UUID.randomUUID())); // REST-update stub: id only
            update.setDbTwinEntity(dbTwin);
            return update;
        }

        @Test
        void fill_update_augendFromOperationWins_dbNotRead() throws Exception {
            var dbTwin = Mockito.mock(TwinEntity.class);
            var output = updateOperation(dbTwin);
            output.addField(new FieldValueText(field(AUGEND_FIELD_ID)).setValue("4"));
            var factoryItem = new FactoryItem().setOutput(output);
            var addend = new FieldValueText(field(ADDEND_FIELD_ID)).setValue("3");
            var fieldEntity = field(AUGEND_FIELD_ID);
            when(twinClassFieldService.findEntitySafe(AUGEND_FIELD_ID)).thenReturn(fieldEntity);
            when(fieldLookupers.getNearestByType(FieldLookupers.Type.fromItemOutputFieldsAndDbTwinFields)).thenReturn(dbTwinLookuper);

            filler.fill(propsWithAugendLookuper("fromItemOutputFieldsAndDbTwinFields"), factoryItem, null, addend);

            var result = (FieldValueText) factoryItem.getOutput().getField(AUGEND_FIELD_ID);
            assertEquals(new BigDecimal("7"), new BigDecimal(result.getValue()));
            verify(twinService, never()).getTwinFieldValue(any(TwinEntity.class), any(TwinClassFieldEntity.class));
        }

        @Test
        void fill_update_augendFallsBackToDbTwin_notUpdateStub() throws Exception {
            var dbTwin = Mockito.mock(TwinEntity.class);
            var output = updateOperation(dbTwin); // no augend in the operation
            var factoryItem = new FactoryItem().setOutput(output);
            var addend = new FieldValueText(field(ADDEND_FIELD_ID)).setValue("3");
            var fieldEntity = field(AUGEND_FIELD_ID);
            when(twinClassFieldService.findEntitySafe(AUGEND_FIELD_ID)).thenReturn(fieldEntity);
            when(fieldLookupers.getNearestByType(FieldLookupers.Type.fromItemOutputFieldsAndDbTwinFields)).thenReturn(dbTwinLookuper);
            when(twinService.getTwinFieldValue(dbTwin, fieldEntity)).thenReturn(new FieldValueText(fieldEntity).setValue("4"));

            filler.fill(propsWithAugendLookuper("fromItemOutputFieldsAndDbTwinFields"), factoryItem, null, addend);

            var result = (FieldValueText) factoryItem.getOutput().getField(AUGEND_FIELD_ID);
            assertEquals(new BigDecimal("7"), new BigDecimal(result.getValue()));
            verify(twinService).getTwinFieldValue(dbTwin, fieldEntity);
        }

        @Test
        void fill_update_augendFromDb_clonesBeforeWrite_keepsCachedDbValue() throws Exception {
            var dbTwin = Mockito.mock(TwinEntity.class);
            var output = updateOperation(dbTwin);
            var factoryItem = new FactoryItem().setOutput(output);
            var addend = new FieldValueText(field(ADDEND_FIELD_ID)).setValue("3");
            var fieldEntity = field(AUGEND_FIELD_ID);
            var cachedDbValue = new FieldValueText(fieldEntity).setValue("4"); // as if from fieldValuesKit
            when(twinClassFieldService.findEntitySafe(AUGEND_FIELD_ID)).thenReturn(fieldEntity);
            when(fieldLookupers.getNearestByType(FieldLookupers.Type.fromItemOutputFieldsAndDbTwinFields)).thenReturn(dbTwinLookuper);
            when(twinService.getTwinFieldValue(dbTwin, fieldEntity)).thenReturn(cachedDbValue);

            filler.fill(propsWithAugendLookuper("fromItemOutputFieldsAndDbTwinFields"), factoryItem, null, addend);

            var result = (FieldValueText) factoryItem.getOutput().getField(AUGEND_FIELD_ID);
            assertEquals(new BigDecimal("7"), new BigDecimal(result.getValue()));
            assertEquals("4", cachedDbValue.getValue()); // kit entry must stay for dropUnchangedFields
            assertNotSame(cachedDbValue, result);
        }

        @Test
        void fill_update_augendLookuperIndependentOfFieldLookuper() throws Exception {
            var dbTwin = Mockito.mock(TwinEntity.class);
            var output = updateOperation(dbTwin);
            var factoryItem = new FactoryItem().setOutput(output);
            var addend = new FieldValueText(field(ADDEND_FIELD_ID)).setValue("3");
            var fieldEntity = field(AUGEND_FIELD_ID);
            when(twinClassFieldService.findEntitySafe(AUGEND_FIELD_ID)).thenReturn(fieldEntity);
            when(fieldLookupers.getNearestByType(FieldLookupers.Type.fromItemOutputFieldsAndDbTwinFields)).thenReturn(dbTwinLookuper);
            when(twinService.getTwinFieldValue(dbTwin, fieldEntity)).thenReturn(new FieldValueText(fieldEntity).setValue("4"));
            var p = propsWithAugendLookuper("fromItemOutputFieldsAndDbTwinFields");
            p.setProperty("fieldLookuper", "fromItemOutputUncommitedFields"); // must not affect the augend branch

            filler.fill(p, factoryItem, null, addend);

            var result = (FieldValueText) factoryItem.getOutput().getField(AUGEND_FIELD_ID);
            assertEquals(new BigDecimal("7"), new BigDecimal(result.getValue()));
        }

        @Test
        void fill_update_augendUndetectableWithOperationOnlyLookuper() throws Exception {
            var output = updateOperation(Mockito.mock(TwinEntity.class));
            var factoryItem = new FactoryItem().setOutput(output);
            var addend = new FieldValueText(field(ADDEND_FIELD_ID)).setValue("3");
            var fieldEntity = field(AUGEND_FIELD_ID);
            when(twinClassFieldService.findEntitySafe(AUGEND_FIELD_ID)).thenReturn(fieldEntity);
            when(fieldLookupers.getNearestByType(FieldLookupers.Type.fromItemOutputUncommitedFields)).thenReturn(uncommitedLookuper);

            var ex = assertThrows(ServiceException.class,
                    () -> filler.fill(propsWithAugendLookuper("fromItemOutputUncommitedFields"), factoryItem, null, addend));
            assertTrue(ex.getMessage().contains("can not be detected"));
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
