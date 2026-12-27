package org.twins.core.service.search;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dao.search.TwinSearchPredicateEntity;
import org.twins.core.dao.search.TwinSearchPredicateRepository;

import java.util.Collection;
import java.util.Collections;
import java.util.UUID;
import java.util.function.Function;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.springframework.context.annotation.Lazy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.UuidUtils;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.domain.searchconfig.TwinSearchPredicateCreate;
import org.twins.core.domain.searchconfig.TwinSearchPredicateUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.twin.finder.TwinFinder;

@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinSearchPredicateService extends EntitySecureFindServiceImpl<TwinSearchPredicateEntity> {

    private final TwinSearchPredicateRepository twinSearchPredicateRepository;
    @Lazy
    private final TwinSearchConfigService twinSearchConfigService;

    @Override
    public CrudRepository<TwinSearchPredicateEntity, UUID> entityRepository() {
        return twinSearchPredicateRepository;
    }

    @Override
    public Function<TwinSearchPredicateEntity, UUID> entityGetIdFunction() {
        return TwinSearchPredicateEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinSearchPredicateEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // the row has no domain of its own: it is readable only when its twin search config is (the load runs the parent read check)
        loadSearch(entity);
        if (entity.getSearch() == null) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logNormal() + " has no accessible twin search config");
            return true;
        }
        return false;
    }

    @Override
    public boolean validateEntity(TwinSearchPredicateEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    public void loadPredicates(TwinSearchEntity src) {
        loadPredicates(Collections.singletonList(src));
    }

    public void loadPredicates(Collection<TwinSearchEntity> srcList) {
        loadKit(srcList,
                TwinSearchEntity::getId,
                TwinSearchEntity::getSearchPredicateKit,
                TwinSearchEntity::setSearchPredicateKit,
                twinSearchPredicateRepository::findByTwinSearchIdIn,
                TwinSearchPredicateEntity::getId,
                TwinSearchPredicateEntity::getTwinSearchId,
                TwinSearchPredicateEntity::setSearch);
    }

    public void loadSearch(TwinSearchPredicateEntity entity) throws ServiceException {
        loadSearch(Collections.singletonList(entity));
    }

    public void loadSearch(Collection<TwinSearchPredicateEntity> entities) throws ServiceException {
        twinSearchConfigService.load(entities,
                TwinSearchPredicateEntity::getTwinSearchId,
                TwinSearchPredicateEntity::getSearch,
                TwinSearchPredicateEntity::setSearch);
    }

    /** The row is editable only when its twin search config is (system rows are read-only). */
    private void checkEditable(TwinSearchPredicateEntity entity) throws ServiceException {
        if (entity.getSearch() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " has no accessible twin search config");
        twinSearchConfigService.checkEditable(entity.getSearch());
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinSearchPredicateEntity> createTwinSearchPredicates(List<TwinSearchPredicateCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        // one bulk read of the parents: also the domain read check for every referenced twin search config
        Kit<TwinSearchEntity, UUID> parentKit = twinSearchConfigService.findEntitiesSafe(createList.stream()
                .map(create -> create.getTwinSearchPredicate().getTwinSearchId())
                .collect(Collectors.toSet()));
        List<TwinSearchPredicateEntity> entities = new ArrayList<>(createList.size());
        for (TwinSearchPredicateCreate create : createList) {
            TwinSearchPredicateEntity entity = create.getTwinSearchPredicate();
            entity.setSearch(parentKit.get(entity.getTwinSearchId()));
            checkEditable(entity);
            HashMap<String, String> twinFinderParams = entity.getTwinFinderParams() != null ? entity.getTwinFinderParams() : new HashMap<>();
            featurerService.checkValid(entity.getTwinFinderFeaturerId(), twinFinderParams, TwinFinder.class);
            entity.setTwinFinderParams(featurerService.prepareForStore(entity.getTwinFinderFeaturerId(), twinFinderParams));
            entity.setId(UuidUtils.generate());
            entities.add(entity);
        }
        List<TwinSearchPredicateEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinSearchPredicateEntity> updateTwinSearchPredicates(List<TwinSearchPredicateUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<TwinSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getTwinSearchPredicate().getId())
                .collect(Collectors.toList()));
        loadSearch(dbEntitiesKit.getList());
        ChangesHelperMulti<TwinSearchPredicateEntity> changes = new ChangesHelperMulti<>();
        for (TwinSearchPredicateUpdate update : updateList) {
            TwinSearchPredicateEntity src = update.getTwinSearchPredicate();
            TwinSearchPredicateEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByEntity(src, dbEntity, TwinSearchPredicateEntity::getDescription, TwinSearchPredicateEntity::setDescription, TwinSearchPredicateEntity.Fields.description, changesHelper);
            updateEntityFeaturerFieldStrict(dbEntity, src.getTwinFinderFeaturerId(), src.getTwinFinderParams(),
                    TwinSearchPredicateEntity::getTwinFinderFeaturerId, TwinSearchPredicateEntity::setTwinFinderFeaturerId,
                    TwinSearchPredicateEntity::getTwinFinderParams, TwinSearchPredicateEntity::setTwinFinderParams,
                    TwinSearchPredicateEntity.Fields.twinFinderFeaturerId, TwinSearchPredicateEntity.Fields.twinFinderParams,
                    TwinFinder.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteTwinSearchPredicates(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<TwinSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        loadSearch(dbEntitiesKit.getList());
        for (TwinSearchPredicateEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        deleteSafe(dbEntitiesKit.getIdSet());
    }
}
