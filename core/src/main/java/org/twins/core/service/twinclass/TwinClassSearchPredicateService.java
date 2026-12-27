package org.twins.core.service.twinclass;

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
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateRepository;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateCreate;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.classfinder.ClassFinder;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinClassSearchPredicateService extends EntitySecureFindServiceImpl<TwinClassSearchPredicateEntity> {
    private final TwinClassSearchPredicateRepository twinClassSearchPredicateRepository;
    @Lazy
    private final TwinClassSearchConfigService twinClassSearchConfigService;

    @Override
    public CrudRepository<TwinClassSearchPredicateEntity, UUID> entityRepository() {
        return twinClassSearchPredicateRepository;
    }

    @Override
    public Function<TwinClassSearchPredicateEntity, UUID> entityGetIdFunction() {
        return TwinClassSearchPredicateEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinClassSearchPredicateEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // the row has no domain of its own: it is readable only when its twin class search config is (the load runs the parent read check)
        loadTwinClassSearch(entity);
        if (entity.getTwinClassSearch() == null) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logNormal() + " has no accessible twin class search config");
            return true;
        }
        return false;
    }

    @Override
    public boolean validateEntity(TwinClassSearchPredicateEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getTwinClassSearchId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty twinClassSearchId");
        if (entity.getClassFinderFeaturerId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty classFinderFeaturerId");
        return true;
    }

    public void loadTwinClassSearch(TwinClassSearchPredicateEntity entity) throws ServiceException {
        loadTwinClassSearch(Collections.singletonList(entity));
    }

    public void loadTwinClassSearch(Collection<TwinClassSearchPredicateEntity> entities) throws ServiceException {
        twinClassSearchConfigService.load(entities,
                TwinClassSearchPredicateEntity::getTwinClassSearchId,
                TwinClassSearchPredicateEntity::getTwinClassSearch,
                TwinClassSearchPredicateEntity::setTwinClassSearch);
    }

    /** The row is editable only when its twin class search config is (system rows are read-only). */
    private void checkEditable(TwinClassSearchPredicateEntity entity) throws ServiceException {
        if (entity.getTwinClassSearch() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " has no accessible twin class search config");
        twinClassSearchConfigService.checkEditable(entity.getTwinClassSearch());
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassSearchPredicateEntity> createTwinClassSearchPredicates(List<TwinClassSearchPredicateCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        // one bulk read of the parents: also the domain read check for every referenced twin class search config
        Kit<TwinClassSearchEntity, UUID> parentKit = twinClassSearchConfigService.findEntitiesSafe(createList.stream()
                .map(create -> create.getTwinClassSearchPredicate().getTwinClassSearchId())
                .collect(Collectors.toSet()));
        List<TwinClassSearchPredicateEntity> entities = new ArrayList<>(createList.size());
        for (TwinClassSearchPredicateCreate create : createList) {
            TwinClassSearchPredicateEntity entity = create.getTwinClassSearchPredicate();
            entity.setTwinClassSearch(parentKit.get(entity.getTwinClassSearchId()));
            checkEditable(entity);
            HashMap<String, String> classFinderParams = entity.getClassFinderParams() != null ? entity.getClassFinderParams() : new HashMap<>();
            featurerService.checkValid(entity.getClassFinderFeaturerId(), classFinderParams, ClassFinder.class);
            entity.setClassFinderParams(featurerService.prepareForStore(entity.getClassFinderFeaturerId(), classFinderParams));
            entity.setId(UuidUtils.generate());
            entities.add(entity);
        }
        List<TwinClassSearchPredicateEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassSearchPredicateEntity> updateTwinClassSearchPredicates(List<TwinClassSearchPredicateUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<TwinClassSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getTwinClassSearchPredicate().getId())
                .collect(Collectors.toList()));
        loadTwinClassSearch(dbEntitiesKit.getList());
        ChangesHelperMulti<TwinClassSearchPredicateEntity> changes = new ChangesHelperMulti<>();
        for (TwinClassSearchPredicateUpdate update : updateList) {
            TwinClassSearchPredicateEntity src = update.getTwinClassSearchPredicate();
            TwinClassSearchPredicateEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFeaturerFieldStrict(dbEntity, src.getClassFinderFeaturerId(), src.getClassFinderParams(),
                    TwinClassSearchPredicateEntity::getClassFinderFeaturerId, TwinClassSearchPredicateEntity::setClassFinderFeaturerId,
                    TwinClassSearchPredicateEntity::getClassFinderParams, TwinClassSearchPredicateEntity::setClassFinderParams,
                    TwinClassSearchPredicateEntity.Fields.classFinderFeaturerId, TwinClassSearchPredicateEntity.Fields.classFinderParams,
                    ClassFinder.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteTwinClassSearchPredicates(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<TwinClassSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        loadTwinClassSearch(dbEntitiesKit.getList());
        for (TwinClassSearchPredicateEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        deleteSafe(dbEntitiesKit.getIdSet());
    }
}
