package org.twins.core.unit.service.worklog;

import org.cambium.common.ValidationResult;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.featurer.FeaturerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.validator.TwinValidatorEntity;
import org.twins.core.dao.validator.WorklogActionAlienValidatorRuleEntity;
import org.twins.core.dao.validator.WorklogActionAlienValidatorRuleRepository;
import org.twins.core.dao.worklog.*;
import org.twins.core.domain.ApiUser;
import org.twins.core.enums.worklog.WorklogAction;
import org.twins.core.featurer.twin.validator.TwinValidator;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinvalidator.TwinValidatorService;
import org.twins.core.service.worklog.WorklogActionService;
import org.twins.core.service.worklog.WorklogService;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class WorklogActionServiceTest extends BaseUnitTest {

    @Mock private WorklogActionAlienPermissionRepository worklogActionAlienPermissionRepository;
    @Mock private WorklogActionAlienValidatorRuleRepository worklogActionAlienValidatorRuleRepository;
    @Mock private WorklogActionSelfRepository worklogActionSelfRepository;
    @Mock private PermissionService permissionService;
    @Mock private FeaturerService featurerService;
    @Mock private TwinValidatorService twinValidatorService;
    @Mock private AuthService authService;
    @Mock private WorklogService worklogService;
    @Mock private ApiUser apiUser;
    @InjectMocks private WorklogActionService worklogActionService;

    private UUID currentUserId;
    private UUID alienUserId;
    private UUID twinClassId;
    private TwinEntity twin;

    @BeforeEach
    void setUp() {
        currentUserId = UUID.randomUUID();
        alienUserId = UUID.randomUUID();
        twinClassId = UUID.randomUUID();
        twin = new TwinEntity();
        twin.setId(UUID.randomUUID());
        twin.setTwinClass(new TwinClassEntity().setId(twinClassId));
    }

    private WorklogEntity newWorklog(UUID authorId) {
        return new WorklogEntity()
                .setId(UUID.randomUUID())
                .setTwinId(twin.getId())
                .setTwin(twin)
                .setAuthorUserId(authorId);
    }

    @Test
    void managePermission_doesNotBypass_alienDeniedOnEmptyConfig() throws ServiceException {
        // WORKLOG_MANAGE deliberately does not bypass the action machinery (locked decision):
        // alien EDIT/DELETE is granted only via worklog_action_alien_* config rows
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getUserId()).thenReturn(currentUserId);
        when(worklogActionAlienPermissionRepository.findByTwinClassId(twinClassId)).thenReturn(Collections.emptyList());
        when(worklogActionAlienValidatorRuleRepository.findByTwinClassIdOrderByOrder(twinClassId)).thenReturn(Collections.emptyList());

        WorklogEntity worklog = newWorklog(alienUserId);
        worklogActionService.loadWorklogActions(worklog);

        assertTrue(worklog.getWorklogActions().isEmpty());
        verify(permissionService, never()).currentUserHasPermission(any(Permissions.class));
    }

    @Test
    void self_noRestrictions_allActions() throws ServiceException {
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getUserId()).thenReturn(currentUserId);
        when(worklogActionSelfRepository.findByTwinClassId(twinClassId)).thenReturn(Collections.emptyList());

        WorklogEntity worklog = newWorklog(currentUserId);
        worklogActionService.loadWorklogActions(worklog);

        assertTrue(worklog.getWorklogActions().containsAll(List.of(WorklogAction.EDIT, WorklogAction.DELETE)));
    }

    @Test
    void self_restriction_removesAction() throws ServiceException {
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getUserId()).thenReturn(currentUserId);
        WorklogActionSelfEntity restrictDelete = new WorklogActionSelfEntity();
        restrictDelete.setTwinClassId(twinClassId);
        restrictDelete.setRestrictWorklogAction(WorklogAction.DELETE);
        when(worklogActionSelfRepository.findByTwinClassId(twinClassId)).thenReturn(List.of(restrictDelete));

        WorklogEntity worklog = newWorklog(currentUserId);
        worklogActionService.loadWorklogActions(worklog);

        assertTrue(worklog.getWorklogActions().contains(WorklogAction.EDIT));
        assertFalse(worklog.getWorklogActions().contains(WorklogAction.DELETE));
        assertFalse(worklogActionService.isAllowed(worklog, WorklogAction.DELETE));
    }

    @Test
    void alien_noConfig_denied() throws ServiceException {
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getUserId()).thenReturn(currentUserId);
        when(worklogActionAlienPermissionRepository.findByTwinClassId(twinClassId)).thenReturn(Collections.emptyList());
        when(worklogActionAlienValidatorRuleRepository.findByTwinClassIdOrderByOrder(twinClassId)).thenReturn(Collections.emptyList());

        WorklogEntity worklog = newWorklog(alienUserId);
        worklogActionService.loadWorklogActions(worklog);

        assertTrue(worklog.getWorklogActions().isEmpty());
        assertThrows(ServiceException.class, () -> worklogActionService.checkAllowed(worklog, WorklogAction.EDIT));
    }

    @Test
    void alien_permissionGranted_onlyForConfiguredAction() throws ServiceException {
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getUserId()).thenReturn(currentUserId);
        UUID permissionId = UUID.randomUUID();
        WorklogActionAlienPermissionEntity alienPermission = new WorklogActionAlienPermissionEntity();
        alienPermission.setTwinClassId(twinClassId);
        alienPermission.setWorklogAction(WorklogAction.EDIT);
        alienPermission.setPermissionId(permissionId);
        when(worklogActionAlienPermissionRepository.findByTwinClassId(twinClassId)).thenReturn(List.of(alienPermission));
        when(worklogActionAlienValidatorRuleRepository.findByTwinClassIdOrderByOrder(twinClassId)).thenReturn(Collections.emptyList());
        when(permissionService.hasPermission(twin, permissionId)).thenReturn(true);

        WorklogEntity worklog = newWorklog(alienUserId);
        worklogActionService.loadWorklogActions(worklog);

        assertTrue(worklog.getWorklogActions().contains(WorklogAction.EDIT));
        assertFalse(worklog.getWorklogActions().contains(WorklogAction.DELETE));
    }

    @Test
    void alien_validatorRule_passing_grantsAction() throws ServiceException {
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getUserId()).thenReturn(currentUserId);
        when(worklogActionAlienPermissionRepository.findByTwinClassId(twinClassId)).thenReturn(Collections.emptyList());

        TwinValidatorEntity validatorEntity = new TwinValidatorEntity()
                .setId(UUID.randomUUID())
                .setTwinValidatorFeaturerId(7)
                .setTwinValidatorParams(new HashMap<>())
                .setInvert(false)
                .setOrder(1)
                .setActive(true);
        WorklogActionAlienValidatorRuleEntity rule = new WorklogActionAlienValidatorRuleEntity()
                .setId(UUID.randomUUID())
                .setTwinClassId(twinClassId)
                .setWorklogAction(WorklogAction.EDIT)
                .setActive(true)
                .setTwinValidatorKit(new Kit<>(List.of(validatorEntity), TwinValidatorEntity::getId));
        when(worklogActionAlienValidatorRuleRepository.findByTwinClassIdOrderByOrder(twinClassId)).thenReturn(List.of(rule));

        TwinValidator twinValidator = mock(TwinValidator.class);
        when(featurerService.getFeaturer(7, TwinValidator.class)).thenReturn(twinValidator);
        when(twinValidator.isValid(ArgumentMatchers.<HashMap<String, String>>any(), eq(twin), eq(false))).thenReturn(new ValidationResult(true));

        WorklogEntity worklog = newWorklog(alienUserId);
        worklogActionService.loadWorklogActions(worklog);

        assertTrue(worklog.getWorklogActions().contains(WorklogAction.EDIT));
    }

    @Test
    void alien_validatorRule_failing_deniesAction() throws ServiceException {
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getUserId()).thenReturn(currentUserId);
        when(worklogActionAlienPermissionRepository.findByTwinClassId(twinClassId)).thenReturn(Collections.emptyList());

        TwinValidatorEntity validatorEntity = new TwinValidatorEntity()
                .setId(UUID.randomUUID())
                .setTwinValidatorFeaturerId(7)
                .setTwinValidatorParams(new HashMap<>())
                .setInvert(false)
                .setOrder(1)
                .setActive(true);
        WorklogActionAlienValidatorRuleEntity rule = new WorklogActionAlienValidatorRuleEntity()
                .setId(UUID.randomUUID())
                .setTwinClassId(twinClassId)
                .setWorklogAction(WorklogAction.EDIT)
                .setActive(true)
                .setTwinValidatorKit(new Kit<>(List.of(validatorEntity), TwinValidatorEntity::getId));
        when(worklogActionAlienValidatorRuleRepository.findByTwinClassIdOrderByOrder(twinClassId)).thenReturn(List.of(rule));

        TwinValidator twinValidator = mock(TwinValidator.class);
        when(featurerService.getFeaturer(7, TwinValidator.class)).thenReturn(twinValidator);
        when(twinValidator.isValid(ArgumentMatchers.<HashMap<String, String>>any(), eq(twin), eq(false))).thenReturn(new ValidationResult(false, "denied by validator"));

        WorklogEntity worklog = newWorklog(alienUserId);
        worklogActionService.loadWorklogActions(worklog);

        assertFalse(worklog.getWorklogActions().contains(WorklogAction.EDIT));
    }
}
