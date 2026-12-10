package org.twins.core.unit.service.twin;

import org.cambium.common.ValidationResult;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.service.EntitySmartService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.action.TwinActionPermissionEntity;
import org.twins.core.dao.action.TwinActionPermissionRepository;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinRepository;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.validator.TwinActionValidatorRuleEntity;
import org.twins.core.dao.validator.TwinActionValidatorRuleRepository;
import org.twins.core.enums.action.TwinAction;
import org.twins.core.service.action.ActionRestrictionReasonService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.twin.TwinActionService;
import org.twins.core.service.twinvalidator.TwinValidatorService;
import org.twins.core.service.twinvalidator.TwinValidatorSetService;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.when;

/**
 * Covers the deny-by-default twin action flow ({@link TwinAction#isDefaultAllow()} == false,
 * e.g. WORKLOG_ADD_ALIEN) inside the real {@link TwinActionService#loadActions}: without an
 * explicit class config the action is silently restricted (no restriction reason); when configured,
 * the standard permission/validator checks decide — and a denial carries the config row's
 * action_restriction_reason_id. Class-level kits are preset, so no repository calls happen.
 */
class TwinActionServiceDefaultAllowTest extends BaseUnitTest {

    @Mock private TwinActionPermissionRepository twinActionPermissionRepository;
    @Mock private TwinActionValidatorRuleRepository twinActionValidatorRuleRepository;
    @Mock private EntitySmartService entitySmartService;
    @Mock private ActionRestrictionReasonService actionRestrictionReasonService;
    @Mock private TwinRepository twinRepository;
    @Mock private TwinValidatorService twinValidatorService;
    @Mock private TwinValidatorSetService twinValidatorSetService;
    @Mock private PermissionService permissionService;
    @InjectMocks private TwinActionService twinActionService;

    private TwinEntity twin;
    private TwinClassEntity twinClass;

    @BeforeEach
    void setUp() {
        twinClass = new TwinClassEntity();
        twinClass.setId(UUID.randomUUID());
        twinClass.setActionsProtectedByPermission(new Kit<>(TwinActionPermissionEntity::getTwinAction));
        twinClass.setActionsProtectedByValidatorRules(new KitGrouped<>(TwinActionValidatorRuleEntity::getId, TwinActionValidatorRuleEntity::getTwinAction));
        twin = new TwinEntity();
        twin.setId(UUID.randomUUID());
        twin.setTwinClassId(twinClass.getId());
        twin.setTwinClass(twinClass);
        // twin.actions stays null so the real loadActions computes them
    }

    private UUID configurePermission(TwinAction action) {
        UUID reasonId = UUID.randomUUID();
        TwinActionPermissionEntity entity = new TwinActionPermissionEntity();
        entity.setId(UUID.randomUUID());
        entity.setTwinClassId(twinClass.getId());
        entity.setTwinAction(action);
        entity.setPermissionId(UUID.randomUUID());
        entity.setActionRestrictionReasonId(reasonId);
        twinClass.getActionsProtectedByPermission().add(entity);
        return reasonId;
    }

    private UUID configureValidatorRule(TwinAction action) {
        UUID reasonId = UUID.randomUUID();
        TwinActionValidatorRuleEntity rule = new TwinActionValidatorRuleEntity()
                .setId(UUID.randomUUID())
                .setTwinClassId(twinClass.getId())
                .setTwinAction(action)
                .setTwinValidatorSetId(UUID.randomUUID())
                .setActionRestrictionReasonId(reasonId)
                .setActive(true);
        twinClass.setActionsProtectedByValidatorRules(new KitGrouped<>(List.of(rule), TwinActionValidatorRuleEntity::getId, TwinActionValidatorRuleEntity::getTwinAction));
        return reasonId;
    }

    private void stubPermissionCheck(boolean granted) throws ServiceException {
        when(permissionService.convertToDetectKeys(ArgumentMatchers.<Collection<TwinEntity>>any())).thenAnswer(inv -> {
            Collection<TwinEntity> twins = inv.getArgument(0);
            Map<PermissionService.PermissionDetectKey, List<TwinEntity>> result = new LinkedHashMap<>();
            result.put(new PermissionService.PermissionDetectKey(twinClass.getId(), null, null, false, false), new ArrayList<>(twins));
            return result;
        });
        when(permissionService.hasPermissionBatch(anyMap())).thenAnswer(inv -> {
            Map<PermissionService.PermissionDetectKey, UUID> keys = inv.getArgument(0);
            Map<PermissionService.PermissionDetectKey, Boolean> result = new HashMap<>();
            for (PermissionService.PermissionDetectKey key : keys.keySet())
                result.put(key, granted);
            return result;
        });
    }

    @Test
    void notConfigured_silentlyDenied_otherActionsStillAllowedByDefault() throws ServiceException {
        twinActionService.loadActions(List.of(twin));

        assertTrue(twin.getActions().contains(TwinAction.WORKLOG_ADD)); // standard action: allow-by-default untouched
        assertFalse(twin.getActions().contains(TwinAction.WORKLOG_ADD_ALIEN));
        assertNull(twin.getActionsRestricted(), "deny-by-default denial must be silent: no config row, no reason");
        assertFalse(twinActionService.isAllowed(twin, TwinAction.WORKLOG_ADD_ALIEN));
        assertThrows(ServiceException.class, () -> twinActionService.checkAllowed(twin, TwinAction.WORKLOG_ADD_ALIEN));
        assertDoesNotThrow(() -> twinActionService.checkAllowed(twin, TwinAction.WORKLOG_ADD));
    }

    @Test
    void configuredByPermission_userHasPermission_allowed() throws ServiceException {
        configurePermission(TwinAction.WORKLOG_ADD_ALIEN);
        stubPermissionCheck(true);

        twinActionService.loadActions(List.of(twin));

        assertTrue(twin.getActions().contains(TwinAction.WORKLOG_ADD_ALIEN));
        assertDoesNotThrow(() -> twinActionService.checkAllowed(twin, TwinAction.WORKLOG_ADD_ALIEN));
    }

    @Test
    void configuredByPermission_userLacksPermission_deniedWithReason() throws ServiceException {
        UUID reasonId = configurePermission(TwinAction.WORKLOG_ADD_ALIEN);
        stubPermissionCheck(false);

        twinActionService.loadActions(List.of(twin));

        assertFalse(twin.getActions().contains(TwinAction.WORKLOG_ADD_ALIEN));
        assertNotNull(twin.getActionsRestricted(), "configured gate denial must expose the reason");
        assertEquals(reasonId, twin.getActionsRestricted().get(TwinAction.WORKLOG_ADD_ALIEN));
    }

    @Test
    void configuredByValidatorRule_passing_allowed() throws ServiceException {
        configureValidatorRule(TwinAction.WORKLOG_ADD_ALIEN);
        when(twinValidatorSetService.isValid(anyList(), anyList())).thenReturn(Map.of(twin.getId(), ValidationResult.VALID));

        twinActionService.loadActions(List.of(twin));

        assertTrue(twin.getActions().contains(TwinAction.WORKLOG_ADD_ALIEN));
    }

    @Test
    void configuredByValidatorRule_failing_deniedWithReason() throws ServiceException {
        UUID reasonId = configureValidatorRule(TwinAction.WORKLOG_ADD_ALIEN);
        when(twinValidatorSetService.isValid(anyList(), anyList())).thenReturn(Map.of(twin.getId(), new ValidationResult(false, "validator said no")));

        twinActionService.loadActions(List.of(twin));

        assertFalse(twin.getActions().contains(TwinAction.WORKLOG_ADD_ALIEN));
        assertNotNull(twin.getActionsRestricted());
        assertEquals(reasonId, twin.getActionsRestricted().get(TwinAction.WORKLOG_ADD_ALIEN));
    }

    @Test
    void configuredForOtherAction_only_denied() throws ServiceException {
        configurePermission(TwinAction.WORKLOG_ADD); // config exists, but for a different action
        stubPermissionCheck(true);

        twinActionService.loadActions(List.of(twin));

        assertFalse(twin.getActions().contains(TwinAction.WORKLOG_ADD_ALIEN));
        assertNull(twin.getActionsRestricted());
    }
}
