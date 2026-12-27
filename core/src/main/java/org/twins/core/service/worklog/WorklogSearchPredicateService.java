package org.twins.core.service.worklog;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.worklog.WorklogSearchEntity;
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.dao.worklog.WorklogSearchPredicateRepository;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateCreate;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.worklog.finder.WorklogFinder;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class WorklogSearchPredicateService extends EntitySecureFindServiceImpl<WorklogSearchPredicateEntity> {
    private final WorklogSearchPredicateRepository worklogSearchPredicateRepository;
    @Lazy
    private final WorklogSearchConfigService worklogSearchConfigService;

    @Override
    public CrudRepository<WorklogSearchPredicateEntity, UUID> entityRepository() {
        return worklogSearchPredicateRepository;
    }

    @Override
    public Function<WorklogSearchPredicateEntity, UUID> entityGetIdFunction() {
        return WorklogSearchPredicateEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(WorklogSearchPredicateEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // the row has no domain of its own: it is readable only when its worklog search config is (the load runs the parent read check)
        loadWorklogSearch(entity);
        if (entity.getWorklogSearch() == null) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logNormal() + " has no accessible worklog search config");
            return true;
        }
        return false;
    }

    @Override
    public boolean validateEntity(WorklogSearchPredicateEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getWorklogSearchId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty worklogSearchId");
        if (entity.getWorklogFinderFeaturerId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty worklogFinderFeaturerId");
        return true;
    }

    public void loadWorklogSearch(WorklogSearchPredicateEntity entity) throws ServiceException {
        loadWorklogSearch(Collections.singletonList(entity));
    }

    public void loadWorklogSearch(Collection<WorklogSearchPredicateEntity> entities) throws ServiceException {
        worklogSearchConfigService.load(entities,
                WorklogSearchPredicateEntity::getWorklogSearchId,
                WorklogSearchPredicateEntity::getWorklogSearch,
                WorklogSearchPredicateEntity::setWorklogSearch);
    }

    /** The row is editable only when its worklog search config is (system rows are read-only). */
    private void checkEditable(WorklogSearchPredicateEntity entity) throws ServiceException {
        if (entity.getWorklogSearch() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " has no accessible worklog search config");
        worklogSearchConfigService.checkEditable(entity.getWorklogSearch());
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<WorklogSearchPredicateEntity> createWorklogSearchPredicates(List<WorklogSearchPredicateCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        // one bulk read of the parents: also the domain read check for every referenced worklog search config
        Kit<WorklogSearchEntity, UUID> parentKit = worklogSearchConfigService.findEntitiesSafe(createList.stream()
                .map(create -> create.getWorklogSearchPredicate().getWorklogSearchId())
                .collect(Collectors.toSet()));
        List<WorklogSearchPredicateEntity> entities = new ArrayList<>(createList.size());
        for (WorklogSearchPredicateCreate create : createList) {
            WorklogSearchPredicateEntity entity = create.getWorklogSearchPredicate();
            entity.setWorklogSearch(parentKit.get(entity.getWorklogSearchId()));
            checkEditable(entity);
            HashMap<String, String> worklogFinderParams = entity.getWorklogFinderParams() != null ? entity.getWorklogFinderParams() : new HashMap<>();
            featurerService.checkValid(entity.getWorklogFinderFeaturerId(), worklogFinderParams, WorklogFinder.class);
            entity.setWorklogFinderParams(featurerService.prepareForStore(entity.getWorklogFinderFeaturerId(), worklogFinderParams));
            entity.setId(UuidUtils.generate());
            entities.add(entity);
        }
        List<WorklogSearchPredicateEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<WorklogSearchPredicateEntity> updateWorklogSearchPredicates(List<WorklogSearchPredicateUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<WorklogSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getWorklogSearchPredicate().getId())
                .collect(Collectors.toList()));
        loadWorklogSearch(dbEntitiesKit.getList());
        ChangesHelperMulti<WorklogSearchPredicateEntity> changes = new ChangesHelperMulti<>();
        for (WorklogSearchPredicateUpdate update : updateList) {
            WorklogSearchPredicateEntity src = update.getWorklogSearchPredicate();
            WorklogSearchPredicateEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFeaturerFieldStrict(dbEntity, src.getWorklogFinderFeaturerId(), src.getWorklogFinderParams(),
                    WorklogSearchPredicateEntity::getWorklogFinderFeaturerId, WorklogSearchPredicateEntity::setWorklogFinderFeaturerId,
                    WorklogSearchPredicateEntity::getWorklogFinderParams, WorklogSearchPredicateEntity::setWorklogFinderParams,
                    WorklogSearchPredicateEntity.Fields.worklogFinderFeaturerId, WorklogSearchPredicateEntity.Fields.worklogFinderParams,
                    WorklogFinder.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteWorklogSearchPredicates(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<WorklogSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        loadWorklogSearch(dbEntitiesKit.getList());
        for (WorklogSearchPredicateEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        deleteSafe(dbEntitiesKit.getIdSet());
    }
}
