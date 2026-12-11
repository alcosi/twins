package org.twins.core.service.worklog;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.dao.worklog.WorklogRepository;
import org.twins.core.enums.action.TwinAction;
import org.twins.core.enums.worklog.WorklogAction;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twin.TwinActionService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.user.UserService;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@Lazy
@RequiredArgsConstructor
public class WorklogService extends EntitySecureFindServiceImpl<WorklogEntity> {
    @Getter
    private final WorklogRepository worklogRepository;
    private final AuthService authService;
    private final TwinService twinService;
    private final TwinActionService twinActionService;
    private final UserService userService;
    private final PermissionService permissionService;
    private final WorklogActionService worklogActionService;

    /**
     * Batch time logging. The TwinAction.WORKLOG_ADD action is checked on every target twin for the
     * current (performing) user. authorUserId is always the current user; userId defaults to the
     * current user and may point at another user only via WORKLOG_MANAGE permission or the
     * WORKLOG_ADD_ALIEN twin action (deny-by-default).
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<WorklogEntity> createWorklogs(List<WorklogEntity> worklogs) throws ServiceException {
        if (CollectionUtils.isEmpty(worklogs))
            return Collections.emptyList();
        UUID currentUserId = authService.getApiUser().getUserId();
        if (worklogs.stream().anyMatch(w -> w.getTwinId() == null))
            throw new ServiceException(ErrorCodeCommon.ENTITY_INVALID, "worklog twinId is required");

        Set<UUID> twinIds = worklogs.stream().map(WorklogEntity::getTwinId).collect(Collectors.toSet());
        Kit<TwinEntity, UUID> twins = twinService.findEntitiesSafe(twinIds);
        twinActionService.checkAllowed(twins.getList(), TwinAction.WORKLOG_ADD);

        List<WorklogEntity> alienLogs = worklogs.stream().filter(w -> w.getUserId() != null && !w.getUserId().equals(currentUserId)).toList();
        checkAlienLoggingAllowed(
                alienLogs.stream().map(WorklogEntity::getUserId).collect(Collectors.toSet()),
                alienLogs.stream().map(w -> twins.get(w.getTwinId())).distinct().toList());

        LocalDate today = LocalDate.now();
        for (WorklogEntity worklog : worklogs) {
            worklog
                    .setAuthorUserId(currentUserId)
                    .setUserId(worklog.getUserId() == null ? currentUserId : worklog.getUserId())
                    .setLoggedAt(worklog.getLoggedAt() == null ? today : worklog.getLoggedAt());
        }
        saveSafe(worklogs);
        return worklogs;
    }

    /**
     * Batch update. WorklogAction.EDIT is checked per entry (see {@link WorklogActionService}):
     * authors edit own entries unless restricted per twin class, alien edits need the configured
     * permission/validator. Reassigning userId to another user requires WORKLOG_MANAGE or the
     * WORKLOG_ADD_ALIEN twin action on the entry's twin. authorUserId is immutable.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<WorklogEntity> updateWorklogs(List<WorklogEntity> updates) throws ServiceException {
        if (CollectionUtils.isEmpty(updates))
            return Collections.emptyList();
        UUID currentUserId = authService.getApiUser().getUserId();
        Kit<WorklogEntity, UUID> currentKit = findEntitiesSafe(updates.stream().map(WorklogEntity::getId).collect(Collectors.toSet()));
        worklogActionService.checkAllowed(currentKit.getList(), WorklogAction.EDIT);

        List<WorklogEntity> alienReassigned = new ArrayList<>();
        ChangesHelperMulti<WorklogEntity> changes = new ChangesHelperMulti<>();
        Timestamp now = Timestamp.from(Instant.now());
        for (WorklogEntity update : updates) {
            WorklogEntity entity = currentKit.get(update.getId());
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByValueIfNotNull(update.getMinutesSpent(), entity, WorklogEntity::getMinutesSpent, WorklogEntity::setMinutesSpent, WorklogEntity.Fields.minutesSpent, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getLoggedAt(), entity, WorklogEntity::getLoggedAt, WorklogEntity::setLoggedAt, WorklogEntity.Fields.loggedAt, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getDescription(), entity, WorklogEntity::getDescription, WorklogEntity::setDescription, WorklogEntity.Fields.description, changesHelper);
            // userId is applied manually: a change to another user triggers the alien-logging check below
            if (update.getUserId() != null && changesHelper.isChanged(WorklogEntity.Fields.userId, entity.getUserId(), update.getUserId())) {
                entity.setUserId(update.getUserId());
                if (!update.getUserId().equals(currentUserId))
                    alienReassigned.add(entity);
            }
            if (changesHelper.hasChanges()) {
                entity.setChangedAt(now);
                changes.add(entity, changesHelper);
            }
        }
        if (CollectionUtils.isNotEmpty(alienReassigned)) {
            loadTwin(alienReassigned);
            checkAlienLoggingAllowed(
                    alienReassigned.stream().map(WorklogEntity::getUserId).collect(Collectors.toSet()),
                    alienReassigned.stream().map(WorklogEntity::getTwin).filter(Objects::nonNull).distinct().toList());
        }
        updateSafe(changes);
        return currentKit.getList();
    }

    /**
     * Batch delete. WorklogAction.DELETE is checked per entry (see {@link WorklogActionService}):
     * authors delete own entries unless restricted per twin class, alien deletes need the configured
     * permission/validator.
     */
    @Transactional(rollbackFor = Throwable.class)
    public void deleteWorklogs(Set<UUID> worklogIds) throws ServiceException {
        if (CollectionUtils.isEmpty(worklogIds))
            return;
        Kit<WorklogEntity, UUID> currentKit = findEntitiesSafe(worklogIds);
        worklogActionService.checkAllowed(currentKit.getList(), WorklogAction.DELETE);
        // not deleteSafe(worklogIds): it would re-run findEntitiesSafe on the ids we already loaded
        entitySmartService.deleteAllAndLog(currentKit.getIdSet(), entityRepository());
    }

    /**
     * Logging time for another user (or reassigning an entry to another user) requires either the
     * WORKLOG_MANAGE permission (administration convention) or the WORKLOG_ADD_ALIEN twin action —
     * deny-by-default ({@link TwinAction#isDefaultAllow()} == false): granted only when explicitly
     * configured on the target twin's class AND passed. Target users are always validated for existence.
     */
    private void checkAlienLoggingAllowed(Set<UUID> alienUserIds, List<TwinEntity> alienTwins) throws ServiceException {
        if (alienUserIds.isEmpty())
            return;
        userService.findEntitiesSafe(alienUserIds);
        if (permissionService.currentUserHasPermission(Permissions.WORKLOG_MANAGE))
            return;
        twinActionService.checkAllowed(alienTwins, TwinAction.WORKLOG_ADD_ALIEN);
    }

    public void loadTwin(WorklogEntity entity) throws ServiceException {
        loadTwin(Collections.singletonList(entity));
    }

    public void loadTwin(Collection<WorklogEntity> entities) throws ServiceException {
        twinService.load(entities,
                WorklogEntity::getTwinId,
                WorklogEntity::getTwin,
                WorklogEntity::setTwin);
    }

    public void loadUser(WorklogEntity entity) throws ServiceException {
        loadUser(Collections.singletonList(entity));
    }

    public void loadUser(Collection<WorklogEntity> entities) throws ServiceException {
        userService.load(entities,
                WorklogEntity::getUserId,
                WorklogEntity::getUser,
                WorklogEntity::setUser);
    }

    public void loadAuthorUser(WorklogEntity entity) throws ServiceException {
        loadAuthorUser(Collections.singletonList(entity));
    }

    public void loadAuthorUser(Collection<WorklogEntity> entities) throws ServiceException {
        userService.load(entities,
                WorklogEntity::getAuthorUserId,
                WorklogEntity::getAuthorUser,
                WorklogEntity::setAuthorUser);
    }

    /**
     * Loads both user relations ({@code user} and {@code authorUser}) via a single batched
     * {@code findEntitiesSafe} on {@link UserService}. Prefer this over calling
     * {@link #loadUser(Collection)} and {@link #loadAuthorUser(Collection)} together.
     */
    public void loadUsers(WorklogEntity entity) throws ServiceException {
        loadUsers(Collections.singletonList(entity));
    }

    public void loadUsers(Collection<WorklogEntity> entities) throws ServiceException {
        userService.load(entities,
                new LoadedField<>(WorklogEntity::getUserId, WorklogEntity::getUser, WorklogEntity::setUser),
                new LoadedField<>(WorklogEntity::getAuthorUserId, WorklogEntity::getAuthorUser, WorklogEntity::setAuthorUser));
    }

    @Override
    public CrudRepository<WorklogEntity, UUID> entityRepository() {
        return worklogRepository;
    }

    @Override
    public Function<WorklogEntity, UUID> entityGetIdFunction() {
        return WorklogEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(WorklogEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // worklog has no domain_id; read isolation is enforced via the twin access filter in WorklogSearchService
        return false;
    }

    @Override
    public boolean validateEntity(WorklogEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getTwinId() == null || entity.getUserId() == null || entity.getAuthorUserId() == null)
            return logErrorAndReturnFalse("worklog[" + entity.getId() + "] twinId/userId/authorUserId are required");
        if (entity.getMinutesSpent() == null || entity.getMinutesSpent() <= 0)
            return logErrorAndReturnFalse("worklog[" + entity.getId() + "] minutesSpent must be positive");
        return true;
    }
}
