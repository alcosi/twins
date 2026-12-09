package org.twins.core.unit.service.twin;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.service.EntitySmartService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Covers the deny-by-default variant ({@link TwinActionService#checkExplicitlyAllowed}): the action
 * must be explicitly protected on the twin's class AND allowed for the current user. Class-level
 * kits and twin.actions are preset manually, so the real {@code loadActions} short-circuits
 * (actions != null) and no permission/validator evaluation runs — only the "configured && allowed"
 * composition is tested.
 */
class TwinActionServiceExplicitlyAllowedTest extends BaseUnitTest {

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
        twin.setTwinClass(twinClass);
    }

    private void withActions(Set<TwinAction> allowed) {
        twin.setActions(allowed); // loadActions() will skip twins with actions already set
    }

    private void configurePermission(TwinAction action) {
        TwinActionPermissionEntity entity = new TwinActionPermissionEntity();
        entity.setId(UUID.randomUUID());
        entity.setTwinClassId(twinClass.getId());
        entity.setTwinAction(action);
        entity.setPermissionId(UUID.randomUUID());
        twinClass.getActionsProtectedByPermission().add(entity);
    }

    private void configureValidatorRule(TwinAction action) {
        TwinActionValidatorRuleEntity rule = new TwinActionValidatorRuleEntity()
                .setId(UUID.randomUUID())
                .setTwinClassId(twinClass.getId())
                .setTwinAction(action)
                .setTwinValidatorSetId(UUID.randomUUID())
                .setActive(true);
        twinClass.setActionsProtectedByValidatorRules(new KitGrouped<>(List.of(rule), TwinActionValidatorRuleEntity::getId, TwinActionValidatorRuleEntity::getTwinAction));
    }

    @Test
    void notConfigured_deniedEvenThoughActionIsAllowedByDefault() throws ServiceException {
        withActions(EnumSet.allOf(TwinAction.class)); // allow-by-default: action passes the standard check

        assertFalse(twinActionService.isExplicitlyAllowed(twin, TwinAction.WORKLOG_ADD_ALIEN));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> twinActionService.checkExplicitlyAllowed(List.of(twin), TwinAction.WORKLOG_ADD_ALIEN));
        assertTrue(ex.getMessage().contains(TwinAction.WORKLOG_ADD_ALIEN.name()));
    }

    @Test
    void configuredByPermission_andAllowed_granted() throws ServiceException {
        configurePermission(TwinAction.WORKLOG_ADD_ALIEN);
        withActions(EnumSet.of(TwinAction.WORKLOG_ADD_ALIEN));

        assertTrue(twinActionService.isExplicitlyAllowed(twin, TwinAction.WORKLOG_ADD_ALIEN));
        assertDoesNotThrow(() -> twinActionService.checkExplicitlyAllowed(List.of(twin), TwinAction.WORKLOG_ADD_ALIEN));
    }

    @Test
    void configuredByPermission_butRestrictedForUser_denied() throws ServiceException {
        configurePermission(TwinAction.WORKLOG_ADD_ALIEN);
        withActions(EnumSet.of(TwinAction.WORKLOG_ADD)); // config exists, but the action did not pass for the current user

        assertFalse(twinActionService.isExplicitlyAllowed(twin, TwinAction.WORKLOG_ADD_ALIEN));
        assertThrows(ServiceException.class,
                () -> twinActionService.checkExplicitlyAllowed(List.of(twin), TwinAction.WORKLOG_ADD_ALIEN));
    }

    @Test
    void configuredByValidatorRuleOnly_andAllowed_granted() throws ServiceException {
        configureValidatorRule(TwinAction.WORKLOG_ADD_ALIEN);
        withActions(EnumSet.of(TwinAction.WORKLOG_ADD_ALIEN));

        assertTrue(twinActionService.isExplicitlyAllowed(twin, TwinAction.WORKLOG_ADD_ALIEN));
        assertDoesNotThrow(() -> twinActionService.checkExplicitlyAllowed(List.of(twin), TwinAction.WORKLOG_ADD_ALIEN));
    }

    @Test
    void configuredForOtherAction_only_denied() throws ServiceException {
        configurePermission(TwinAction.WORKLOG_ADD); // config exists, but for a different action
        withActions(EnumSet.allOf(TwinAction.class));

        assertFalse(twinActionService.isExplicitlyAllowed(twin, TwinAction.WORKLOG_ADD_ALIEN));
    }
}
