package org.twins.core.unit.service.worklog;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.service.EntitySmartService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.dao.worklog.WorklogRepository;
import org.twins.core.domain.ApiUser;
import org.twins.core.enums.action.TwinAction;
import org.twins.core.enums.worklog.WorklogAction;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twin.TwinActionService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.user.UserService;
import org.twins.core.service.worklog.WorklogActionService;
import org.twins.core.service.worklog.WorklogService;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WorklogServiceTest extends BaseUnitTest {

    @Mock private WorklogRepository worklogRepository;
    @Mock private AuthService authService;
    @Mock private TwinService twinService;
    @Mock private TwinActionService twinActionService;
    @Mock private UserService userService;
    @Mock private PermissionService permissionService;
    @Mock private WorklogActionService worklogActionService;
    @Mock private EntitySmartService entitySmartService;
    @Mock private ApiUser apiUser;
    @Spy @InjectMocks private WorklogService worklogService;

    private UUID currentUserId;
    private UUID alienUserId;
    private UUID twinId;
    private UUID worklogId;

    @BeforeEach
    void setUp() throws ServiceException {
        currentUserId = UUID.randomUUID();
        alienUserId = UUID.randomUUID();
        twinId = UUID.randomUUID();
        worklogId = UUID.randomUUID();
        // Mockito does not field-inject superclass @Autowired fields into a @Spy, so set it directly
        worklogService.entitySmartService = entitySmartService;
    }

    private void stubAuth() throws ServiceException {
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getUserId()).thenReturn(currentUserId);
    }

    private WorklogEntity newWorklog(UUID authorId) {
        return new WorklogEntity()
                .setId(worklogId)
                .setTwinId(twinId)
                .setUserId(authorId)
                .setAuthorUserId(authorId)
                .setMinutesSpent(30)
                .setLoggedAt(LocalDate.now());
    }

    private Kit<WorklogEntity, UUID> kitOf(WorklogEntity... entities) {
        return new Kit<>(List.of(entities), WorklogEntity::getId);
    }

    private void stubTwinLookup() throws ServiceException {
        TwinEntity twin = new TwinEntity();
        twin.setId(twinId);
        when(twinService.findEntitiesSafe(anyCollection())).thenReturn(new Kit<>(List.of(twin), TwinEntity::getId));
    }

    @Nested
    class CreateWorklogs {

        @BeforeEach
        void stubCurrentUser() throws ServiceException {
            stubAuth();
        }

        @Test
        void worklogAddDenied_propagates() throws ServiceException {
            stubTwinLookup();
            doThrow(new ServiceException(ErrorCodeTwins.NO_REQUIRED_PERMISSION, "WORKLOG_ADD denied on twin"))
                    .when(twinActionService).checkAllowed(anyCollection(), eq(TwinAction.WORKLOG_ADD));

            WorklogEntity worklog = newWorklog(null);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> worklogService.createWorklogs(List.of(worklog)));

            assertTrue(ex.getMessage().contains("WORKLOG_ADD"));
            verify(entitySmartService, never()).saveAllAndLog(any(), any());
        }

        @Test
        void alienUserId_actionDenied_throws() throws ServiceException {
            stubTwinLookup();
            UserEntity alien = new UserEntity();
            alien.setId(alienUserId);
            when(userService.findEntitiesSafe(ArgumentMatchers.<Collection<UUID>>any()))
                    .thenReturn(new Kit<>(List.of(alien), UserEntity::getId));
            when(permissionService.currentUserHasPermission(Permissions.WORKLOG_MANAGE)).thenReturn(false);
            doAnswer(inv -> {
                if (inv.getArgument(1) == TwinAction.WORKLOG_ADD_ALIEN)
                    throw new ServiceException(ErrorCodeTwins.TWIN_ACTION_NOT_AVAILABLE, "The action[WORKLOG_ADD_ALIEN] is not available (deny-by-default)");
                return null;
            }).when(twinActionService).checkAllowed(anyList(), any(TwinAction.class));

            WorklogEntity worklog = newWorklog(null).setUserId(alienUserId);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> worklogService.createWorklogs(List.of(worklog)));

            assertTrue(ex.getMessage().contains(TwinAction.WORKLOG_ADD_ALIEN.name()));
            verify(entitySmartService, never()).saveAllAndLog(any(), any());
        }

        @Test
        void alienUserId_actionGranted_saved() throws ServiceException {
            stubTwinLookup();
            UserEntity alien = new UserEntity();
            alien.setId(alienUserId);
            when(userService.findEntitiesSafe(ArgumentMatchers.<Collection<UUID>>any()))
                    .thenReturn(new Kit<>(List.of(alien), UserEntity::getId));
            when(permissionService.currentUserHasPermission(Permissions.WORKLOG_MANAGE)).thenReturn(false);

            WorklogEntity worklog = newWorklog(null).setUserId(alienUserId);
            List<WorklogEntity> result = worklogService.createWorklogs(List.of(worklog));

            assertEquals(1, result.size());
            assertEquals(alienUserId, result.getFirst().getUserId());
            verify(twinActionService).checkAllowed(anyList(), eq(TwinAction.WORKLOG_ADD_ALIEN));
            verify(entitySmartService).saveAllAndLog(any(), eq(worklogRepository));
        }

        @Test
        void alienUserId_withManage_saved() throws ServiceException {
            stubTwinLookup();
            when(permissionService.currentUserHasPermission(Permissions.WORKLOG_MANAGE)).thenReturn(true);
            UserEntity alien = new UserEntity();
            alien.setId(alienUserId);
            when(userService.findEntitiesSafe(ArgumentMatchers.<Collection<UUID>>any()))
                    .thenReturn(new Kit<>(List.of(alien), UserEntity::getId));

            WorklogEntity worklog = newWorklog(null).setUserId(alienUserId).setLoggedAt(null);
            List<WorklogEntity> result = worklogService.createWorklogs(List.of(worklog));

            assertEquals(1, result.size());
            assertEquals(currentUserId, result.getFirst().getAuthorUserId());
            assertEquals(alienUserId, result.getFirst().getUserId());
            assertNotNull(result.getFirst().getLoggedAt());
            verify(twinActionService, never()).checkAllowed(anyList(), eq(TwinAction.WORKLOG_ADD_ALIEN));
            verify(entitySmartService).saveAllAndLog(any(), eq(worklogRepository));
        }

        @Test
        void emptyUserId_defaultsToCurrentUser_andSkipsPermissionCheck() throws ServiceException {
            stubTwinLookup();

            WorklogEntity worklog = newWorklog(null).setUserId(null).setAuthorUserId(null).setLoggedAt(null);
            List<WorklogEntity> result = worklogService.createWorklogs(List.of(worklog));

            assertEquals(currentUserId, result.getFirst().getUserId());
            assertEquals(currentUserId, result.getFirst().getAuthorUserId());
            assertNotNull(result.getFirst().getLoggedAt());
            verify(permissionService, never()).currentUserHasPermission(any(Permissions.class));
        }

        @Test
        void nullTwinId_throws() {
            WorklogEntity worklog = newWorklog(null).setTwinId(null);

            assertThrows(ServiceException.class, () -> worklogService.createWorklogs(List.of(worklog)));
        }
    }

    @Nested
    class UpdateWorklogs {

        @BeforeEach
        void stubCurrentUser() throws ServiceException {
            stubAuth();
        }

        private void stubFind(WorklogEntity... dbEntities) throws ServiceException {
            doReturn(kitOf(dbEntities)).when(worklogService).findEntitiesSafe(ArgumentMatchers.<Collection<UUID>>any());
        }

        @Test
        void ownEntry_updatedAndChangedAtSet() throws ServiceException {
            WorklogEntity db = newWorklog(currentUserId).setDescription("old");
            stubFind(db);

            WorklogEntity update = new WorklogEntity().setId(worklogId).setMinutesSpent(60);
            List<WorklogEntity> result = worklogService.updateWorklogs(List.of(update));

            assertEquals(60, db.getMinutesSpent());
            assertEquals("old", db.getDescription());
            assertNotNull(db.getChangedAt());
            assertEquals(1, result.size());
            verify(worklogActionService).checkAllowed(anyList(), eq(WorklogAction.EDIT));
            verify(entitySmartService).saveAllAndLogChanges(anyList(), eq(worklogRepository), any(StringBuilder.class));
        }

        @Test
        void noFieldChanges_nothingSaved() throws ServiceException {
            WorklogEntity db = newWorklog(currentUserId);
            stubFind(db);

            WorklogEntity update = new WorklogEntity().setId(worklogId).setMinutesSpent(30);
            worklogService.updateWorklogs(List.of(update));

            assertNull(db.getChangedAt());
            verify(entitySmartService, never()).saveAllAndLogChanges(any(), any(), any(StringBuilder.class));
        }

        @Test
        void editDenied_propagates() throws ServiceException {
            WorklogEntity db = newWorklog(alienUserId);
            stubFind(db);
            doThrow(new ServiceException(ErrorCodeTwins.TWIN_ACTION_NOT_AVAILABLE, "The action[EDIT] not available"))
                    .when(worklogActionService).checkAllowed(anyList(), eq(WorklogAction.EDIT));

            WorklogEntity update = new WorklogEntity().setId(worklogId).setMinutesSpent(60);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> worklogService.updateWorklogs(List.of(update)));

            assertTrue(ex.getMessage().contains("EDIT"));
            verify(entitySmartService, never()).saveAllAndLogChanges(any(), any(), any(StringBuilder.class));
        }

        @Test
        void reassignToAlienUser_actionDenied_throws() throws ServiceException {
            stubFind(newWorklog(currentUserId));
            UserEntity alien = new UserEntity();
            alien.setId(alienUserId);
            when(userService.findEntitiesSafe(ArgumentMatchers.<Collection<UUID>>any()))
                    .thenReturn(new Kit<>(List.of(alien), UserEntity::getId));
            when(permissionService.currentUserHasPermission(Permissions.WORKLOG_MANAGE)).thenReturn(false);
            doAnswer(inv -> {
                if (inv.getArgument(1) == TwinAction.WORKLOG_ADD_ALIEN)
                    throw new ServiceException(ErrorCodeTwins.TWIN_ACTION_NOT_AVAILABLE, "The action[WORKLOG_ADD_ALIEN] is not available (deny-by-default)");
                return null;
            }).when(twinActionService).checkAllowed(anyList(), any(TwinAction.class));

            WorklogEntity update = new WorklogEntity().setId(worklogId).setUserId(alienUserId);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> worklogService.updateWorklogs(List.of(update)));

            assertTrue(ex.getMessage().contains(TwinAction.WORKLOG_ADD_ALIEN.name()));
            verify(entitySmartService, never()).saveAllAndLogChanges(any(), any(), any(StringBuilder.class));
        }

        @Test
        void reassignToAlienUser_withManage_saved() throws ServiceException {
            WorklogEntity db = newWorklog(currentUserId);
            stubFind(db);
            UserEntity alien = new UserEntity();
            alien.setId(alienUserId);
            when(userService.findEntitiesSafe(ArgumentMatchers.<Collection<UUID>>any()))
                    .thenReturn(new Kit<>(List.of(alien), UserEntity::getId));
            when(permissionService.currentUserHasPermission(Permissions.WORKLOG_MANAGE)).thenReturn(true);

            WorklogEntity update = new WorklogEntity().setId(worklogId).setUserId(alienUserId);
            List<WorklogEntity> result = worklogService.updateWorklogs(List.of(update));

            assertEquals(alienUserId, db.getUserId());
            assertNotNull(db.getChangedAt());
            assertEquals(1, result.size());
            verify(twinActionService, never()).checkAllowed(anyList(), eq(TwinAction.WORKLOG_ADD_ALIEN));
            verify(entitySmartService).saveAllAndLogChanges(anyList(), eq(worklogRepository), any(StringBuilder.class));
        }
    }

    @Nested
    class DeleteWorklogs {

        @Test
        void ownEntry_deleted() throws ServiceException {
            doReturn(kitOf(newWorklog(currentUserId))).when(worklogService)
                    .findEntitiesSafe(ArgumentMatchers.<Collection<UUID>>any());

            assertDoesNotThrow(() -> worklogService.deleteWorklogs(Set.of(worklogId)));

            verify(worklogActionService).checkAllowed(anyList(), eq(WorklogAction.DELETE));
            verify(entitySmartService).deleteAllAndLog(any(), eq(worklogRepository));
        }

        @Test
        void deleteDenied_propagates() throws ServiceException {
            doReturn(kitOf(newWorklog(alienUserId))).when(worklogService)
                    .findEntitiesSafe(ArgumentMatchers.<Collection<UUID>>any());
            doThrow(new ServiceException(ErrorCodeTwins.TWIN_ACTION_NOT_AVAILABLE, "The action[DELETE] not available"))
                    .when(worklogActionService).checkAllowed(anyList(), eq(WorklogAction.DELETE));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> worklogService.deleteWorklogs(Set.of(worklogId)));

            assertTrue(ex.getMessage().contains("DELETE"));
            verify(entitySmartService, never()).deleteAllAndLog(any(), any());
        }
    }
}
