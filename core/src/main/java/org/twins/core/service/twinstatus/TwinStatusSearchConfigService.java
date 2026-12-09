package org.twins.core.service.twinstatus;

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
import org.twins.core.dao.twin.*;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.TwinStatusSearch;
import org.twins.core.domain.twinstatus.TwinStatusSearchConfigCreate;
import org.twins.core.domain.twinstatus.TwinStatusSearchConfigUpdate;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.TwinStatusGroupField;
import org.twins.core.enums.sort.TwinStatusSortField;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.featurer.twinstatus.finder.TwinStatusFinder;
import org.twins.core.featurer.twinstatus.sorter.TwinStatusSorter;
import org.twins.core.service.ConfiguredSearchService;

import java.util.*;
import java.util.function.Function;

@RequiredArgsConstructor
@Service
public class TwinStatusSearchConfigService extends ConfiguredSearchService<TwinStatusSearchEntity, TwinStatusSearchPredicateEntity, TwinStatusSearch, TwinStatusEntity, TwinStatusSortField, TwinStatusGroupField> {
    private final TwinStatusSearchRepository twinStatusSearchRepository;
    private final TwinStatusSearchPredicateRepository twinStatusSearchPredicateRepository;
    private final TwinStatusRepository twinStatusRepository;
    private final TwinStatusSearchService twinStatusSearchService;

    @Override
    public CrudRepository<TwinStatusSearchEntity, UUID> entityRepository() {
        return twinStatusSearchRepository;
    }

    @Override
    public Function<TwinStatusSearchEntity, UUID> entityGetIdFunction() {
        return TwinStatusSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinStatusSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(TwinStatusSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.TwinStatusSearch.UNLIMITED;
    }

    @Override
    protected List<TwinStatusSearchPredicateEntity> loadPredicates(TwinStatusSearchEntity searchEntity) {
        return twinStatusSearchPredicateRepository.findByTwinStatusSearchId(searchEntity.getId());
    }

    @Override
    protected Class<? extends SearchFinder<TwinStatusSearch>> finderClass() {
        return TwinStatusFinder.class;
    }

    @Override
    protected Class<? extends SearchSorter<TwinStatusEntity>> sorterClass() {
        return TwinStatusSorter.class;
    }

    @Override
    protected JpaSpecificationExecutor<TwinStatusEntity> searchExecutor() {
        return twinStatusRepository;
    }

    @Override
    protected TwinStatusSearchService entitySearchService() {
        return twinStatusSearchService;
    }

    /**
     * Batch create of configured searches. New searches always land in the caller's domain —
     * global (domain_id IS NULL) rows are managed via migrations only. Predicates are managed
     * via the dedicated predicate API.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<TwinStatusSearchEntity> createSearchConfigs(List<TwinStatusSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList)) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_CREATE_REQUEST_EMPTY, "configured search create request has no items");
        }
        ApiUser apiUser = authService.getApiUser();
        List<TwinStatusSearchEntity> searches = new ArrayList<>(createList.size());
        for (var create : createList) {
            HashMap<String, String> sorterParams = create.getSorterParams() != null ? create.getSorterParams() : new HashMap<>();
            validateAndPrepareFeaturer(create.getSorterFeaturerId(), sorterParams, TwinStatusSorter.class);
            var search = new TwinStatusSearchEntity()
                    .setId(UuidUtils.generate())
                    .setDomainId(apiUser.getDomainId())
                    .setName(create.getName())
                    .setForceSorting(Boolean.TRUE.equals(create.getForceSorting()))
                    .setStatusSorterFeaturerId(create.getSorterFeaturerId())
                    .setStatusSorterParams(sorterParams);
            validateEntityAndThrow(search, EntitySmartService.EntityValidateMode.beforeSave);
            searches.add(search);
        }
        twinStatusSearchRepository.saveAll(searches);
        return searches;
    }

    /**
     * Batch update with null-keeps-current semantics per field. Predicates are managed via the
     * dedicated predicate API.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<TwinStatusSearchEntity> updateSearchConfigs(List<TwinStatusSearchConfigUpdate> updates) throws ServiceException {
        if (CollectionUtils.isEmpty(updates)) {
            return Collections.emptyList();
        }
        Set<UUID> ids = new HashSet<>(updates.size());
        for (var update : updates) {
            if (update.getId() == null || !ids.add(update.getId())) {
                throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_DUPLICATE_ID, "duplicate or empty search id in update batch: " + update.getId());
            }
        }
        Kit<TwinStatusSearchEntity, UUID> searchesKit = findEntitiesSafe(new ArrayList<>(ids));
        ChangesHelperMulti<TwinStatusSearchEntity> changes = new ChangesHelperMulti<>();
        List<TwinStatusSearchEntity> allEntities = new ArrayList<>(updates.size());
        for (var update : updates) {
            var entity = searchesKit.get(update.getId());
            checkSystemReadOnly(entity);
            allEntities.add(entity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByValueIfNotNull(update.getName(), entity,
                    TwinStatusSearchEntity::getName, TwinStatusSearchEntity::setName, TwinStatusSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getForceSorting(), entity,
                    TwinStatusSearchEntity::getForceSorting, TwinStatusSearchEntity::setForceSorting, TwinStatusSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerField(entity, update.getSorterFeaturerId(), update.getSorterParams(),
                    TwinStatusSearchEntity::getStatusSorterFeaturerId, TwinStatusSearchEntity::setStatusSorterFeaturerId,
                    TwinStatusSearchEntity::getStatusSorterParams, TwinStatusSearchEntity::setStatusSorterParams,
                    TwinStatusSearchEntity.Fields.statusSorterFeaturerId, TwinStatusSearchEntity.Fields.statusSorterParams,
                    TwinStatusSorter.class, changesHelper);
            changes.add(entity, changesHelper);
        }
        updateSafe(changes);
        return allEntities;
    }

    /**
     * Global rows (domain_id IS NULL) ship with the platform and are read-only via API — the caller
     * is expected to duplicate one into their own domain and edit the copy.
     */
    protected void checkSystemReadOnly(TwinStatusSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_SYSTEM_READ_ONLY,
                    entity.logNormal() + " is a system configured search — duplicate it into your domain first");
        }
    }
}
