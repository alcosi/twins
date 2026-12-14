package org.twins.core.service.twinclassfield;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.twinclass.TwinClassFieldConditionEntity;
import org.twins.core.dao.twinclass.TwinClassFieldConditionRepository;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.twinclass.TwinClassFieldRuleEntity;
import org.twins.core.domain.field.rule.ConditionNode;
import org.twins.core.domain.twinclass.TwinClassFieldConditionTree;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.factory.multiplier.Multiplier;
import org.twins.core.service.twinclass.TwinClassService;

import java.util.*;
import java.util.function.Function;
import java.util.stream.StreamSupport;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinClassFieldConditionService extends EntitySecureFindServiceImpl<TwinClassFieldConditionEntity> {
    public static final int MAX_RECURSION_DEPTH = 5;

    private final TwinClassFieldConditionRepository twinClassFieldConditionRepository;

    @Lazy
    private final TwinClassService twinClassService;

    @Lazy
    private final TwinClassFieldService twinClassFieldService;


    public void loadConditions(TwinClassFieldRuleEntity ruleEntity) {
        loadConditions(Collections.singleton(ruleEntity));
    }

    public void loadConditions(Collection<TwinClassFieldRuleEntity> ruleEntities) {
        loadKit(
            ruleEntities,
            TwinClassFieldRuleEntity::getId,
            TwinClassFieldRuleEntity::getConditionKit,
            TwinClassFieldRuleEntity::setConditionKit,
            twinClassFieldConditionRepository::findByTwinClassFieldRuleIdIn,
                TwinClassFieldConditionEntity::getId,
            TwinClassFieldConditionEntity::getTwinClassFieldRuleId,
            TwinClassFieldConditionEntity::setTwinClassFieldRule);
    }

    public void loadBaseTwinClassField(TwinClassFieldConditionEntity conditionEntity) throws ServiceException {
        loadBaseTwinClassFields(Collections.singleton(conditionEntity));
    }

    public void loadBaseTwinClassFields(Collection<TwinClassFieldConditionEntity> entities) throws ServiceException {
        KitGrouped<TwinClassFieldConditionEntity, UUID, UUID> needLoad = new KitGrouped<>(TwinClassFieldConditionEntity::getId, TwinClassFieldConditionEntity::getBaseTwinClassFieldId);
        for (var entity : entities) {
            if (entity.getBaseTwinClassField() == null) {
                needLoad.add(entity);
            }
        }
        if (needLoad.isEmpty())
            return;
        Kit<TwinClassFieldEntity, UUID> loaded = twinClassFieldService.findEntitiesSafe(needLoad.getGroupedKeySet());
        for (var entity : needLoad) {
            entity.setBaseTwinClassField(loaded.get(entity.getBaseTwinClassFieldId()));
        }
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassFieldConditionEntity> updateConditions(Collection<TwinClassFieldConditionEntity> conditions) throws ServiceException {
        if (CollectionUtils.isEmpty(conditions))
            return Collections.emptyList();

        Kit<TwinClassFieldConditionEntity, UUID> dbConditionEntitiesKit = findEntitiesSafe(
                conditions.stream().map(TwinClassFieldConditionEntity::getId).toList()        );

        ChangesHelperMulti<TwinClassFieldConditionEntity> changes = new ChangesHelperMulti<>();
        List<TwinClassFieldConditionEntity> allEntities = dbConditionEntitiesKit.getList();

        for (var condition : conditions) {
            TwinClassFieldConditionEntity dbEntity = dbConditionEntitiesKit.get(condition.getId());
            ChangesHelper changesHelper = new ChangesHelper();

            updateEntityFieldByValue(condition.getBaseTwinClassFieldId(), dbEntity, TwinClassFieldConditionEntity::getBaseTwinClassFieldId, TwinClassFieldConditionEntity::setBaseTwinClassFieldId, TwinClassFieldConditionEntity.Fields.baseTwinClassFieldId, changesHelper);
            updateEntityFieldByValue(condition.getConditionOrder(), dbEntity, TwinClassFieldConditionEntity::getConditionOrder, TwinClassFieldConditionEntity::setConditionOrder, TwinClassFieldConditionEntity.Fields.conditionOrder, changesHelper);
            updateEntityFieldByValue(condition.getParentTwinClassFieldConditionId(), dbEntity, TwinClassFieldConditionEntity::getParentTwinClassFieldConditionId, TwinClassFieldConditionEntity::setParentTwinClassFieldConditionId, TwinClassFieldConditionEntity.Fields.parentTwinClassFieldConditionId, changesHelper);
            updateEntityFieldByValue(condition.getLogicOperatorId(), dbEntity, TwinClassFieldConditionEntity::getLogicOperatorId, TwinClassFieldConditionEntity::setLogicOperatorId, TwinClassFieldConditionEntity.Fields.logicOperatorId, changesHelper);
            updateEvaluatorFeaturer(dbEntity, condition.getConditionEvaluatorFeaturerId(), condition.getConditionEvaluatorParams(), changesHelper);

            changes.add(dbEntity, changesHelper);
        }

        updateSafe(changes);

        return allEntities;
    }

    public void updateEvaluatorFeaturer(TwinClassFieldConditionEntity dbConditionEntity, Integer newFeaturerId, HashMap<String, String> newFeaturerParams, ChangesHelper changesHelper) throws ServiceException {
        updateEntityFeaturerField(dbConditionEntity, newFeaturerId, newFeaturerParams,
                TwinClassFieldConditionEntity::getConditionEvaluatorFeaturerId, TwinClassFieldConditionEntity::setConditionEvaluatorFeaturerId,
                TwinClassFieldConditionEntity::getConditionEvaluatorParams, TwinClassFieldConditionEntity::setConditionEvaluatorParams,
                TwinClassFieldConditionEntity.Fields.conditionEvaluatorFeaturerId, TwinClassFieldConditionEntity.Fields.conditionEvaluatorParams,
                Multiplier.class, changesHelper);
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassFieldConditionEntity> createConditions(Collection<TwinClassFieldConditionEntity> conditions) throws ServiceException {
        if (CollectionUtils.isEmpty(conditions))
            return Collections.emptyList();

        for (TwinClassFieldConditionEntity condition : conditions) {
            condition.setId(UuidUtils.generate());
        }

        return StreamSupport.stream(saveSafe(conditions).spliterator(), false).toList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassFieldConditionEntity> createConditionsTree(Collection<TwinClassFieldConditionTree> conditionTrees) throws ServiceException {
        if (CollectionUtils.isEmpty(conditionTrees)) {
            return Collections.emptyList();
        }

        List<TwinClassFieldConditionEntity> allEntities = new ArrayList<>();

        for (TwinClassFieldConditionTree tree : conditionTrees) {
            List<TwinClassFieldConditionEntity> treeEntities = flattenConditionTree(tree);
            allEntities.addAll(treeEntities);
        }

        return StreamSupport.stream(saveSafe(allEntities).spliterator(), false).toList();
    }

    /**
     * Converts a condition tree into a flat list of entities
     */
    private List<TwinClassFieldConditionEntity> flattenConditionTree(TwinClassFieldConditionTree tree) throws ServiceException {
        List<TwinClassFieldConditionEntity> result = new ArrayList<>();
        flattenTreeRecursive(tree, null, result, 0);
        return result;
    }

    /**
     * Recursively traverses the tree and init entities
     */
    private void flattenTreeRecursive(TwinClassFieldConditionTree node,
                                      UUID parentId,
                                      List<TwinClassFieldConditionEntity> result,
                                      int currentDepth) throws ServiceException {
        if (currentDepth > MAX_RECURSION_DEPTH) {
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_CONDITION_DEPTH_EXCEEDED, " maximum depth is " + MAX_RECURSION_DEPTH);
        }

        TwinClassFieldConditionEntity entity = new TwinClassFieldConditionEntity()
                .setId(UuidUtils.generate())
                .setTwinClassFieldRuleId(node.getTwinClassFieldRuleId())
                .setBaseTwinClassFieldId(node.getBaseTwinClassFieldId())
                .setConditionOrder(node.getConditionOrder())
                .setConditionEvaluatorFeaturerId(node.getConditionEvaluatorFeaturerId())
                .setConditionEvaluatorParams(node.getConditionEvaluatorParams())
                .setLogicOperatorId(node.getLogicOperator())
                .setParentTwinClassFieldConditionId(parentId);

        result.add(entity);

        if (node.getChildConditions() != null && !node.getChildConditions().isEmpty()) {
            for (TwinClassFieldConditionTree childTree : node.getChildConditions()) {
                flattenTreeRecursive(childTree, entity.getId(), result, currentDepth + 1);
            }
        }
    }

    public void deleteConditions(UUID twinClassId) throws ServiceException {
        if (twinClassId == null)
            return;
        twinClassService.findEntitySafe(twinClassId);
        twinClassFieldConditionRepository.deleteByTwinClassId(twinClassId);
    }

    @Override
    public CrudRepository<TwinClassFieldConditionEntity, UUID> entityRepository() {
        return twinClassFieldConditionRepository;
    }

    @Override
    public Function<TwinClassFieldConditionEntity, UUID> entityGetIdFunction() {
        return TwinClassFieldConditionEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinClassFieldConditionEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // a condition has no domain of its own - its visibility is the visibility of the base field it belongs to.
        // Bulk paths preload base fields via beforeReadChecks, so loadBaseTwinClassField here hits the already-loaded shortcut.
        // The old findEntitySafe call already ran this very permission check internally (double check)
        loadBaseTwinClassField(entity);
        TwinClassFieldEntity baseTwinClassField = entity.getBaseTwinClassField();
        if (baseTwinClassField == null) {
            // fail closed: a condition without a resolvable base field must not be readable
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logNormal() + " has no resolvable base twin class field");
            return true;
        }
        return twinClassFieldService.isEntityReadDenied(baseTwinClassField, readPermissionCheckMode);
    }

    @Override
    protected void beforeReadChecks(Kit<TwinClassFieldConditionEntity, UUID> entities, EntitySmartService.ReadPermissionCheckMode permissionCheckMode) throws ServiceException {
        if (EntitySmartService.ReadPermissionCheckMode.none == permissionCheckMode)
            return;
        // one bulk base field load for the whole batch: the per-entity isEntityReadDenied then hits the
        // already-loaded shortcut in loadBaseTwinClassField instead of one query per condition (N+1)
        loadBaseTwinClassFields(entities.getCollection());
    }

    @Override
    public boolean validateEntity(TwinClassFieldConditionEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (null == entity.getTwinClassFieldRuleId())
            return logErrorAndReturnFalse(entity.logNormal() + " empty twinClassFieldRuleId");
        if (null == entity.getBaseTwinClassFieldId())
            return logErrorAndReturnFalse(ErrorCodeTwins.TWIN_CLASS_FIELD_CONDITION_BASE_FIELD_NOT_SPECIFIED.getMessage());
        if (null == entity.getConditionEvaluatorFeaturerId())
            return logErrorAndReturnFalse(ErrorCodeTwins.TWIN_CLASS_FIELD_CONDITION_FEATURER_NOT_SPECIFIED.getMessage());
        switch (entityValidateMode) {
            case beforeSave:
                if (entity.getBaseTwinClassField() == null || !entity.getBaseTwinClassField().getId().equals(entity.getBaseTwinClassFieldId()))
                    entity.setBaseTwinClassField(twinClassFieldService.findEntitySafe(entity.getBaseTwinClassFieldId()));
            default:
        }
        return true;
    }

    public void buildConditionTree(TwinClassFieldRuleEntity rule) {
        if (rule.getConditionTreeNodes() != null) {
            return;
        }
        loadConditions(rule);
        var conditionTree = buildNewConditionTree(rule.getConditionKit().getCollection());
        rule.setConditionTreeNodes(conditionTree);
    }

    protected List<ConditionNode> buildNewConditionTree(Collection<TwinClassFieldConditionEntity> conditions) {
        if (CollectionUtils.isEmpty(conditions))
            return Collections.emptyList();
        Map<UUID, ConditionNode> nodesById = new HashMap<>();
        for (var condition : conditions) {
            nodesById.put(condition.getId(), new ConditionNode(condition, condition.getLogicOperatorId()));
        }

        List<ConditionNode> roots = new ArrayList<>();
        for (var condition : conditions) {
            ConditionNode node = nodesById.get(condition.getId());
            if (condition.getParentTwinClassFieldConditionId() != null
                    && nodesById.containsKey(condition.getParentTwinClassFieldConditionId())) {
                nodesById.get(condition.getParentTwinClassFieldConditionId()).getChildren().add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

}
