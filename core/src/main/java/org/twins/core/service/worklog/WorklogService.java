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
import org.twins.core.exception.ErrorCodeTwins;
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

    /**
     * Batch time logging. The TwinAction.WORKLOG_ADD action is checked on every target twin for the
     * current (performing) user. authorUserId is always the current user; userId defaults to the
     * current user and may point at another user only with the WORKLOG_MANAGE permission.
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

        checkAlienUsers(worklogs.stream().map(WorklogEntity::getUserId).filter(Objects::nonNull).collect(Collectors.toSet()), currentUserId);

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
     * Batch update. Only the log author may edit their own entries; editing entries of another
     * author requires WORKLOG_MANAGE. Reassigning userId to another user also requires WORKLOG_MANAGE.
     * authorUserId is immutable.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<WorklogEntity> updateWorklogs(List<WorklogEntity> updates) throws ServiceException {
        if (CollectionUtils.isEmpty(updates))
            return Collections.emptyList();
        UUID currentUserId = authService.getApiUser().getUserId();
        Kit<WorklogEntity, UUID> currentKit = findEntitiesSafe(updates.stream().map(WorklogEntity::getId).collect(Collectors.toSet()));
        checkAuthorsAreCurrent(currentKit.getList(), currentUserId, "edit");

        Set<UUID> newAlienUserIds = new HashSet<>();
        List<WorklogEntity> toSave = new ArrayList<>();
        Timestamp now = Timestamp.from(Instant.now());
        for (WorklogEntity update : updates) {
            WorklogEntity entity = currentKit.get(update.getId());
            ChangesHelper changesHelper = new ChangesHelper();
            if (update.getMinutesSpent() != null && changesHelper.isChanged(WorklogEntity.Fields.minutesSpent, entity.getMinutesSpent(), update.getMinutesSpent()))
                entity.setMinutesSpent(update.getMinutesSpent());
            if (update.getLoggedAt() != null && changesHelper.isChanged(WorklogEntity.Fields.loggedAt, entity.getLoggedAt(), update.getLoggedAt()))
                entity.setLoggedAt(update.getLoggedAt());
            if (update.getDescription() != null && changesHelper.isChanged(WorklogEntity.Fields.description, entity.getDescription(), update.getDescription()))
                entity.setDescription(update.getDescription());
            if (update.getUserId() != null && changesHelper.isChanged(WorklogEntity.Fields.userId, entity.getUserId(), update.getUserId())) {
                entity.setUserId(update.getUserId());
                if (!update.getUserId().equals(currentUserId))
                    newAlienUserIds.add(update.getUserId());
            }
            if (changesHelper.hasChanges()) {
                entity.setChangedAt(now);
                toSave.add(entity);
            }
        }
        checkAlienUsers(newAlienUserIds, currentUserId);
        if (CollectionUtils.isNotEmpty(toSave))
            saveSafe(toSave);
        return currentKit.getList();
    }

    /**
     * Batch delete. Only the log author may delete their own entries; deleting entries of another
     * author requires WORKLOG_MANAGE.
     */
    @Transactional(rollbackFor = Throwable.class)
    public void deleteWorklogs(Set<UUID> worklogIds) throws ServiceException {
        if (CollectionUtils.isEmpty(worklogIds))
            return;
        Kit<WorklogEntity, UUID> currentKit = findEntitiesSafe(worklogIds);
        checkAuthorsAreCurrent(currentKit.getList(), authService.getApiUser().getUserId(), "delete");
        deleteSafe(worklogIds);
    }

    private void checkAuthorsAreCurrent(List<WorklogEntity> entities, UUID currentUserId, String operation) throws ServiceException {
        boolean alien = entities.stream().anyMatch(w -> !w.getAuthorUserId().equals(currentUserId));
        if (alien && !permissionService.currentUserHasPermission(Permissions.WORKLOG_MANAGE))
            throw new ServiceException(ErrorCodeTwins.NO_REQUIRED_PERMISSION,
                    "Can not " + operation + " worklog entries of another author without " + Permissions.WORKLOG_MANAGE.name() + " permission");
    }

    private void checkAlienUsers(Set<UUID> userIds, UUID currentUserId) throws ServiceException {
        Set<UUID> alienUserIds = userIds.stream().filter(id -> !id.equals(currentUserId)).collect(Collectors.toSet());
        if (alienUserIds.isEmpty())
            return;
        if (!permissionService.currentUserHasPermission(Permissions.WORKLOG_MANAGE))
            throw new ServiceException(ErrorCodeTwins.NO_REQUIRED_PERMISSION,
                    "Logging time for another user requires " + Permissions.WORKLOG_MANAGE.name() + " permission");
        userService.findEntitiesSafe(alienUserIds);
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
        if (entity.getTwinId() == null || entity.getUserId() == null || entity.getAuthorUserId() == null) {
            log.error("worklog[{}] twinId/userId/authorUserId are required", entity.getId());
            return false;
        }
        if (entity.getMinutesSpent() == null || entity.getMinutesSpent() <= 0) {
            log.error("worklog[{}] minutesSpent must be positive", entity.getId());
            return false;
        }
        return true;
    }
}
