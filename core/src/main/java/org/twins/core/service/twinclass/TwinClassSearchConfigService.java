package org.twins.core.service.twinclass;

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
import org.twins.core.dao.twinclass.*;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.TwinClassSearch;
import org.twins.core.domain.twinclass.TwinClassSearchConfigCreate;
import org.twins.core.domain.twinclass.TwinClassSearchConfigUpdate;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.TwinClassGroupField;
import org.twins.core.enums.sort.TwinClassSortField;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.classfinder.ClassFinder;
import org.twins.core.featurer.classfinder.sorter.ClassSorter;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.service.ConfiguredSearchService;

import java.util.*;
import java.util.function.Function;

@RequiredArgsConstructor
@Service
public class TwinClassSearchConfigService extends ConfiguredSearchService<TwinClassSearchEntity, TwinClassSearchPredicateEntity, TwinClassSearch, TwinClassEntity, TwinClassSortField, TwinClassGroupField> {
    private final TwinClassSearchRepository classSearchRepository;
    private final TwinClassSearchPredicateRepository classSearchPredicateRepository;
    private final TwinClassRepository twinClassRepository;
    private final TwinClassSearchService twinClassSearchService;

    @Override
    public CrudRepository<TwinClassSearchEntity, UUID> entityRepository() {
        return classSearchRepository;
    }

    @Override
    public Function<TwinClassSearchEntity, UUID> entityGetIdFunction() {
        return TwinClassSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinClassSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(TwinClassSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.TwinClassSearch.UNLIMITED;
    }

    @Override
    protected List<TwinClassSearchPredicateEntity> loadPredicates(TwinClassSearchEntity searchEntity) {
        return classSearchPredicateRepository.findByTwinClassSearchId(searchEntity.getId());
    }

    @Override
    protected Class<? extends SearchFinder<TwinClassSearch>> finderClass() {
        return ClassFinder.class;
    }

    @Override
    protected Class<? extends SearchSorter<TwinClassEntity>> sorterClass() {
        return ClassSorter.class;
    }

    @Override
    protected JpaSpecificationExecutor<TwinClassEntity> searchExecutor() {
        return twinClassRepository;
    }

    @Override
    protected TwinClassSearchService entitySearchService() {
        return twinClassSearchService;
    }

    /**
     * Batch create of configured searches. New searches always land in the caller's domain —
     * global (domain_id IS NULL) rows are managed via migrations only. Predicates are managed
     * via the dedicated predicate API.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassSearchEntity> createSearchConfigs(List<TwinClassSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList)) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_CREATE_REQUEST_EMPTY, "configured search create request has no items");
        }
        ApiUser apiUser = authService.getApiUser();
        List<TwinClassSearchEntity> searches = new ArrayList<>(createList.size());
        for (var create : createList) {
            HashMap<String, String> sorterParams = create.getSorterParams() != null ? create.getSorterParams() : new HashMap<>();
            validateAndPrepareFeaturer(create.getSorterFeaturerId(), sorterParams, ClassSorter.class);
            var search = new TwinClassSearchEntity()
                    .setId(UuidUtils.generate())
                    .setDomainId(apiUser.getDomainId())
                    .setName(create.getName())
                    .setForceSorting(Boolean.TRUE.equals(create.getForceSorting()))
                    .setClassSorterFeaturerId(create.getSorterFeaturerId())
                    .setClassSorterParams(sorterParams);
            validateEntityAndThrow(search, EntitySmartService.EntityValidateMode.beforeSave);
            searches.add(search);
        }
        classSearchRepository.saveAll(searches);
        return searches;
    }

    /**
     * Batch update with null-keeps-current semantics per field. Predicates are managed via the
     * dedicated predicate API.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassSearchEntity> updateSearchConfigs(List<TwinClassSearchConfigUpdate> updates) throws ServiceException {
        if (CollectionUtils.isEmpty(updates)) {
            return Collections.emptyList();
        }
        Set<UUID> ids = new HashSet<>(updates.size());
        for (var update : updates) {
            if (update.getId() == null || !ids.add(update.getId())) {
                throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_DUPLICATE_ID, "duplicate or empty search id in update batch: " + update.getId());
            }
        }
        Kit<TwinClassSearchEntity, UUID> searchesKit = findEntitiesSafe(new ArrayList<>(ids));
        ChangesHelperMulti<TwinClassSearchEntity> changes = new ChangesHelperMulti<>();
        List<TwinClassSearchEntity> allEntities = new ArrayList<>(updates.size());
        for (var update : updates) {
            var entity = searchesKit.get(update.getId());
            checkSystemReadOnly(entity);
            allEntities.add(entity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByValueIfNotNull(update.getName(), entity,
                    TwinClassSearchEntity::getName, TwinClassSearchEntity::setName, TwinClassSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getForceSorting(), entity,
                    TwinClassSearchEntity::getForceSorting, TwinClassSearchEntity::setForceSorting, TwinClassSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerField(entity, update.getSorterFeaturerId(), update.getSorterParams(),
                    TwinClassSearchEntity::getClassSorterFeaturerId, TwinClassSearchEntity::setClassSorterFeaturerId,
                    TwinClassSearchEntity::getClassSorterParams, TwinClassSearchEntity::setClassSorterParams,
                    TwinClassSearchEntity.Fields.classSorterFeaturerId, TwinClassSearchEntity.Fields.classSorterParams,
                    ClassSorter.class, changesHelper);
            changes.add(entity, changesHelper);
        }
        updateSafe(changes);
        return allEntities;
    }

    /**
     * Global rows (domain_id IS NULL) ship with the platform and are read-only via API — the caller
     * is expected to duplicate one into their own domain and edit the copy.
     */
    protected void checkSystemReadOnly(TwinClassSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_SYSTEM_READ_ONLY,
                    entity.logNormal() + " is a system configured search — duplicate it into your domain first");
        }
    }
}
