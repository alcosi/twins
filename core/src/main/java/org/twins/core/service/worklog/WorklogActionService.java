package org.twins.core.service.worklog;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.EasyLoggable;
import org.cambium.common.ValidationResult;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.common.util.KitUtils;
import org.cambium.common.util.MapUtils;
import org.cambium.featurer.FeaturerService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.validator.TwinValidatorEntity;
import org.twins.core.dao.validator.WorklogActionAlienValidatorRuleEntity;
import org.twins.core.dao.validator.WorklogActionAlienValidatorRuleRepository;
import org.twins.core.dao.worklog.*;
import org.twins.core.enums.worklog.WorklogAction;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.twin.validator.TwinValidator;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.twinvalidator.TwinValidatorService;

import java.util.*;

/**
 * Comment-style action machinery for worklog (see {@code CommentActionService}); the only semantic
 * difference is that the "self" owner is {@code authorUserId} (who entered the log). Per-twin-class
 * rules apply: self actions can be restricted via {@code worklog_action_self}, alien actions are
 * granted via {@code worklog_action_alien_permission} / {@code worklog_action_alien_validator_rule}.
 * WORKLOG_MANAGE deliberately does NOT bypass this machinery — it only gates logging time for
 * another user on the create/reassign path (see {@code WorklogService}).
 */
@Lazy
@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class WorklogActionService {
    final WorklogActionAlienPermissionRepository worklogActionAlienPermissionRepository;
    final WorklogActionAlienValidatorRuleRepository worklogActionAlienValidatorRuleRepository;
    private final WorklogActionSelfRepository worklogActionSelfRepository;
    @Lazy
    final PermissionService permissionService;
    @Lazy
    final FeaturerService featurerService;
    @Lazy
    final TwinValidatorService twinValidatorService;

    private final AuthService authService;
    @Lazy
    private final WorklogService worklogService;

    public void loadWorklogActions(WorklogEntity worklog) throws ServiceException {
        if (worklog.getWorklogActions() != null)
            return;
        worklogService.loadTwin(worklog);
        if (worklog.getAuthorUserId().equals(authService.getApiUser().getUserId()))
            loadWorklogSelfActions(worklog);
        else
            loadWorklogAlienActions(worklog);
    }

    private void loadWorklogAlienActions(WorklogEntity worklog) throws ServiceException {
        TwinEntity twinEntity = worklog.getTwin();
        loadClassWorklogActionsAlienProtected(twinEntity.getTwinClass());
        if (KitUtils.isEmpty(twinEntity.getTwinClass().getWorklogAlienActionsProtectedByPermission()) && KitUtils.isEmpty(twinEntity.getTwinClass().getWorklogAlienActionsProtectedByValidatorRules())) {
            worklog.setWorklogActions(Collections.EMPTY_SET);
            return;
        }
        worklog.setWorklogActions(new HashSet<>());
        for (WorklogAction worklogAction : WorklogAction.values()) {
            WorklogActionAlienPermissionEntity worklogActionAlienPermission = twinEntity.getTwinClass().getWorklogAlienActionsProtectedByPermission().get(worklogAction);
            if (worklogActionAlienPermission != null) {
                if (permissionService.hasPermission(twinEntity, worklogActionAlienPermission.getPermissionId())) {
                    worklog.getWorklogActions().add(worklogAction);
                    continue; // current worklog action is permitted (we will not check validators)
                }
            }
            if (KitUtils.isEmpty(twinEntity.getTwinClass().getWorklogAlienActionsProtectedByValidatorRules())) {
                continue;
            }
            boolean isValid = true;
            for (WorklogActionAlienValidatorRuleEntity worklogActionAlienValidatorRule : twinEntity.getTwinClass().getWorklogAlienActionsProtectedByValidatorRules().getGrouped(worklogAction)) {
                if (!worklogActionAlienValidatorRule.isActive()) {
                    log.info("{} will not be used, since it is inactive.", worklogActionAlienValidatorRule.easyLog(EasyLoggable.Level.NORMAL));
                    continue;
                }
                twinValidatorService.loadValidators(twinEntity.getTwinClass().getWorklogAlienActionsProtectedByValidatorRules().getCollection());
                List<TwinValidatorEntity> sortedTwinValidators = new ArrayList<>(worklogActionAlienValidatorRule.getTwinValidatorKit().getList());
                sortedTwinValidators.sort(Comparator.comparing(TwinValidatorEntity::getOrder));
                isValid = true;
                for (TwinValidatorEntity twinValidatorEntity : sortedTwinValidators) {
                    if (!twinValidatorEntity.isActive()) {
                        log.info("{} from {} will not be used, since it is inactive.", twinValidatorEntity.easyLog(EasyLoggable.Level.NORMAL), worklogActionAlienValidatorRule.easyLog(EasyLoggable.Level.NORMAL));
                        continue;
                    }
                    TwinValidator twinValidator = featurerService.getFeaturer(twinValidatorEntity.getTwinValidatorFeaturerId(), TwinValidator.class);
                    ValidationResult validationResult = twinValidator.isValid(twinValidatorEntity.getTwinValidatorParams(), twinEntity, twinValidatorEntity.isInvert());
                    if (!validationResult.isValid()) {
                        log.error(validationResult.getMessage());
                        isValid = false;
                        break;
                    }
                }
                if (isValid) break;
            }
            if (isValid)
                worklog.getWorklogActions().add(worklogAction);
        }
    }

    private void loadWorklogSelfActions(WorklogEntity worklog) {
        TwinEntity twinEntity = worklog.getTwin();
        loadClassWorklogActionsSelfRestrict(twinEntity.getTwinClass());
        worklog.setWorklogActions(EnumSet.allOf(WorklogAction.class));
        if (KitUtils.isEmpty(twinEntity.getTwinClass().getWorklogSelfActionsRestriction()))
            return;
        for (WorklogAction action : twinEntity.getTwinClass().getWorklogSelfActionsRestriction().getIdSet()) {
            worklog.getWorklogActions().remove(action);
        }
    }

    public void loadClassWorklogActionsAlienProtected(TwinClassEntity twinClassEntity) {
        if (twinClassEntity.getWorklogAlienActionsProtectedByPermission() == null)
            twinClassEntity.setWorklogAlienActionsProtectedByPermission(new Kit<>(
                    worklogActionAlienPermissionRepository.findByTwinClassId(twinClassEntity.getId()),
                    WorklogActionAlienPermissionEntity::getWorklogAction));
        if (twinClassEntity.getWorklogAlienActionsProtectedByValidatorRules() == null)
            twinClassEntity.setWorklogAlienActionsProtectedByValidatorRules(new KitGrouped<>(
                    worklogActionAlienValidatorRuleRepository.findByTwinClassIdOrderByOrder(twinClassEntity.getId()),
                    WorklogActionAlienValidatorRuleEntity::getId,
                    WorklogActionAlienValidatorRuleEntity::getWorklogAction));
    }

    public void loadClassWorklogActionsSelfRestrict(TwinClassEntity twinClassEntity) {
        if (twinClassEntity.getWorklogSelfActionsRestriction() == null)
            twinClassEntity.setWorklogSelfActionsRestriction(new Kit<>(
                    worklogActionSelfRepository.findByTwinClassId(twinClassEntity.getId()),
                    WorklogActionSelfEntity::getRestrictWorklogAction));
    }

    public void loadClassWorklogActionsAlienProtected(Collection<TwinClassEntity> twinClassCollection) throws ServiceException {
        Map<UUID, TwinClassEntity> needLoadByPermissions = new HashMap<>();
        Map<UUID, TwinClassEntity> needLoadByValidators = new HashMap<>();
        for (TwinClassEntity twinClassEntity : twinClassCollection) {
            if (twinClassEntity.getWorklogAlienActionsProtectedByPermission() == null)
                needLoadByPermissions.put(twinClassEntity.getId(), twinClassEntity);
            if (twinClassEntity.getWorklogAlienActionsProtectedByValidatorRules() == null)
                needLoadByValidators.put(twinClassEntity.getId(), twinClassEntity);
        }
        if (MapUtils.isNotEmpty(needLoadByPermissions)) {
            List<WorklogActionAlienPermissionEntity> worklogActionAlienPermissionEntities = worklogActionAlienPermissionRepository.findByTwinClassIdIn(needLoadByPermissions.keySet());
            KitGrouped<WorklogActionAlienPermissionEntity, UUID, UUID> worklogActionGroupedByClass = new KitGrouped<>(worklogActionAlienPermissionEntities, WorklogActionAlienPermissionEntity::getId, WorklogActionAlienPermissionEntity::getTwinClassId);
            for (TwinClassEntity twinClassEntity : needLoadByPermissions.values()) {
                twinClassEntity.setWorklogAlienActionsProtectedByPermission(new Kit<>(worklogActionGroupedByClass.getGrouped(twinClassEntity.getId()), WorklogActionAlienPermissionEntity::getWorklogAction));
            }
        }
        if (MapUtils.isNotEmpty(needLoadByValidators)) {
            List<WorklogActionAlienValidatorRuleEntity> worklogActionValidatorEntities = worklogActionAlienValidatorRuleRepository.findByTwinClassIdIn(needLoadByValidators.keySet());
            twinValidatorService.loadValidators(worklogActionValidatorEntities);
            KitGrouped<WorklogActionAlienValidatorRuleEntity, UUID, UUID> worklogActionGroupedByClass = new KitGrouped<>(worklogActionValidatorEntities, WorklogActionAlienValidatorRuleEntity::getId, WorklogActionAlienValidatorRuleEntity::getTwinClassId);
            for (TwinClassEntity twinClassEntity : needLoadByValidators.values()) {
                twinClassEntity.setWorklogAlienActionsProtectedByValidatorRules(new KitGrouped<>(worklogActionGroupedByClass.getGrouped(twinClassEntity.getId()), WorklogActionAlienValidatorRuleEntity::getId, WorklogActionAlienValidatorRuleEntity::getWorklogAction));
            }
        }
    }

    public void loadClassWorklogActionsSelfRestrict(Collection<TwinClassEntity> twinClassCollection) {
        Map<UUID, TwinClassEntity> needLoad = new HashMap<>();
        for (TwinClassEntity twinClassEntity : twinClassCollection) {
            if (twinClassEntity.getWorklogSelfActionsRestriction() == null)
                needLoad.put(twinClassEntity.getId(), twinClassEntity);
        }
        if (MapUtils.isEmpty(needLoad))
            return;
        List<WorklogActionSelfEntity> worklogActionSelfEntities = worklogActionSelfRepository.findByTwinClassIdIn(needLoad.keySet());
        KitGrouped<WorklogActionSelfEntity, UUID, UUID> worklogActionGroupedByClass = new KitGrouped<>(worklogActionSelfEntities, WorklogActionSelfEntity::getId, WorklogActionSelfEntity::getTwinClassId);
        for (TwinClassEntity twinClassEntity : needLoad.values()) {
            twinClassEntity.setWorklogSelfActionsRestriction(new Kit<>(worklogActionGroupedByClass.getGrouped(twinClassEntity.getId()), WorklogActionSelfEntity::getRestrictWorklogAction));
        }
    }

    // this method can give some load speedup in case when input list of worklogs belong to different twins of different twin classes.
    // For example if it is called from worklog search API
    public void loadWorklogActions(Collection<WorklogEntity> worklogs) throws ServiceException {
        List<WorklogEntity> needLoad = new ArrayList<>();
        Set<TwinClassEntity> needLoadWorklogActionsAlienProtected = new HashSet<>();
        Set<TwinClassEntity> needLoadWorklogActionsSelfRestrict = new HashSet<>();
        TwinClassEntity twinClassEntity = null;
        UUID currentUserId = authService.getApiUser().getUserId();
        worklogService.loadTwin(worklogs);
        for (WorklogEntity worklog : worklogs) {
            if (worklog.getWorklogActions() != null)
                continue;
            needLoad.add(worklog);
            twinClassEntity = worklog.getTwin().getTwinClass();
            if (worklog.getAuthorUserId().equals(currentUserId) && twinClassEntity.getWorklogSelfActionsRestriction() == null)
                needLoadWorklogActionsSelfRestrict.add(twinClassEntity);
            else if (twinClassEntity.getWorklogAlienActionsProtectedByValidatorRules() == null || twinClassEntity.getWorklogAlienActionsProtectedByPermission() == null)
                needLoadWorklogActionsAlienProtected.add(twinClassEntity);
        }
        if (needLoad.isEmpty())
            return;
        if (!needLoadWorklogActionsAlienProtected.isEmpty()) //bulk load
            loadClassWorklogActionsAlienProtected(needLoadWorklogActionsAlienProtected);
        if (!needLoadWorklogActionsSelfRestrict.isEmpty()) //bulk load
            loadClassWorklogActionsSelfRestrict(needLoadWorklogActionsSelfRestrict);
        for (WorklogEntity worklog : needLoad) { //now it's N+1 safe to do it in loop because TwinClassEntities are already loaded with all necessary data
            loadWorklogActions(worklog);
        }
    }

    public void checkAllowed(WorklogEntity worklog, WorklogAction action) throws ServiceException {
        if (!isAllowed(worklog, action))
            throw denied(worklog, action);
    }

    public void checkAllowed(Collection<WorklogEntity> worklogs, WorklogAction action) throws ServiceException {
        loadWorklogActions(worklogs);
        for (WorklogEntity worklog : worklogs)
            if (!worklog.getWorklogActions().contains(action))
                throw denied(worklog, action);
    }

    public boolean isAllowed(WorklogEntity worklog, WorklogAction action) throws ServiceException {
        loadWorklogActions(worklog);
        return worklog.getWorklogActions().contains(action);
    }

    private ServiceException denied(WorklogEntity worklog, WorklogAction action) {
        String message = "The action[" + action.name() + "] not available for worklog[" + worklog.getId() + "]";
        if (worklog.getTwin() != null)
            message += " on " + worklog.getTwin().logNormal();
        return new ServiceException(ErrorCodeTwins.TWIN_ACTION_NOT_AVAILABLE, message);
    }
}
