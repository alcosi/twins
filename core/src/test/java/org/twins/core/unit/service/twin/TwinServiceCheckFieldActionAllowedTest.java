package org.twins.core.unit.service.twin;

import org.cambium.common.ValidationResult;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.KitGrouped;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;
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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TwinServiceCheckFieldActionAllowedTest extends BaseUnitTest {

    @Mock
    private TwinClassFieldService twinClassFieldService;
    @Mock
    private PermissionService permissionService;
    @Mock
    private TwinValidatorSetService twinValidatorSetService;

    @InjectMocks
    private TwinService twinService;

    private TwinEntity twin;
    private TwinClassFieldEntity field;

    @BeforeEach
    void setUp() {
        twin = new TwinEntity().setId(UUID.randomUUID());
        field = new TwinClassFieldEntity().setId(UUID.randomUUID());
    }

    @Test
    void nullField_doesNotThrow() throws Exception {
        assertDoesNotThrow(() -> twinService.checkFieldActionAllowed(twin, (TwinClassFieldEntity) null, TwinClassFieldAction.EDIT));
        verify(twinClassFieldService, never()).loadTwinClassFieldActionValidationRules(anyCollection());
    }

    @Test
    void emptyFields_doesNotThrow() throws Exception {
        assertDoesNotThrow(() -> twinService.checkFieldActionAllowed(twin, List.of(), TwinClassFieldAction.EDIT));
        verify(twinClassFieldService, never()).loadTwinClassFieldActionValidationRules(anyCollection());
    }

    @Test
    void noRules_allows() throws Exception {
        doAnswer(invocation -> null).when(twinClassFieldService).loadTwinClassFieldActionValidationRules(anyCollection());
        field.setTwinClassFieldActionValidationRules(new KitGrouped<>(
                List.of(),
                TwinClassFieldActionValidatorRuleEntity::getId,
                TwinClassFieldActionValidatorRuleEntity::getTwinClassFieldAction
        ));

        assertDoesNotThrow(() -> twinService.checkFieldActionAllowed(twin, List.of(field), TwinClassFieldAction.EDIT));
        verify(twinValidatorSetService, never()).isValid(anyCollection(), anyCollection());
    }

    @Test
    void missingEditPermission_denies() throws Exception {
        UUID permissionId = UUID.randomUUID();
        field.setEditPermissionId(permissionId);
        when(permissionService.hasPermission(twin, permissionId)).thenReturn(false);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> twinService.checkFieldActionAllowed(twin, List.of(field), TwinClassFieldAction.EDIT));

        assertEquals(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE.getCode(), ex.getErrorCode());
        verify(twinClassFieldService, never()).loadTwinClassFieldActionValidationRules(anyCollection());
    }

    @Test
    void activeRuleFails_denies() throws Exception {
        TwinClassFieldActionValidatorRuleEntity rule = activeRule(TwinClassFieldAction.EDIT);
        field.setTwinClassFieldActionValidationRules(new KitGrouped<>(
                List.of(rule),
                TwinClassFieldActionValidatorRuleEntity::getId,
                TwinClassFieldActionValidatorRuleEntity::getTwinClassFieldAction
        ));
        doAnswer(invocation -> null).when(twinClassFieldService).loadTwinClassFieldActionValidationRules(anyCollection());
        when(twinValidatorSetService.isValid(anyCollection(), anyCollection()))
                .thenReturn(Map.of(twin.getId(), new ValidationResult().setValid(false)));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> twinService.checkFieldActionAllowed(twin, List.of(field), TwinClassFieldAction.EDIT));

        assertEquals(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE.getCode(), ex.getErrorCode());
    }

    @Test
    void activeRulePasses_allows() throws Exception {
        TwinClassFieldActionValidatorRuleEntity rule = activeRule(TwinClassFieldAction.EDIT);
        field.setTwinClassFieldActionValidationRules(new KitGrouped<>(
                List.of(rule),
                TwinClassFieldActionValidatorRuleEntity::getId,
                TwinClassFieldActionValidatorRuleEntity::getTwinClassFieldAction
        ));
        doAnswer(invocation -> null).when(twinClassFieldService).loadTwinClassFieldActionValidationRules(anyCollection());
        when(twinValidatorSetService.isValid(anyCollection(), anyCollection()))
                .thenReturn(Map.of(twin.getId(), new ValidationResult().setValid(true)));

        assertDoesNotThrow(() -> twinService.checkFieldActionAllowed(twin, List.of(field), TwinClassFieldAction.EDIT));
    }

    @Test
    void createAction_usesCreateRules() throws Exception {
        TwinClassFieldActionValidatorRuleEntity createRule = activeRule(TwinClassFieldAction.CREATE);
        TwinClassFieldActionValidatorRuleEntity editRule = activeRule(TwinClassFieldAction.EDIT);
        field.setTwinClassFieldActionValidationRules(new KitGrouped<>(
                List.of(createRule, editRule),
                TwinClassFieldActionValidatorRuleEntity::getId,
                TwinClassFieldActionValidatorRuleEntity::getTwinClassFieldAction
        ));
        doAnswer(invocation -> null).when(twinClassFieldService).loadTwinClassFieldActionValidationRules(anyCollection());
        when(twinValidatorSetService.isValid(anyCollection(), anyCollection()))
                .thenReturn(Map.of(twin.getId(), new ValidationResult().setValid(true)));

        assertDoesNotThrow(() -> twinService.checkFieldActionAllowed(twin, List.of(field), TwinClassFieldAction.CREATE));

        verify(twinValidatorSetService).isValid(anyCollection(), eq(List.of(createRule)));
    }

    @Test
    void inactiveRule_ignored() throws Exception {
        TwinClassFieldActionValidatorRuleEntity inactive = activeRule(TwinClassFieldAction.EDIT).setActive(false);
        field.setTwinClassFieldActionValidationRules(new KitGrouped<>(
                List.of(inactive),
                TwinClassFieldActionValidatorRuleEntity::getId,
                TwinClassFieldActionValidatorRuleEntity::getTwinClassFieldAction
        ));
        doAnswer(invocation -> null).when(twinClassFieldService).loadTwinClassFieldActionValidationRules(anyCollection());

        assertDoesNotThrow(() -> twinService.checkFieldActionAllowed(twin, List.of(field), TwinClassFieldAction.EDIT));
        verify(twinValidatorSetService, never()).isValid(anyCollection(), anyCollection());
    }

    @Test
    void multipleFields_loadsRulesOnce() throws Exception {
        TwinClassFieldEntity second = new TwinClassFieldEntity().setId(UUID.randomUUID());
        field.setTwinClassFieldActionValidationRules(new KitGrouped<>(
                List.of(),
                TwinClassFieldActionValidatorRuleEntity::getId,
                TwinClassFieldActionValidatorRuleEntity::getTwinClassFieldAction
        ));
        second.setTwinClassFieldActionValidationRules(new KitGrouped<>(
                List.of(),
                TwinClassFieldActionValidatorRuleEntity::getId,
                TwinClassFieldActionValidatorRuleEntity::getTwinClassFieldAction
        ));
        doAnswer(invocation -> null).when(twinClassFieldService).loadTwinClassFieldActionValidationRules(anyCollection());

        assertDoesNotThrow(() -> twinService.checkFieldActionAllowed(twin, List.of(field, second), TwinClassFieldAction.EDIT));

        verify(twinClassFieldService).loadTwinClassFieldActionValidationRules(argThat(fields ->
                fields != null && fields.size() == 2));
    }

    private static TwinClassFieldActionValidatorRuleEntity activeRule(TwinClassFieldAction action) {
        return new TwinClassFieldActionValidatorRuleEntity()
                .setId(UUID.randomUUID())
                .setTwinClassFieldAction(action)
                .setActive(true)
                .setOrder(1)
                .setTwinValidatorSetId(UUID.randomUUID());
    }
}
