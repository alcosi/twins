package org.twins.core.service.twinstatus;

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
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.dao.twin.TwinStatusSearchPredicateRepository;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateCreate;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.twinstatus.finder.TwinStatusFinder;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinStatusSearchPredicateService extends EntitySecureFindServiceImpl<TwinStatusSearchPredicateEntity> {
    private final TwinStatusSearchPredicateRepository twinStatusSearchPredicateRepository;
    @Lazy
    private final TwinStatusSearchConfigService twinStatusSearchConfigService;

    @Override
    public CrudRepository<TwinStatusSearchPredicateEntity, UUID> entityRepository() {
        return twinStatusSearchPredicateRepository;
    }

    @Override
    public Function<TwinStatusSearchPredicateEntity, UUID> entityGetIdFunction() {
        return TwinStatusSearchPredicateEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinStatusSearchPredicateEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // the row has no domain of its own: it is readable only when its twin status search config is (the load runs the parent read check)
        loadTwinStatusSearch(entity);
        if (entity.getTwinStatusSearch() == null) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logNormal() + " has no accessible twin status search config");
            return true;
        }
        return false;
    }

    @Override
    public boolean validateEntity(TwinStatusSearchPredicateEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getTwinStatusSearchId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty twinStatusSearchId");
        if (entity.getStatusFinderFeaturerId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty statusFinderFeaturerId");
        return true;
    }

    public void loadTwinStatusSearch(TwinStatusSearchPredicateEntity entity) throws ServiceException {
        loadTwinStatusSearch(Collections.singletonList(entity));
    }

    public void loadTwinStatusSearch(Collection<TwinStatusSearchPredicateEntity> entities) throws ServiceException {
        twinStatusSearchConfigService.load(entities,
                TwinStatusSearchPredicateEntity::getTwinStatusSearchId,
                TwinStatusSearchPredicateEntity::getTwinStatusSearch,
                TwinStatusSearchPredicateEntity::setTwinStatusSearch);
    }

    /** The row is editable only when its twin status search config is (system rows are read-only). */
    private void checkEditable(TwinStatusSearchPredicateEntity entity) throws ServiceException {
        if (entity.getTwinStatusSearch() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " has no accessible twin status search config");
        twinStatusSearchConfigService.checkEditable(entity.getTwinStatusSearch());
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinStatusSearchPredicateEntity> createTwinStatusSearchPredicates(List<TwinStatusSearchPredicateCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        // one bulk read of the parents: also the domain read check for every referenced twin status search config
        Kit<TwinStatusSearchEntity, UUID> parentKit = twinStatusSearchConfigService.findEntitiesSafe(createList.stream()
                .map(create -> create.getTwinStatusSearchPredicate().getTwinStatusSearchId())
                .collect(Collectors.toSet()));
        List<TwinStatusSearchPredicateEntity> entities = new ArrayList<>(createList.size());
        for (TwinStatusSearchPredicateCreate create : createList) {
            TwinStatusSearchPredicateEntity entity = create.getTwinStatusSearchPredicate();
            entity.setTwinStatusSearch(parentKit.get(entity.getTwinStatusSearchId()));
            checkEditable(entity);
            HashMap<String, String> statusFinderParams = entity.getStatusFinderParams() != null ? entity.getStatusFinderParams() : new HashMap<>();
            featurerService.checkValid(entity.getStatusFinderFeaturerId(), statusFinderParams, TwinStatusFinder.class);
            entity.setStatusFinderParams(featurerService.prepareForStore(entity.getStatusFinderFeaturerId(), statusFinderParams));
            entity.setId(UuidUtils.generate());
            entities.add(entity);
        }
        List<TwinStatusSearchPredicateEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinStatusSearchPredicateEntity> updateTwinStatusSearchPredicates(List<TwinStatusSearchPredicateUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<TwinStatusSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getTwinStatusSearchPredicate().getId())
                .collect(Collectors.toList()));
        loadTwinStatusSearch(dbEntitiesKit.getList());
        ChangesHelperMulti<TwinStatusSearchPredicateEntity> changes = new ChangesHelperMulti<>();
        for (TwinStatusSearchPredicateUpdate update : updateList) {
            TwinStatusSearchPredicateEntity src = update.getTwinStatusSearchPredicate();
            TwinStatusSearchPredicateEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFeaturerFieldStrict(dbEntity, src.getStatusFinderFeaturerId(), src.getStatusFinderParams(),
                    TwinStatusSearchPredicateEntity::getStatusFinderFeaturerId, TwinStatusSearchPredicateEntity::setStatusFinderFeaturerId,
                    TwinStatusSearchPredicateEntity::getStatusFinderParams, TwinStatusSearchPredicateEntity::setStatusFinderParams,
                    TwinStatusSearchPredicateEntity.Fields.statusFinderFeaturerId, TwinStatusSearchPredicateEntity.Fields.statusFinderParams,
                    TwinStatusFinder.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteTwinStatusSearchPredicates(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<TwinStatusSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        loadTwinStatusSearch(dbEntitiesKit.getList());
        for (TwinStatusSearchPredicateEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        deleteSafe(dbEntitiesKit.getIdSet());
    }
}
