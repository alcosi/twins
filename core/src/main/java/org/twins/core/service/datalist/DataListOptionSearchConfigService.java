package org.twins.core.service.datalist;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.datalist.*;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.datalist.DataListOptionSearchConfigCreate;
import org.twins.core.domain.datalist.DataListOptionSearchConfigUpdate;
import org.twins.core.domain.search.DataListOptionSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.DataListOptionGroupField;
import org.twins.core.enums.sort.DataListOptionSortField;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.datalist.finder.DataListOptionFinder;
import org.twins.core.featurer.datalist.sorter.DataListOptionSorter;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.service.ConfiguredSearchService;

import java.util.*;
import java.util.function.Function;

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

    /**
     * Batch create of configured searches. New searches always land in the caller's domain —
     * global (domain_id IS NULL) rows are managed via migrations only. Predicates are managed
     * via the dedicated predicate API.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<DataListOptionSearchEntity> createSearchConfigs(List<DataListOptionSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList)) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_CREATE_REQUEST_EMPTY, "configured search create request has no items");
        }
        ApiUser apiUser = authService.getApiUser();
        List<DataListOptionSearchEntity> searches = new ArrayList<>(createList.size());
        for (var create : createList) {
            HashMap<String, String> sorterParams = create.getSorterParams() != null ? create.getSorterParams() : new HashMap<>();
            validateAndPrepareFeaturer(create.getSorterFeaturerId(), sorterParams, DataListOptionSorter.class);
            var search = new DataListOptionSearchEntity()
                    .setId(UuidUtils.generate())
                    .setDomainId(apiUser.getDomainId())
                    .setName(create.getName())
                    .setForceSorting(Boolean.TRUE.equals(create.getForceSorting()))
                    .setOptionSorterFeaturerId(create.getSorterFeaturerId())
                    .setOptionSorterParams(sorterParams);
            validateEntityAndThrow(search, EntitySmartService.EntityValidateMode.beforeSave);
            searches.add(search);
        }
        dataListOptionSearchRepository.saveAll(searches);
        return searches;
    }

    /**
     * Batch update with null-keeps-current semantics per field. Predicates are managed via the
     * dedicated predicate API.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<DataListOptionSearchEntity> updateSearchConfigs(List<DataListOptionSearchConfigUpdate> updates) throws ServiceException {
        if (CollectionUtils.isEmpty(updates)) {
            return Collections.emptyList();
        }
        Set<UUID> ids = new HashSet<>(updates.size());
        for (var update : updates) {
            if (update.getId() == null || !ids.add(update.getId())) {
                throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_DUPLICATE_ID, "duplicate or empty search id in update batch: " + update.getId());
            }
        }
        Kit<DataListOptionSearchEntity, UUID> searchesKit = findEntitiesSafe(new ArrayList<>(ids));
        ChangesHelperMulti<DataListOptionSearchEntity> changes = new ChangesHelperMulti<>();
        List<DataListOptionSearchEntity> allEntities = new ArrayList<>(updates.size());
        for (var update : updates) {
            var entity = searchesKit.get(update.getId());
            checkSystemReadOnly(entity);
            allEntities.add(entity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByValueIfNotNull(update.getName(), entity,
                    DataListOptionSearchEntity::getName, DataListOptionSearchEntity::setName, DataListOptionSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getForceSorting(), entity,
                    DataListOptionSearchEntity::getForceSorting, DataListOptionSearchEntity::setForceSorting, DataListOptionSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerField(entity, update.getSorterFeaturerId(), update.getSorterParams(),
                    DataListOptionSearchEntity::getOptionSorterFeaturerId, DataListOptionSearchEntity::setOptionSorterFeaturerId,
                    DataListOptionSearchEntity::getOptionSorterParams, DataListOptionSearchEntity::setOptionSorterParams,
                    DataListOptionSearchEntity.Fields.optionSorterFeaturerId, DataListOptionSearchEntity.Fields.optionSorterParams,
                    DataListOptionSorter.class, changesHelper);
            changes.add(entity, changesHelper);
        }
        updateSafe(changes);
        return allEntities;
    }

    /**
     * Global rows (domain_id IS NULL) ship with the platform and are read-only via API — the caller
     * is expected to duplicate one into their own domain and edit the copy.
     */
    protected void checkSystemReadOnly(DataListOptionSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_SYSTEM_READ_ONLY,
                    entity.logNormal() + " is a system configured search — duplicate it into your domain first");
        }
    }
}
