package org.twins.core.unit.featurer.factory.lookuper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.factory.FactoryItem;
import org.twins.core.domain.twinoperation.TwinUpdate;
import org.twins.core.enums.status.StatusType;
import org.twins.core.featurer.factory.lookuper.FieldLookuperFromItemOutputFieldsAndDbTwinFields;
import org.twins.core.featurer.fieldtyper.value.FieldValueText;
import org.twins.core.service.twin.TwinService;

import java.lang.reflect.Field;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Contract: filled operation fields first, then the persisted twin's db fields via
 * {@link TwinUpdate#getDbTwinEntity()} — the REST-update stub (update entity) is never
 * wrapped, so the shared field rows' owner back-reference stays on the loaded twin
 * (doc backlog/152 §4).
 */
class FieldLookuperFromItemOutputFieldsAndDbTwinFieldsTest extends BaseUnitTest {

    @Mock
    private TwinService twinService;

    @Mock
    private TwinEntity dbTwin;

    private FieldLookuperFromItemOutputFieldsAndDbTwinFields lookuper;

    @BeforeEach
    void setUp() throws Exception {
        lookuper = new FieldLookuperFromItemOutputFieldsAndDbTwinFields();
        setField(lookuper, "twinService", twinService);
    }

    private FactoryItem item(TwinUpdate output) {
        return new FactoryItem().setOutput(output);
    }

    private TwinUpdate update(TwinEntity updateEntity) {
        TwinUpdate update = new TwinUpdate();
        update.setTwinEntity(updateEntity);
        update.setDbTwinEntity(dbTwin); // mock: isSketch() defaults to false
        return update;
    }

    @Test
    void readsDbFallbackThroughPersistedTwin_notThroughUpdateStub() throws Exception {
        var field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        var stub = new TwinEntity().setId(UUID.randomUUID()); // REST-update stub: id only
        var item = item(update(stub));
        var expected = new FieldValueText(field).setValue("7");

        when(twinService.getTwinFieldValue(dbTwin, field)).thenReturn(expected);

        var value = lookuper.lookupFieldValueOrNull(item, field);

        assertSame(expected, value);
        verify(twinService).getTwinFieldValue(dbTwin, field);
        verify(twinService, never()).getTwinFieldValue(same(stub), any(TwinClassFieldEntity.class));
    }

    @Test
    void operationValueWins_overDbRead() throws Exception {
        var field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        var update = update(new TwinEntity().setId(UUID.randomUUID()));
        var operationValue = new FieldValueText(field).setValue("+3");
        update.addField(operationValue);
        var item = item(update);

        var value = lookuper.lookupFieldValueOrNull(item, field);

        assertSame(operationValue, value);
        verify(twinService, never()).getTwinFieldValue(dbTwin, field);
    }

    @Test
    void emptyOperationValue_fallsThroughToDb() throws Exception {
        var field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        var update = update(new TwinEntity().setId(UUID.randomUUID()));
        update.addField(new FieldValueText(field)); // present but empty — not filled
        var item = item(update);
        var expected = new FieldValueText(field).setValue("7");

        when(twinService.getTwinFieldValue(dbTwin, field)).thenReturn(expected);

        assertSame(expected, lookuper.lookupFieldValueOrNull(item, field));
    }

    @Test
    void twinUpdateWithoutDbTwin_returnsNull_neverReadsStub() throws Exception {
        var field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        var stub = new TwinEntity()
                .setId(UUID.randomUUID())
                .setTwinStatus(new TwinStatusEntity().setType(StatusType.BASIC));
        var update = new TwinUpdate();
        update.setTwinEntity(stub);
        // no setDbTwinEntity — getTwin() is null; must not fall back to stub

        assertNull(lookuper.lookupFieldValueOrNull(item(update), field));
        verify(twinService, never()).getTwinFieldValue(any(TwinEntity.class), any(TwinClassFieldEntity.class));
    }

    @Test
    void missingEverywhere_returnsNull() throws Exception {
        var field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        var item = item(update(new TwinEntity().setId(UUID.randomUUID())));

        when(twinService.getTwinFieldValue(dbTwin, field)).thenReturn(null);

        assertNull(lookuper.lookupFieldValueOrNull(item, field));
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        var field = findField(target.getClass(), fieldName); // the field lives in the abstract FieldLookuper, not the concrete class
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
