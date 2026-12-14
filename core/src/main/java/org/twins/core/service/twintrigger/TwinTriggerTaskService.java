package org.twins.core.service.twintrigger;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.trigger.TwinTriggerTaskEntity;
import org.twins.core.dao.trigger.TwinTriggerTaskRepository;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.enums.trigger.TwinTriggerTaskStatus;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.businessaccount.BusinessAccountService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinstatus.TwinStatusService;
import org.twins.core.service.user.UserService;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.UUID;
import java.util.function.Function;

@Getter
@Slf4j
@Service
@Lazy
@AllArgsConstructor
public class TwinTriggerTaskService extends EntitySecureFindServiceImpl<TwinTriggerTaskEntity> {
    private final TwinTriggerTaskRepository repository;
    private final AuthService authService;
    @Lazy
    private final TwinTriggerService twinTriggerService;
    private final BusinessAccountService businessAccountService;
    private final TwinStatusService twinStatusService;
    @Lazy
    private final TwinService twinService;
    @Lazy
    private final UserService userService;

    @Override
    public CrudRepository<TwinTriggerTaskEntity, UUID> entityRepository() {
        return repository;
    }

    @Override
    public Function<TwinTriggerTaskEntity, UUID> entityGetIdFunction() {
        return TwinTriggerTaskEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinTriggerTaskEntity entity, org.cambium.service.EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(TwinTriggerTaskEntity entity, org.cambium.service.EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return !isEntityReadDenied(entity, org.cambium.service.EntitySmartService.ReadPermissionCheckMode.none);
    }

    public void addTasks(Collection<TwinTriggerTaskEntity> tasks) throws ServiceException {
        if (CollectionUtils.isEmpty(tasks))
            return;
        log.info("Adding {} twin trigger tasks", tasks.size());
        ApiUser apiUser = authService.getApiUser();
        for (var task : tasks) {
            task
                    .setCreatedAt(Timestamp.from(Instant.now()))
                    .setCreatedByUserId(apiUser.getUserId())
                    .setBusinessAccountId(apiUser.getBusinessAccountId());
            if (task.getStatusId() == null)
                task.setStatusId(TwinTriggerTaskStatus.NEED_START);
        }
        entitySmartService.saveAllAndLog(tasks, repository);
    }

    public void loadBusinessAccount(TwinTriggerTaskEntity src) throws ServiceException {
        loadBusinessAccounts(Collections.singletonList(src));
    }

    public void loadBusinessAccounts(Collection<TwinTriggerTaskEntity> srcCollection) throws ServiceException {
        businessAccountService.load(srcCollection,
                TwinTriggerTaskEntity::getBusinessAccountId,
                TwinTriggerTaskEntity::getBusinessAccount,
                TwinTriggerTaskEntity::setBusinessAccount);
    }

    public void loadTwinTrigger(TwinTriggerTaskEntity src) throws ServiceException {
        loadTwinTriggers(Collections.singletonList(src));
    }

    public void loadTwinTriggers(Collection<TwinTriggerTaskEntity> srcCollection) throws ServiceException {
        twinTriggerService.load(srcCollection,
                TwinTriggerTaskEntity::getTwinTriggerId,
                TwinTriggerTaskEntity::getTwinTrigger,
                TwinTriggerTaskEntity::setTwinTrigger);
    }

    public void loadCreatedByUser(TwinTriggerTaskEntity src) throws ServiceException {
        loadCreatedByUser(Collections.singletonList(src));
    }

    public void loadCreatedByUser(Collection<TwinTriggerTaskEntity> srcCollection) throws ServiceException {
        userService.load(srcCollection,
                TwinTriggerTaskEntity::getCreatedByUserId,
                TwinTriggerTaskEntity::getCreatedByUser,
                TwinTriggerTaskEntity::setCreatedByUser);
    }

    public void loadTwin(TwinTriggerTaskEntity src) throws ServiceException {
        loadTwins(Collections.singletonList(src));
    }

    public void loadTwins(Collection<TwinTriggerTaskEntity> srcCollection) throws ServiceException {
        twinService.load(srcCollection,
                TwinTriggerTaskEntity::getTwinId,
                TwinTriggerTaskEntity::getTwin,
                TwinTriggerTaskEntity::setTwin);
    }

    /**
     * Unsafe twin load for the async scheduler path: no ApiUser / request context yet, so the secure
     * path (TwinService.isEntityReadDenied → AuthService.getApiUser on a request-scoped proxy) throws.
     * Domain/BA/user for ThreadLocal ApiUser are taken from the task + loaded twin afterward.
     */
    public void loadTwinUnsafe(TwinTriggerTaskEntity src) throws ServiceException {
        loadTwinsUnsafe(Collections.singletonList(src));
    }

    public void loadTwinsUnsafe(Collection<TwinTriggerTaskEntity> srcCollection) throws ServiceException {
        twinService.loadUnsafe(srcCollection,
                TwinTriggerTaskEntity::getTwinId,
                TwinTriggerTaskEntity::getTwin,
                TwinTriggerTaskEntity::setTwin);
    }

    public void loadPreviousTwinStatus(TwinTriggerTaskEntity src) throws ServiceException {
        loadPreviousTwinStatuses(Collections.singletonList(src));
    }

    public void loadPreviousTwinStatuses(Collection<TwinTriggerTaskEntity> srcCollection) throws ServiceException {
        twinStatusService.load(srcCollection,
                TwinTriggerTaskEntity::getPreviousTwinStatusId,
                TwinTriggerTaskEntity::getPreviousTwinStatus,
                TwinTriggerTaskEntity::setPreviousTwinStatus);
    }

    public TwinTriggerTaskEntity addSyncTask(UUID twinId, UUID twinTriggerId, UUID previousTwinStatusId) throws ServiceException {
        log.info("Adding sync trigger task for twin[{}], trigger[{}]", twinId, twinTriggerId);
        ApiUser apiUser = authService.getApiUser();
        Timestamp now = Timestamp.from(Instant.now());
        TwinTriggerTaskEntity syncTask = new TwinTriggerTaskEntity()
                .setTwinId(twinId)
                .setTwinTriggerId(twinTriggerId)
                .setPreviousTwinStatusId(previousTwinStatusId)
                .setStatusId(TwinTriggerTaskStatus.SYNC_EXECUTION)
                .setCreatedAt(now)
                .setDoneAt(now)
                .setCreatedByUserId(apiUser.getUserId())
                .setBusinessAccountId(apiUser.getBusinessAccountId());
        return saveSafe(syncTask);
    }

    @Transactional(rollbackFor = Throwable.class)
    public void runTrigger(TwinTriggerTaskEntity triggerTaskEntity, TwinStatusEntity dstTwinStatus) throws ServiceException {
        loadTwinTrigger(triggerTaskEntity);
        loadTwin(triggerTaskEntity);
        loadPreviousTwinStatus(triggerTaskEntity);
        twinTriggerService.runTrigger(
                triggerTaskEntity.getTwinTrigger(),
                triggerTaskEntity.getTwin(),
                triggerTaskEntity.getPreviousTwinStatus(),
                dstTwinStatus,
                triggerTaskEntity.getId());
    }
}
