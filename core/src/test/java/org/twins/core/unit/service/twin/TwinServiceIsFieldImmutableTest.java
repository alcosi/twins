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
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.validator.TwinClassFieldActionValidatorRuleEntity;
import org.twins.core.enums.action.TwinClassFieldAction;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.core.service.twinvalidator.TwinValidatorSetService;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

/**
 * Covers loadFieldEditability + isFieldImmutable/checkFieldEditable — the single mechanism
 * behind both the fields api gates and the field-attachment write gate.
 */
class TwinServiceIsFieldImmutableTest extends BaseUnitTest {

    @Mock
    private TwinClassFieldService twinClassFieldService;
    @Mock
    private PermissionService permissionService;
    @Mock
    private TwinValidatorSetService twinValidatorSetService;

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
        twin = new TwinEntity()
                .setId(UUID.randomUUID())
                .setTwinClassId(twinClass.getId())
                .setTwinClass(twinClass);

        doAnswer(invocation -> null).when(twinClassFieldService).loadTwinClassFields(anyCollection());
        // lenient: read-only / no-permission flows short-circuit before rules are loaded
        org.mockito.Mockito.lenient().doAnswer(invocation -> null)
                .when(twinClassFieldService).loadTwinClassFieldActionValidationRules(anyCollection());
        when(twinClassFieldService.isImmutable(any())).thenReturn(false);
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
        field.setEditPermissionId(permissionId);
        when(permissionService.hasPermission(twin, permissionId)).thenReturn(false);

        assertTrue(twinService.isFieldImmutable(twin, field));
        assertThrows(ServiceException.class, () -> twinService.checkFieldEditable(twin, field));
        verify(twinValidatorSetService, never()).isValid(anyCollection(), anyCollection());
    }

    @Test
    void activeEditRuleFails_immutable() throws Exception {
        TwinClassFieldActionValidatorRuleEntity rule = activeRule(TwinClassFieldAction.EDIT);
        field.setTwinClassFieldActionValidationRules(rulesKit(rule));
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
        field.setTwinClassFieldActionValidationRules(rulesKit(rule));
        when(twinValidatorSetService.isValid(anyCollection(), anyCollection()))
                .thenReturn(Map.of(twin.getId(), new ValidationResult().setValid(true)));

        assertFalse(twinService.isFieldImmutable(twin, field));
        assertDoesNotThrow(() -> twinService.checkFieldEditable(twin, field));
    }

    @Test
    void inactiveRule_ignored() throws Exception {
        TwinClassFieldActionValidatorRuleEntity inactive = activeRule(TwinClassFieldAction.EDIT).setActive(false);
        field.setTwinClassFieldActionValidationRules(rulesKit(inactive));

        assertFalse(twinService.isFieldImmutable(twin, field));
        verify(twinValidatorSetService, never()).isValid(anyCollection(), anyCollection());
    }

    @Test
    void createRuleIgnoredOnEdit() throws Exception {
        TwinClassFieldActionValidatorRuleEntity createRule = activeRule(TwinClassFieldAction.CREATE);
        field.setTwinClassFieldActionValidationRules(rulesKit(createRule));

        assertFalse(twinService.isFieldImmutable(twin, field));
        verify(twinValidatorSetService, never()).isValid(anyCollection(), anyCollection());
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
