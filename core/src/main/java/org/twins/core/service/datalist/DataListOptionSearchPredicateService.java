package org.twins.core.service.datalist;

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
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateRepository;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateCreate;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.datalist.finder.DataListOptionFinder;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class DataListOptionSearchPredicateService extends EntitySecureFindServiceImpl<DataListOptionSearchPredicateEntity> {
    private final DataListOptionSearchPredicateRepository dataListOptionSearchPredicateRepository;
    @Lazy
    private final DataListOptionSearchConfigService dataListOptionSearchConfigService;

    @Override
    public CrudRepository<DataListOptionSearchPredicateEntity, UUID> entityRepository() {
        return dataListOptionSearchPredicateRepository;
    }

    @Override
    public Function<DataListOptionSearchPredicateEntity, UUID> entityGetIdFunction() {
        return DataListOptionSearchPredicateEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(DataListOptionSearchPredicateEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // the row has no domain of its own: it is readable only when its data list option search config is (the load runs the parent read check)
        loadDataListOptionSearch(entity);
        if (entity.getDataListOptionSearch() == null) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logNormal() + " has no accessible data list option search config");
            return true;
        }
        return false;
    }

    @Override
    public boolean validateEntity(DataListOptionSearchPredicateEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getDataListOptionSearchId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty dataListOptionSearchId");
        if (entity.getOptionFinderFeaturerId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty optionFinderFeaturerId");
        return true;
    }

    public void loadDataListOptionSearch(DataListOptionSearchPredicateEntity entity) throws ServiceException {
        loadDataListOptionSearch(Collections.singletonList(entity));
    }

    public void loadDataListOptionSearch(Collection<DataListOptionSearchPredicateEntity> entities) throws ServiceException {
        dataListOptionSearchConfigService.load(entities,
                DataListOptionSearchPredicateEntity::getDataListOptionSearchId,
                DataListOptionSearchPredicateEntity::getDataListOptionSearch,
                DataListOptionSearchPredicateEntity::setDataListOptionSearch);
    }

    /** The row is editable only when its data list option search config is (system rows are read-only). */
    private void checkEditable(DataListOptionSearchPredicateEntity entity) throws ServiceException {
        if (entity.getDataListOptionSearch() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " has no accessible data list option search config");
        dataListOptionSearchConfigService.checkEditable(entity.getDataListOptionSearch());
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<DataListOptionSearchPredicateEntity> createDataListOptionSearchPredicates(List<DataListOptionSearchPredicateCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        // one bulk read of the parents: also the domain read check for every referenced data list option search config
        Kit<DataListOptionSearchEntity, UUID> parentKit = dataListOptionSearchConfigService.findEntitiesSafe(createList.stream()
                .map(create -> create.getDataListOptionSearchPredicate().getDataListOptionSearchId())
                .collect(Collectors.toSet()));
        List<DataListOptionSearchPredicateEntity> entities = new ArrayList<>(createList.size());
        for (DataListOptionSearchPredicateCreate create : createList) {
            DataListOptionSearchPredicateEntity entity = create.getDataListOptionSearchPredicate();
            entity.setDataListOptionSearch(parentKit.get(entity.getDataListOptionSearchId()));
            checkEditable(entity);
            HashMap<String, String> optionFinderParams = entity.getOptionFinderParams() != null ? entity.getOptionFinderParams() : new HashMap<>();
            featurerService.checkValid(entity.getOptionFinderFeaturerId(), optionFinderParams, DataListOptionFinder.class);
            entity.setOptionFinderParams(featurerService.prepareForStore(entity.getOptionFinderFeaturerId(), optionFinderParams));
            entity.setId(UuidUtils.generate());
            entities.add(entity);
        }
        List<DataListOptionSearchPredicateEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<DataListOptionSearchPredicateEntity> updateDataListOptionSearchPredicates(List<DataListOptionSearchPredicateUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<DataListOptionSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getDataListOptionSearchPredicate().getId())
                .collect(Collectors.toList()));
        loadDataListOptionSearch(dbEntitiesKit.getList());
        ChangesHelperMulti<DataListOptionSearchPredicateEntity> changes = new ChangesHelperMulti<>();
        for (DataListOptionSearchPredicateUpdate update : updateList) {
            DataListOptionSearchPredicateEntity src = update.getDataListOptionSearchPredicate();
            DataListOptionSearchPredicateEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFeaturerFieldStrict(dbEntity, src.getOptionFinderFeaturerId(), src.getOptionFinderParams(),
                    DataListOptionSearchPredicateEntity::getOptionFinderFeaturerId, DataListOptionSearchPredicateEntity::setOptionFinderFeaturerId,
                    DataListOptionSearchPredicateEntity::getOptionFinderParams, DataListOptionSearchPredicateEntity::setOptionFinderParams,
                    DataListOptionSearchPredicateEntity.Fields.optionFinderFeaturerId, DataListOptionSearchPredicateEntity.Fields.optionFinderParams,
                    DataListOptionFinder.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteDataListOptionSearchPredicates(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<DataListOptionSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        loadDataListOptionSearch(dbEntitiesKit.getList());
        for (DataListOptionSearchPredicateEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        deleteSafe(dbEntitiesKit.getIdSet());
    }
}
