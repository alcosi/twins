package org.twins.core.unit.service.twin;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.featurer.FeaturerService;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.specifications.GroupExpressionProvider;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.TwinField;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseStatusField;
import org.twins.core.featurer.fieldtyper.FieldTyperTextField;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorage;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageMarker;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageTag;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageTwin;
import org.twins.core.featurer.fieldtyper.value.*;
import org.twins.core.service.twin.TwinFieldService;
import org.twins.core.service.twin.TwinMarkerService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twin.TwinTagService;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit contract of TwinFieldService — the field access behind twin grouping. checkGroupable is the
 * pre-search gate (the field typer's storage must provide a group expression — one uniform rule for
 * base and dynamic fields); getFieldValue is the single read point: a base field delegates to the
 * typer's deserializeValue over the wrapped TwinField (the typer loads the twin relation on demand —
 * a no-op when the caller bulk-preloaded it) and caches the value on the twin, dynamic fields come
 * from twin.fieldValuesKit when the canonical store is loaded and otherwise from the typer's
 * deserializeValue over the storage slice bulk-filled by TwinService.loadFields, and an absent value
 * comes back as an undefined value of the field's type, never null. setFieldValue is the write
 * counterpart and goes to the field's typer: its default keeps a dynamic field value in the twin's
 * field values kit (created on demand) and rejects a base field value — a base field typer that
 * supports the write overrides it.
 */
class TwinFieldServiceTest extends BaseUnitTest {

    @Mock
    private TwinService twinService;

    @Mock
    private FeaturerService featurerService;

    @InjectMocks
    private TwinFieldService twinFieldService;

    @Test
    void baseFieldDelegatesToTheTyperDeserialize() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID).setFieldTyperFeaturerId(1322);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID()).setAssignerUserId(UUID.randomUUID());
        TwinField wrapped = new TwinField(twin, field);
        FieldValueUserSingle value = new FieldValueUserSingle(field).setValue(new UserEntity().setId(twin.getAssignerUserId()));
        FieldTyper typer = mock(FieldTyper.class);
        when(twinService.wrapField(twin, field)).thenReturn(wrapped);
        when(featurerService.getFeaturer(1322, FieldTyper.class)).thenReturn(typer);
        when(typer.deserializeValue(wrapped)).thenReturn(value);

        // the typer's value comes back as-is: no reference in between, nothing to materialize
        assertSame(value, twinFieldService.getFieldValue(twin, field));
        verify(typer).deserializeValue(wrapped);
    }

    @Test
    void missingBaseValueComesBackAsTheTypersTypedEmpty() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID).setFieldTyperFeaturerId(1322);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        FieldTyper typer = mock(FieldTyper.class);
        when(twinService.wrapField(twin, field)).thenReturn(new TwinField(twin, field));
        when(featurerService.getFeaturer(1322, FieldTyper.class)).thenReturn(typer);
        // the typer answers an undefined value of the field's type, never null
        when(typer.deserializeValue(any(TwinField.class))).thenReturn(new FieldValueUserSingle(field));

        FieldValueUserSingle value = assertInstanceOf(FieldValueUserSingle.class, twinFieldService.getFieldValue(twin, field));
        assertNull(value.getValue());
        assertNull(value.getScalarValue());
    }

    @Test
    void groupableBaseFieldsPassTheCheck() throws Exception {
        assertDoesNotThrow(() -> twinFieldService.checkGroupable(twinStorageField(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID)));
        assertDoesNotThrow(() -> twinFieldService.checkGroupable(twinStorageField(SystemIds.TwinClassField.Base.STATUS_ID)));
    }

    @Test
    void tagsAndMarkersAreGroupableKitFields() throws Exception {
        TwinClassFieldEntity tags = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.TAGS).setFieldTyperFeaturerId(1330);
        FieldTyper tagTyper = mock(FieldTyper.class);
        when(tagTyper.getStorage(tags)).thenReturn(new TwinFieldStorageTag(mock(TwinTagService.class)));
        when(featurerService.getFeaturer(1330, FieldTyper.class)).thenReturn(tagTyper);
        TwinClassFieldEntity markers = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.MARKERS).setFieldTyperFeaturerId(1331);
        FieldTyper markerTyper = mock(FieldTyper.class);
        when(markerTyper.getStorage(markers)).thenReturn(new TwinFieldStorageMarker(mock(TwinMarkerService.class)));
        when(featurerService.getFeaturer(1331, FieldTyper.class)).thenReturn(markerTyper);

        assertDoesNotThrow(() -> twinFieldService.checkGroupable(tags));
        assertDoesNotThrow(() -> twinFieldService.checkGroupable(markers));
    }

    @Test
    void aliasSystemFieldIsNotGroupable() throws Exception {
        TwinClassFieldEntity field = twinStorageField(SystemIds.TwinClassField.Base.MAIN_ALIAS);
        ServiceException exception = assertThrows(ServiceException.class, () -> twinFieldService.checkGroupable(field));
        assertEquals(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT.getCode(), exception.getErrorCode());
    }

    @Test
    void kitBackedSystemFieldsReadThroughTheTyper() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.TAGS).setFieldTyperFeaturerId(1330);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        FieldValueSelect select = new FieldValueSelect(field);
        FieldTyper typer = mock(FieldTyper.class);
        // the tag options come from the typer (twinTagKit -> FieldValueSelect), not from fieldValuesKit
        when(twinService.wrapField(twin, field)).thenReturn(new TwinField(twin, field));
        when(typer.deserializeValue(any(TwinField.class))).thenReturn(select);
        when(featurerService.getFeaturer(1330, FieldTyper.class)).thenReturn(typer);

        assertSame(select, twinFieldService.getFieldValue(twin, field));
    }

    @Test
    void baseFieldValueIsCachedOnTheTwin() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID).setFieldTyperFeaturerId(1322);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID()).setAssignerUserId(UUID.randomUUID());
        FieldValueUserSingle value = new FieldValueUserSingle(field).setValue(new UserEntity().setId(twin.getAssignerUserId()));
        FieldTyper typer = mock(FieldTyper.class);
        when(twinService.wrapField(twin, field)).thenReturn(new TwinField(twin, field));
        when(featurerService.getFeaturer(1322, FieldTyper.class)).thenReturn(typer);
        when(typer.deserializeValue(any(TwinField.class))).thenReturn(value);

        FieldValue first = twinFieldService.getFieldValue(twin, field);

        assertSame(first, twinFieldService.getFieldValue(twin, field));
        assertSame(first, twin.getBaseFieldValuesKit().get(field.getId()));
        verify(typer, times(1)).deserializeValue(any(TwinField.class));
    }

    @Test
    void kitBackedValueIsCachedAndComputedOnlyOnce() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.TAGS).setFieldTyperFeaturerId(1330);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        FieldValueSelect select = new FieldValueSelect(field);
        FieldTyper typer = mock(FieldTyper.class);
        when(twinService.wrapField(twin, field)).thenReturn(new TwinField(twin, field));
        when(typer.deserializeValue(any(TwinField.class))).thenReturn(select);
        when(featurerService.getFeaturer(1330, FieldTyper.class)).thenReturn(typer);

        assertSame(select, twinFieldService.getFieldValue(twin, field));
        assertSame(select, twinFieldService.getFieldValue(twin, field));
        verify(typer, times(1)).deserializeValue(any(TwinField.class));
    }

    @Test
    void dynamicFieldWithAGroupExpressionIsGroupable() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID()).setFieldTyperFeaturerId(1310);
        FieldTyper typer = mock(FieldTyper.class);
        TwinFieldStorage storage = mock(TwinFieldStorage.class);
        when(storage.countGroup(field)).thenReturn(mock(GroupExpressionProvider.class));
        when(typer.getStorage(field)).thenReturn(storage);
        when(featurerService.getFeaturer(1310, FieldTyper.class)).thenReturn(typer);

        assertDoesNotThrow(() -> twinFieldService.checkGroupable(field));
    }

    @Test
    void dynamicFieldWithoutAGroupExpressionIsNotGroupable() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID()).setFieldTyperFeaturerId(1310);
        FieldTyper typer = mock(FieldTyper.class);
        // a storage without a group expression (countGroup == null) is not a group dimension
        when(typer.getStorage(field)).thenReturn(mock(TwinFieldStorage.class));
        when(featurerService.getFeaturer(1310, FieldTyper.class)).thenReturn(typer);

        ServiceException exception = assertThrows(ServiceException.class, () -> twinFieldService.checkGroupable(field));
        assertEquals(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT.getCode(), exception.getErrorCode());
    }

    @Test
    void dynamicFieldReadsTheKit() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        twin.setFieldValuesKit(new Kit<>(FieldValue::getTwinClassFieldId));
        FieldValueText text = new FieldValueText(field).setValue("some value");
        twin.getFieldValuesKit().add(text);

        assertEquals(text, twinFieldService.getFieldValue(twin, field));
    }

    @Test
    void absentDynamicValueComesBackAsTypedEmptyWhenTheKitIsLoaded() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        twin.setFieldValuesKit(new Kit<>(FieldValue::getTwinClassFieldId));
        when(twinService.createFieldValue(any(TwinClassFieldEntity.class))).thenReturn(new FieldValueText(field));

        FieldValueText value = assertInstanceOf(FieldValueText.class,
                twinFieldService.getFieldValue(twin, field));
        assertNull(value.getScalarValue());
    }

    @Test
    void dynamicFieldDeserializesThroughTheTyperWhenNoFieldValuesKit() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID()).setFieldTyperFeaturerId(1310);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        FieldValueText text = new FieldValueText(field).setValue("some value");
        FieldTyper typer = mock(FieldTyper.class);
        // TwinService.loadFields filled only the field's own storage slice: the typer's
        // deserializeValue hands the value straight from it (its isLoaded guard stays quiet)
        when(twinService.wrapField(twin, field)).thenReturn(new TwinField(twin, field));
        when(featurerService.getFeaturer(1310, FieldTyper.class)).thenReturn(typer);
        when(typer.deserializeValue(any(TwinField.class))).thenReturn(text);

        assertSame(text, twinFieldService.getFieldValue(twin, field));
    }

    @Test
    void setFieldValueGoesToTheTyperOfTheField() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID()).setFieldTyperFeaturerId(1310);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        FieldValue value = new FieldValueText(field).setValue("some value");
        FieldTyper typer = mock(FieldTyper.class);
        when(featurerService.getFeaturer(1310, FieldTyper.class)).thenReturn(typer);

        twinFieldService.setFieldValue(twin, value);

        verify(typer).setFieldValue(twin, value);
    }

    @Test
    void dynamicFieldValueGoesToTheFieldValuesKitByTheTyper() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID()).setFieldTyperFeaturerId(1301);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        FieldValueText value = new FieldValueText(field).setValue("some value");
        // the real text typer: its default keeps a dynamic field value in the kit, created on demand
        when(featurerService.getFeaturer(1301, FieldTyper.class)).thenReturn(new FieldTyperTextField());

        twinFieldService.setFieldValue(twin, value);

        assertSame(value, twin.getFieldValuesKit().get(field.getId()));
    }

    @Test
    void dynamicFieldValuesAccumulateInTheSameFieldValuesKit() throws Exception {
        TwinClassFieldEntity first = new TwinClassFieldEntity().setId(UUID.randomUUID()).setFieldTyperFeaturerId(1301);
        TwinClassFieldEntity second = new TwinClassFieldEntity().setId(UUID.randomUUID()).setFieldTyperFeaturerId(1301);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        FieldValueText firstValue = new FieldValueText(first).setValue("first");
        FieldValueText secondValue = new FieldValueText(second).setValue("second");
        // the kit is created on demand only: a second value must not drop the first one
        when(featurerService.getFeaturer(1301, FieldTyper.class)).thenReturn(new FieldTyperTextField());

        twinFieldService.setFieldValue(twin, firstValue);
        twinFieldService.setFieldValue(twin, secondValue);

        assertSame(firstValue, twin.getFieldValuesKit().get(first.getId()));
        assertSame(secondValue, twin.getFieldValuesKit().get(second.getId()));
    }

    @Test
    void laterValueOfTheSameDynamicFieldReplacesTheEarlierOne() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID()).setFieldTyperFeaturerId(1301);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        FieldValueText firstValue = new FieldValueText(field).setValue("first");
        FieldValueText secondValue = new FieldValueText(field).setValue("second");
        // the real text typer: the kit is created on demand with REPLACE — the last write wins, as it does with base fields
        when(featurerService.getFeaturer(1301, FieldTyper.class)).thenReturn(new FieldTyperTextField());

        twinFieldService.setFieldValue(twin, firstValue);
        twinFieldService.setFieldValue(twin, secondValue);

        assertEquals(1, twin.getFieldValuesKit().getCollection().size());
        assertSame(secondValue, twin.getFieldValuesKit().get(field.getId()));
    }

    @Test
    void unwritableBaseFieldValueIsRejectedByTheTyper() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.STATUS_ID).setFieldTyperFeaturerId(1324);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        // the real status typer: no write of its own — a base field value never goes into the kit
        when(featurerService.getFeaturer(1324, FieldTyper.class)).thenReturn(new FieldTyperBaseStatusField());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> twinFieldService.setFieldValue(twin, new FieldValueStatus(field)));

        assertEquals(ErrorCodeTwins.CONFIGURATION_IS_INVALID.getCode(), exception.getErrorCode());
        assertNull(twin.getFieldValuesKit());
    }

    /** A base column field row whose typer resolves to TwinFieldStorageTwin (the metadata path). */
    private TwinClassFieldEntity twinStorageField(UUID fieldId) throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(fieldId).setFieldTyperFeaturerId(1321);
        FieldTyper typer = mock(FieldTyper.class);
        when(typer.getStorage(field)).thenReturn(new TwinFieldStorageTwin());
        when(featurerService.getFeaturer(1321, FieldTyper.class)).thenReturn(typer);
        return field;
    }
}
