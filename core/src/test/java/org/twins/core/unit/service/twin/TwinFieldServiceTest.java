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
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseFlavorField;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseStatusField;
import org.twins.core.featurer.fieldtyper.FieldTyperBaseUserField;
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
 * base and dynamic fields); getFieldValue is the single read point: base fields delegate to the
 * typer's groupValue (an attached entity wins over the bare id, an id-only key becomes a reference
 * for bulk materialization), dynamic fields come from twin.fieldValuesKit, and an absent value comes
 * back as an undefined value of the field's type, never null.
 */
class TwinFieldServiceTest extends BaseUnitTest {

    @Mock
    private TwinService twinService;

    @Mock
    private FeaturerService featurerService;

    @InjectMocks
    private TwinFieldService twinFieldService;

    @Test
    void bareBaseFieldIdBecomesAnIdOnlyReference() throws Exception {
        UUID assigneeId = UUID.randomUUID();
        TwinClassFieldEntity field = userField(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID()).setAssignerUserId(assigneeId);

        FieldValueReferenceSingle value = assertInstanceOf(FieldValueReferenceSingle.class, twinFieldService.getFieldValue(twin, field));
        assertEquals(FieldValueUserSingle.class, value.getValueType());
        assertEquals(assigneeId, value.getId());
        // the id itself is the scalar key
        assertEquals(assigneeId, value.getScalarValue());
    }

    @Test
    void entityAttachedToTheTwinBecomesTheConcreteValueAtOnce() throws Exception {
        UUID userId = UUID.randomUUID();
        UserEntity assigner = new UserEntity().setId(userId).setName("Ann");
        TwinEntity twin = new TwinEntity()
                .setId(UUID.randomUUID())
                .setAssignerUserId(userId)
                .setAssignerUser(assigner);

        // the concrete value arrives directly: no reference in between, nothing to materialize
        FieldValueUserSingle value = assertInstanceOf(FieldValueUserSingle.class,
                twinFieldService.getFieldValue(twin, userField(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID)));
        assertEquals(assigner, value.getValue());

        // an EAGER association works the same way as a filled transient
        TwinClassFieldEntity statusField = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.STATUS_ID).setFieldTyperFeaturerId(1324);
        when(featurerService.getFeaturer(1324, FieldTyper.class)).thenReturn(new FieldTyperBaseStatusField());
        TwinStatusEntity status = new TwinStatusEntity().setId(UUID.randomUUID());
        twin.setTwinStatus(status);
        FieldValueStatus statusValue = assertInstanceOf(FieldValueStatus.class, twinFieldService.getFieldValue(twin, statusField));
        assertEquals(status, statusValue.getValue());
    }

    @Test
    void missingBaseKeyComesBackAsTypedEmpty() throws Exception {
        FieldValueUserSingle value = assertInstanceOf(FieldValueUserSingle.class, twinFieldService.getFieldValue(
                new TwinEntity().setId(UUID.randomUUID()),
                userField(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID)));
        assertNull(value.getValue());
        assertNull(value.getScalarValue());
    }

    @Test
    void flavorWithoutAnAttachedOptionStaysAReference() throws Exception {
        UUID optionId = UUID.randomUUID();
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.FLAVOR_ID).setFieldTyperFeaturerId(1359);
        when(featurerService.getFeaturer(1359, FieldTyper.class)).thenReturn(new FieldTyperBaseFlavorField());
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID()).setFlavorDataListOptionId(optionId);

        FieldValueReferenceSingle value = assertInstanceOf(FieldValueReferenceSingle.class, twinFieldService.getFieldValue(twin, field));
        assertEquals(FieldValueSelectSingle.class, value.getValueType());
        assertEquals(optionId, value.getId());
    }

    @Test
    void nonGroupableBaseFieldIsRejectedByTheTyper() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.NAME).setFieldTyperFeaturerId(1321);
        FieldTyper typer = mock(FieldTyper.class);
        // the default FieldTyper.groupValue throws: a typer that does not opt into grouping cannot group
        when(typer.groupValue(any(TwinEntity.class), any(TwinClassFieldEntity.class))).thenCallRealMethod();
        when(featurerService.getFeaturer(1321, FieldTyper.class)).thenReturn(typer);

        ServiceException exception = assertThrows(ServiceException.class,
                () -> twinFieldService.getFieldValue(new TwinEntity().setId(UUID.randomUUID()), field));
        assertEquals(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT.getCode(), exception.getErrorCode());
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
        TwinClassFieldEntity field = twinStorageField(SystemIds.TwinClassField.Base.ALIASES);
        ServiceException exception = assertThrows(ServiceException.class, () -> twinFieldService.checkGroupable(field));
        assertEquals(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT.getCode(), exception.getErrorCode());
    }

    @Test
    void kitBackedSystemFieldsReadThroughTheTyper() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.TAGS).setFieldTyperFeaturerId(1330);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        FieldValueSelect select = new FieldValueSelect(field);
        FieldTyper typer = mock(FieldTyper.class);
        // the tag options come from the typer (twinTagKit -> FieldValueSelect), not from the kit
        when(typer.groupValue(twin, field)).thenReturn(select);
        when(featurerService.getFeaturer(1330, FieldTyper.class)).thenReturn(typer);

        assertEquals(select, twinFieldService.getFieldValue(twin, field));
    }

    @Test
    void baseFieldValueIsCachedOnTheTwin() throws Exception {
        UUID assigneeId = UUID.randomUUID();
        TwinClassFieldEntity field = userField(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID()).setAssignerUserId(assigneeId);

        FieldValue first = twinFieldService.getFieldValue(twin, field);

        assertSame(first, twinFieldService.getFieldValue(twin, field));
        assertSame(first, twin.getBaseFieldValuesKit().get(field.getId()));
    }

    @Test
    void kitBackedValueIsCachedAndComputedOnlyOnce() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.TAGS).setFieldTyperFeaturerId(1330);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        FieldValueSelect select = new FieldValueSelect(field);
        FieldTyper typer = mock(FieldTyper.class);
        when(typer.groupValue(twin, field)).thenReturn(select);
        when(featurerService.getFeaturer(1330, FieldTyper.class)).thenReturn(typer);

        assertSame(select, twinFieldService.getFieldValue(twin, field));
        assertSame(select, twinFieldService.getFieldValue(twin, field));
        verify(typer, times(1)).groupValue(any(TwinEntity.class), any(TwinClassFieldEntity.class));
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
    void absentDynamicValueComesBackAsTypedEmpty() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        when(twinService.createFieldValue(any(TwinClassFieldEntity.class))).thenReturn(new FieldValueText(field));

        FieldValueText value = assertInstanceOf(FieldValueText.class,
                twinFieldService.getFieldValue(new TwinEntity().setId(UUID.randomUUID()), field));
        assertNull(value.getScalarValue());
    }

    /** A base user field row with its real typer (1322), so groupValue runs for real. */
    private TwinClassFieldEntity userField(UUID fieldId) throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(fieldId).setFieldTyperFeaturerId(1322);
        when(featurerService.getFeaturer(1322, FieldTyper.class)).thenReturn(new FieldTyperBaseUserField());
        return field;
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
