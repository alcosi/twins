package org.twins.core.service.twin;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.ValidationResult;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.common.kit.KitGroupedObj;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.KitUtils;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.twins.core.dao.action.ActionRestrictionReasonEntity;
import org.twins.core.dao.action.TwinActionPermissionEntity;
import org.twins.core.dao.action.TwinActionPermissionRepository;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinRepository;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.validator.TwinActionValidatorRuleEntity;
import org.twins.core.dao.validator.TwinActionValidatorRuleRepository;
import org.twins.core.enums.action.TwinAction;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.action.ActionRestrictionReasonService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.twinvalidator.TwinValidatorService;
import org.twins.core.service.twinvalidator.TwinValidatorSetService;

import java.util.*;

@Lazy
@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinActionService {
    final TwinActionPermissionRepository twinActionPermissionRepository;
    final TwinActionValidatorRuleRepository twinActionValidatorRuleRepository;
    private final EntitySmartService entitySmartService;
    private final ActionRestrictionReasonService actionRestrictionReasonService;
    final TwinRepository twinRepository;
    @Lazy
    final TwinValidatorService twinValidatorService;
    @Lazy
    final TwinValidatorSetService twinValidatorSetService;
    @Lazy
    final PermissionService permissionService;

    public void loadActionRestrictionReasons(TwinEntity twinEntity) throws ServiceException {
        loadActionRestrictionReasons(Collections.singletonList(twinEntity));
    }

    public void loadActionRestrictionReasons(Collection<TwinEntity> twinEntityList) throws ServiceException {
        List<TwinEntity> needLoad = new ArrayList<>();
        for (TwinEntity twinEntity : twinEntityList)
            if (twinEntity.getActionsRestrictedReasons() == null && twinEntity.getActionsRestricted() != null && !twinEntity.getActionsRestricted().isEmpty())
                needLoad.add(twinEntity);
        if (needLoad.isEmpty())
            return;

        Set<UUID> allReasonIds = new HashSet<>();
        for (TwinEntity twinEntity : needLoad) {
            allReasonIds.addAll(twinEntity.getActionsRestricted().values());
        }

        if (allReasonIds.isEmpty())
            return;

        Kit<ActionRestrictionReasonEntity, UUID> reasonsKit = actionRestrictionReasonService.findEntitiesSafe(allReasonIds);

        for (TwinEntity twinEntity : needLoad) {
            Map<TwinAction, ActionRestrictionReasonEntity> actionsRestrictedReasons = new HashMap<>();
            for (Map.Entry<TwinAction, UUID> entry : twinEntity.getActionsRestricted().entrySet()) {
                ActionRestrictionReasonEntity reason = reasonsKit.get(entry.getValue());
                if (reason != null) {
                    actionsRestrictedReasons.put(entry.getKey(), reason);
                }
            }
            if (!actionsRestrictedReasons.isEmpty()) {
                twinEntity.setActionsRestrictedReasons(actionsRestrictedReasons);
            }
        }
    }

    public void loadClassProtectedActions(TwinClassEntity twinClassEntity) throws ServiceException {
        loadClassProtectedActions(Collections.singletonList(twinClassEntity));
    }

    public void loadClassProtectedActions(Collection<TwinClassEntity> srcCollection) throws ServiceException {
        List<TwinClassEntity> needLoadByPermissions = new ArrayList<>();
        List<TwinClassEntity> needLoadByValidators = new ArrayList<>();
        Set<UUID> needLoadByPermissionsClassIds = new HashSet<>();
        Set<UUID> needLoadBysValidatorsClassIds = new HashSet<>();
        for (TwinClassEntity twinClassEntity : srcCollection) {
            if (twinClassEntity.getActionsProtectedByPermission() == null) {
                needLoadByPermissionsClassIds.addAll(twinClassEntity.getExtendedClassIdSet()); // rules are inherited
                needLoadByPermissions.add(twinClassEntity);
            }
            if (twinClassEntity.getActionsProtectedByValidatorRules() == null) {
                needLoadBysValidatorsClassIds.addAll(twinClassEntity.getExtendedClassIdSet()); // rules are inherited
                needLoadByValidators.add(twinClassEntity);
            }
        }
        needLoadByPermissionsClassIds.remove(SystemIds.TwinClass.GLOBAL_ANCESTOR);
        if (!needLoadByPermissions.isEmpty()) {
            List<TwinActionPermissionEntity> twinClassActionPermissionEntities = twinActionPermissionRepository.findByTwinClassIdIn(needLoadByPermissionsClassIds);
            Map<TwinAction, Map<UUID, TwinActionPermissionEntity>> groupedByActionThenByClass = new HashMap<>();
            for (var twinActionPermissionEntity : twinClassActionPermissionEntities) {
                groupedByActionThenByClass.computeIfAbsent(twinActionPermissionEntity.getTwinAction(), k -> new HashMap<>()).put(twinActionPermissionEntity.getTwinClassId(), twinActionPermissionEntity);
            }
            for (TwinClassEntity twinClassEntity : needLoadByPermissions) {
                twinClassEntity.setActionsProtectedByPermission(new Kit<>(TwinActionPermissionEntity::getTwinAction));
                for (var action : TwinAction.values()) {
                    if (groupedByActionThenByClass.get(action) == null) {
                        continue; // protectedByPermission is not configured to any class
                    }
                    for (var extendsClassId : twinClassEntity.getExtendedClassIdSet()) { // set order is important
                        var actionPermission = groupedByActionThenByClass.get(action).get(extendsClassId);
                        if (actionPermission != null) {
                            twinClassEntity.getActionsProtectedByPermission().add(actionPermission);
                            break; // no need to go deeper
                        }
                    }
                }
            }
        }
        if (!needLoadByValidators.isEmpty()) {
            List<TwinActionValidatorRuleEntity> twinClassActionValidatorEntities = twinActionValidatorRuleRepository.findByTwinClassIdIn(needLoadBysValidatorsClassIds);
            twinValidatorService.loadValidators(twinClassActionValidatorEntities);
            Map<TwinAction, Map<UUID, List<TwinActionValidatorRuleEntity>>> groupedByActionThenByClass = new HashMap<>();
            for (var twinActionValidatorRuleEntity : twinClassActionValidatorEntities) {
                groupedByActionThenByClass
                        .computeIfAbsent(twinActionValidatorRuleEntity.getTwinAction(), k -> new HashMap<>())
                        .computeIfAbsent(twinActionValidatorRuleEntity.getTwinClassId(), k -> new ArrayList<>())
                        .add(twinActionValidatorRuleEntity);
            }
            for (TwinClassEntity twinClassEntity : needLoadByValidators) {
                twinClassEntity.setActionsProtectedByValidatorRules(new KitGrouped<>(TwinActionValidatorRuleEntity::getId, TwinActionValidatorRuleEntity::getTwinAction));
                for (var action : TwinAction.values()) {
                    if (groupedByActionThenByClass.get(action) == null) {
                        continue; // protectedByValidator is not configured to any class
                    }
                    for (var extendsClassId : twinClassEntity.getExtendedClassIdSet()) { // set order is important
                        List<TwinActionValidatorRuleEntity> rulesForClass = groupedByActionThenByClass.get(action).get(extendsClassId);
                        if (CollectionUtils.isNotEmpty(rulesForClass)) {
                            twinClassEntity.getActionsProtectedByValidatorRules().addAll(rulesForClass);
                            break; // nearest class with rules wins, take all of them
                        }
                    }
                }
            }
        }
    }

    public void loadActions(TwinEntity twinEntity) throws ServiceException {
        loadActions(Collections.singletonList(twinEntity));
    }

    /**
     * This method loads available actions for each `TwinEntity` object from the provided `twinEntityList`.
     * Every twin starts with {@code EnumSet.allOf(TwinAction)} (allow-by-default); the per-class loops
     * then CUT actions from it: permission-based and validator-based restrictions, and — for actions
     * with {@link TwinAction#isDefaultAllow()} == false — silent deny-by-default when the twin's class
     * has no explicit config row (granted only when explicitly protected AND the check passes).
     * Denials with a configured reason are recorded in `twin.actionsRestricted`; silent deny-by-default
     * cuts are not (there is no config row to take an action_restriction_reason_id from).
     * The processing is grouped by the entity's class (`TwinClassEntity`).
     *
     * @param twinEntityList collection of `TwinEntity` objects for which actions need to be loaded.
     * @throws ServiceException if an error occurs during permission or validation loading.
     */
    public void loadActions(Collection<TwinEntity> twinEntityList) throws ServiceException {
        // List of entities that need action loading (those with null actions)
        List<TwinEntity> needLoad = twinEntityList.stream()
                .filter(t -> t.getActions() == null)
                .toList();
        // If there are no entities requiring action loading, exit the method
        if (needLoad.isEmpty())
            return;

        // Group TwinEntity objects by class, so permissions and validators can be processed by class
        KitGroupedObj<TwinEntity, UUID, UUID, TwinClassEntity> groupedByClass = new KitGroupedObj<>(needLoad, TwinEntity::getId, TwinEntity::getTwinClassId, TwinEntity::getTwinClass);
        // Load class-protected actions for all involved classes
        loadClassProtectedActions(groupedByClass.getGroupingObjectMap().values());

        // Start allow-by-default for every twin; the loops below only CUT actions from this set
        // (deny-by-default actions without class config are cut right in the loop, see TwinAction.isDefaultAllow)
        for (TwinEntity twin : needLoad)
            twin.setActions(EnumSet.allOf(TwinAction.class));

        for (Map.Entry<UUID, List<TwinEntity>> entry : groupedByClass.getGroupedMap().entrySet()) {
            TwinClassEntity twinClassEntity = groupedByClass.getGroupingObject(entry.getKey());
            // Check each possible action (TwinAction) for permission and validator protection
            for (TwinAction twinAction : TwinAction.values()) {
                if (!isActionConfigured(twinClassEntity, twinAction)) {
                    // No config row on the class (incl. inherited):
                    // defaultAllow=true  → stays allowed (the initial allOf already covers it)
                    // defaultAllow=false → deny-by-default: cut the action for all twins, silently
                    //                      (no actionsRestricted entry — there is no config row
                    //                      to take an action_restriction_reason_id from)
                    if (!twinAction.isDefaultAllow())
                        for (TwinEntity twin : entry.getValue())
                            twin.getActions().remove(twinAction);
                    continue;
                }
                // List of entities needing validator checks FOR THIS ACTION
                List<TwinEntity> twinsNeedsValidatorCheck = checkPermissionRestrictions(entry.getValue(), twinClassEntity, twinAction);
                checkValidatorRestrictions(twinsNeedsValidatorCheck, twinClassEntity, twinAction);
            }
        }
    }

    /**
     * Checks permission restrictions for an action and returns list of twins that need validator checks.
     *
     * @param twins list of twins to check permissions for
     * @param twinClassEntity the twin class containing permission rules
     * @param twinAction the action to check
     * @return list of twins that passed permission check and need validator validation
     * @throws ServiceException if permission check fails
     */
    private List<TwinEntity> checkPermissionRestrictions(
            List<TwinEntity> twins,
            TwinClassEntity twinClassEntity,
            TwinAction twinAction) throws ServiceException {
        // Check if the action is protected by permissions
        TwinActionPermissionEntity permissionEntity = KitUtils.getOrNull(twinClassEntity.getActionsProtectedByPermission(), twinAction);
        if (permissionEntity == null) {
            // Action is not protected by permission, all twins need validator check
            return twins;
        }

        // Convert entities into permission check keys
        List<TwinEntity> twinsNeedsValidatorCheck = new ArrayList<>();
        Map<PermissionService.PermissionDetectKey, List<TwinEntity>> permissionDetectKeys = permissionService.convertToDetectKeys(twins);

        // Verify all keys with one batch SQL call: every key of this action shares the permission id
        Map<PermissionService.PermissionDetectKey, UUID> batchCheck = new LinkedHashMap<>();
        for (PermissionService.PermissionDetectKey permissionDetectKey : permissionDetectKeys.keySet())
            batchCheck.put(permissionDetectKey, permissionEntity.getPermissionId());
        Map<PermissionService.PermissionDetectKey, Boolean> permissionCheck = permissionService.hasPermissionBatch(batchCheck);

        // Loop through permission check keys and verify permission
        for (Map.Entry<PermissionService.PermissionDetectKey, List<TwinEntity>> keyEntry : permissionDetectKeys.entrySet()) {
            // If the permission is denied for an action, restrict the action for those entities
            if (!permissionCheck.getOrDefault(keyEntry.getKey(), false)) {
                for (TwinEntity twin : keyEntry.getValue())
                    restrict(twin, twinAction, permissionEntity.getActionRestrictionReasonId());
            } else {
                twinsNeedsValidatorCheck.addAll(keyEntry.getValue()); // If permission is granted, add to validator check list
            }
        }
        return twinsNeedsValidatorCheck;
    }

    /**
     * Checks validator restrictions for an action.
     * Twins are validated against rules sequentially; if a rule passes, the action is allowed for that twin.
     *
     * @param twins list of twins to validate
     * @param twinClassEntity the twin class containing validator rules
     * @param twinAction the action to check
     * @throws ServiceException if validation fails
     */
    private void checkValidatorRestrictions(
            List<TwinEntity> twins,
            TwinClassEntity twinClassEntity,
            TwinAction twinAction) throws ServiceException {
        if (CollectionUtils.isEmpty(twins) || KitUtils.isEmpty(twinClassEntity.getActionsProtectedByValidatorRules())) {
            return;
        }

        List<TwinActionValidatorRuleEntity> validatorRules = twinClassEntity.getActionsProtectedByValidatorRules().getGrouped(twinAction);
        if (CollectionUtils.isEmpty(validatorRules)) {
            return;
        }

        List<TwinActionValidatorRuleEntity> activeRules = validatorRules.stream().filter(TwinActionValidatorRuleEntity::isActive).toList();

        if (activeRules.isEmpty()) {
            return;
        }

        UUID restrictionReasonId = activeRules.getFirst().getActionRestrictionReasonId();
        Map<UUID, ValidationResult> results = twinValidatorSetService.isValid(twins, activeRules);

        for (TwinEntity twin : twins) {
            ValidationResult result = results.get(twin.getId());
            if (result.isValid()) {
                unrestrict(twin, twinAction);
            } else {
                if (twin.getActions().contains(twinAction)) {
                    log.info("Action {} RESTRICTED for {}, reason: {}", twinAction, twin.logShort(), restrictionReasonId);
                    restrict(twin, twinAction, restrictionReasonId);
                }
            }
        }
    }

    /**
     * Cuts the action from twin.actions and records the reason in twin.actionsRestricted.
     * The reason is stored only when given (a config row exists) and only once per action —
     * permission denial has priority over validator denial (permission check runs first).
     */
    private void restrict(TwinEntity twin, TwinAction action, UUID restrictionReasonId) {
        twin.getActions().remove(action);
        if (restrictionReasonId == null)
            return;
        if (twin.getActionsRestricted() == null)
            twin.setActionsRestricted(new HashMap<>());
        twin.getActionsRestricted().putIfAbsent(action, restrictionReasonId);
    }

    /**
     * Lifts the restriction for the action (validator passed). Normally a no-op: validator checks
     * run only on permission-passed twins, which were never restricted for this action.
     */
    private void unrestrict(TwinEntity twin, TwinAction action) {
        twin.getActions().add(action);
        if (twin.getActionsRestricted() != null && twin.getActionsRestricted().remove(action) != null) {
            log.info("Action {} ALLOWED for {}", action, twin.logShort());
            if (twin.getActionsRestricted().isEmpty())
                twin.setActionsRestricted(null); // keep the contract: null, not an empty map
        }
    }

    /**
     * True when the action is explicitly protected on the twin's class (a twin_action_permission row
     * or at least one twin_action_validator_rule row; inherited class config counts — the kits are
     * loaded with inheritance by {@link #loadClassProtectedActions}). Matters only for
     * deny-by-default actions ({@link TwinAction#isDefaultAllow()} == false).
     */
    private boolean isActionConfigured(TwinClassEntity twinClassEntity, TwinAction twinAction) {
        return KitUtils.getOrNull(twinClassEntity.getActionsProtectedByPermission(), twinAction) != null
                || KitUtils.isNotEmpty(twinClassEntity.getActionsProtectedByValidatorRules())
                && CollectionUtils.isNotEmpty(twinClassEntity.getActionsProtectedByValidatorRules().getGrouped(twinAction));
    }

    public void checkAllowed(UUID twinId, TwinAction action) throws ServiceException {
        checkAllowed(entitySmartService.findById(twinId, twinRepository, EntitySmartService.FindMode.ifEmptyThrows), action);
    }

    public void checkAllowed(TwinEntity twinEntity, TwinAction action) throws ServiceException {
        if (!isAllowed(twinEntity, action))
            throw new ServiceException(ErrorCodeTwins.TWIN_ACTION_NOT_AVAILABLE, "The action[" + action.name() + "] not available for " + twinEntity.logShort());
    }

    public void checkAllowed(Collection<TwinEntity> twinEntities, TwinAction action) throws ServiceException {
        loadActions(twinEntities);
        for (TwinEntity twinEntity : twinEntities) {
            if (!twinEntity.getActions().contains(action)) //todo refactor on smart load. no sense to load all actions
                throw new ServiceException(ErrorCodeTwins.TWIN_ACTION_NOT_AVAILABLE, "The action[" + action.name() + "] not available for " + twinEntity.logShort());
        }
    }

    public boolean isAllowed(TwinEntity twinEntity, TwinAction action) throws ServiceException {
        loadActions(twinEntity); //todo refactor on smart load. no sense to load all actions
        return twinEntity.getActions().contains(action);
    }
}
