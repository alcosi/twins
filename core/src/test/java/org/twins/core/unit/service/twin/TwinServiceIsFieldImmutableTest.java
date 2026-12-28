package org.twins.core.unit.service.twin;

import org.cambium.common.ValidationResult;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.action.TwinClassFieldPermissionEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.validator.TwinClassFieldActionValidatorRuleEntity;
import org.twins.core.enums.action.TwinAction;
import org.twins.core.enums.action.TwinClassFieldAction;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.twin.TwinActionService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldPermissionService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.core.service.twinvalidator.TwinValidatorSetService;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

/**
 * Covers loadFieldEditability + isFieldImmutable/checkFieldEditable — the single mechanism
 * behind both the fields api gates and the field-attachment write gate.
 * TWINS-992: rules and edit permissions resolve from the class-scoped kits on TwinClassEntity
 * (nearest class wins along the extends chain — populated here directly, the loaders are mocked),
 * the class-level EDIT gate blanket denies every field at once, and the base fields of the
 * owner-approved scope go through the same pipeline.
 */
class TwinServiceIsFieldImmutableTest extends BaseUnitTest {

    @Mock
    private TwinClassFieldService twinClassFieldService;
    @Mock
    private TwinClassFieldPermissionService twinClassFieldPermissionService;
    @Mock
    private PermissionService permissionService;
    @Mock
    private TwinValidatorSetService twinValidatorSetService;
    @Mock
    private TwinActionService twinActionService;

    @InjectMocks
    private TwinService twinService;

    private TwinEntity twin;
    private TwinClassEntity twinClass;
    private TwinClassFieldEntity field;

    @BeforeEach
    void setUp() throws Exception {
        field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        twinClass = new TwinClassEntity().setId(UUID.randomUUID());
        twinClass.setTwinClassFieldKit(new Kit<>(List.of(field), TwinClassFieldEntity::getId));
        // TWINS-992: both class kits are "loaded" (empty) so the mocked loaders keep them untouched
        twinClass.setFieldEditPermissionKit(new HashMap<>());
        twinClass.setFieldActionValidatorRules(new HashMap<>());
        twin = new TwinEntity()
                .setId(UUID.randomUUID())
                .setTwinClassId(twinClass.getId())
                .setTwinClass(twinClass)
                // class-level EDIT gate allowed — the blanket must leave the per-field computation on
                .setActions(EnumSet.allOf(TwinAction.class));

        doAnswer(invocation -> null).when(twinClassFieldService).loadTwinClassFields(anyCollection());
        org.mockito.Mockito.lenient().doAnswer(invocation -> null)
                .when(twinClassFieldPermissionService).loadClassFieldEditPermissions(anyCollection());
        org.mockito.Mockito.lenient().doAnswer(invocation -> null)
                .when(twinClassFieldService).loadFieldActionValidationRules(anyCollection());
        // no base-field rows in the mocked GLOBAL_ANCESTOR kit — the base loop stays silent unless a test
        // puts a base field in the scope explicitly
        org.mockito.Mockito.lenient().when(twinClassFieldService.getBaseFieldsInEditScope()).thenReturn(List.of());
        // lenient: the blanket test never reaches the per-field loop where isImmutable is consumed
        org.mockito.Mockito.lenient().when(twinClassFieldService.isImmutable(any())).thenReturn(false);
    }

    @Test
    void noPermissionNoRules_fieldIsMutable() throws Exception {
        assertFalse(twinService.isFieldImmutable(twin, field));
        assertDoesNotThrow(() -> twinService.checkFieldEditable(twin, field));
        verify(twinValidatorSetService, never()).isValid(anyCollection(), anyCollection());
    }

    @Test
    void immutableTyperField_immutable() throws Exception {
        when(twinClassFieldService.isImmutable(field)).thenReturn(true);

        assertTrue(twinService.isFieldImmutable(twin, field));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> twinService.checkFieldEditable(twin, field));

        assertEquals(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE.getCode(), ex.getErrorCode());
        verify(permissionService, never()).hasPermission(any(TwinEntity.class), any(UUID.class));
        verify(twinValidatorSetService, never()).isValid(anyCollection(), anyCollection());
    }

    @Test
    void missingEditPermission_immutable() throws Exception {
        UUID permissionId = UUID.randomUUID();
        twinClass.getFieldEditPermissionKit().put(field.getId(),
                new TwinClassFieldPermissionEntity().setEditPermissionId(permissionId));
        when(permissionService.hasPermission(twin, permissionId)).thenReturn(false);

        assertTrue(twinService.isFieldImmutable(twin, field));
        assertThrows(ServiceException.class, () -> twinService.checkFieldEditable(twin, field));
        verify(twinValidatorSetService, never()).isValid(anyCollection(), anyCollection());
    }

    @Test
    void nullPermissionRow_relaxesToMutable() throws Exception {
        // an explicit "no gate" row — a child class relaxing an ancestor restriction
        twinClass.getFieldEditPermissionKit().put(field.getId(),
                new TwinClassFieldPermissionEntity().setEditPermissionId(null));

        assertFalse(twinService.isFieldImmutable(twin, field));
        verify(permissionService, never()).hasPermission(any(TwinEntity.class), any(UUID.class));
    }

    @Test
    void activeEditRuleFails_immutable() throws Exception {
        TwinClassFieldActionValidatorRuleEntity rule = activeRule(TwinClassFieldAction.EDIT);
        twinClass.getFieldActionValidatorRules().put(field.getId(), rulesKit(rule));
        when(twinValidatorSetService.isValid(anyCollection(), anyCollection()))
                .thenReturn(Map.of(twin.getId(), new ValidationResult().setValid(false)));

        assertTrue(twinService.isFieldImmutable(twin, field));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> twinService.checkFieldEditable(twin, field));

        assertEquals(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE.getCode(), ex.getErrorCode());
    }

    @Test
    void activeEditRulePasses_mutable() throws Exception {
        TwinClassFieldActionValidatorRuleEntity rule = activeRule(TwinClassFieldAction.EDIT);
        twinClass.getFieldActionValidatorRules().put(field.getId(), rulesKit(rule));
        when(twinValidatorSetService.isValid(anyCollection(), anyCollection()))
                .thenReturn(Map.of(twin.getId(), new ValidationResult().setValid(true)));

        assertFalse(twinService.isFieldImmutable(twin, field));
        assertDoesNotThrow(() -> twinService.checkFieldEditable(twin, field));
    }

    @Test
    void inactiveRule_ignored() throws Exception {
        TwinClassFieldActionValidatorRuleEntity inactive = activeRule(TwinClassFieldAction.EDIT).setActive(false);
        twinClass.getFieldActionValidatorRules().put(field.getId(), rulesKit(inactive));

        assertFalse(twinService.isFieldImmutable(twin, field));
        verify(twinValidatorSetService, never()).isValid(anyCollection(), anyCollection());
    }

    @Test
    void createRuleIgnoredOnEdit() throws Exception {
        TwinClassFieldActionValidatorRuleEntity createRule = activeRule(TwinClassFieldAction.CREATE);
        twinClass.getFieldActionValidatorRules().put(field.getId(), rulesKit(createRule));

        assertFalse(twinService.isFieldImmutable(twin, field));
        verify(twinValidatorSetService, never()).isValid(anyCollection(), anyCollection());
    }

    @Test
    void classEditDenied_blanketDeniesEveryField() throws Exception {
        // the class-level EDIT gate stays the common gate: denied → every field (base and regular) is
        // non-editable, nothing is computed per field
        UUID permissionId = UUID.randomUUID();
        twinClass.getFieldEditPermissionKit().put(field.getId(),
                new TwinClassFieldPermissionEntity().setEditPermissionId(permissionId));
        // lenient on purpose: the per-field check WOULD pass if reached — the blanket must prevent exactly that
        org.mockito.Mockito.lenient().when(permissionService.hasPermission(twin, permissionId)).thenReturn(true);
        twin.getActions().remove(TwinAction.EDIT);

        assertTrue(twinService.isFieldImmutable(twin, field));
        verify(permissionService, never()).hasPermission(any(TwinEntity.class), any(UUID.class));
        verify(twinValidatorSetService, never()).isValid(anyCollection(), anyCollection());
    }

    @Test
    void baseFieldEditPermissionDenied_immutable() throws Exception {
        TwinClassFieldEntity baseField = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.NAME);
        when(twinClassFieldService.getBaseFieldsInEditScope()).thenReturn(List.of(baseField));
        UUID permissionId = UUID.randomUUID();
        twinClass.getFieldEditPermissionKit().put(baseField.getId(),
                new TwinClassFieldPermissionEntity().setEditPermissionId(permissionId));
        when(permissionService.hasPermission(twin, permissionId)).thenReturn(false);

        assertTrue(twinService.isFieldImmutable(twin, baseField));
        // the regular field is unaffected
        assertFalse(twinService.isFieldImmutable(twin, field));
    }

    @Test
    void baseFieldNoConfig_mutable() throws Exception {
        TwinClassFieldEntity baseField = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.NAME);
        when(twinClassFieldService.getBaseFieldsInEditScope()).thenReturn(List.of(baseField));

        assertFalse(twinService.isFieldImmutable(twin, baseField));
    }

    @Test
    void editabilityMapReusedOnSecondCall() throws Exception {
        assertFalse(twinService.isFieldImmutable(twin, field));
        assertFalse(twinService.isFieldImmutable(twin, field));

        verify(twinClassFieldService, times(1)).loadTwinClassFields(anyCollection());
    }

    @Test
    void fieldOutsideTwinClass_immutable() throws Exception {
        TwinClassFieldEntity stranger = new TwinClassFieldEntity().setId(UUID.randomUUID());

        assertTrue(twinService.isFieldImmutable(twin, stranger));
    }

    private static TwinClassFieldActionValidatorRuleEntity activeRule(TwinClassFieldAction action) {
        return new TwinClassFieldActionValidatorRuleEntity()
                .setId(UUID.randomUUID())
                .setTwinClassFieldAction(action)
                .setActive(true)
                .setOrder(1)
                .setTwinValidatorSetId(UUID.randomUUID());
    }

    private static KitGrouped<TwinClassFieldActionValidatorRuleEntity, UUID, TwinClassFieldAction> rulesKit(TwinClassFieldActionValidatorRuleEntity... rules) {
        return new KitGrouped<>(
                List.of(rules),
                TwinClassFieldActionValidatorRuleEntity::getId,
                TwinClassFieldActionValidatorRuleEntity::getTwinClassFieldAction
        );
    }
}
