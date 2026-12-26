package org.twins.core.service.datalist;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.datalist.*;
import org.twins.core.domain.search.DataListOptionSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.DataListOptionGroupField;
import org.twins.core.enums.sort.DataListOptionSortField;
import org.twins.core.featurer.datalist.finder.DataListOptionFinder;
import org.twins.core.featurer.datalist.sorter.DataListOptionSorter;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.service.ConfiguredSearchService;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.BooleanUtils;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.UuidUtils;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.domain.searchconfig.DataListOptionSearchConfigCreate;
import org.twins.core.domain.searchconfig.DataListOptionSearchConfigUpdate;
import org.twins.core.exception.ErrorCodeTwins;

@RequiredArgsConstructor
@Service
public class DataListOptionSearchConfigService extends ConfiguredSearchService<DataListOptionSearchEntity, DataListOptionSearchPredicateEntity, DataListOptionSearch, DataListOptionEntity, DataListOptionSortField, DataListOptionGroupField> {
    private final DataListOptionSearchRepository dataListOptionSearchRepository;
    private final DataListOptionSearchPredicateRepository dataListOptionSearchPredicateRepository;
    private final DataListOptionRepository dataListOptionRepository;
    private final DataListOptionSearchService dataListOptionSearchService;

    @Override
    public CrudRepository<DataListOptionSearchEntity, UUID> entityRepository() {
        return dataListOptionSearchRepository;
    }

    @Override
    public Function<DataListOptionSearchEntity, UUID> entityGetIdFunction() {
        return DataListOptionSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(DataListOptionSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(DataListOptionSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.DataListOptionSearch.UNLIMITED;
    }

    @Override
    protected List<DataListOptionSearchPredicateEntity> loadPredicates(DataListOptionSearchEntity searchEntity) {
        return dataListOptionSearchPredicateRepository.findByDataListOptionSearchId(searchEntity.getId());
    }

    @Override
    protected Class<? extends SearchFinder<DataListOptionSearch>> finderClass() {
        return DataListOptionFinder.class;
    }

    @Override
    protected Class<? extends SearchSorter<DataListOptionEntity>> sorterClass() {
        return DataListOptionSorter.class;
    }

    @Override
    protected JpaSpecificationExecutor<DataListOptionEntity> searchExecutor() {
        return dataListOptionRepository;
    }

    @Override
    protected DataListOptionSearchService entitySearchService() {
        return dataListOptionSearchService;
    }

    /** System rows (domain_id IS NULL, incl. UNLIMITED) are readable from every domain but never editable. */
    public void checkEditable(DataListOptionSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " is a system configured search and can not be changed");
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<DataListOptionSearchEntity> createDataListOptionSearchConfigs(List<DataListOptionSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        UUID domainId = authService.getApiUser().getDomainId();
        List<DataListOptionSearchEntity> entities = new ArrayList<>(createList.size());
        for (DataListOptionSearchConfigCreate create : createList) {
            DataListOptionSearchEntity entity = create.getDataListOptionSearchConfig();
            HashMap<String, String> optionSorterParams = entity.getOptionSorterParams() != null ? entity.getOptionSorterParams() : new HashMap<>();
            featurerService.checkValid(entity.getOptionSorterFeaturerId(), optionSorterParams, DataListOptionSorter.class);
            entity.setOptionSorterParams(featurerService.prepareForStore(entity.getOptionSorterFeaturerId(), optionSorterParams));
            entity.setForceSorting(BooleanUtils.isTrue(entity.getForceSorting()));
            entity.setId(UuidUtils.generate());
            entity.setDomainId(domainId);
            entities.add(entity);
        }
        List<DataListOptionSearchEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<DataListOptionSearchEntity> updateDataListOptionSearchConfigs(List<DataListOptionSearchConfigUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<DataListOptionSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getDataListOptionSearchConfig().getId())
                .collect(Collectors.toList()));
        ChangesHelperMulti<DataListOptionSearchEntity> changes = new ChangesHelperMulti<>();
        for (DataListOptionSearchConfigUpdate update : updateList) {
            DataListOptionSearchEntity src = update.getDataListOptionSearchConfig();
            DataListOptionSearchEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByEntity(src, dbEntity, DataListOptionSearchEntity::getName, DataListOptionSearchEntity::setName, DataListOptionSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, DataListOptionSearchEntity::getForceSorting, DataListOptionSearchEntity::setForceSorting, DataListOptionSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerFieldStrict(dbEntity, src.getOptionSorterFeaturerId(), src.getOptionSorterParams(),
                    DataListOptionSearchEntity::getOptionSorterFeaturerId, DataListOptionSearchEntity::setOptionSorterFeaturerId,
                    DataListOptionSearchEntity::getOptionSorterParams, DataListOptionSearchEntity::setOptionSorterParams,
                    DataListOptionSearchEntity.Fields.optionSorterFeaturerId, DataListOptionSearchEntity.Fields.optionSorterParams,
                    DataListOptionSorter.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteDataListOptionSearchConfigs(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<DataListOptionSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        for (DataListOptionSearchEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        // children first: the FK to the header is not ON DELETE CASCADE in every table
        dataListOptionSearchPredicateRepository.deleteByDataListOptionSearchIdIn(dbEntitiesKit.getIdSet());
        deleteSafeOrInUse(dbEntitiesKit.getIdSet(), "data list option search config is still referenced by other settings and can not be deleted");
    }

    public void loadPredicateKit(DataListOptionSearchEntity entity) {
        loadPredicateKit(Collections.singletonList(entity));
    }

    public void loadPredicateKit(Collection<DataListOptionSearchEntity> entities) {
        loadKit(entities,
                DataListOptionSearchEntity::getId,
                DataListOptionSearchEntity::getPredicateKit,
                DataListOptionSearchEntity::setPredicateKit,
                dataListOptionSearchPredicateRepository::findByDataListOptionSearchIdIn,
                DataListOptionSearchPredicateEntity::getId,
                DataListOptionSearchPredicateEntity::getDataListOptionSearchId,
                DataListOptionSearchPredicateEntity::setDataListOptionSearch);
    }
}
