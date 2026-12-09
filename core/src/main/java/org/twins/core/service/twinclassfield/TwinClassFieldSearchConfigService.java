package org.twins.core.service.twinclassfield;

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
import org.twins.core.domain.search.TwinClassFieldSearch;
import org.twins.core.domain.twinclass.TwinClassFieldSearchConfigCreate;
import org.twins.core.domain.twinclass.TwinClassFieldSearchConfigUpdate;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.TwinClassFieldGroupField;
import org.twins.core.enums.sort.TwinClassFieldSortField;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.classfield.finder.FieldFinder;
import org.twins.core.featurer.classfield.sorter.FieldSorter;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.service.ConfiguredSearchService;

import java.util.*;
import java.util.function.Function;

@RequiredArgsConstructor
@Service
public class TwinClassFieldSearchConfigService extends ConfiguredSearchService<TwinClassFieldSearchEntity, TwinClassFieldSearchPredicateEntity, TwinClassFieldSearch, TwinClassFieldEntity, TwinClassFieldSortField, TwinClassFieldGroupField> {
    private final TwinClassFieldSearchRepository fieldSearchRepository;
    private final TwinClassFieldSearchPredicateRepository fieldSearchPredicateRepository;
    private final TwinClassFieldRepository twinClassFieldRepository;
    private final TwinClassFieldSearchService twinClassFieldSearchService;

    @Override
    public CrudRepository<TwinClassFieldSearchEntity, UUID> entityRepository() {
        return fieldSearchRepository;
    }

    @Override
    public Function<TwinClassFieldSearchEntity, UUID> entityGetIdFunction() {
        return TwinClassFieldSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinClassFieldSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(TwinClassFieldSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.TwinClassFieldSearch.UNLIMITED;
    }

    @Override
    protected List<TwinClassFieldSearchPredicateEntity> loadPredicates(TwinClassFieldSearchEntity searchEntity) {
        return fieldSearchPredicateRepository.findByTwinClassFieldSearchId(searchEntity.getId());
    }

    @Override
    protected Class<? extends SearchFinder<TwinClassFieldSearch>> finderClass() {
        return FieldFinder.class;
    }

    @Override
    protected Class<? extends SearchSorter<TwinClassFieldEntity>> sorterClass() {
        return FieldSorter.class;
    }

    @Override
    protected JpaSpecificationExecutor<TwinClassFieldEntity> searchExecutor() {
        return twinClassFieldRepository;
    }

    @Override
    protected TwinClassFieldSearchService entitySearchService() {
        return twinClassFieldSearchService;
    }

    /**
     * Batch create of configured searches. New searches always land in the caller's domain —
     * global (domain_id IS NULL) rows are managed via migrations only. Predicates are managed
     * via the dedicated predicate API.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassFieldSearchEntity> createSearchConfigs(List<TwinClassFieldSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList)) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_CREATE_REQUEST_EMPTY, "configured search create request has no items");
        }
        ApiUser apiUser = authService.getApiUser();
        List<TwinClassFieldSearchEntity> searches = new ArrayList<>(createList.size());
        for (var create : createList) {
            HashMap<String, String> sorterParams = create.getSorterParams() != null ? create.getSorterParams() : new HashMap<>();
            validateAndPrepareFeaturer(create.getSorterFeaturerId(), sorterParams, FieldSorter.class);
            var search = new TwinClassFieldSearchEntity()
                    .setId(UuidUtils.generate())
                    .setDomainId(apiUser.getDomainId())
                    .setName(create.getName())
                    .setForceSorting(Boolean.TRUE.equals(create.getForceSorting()))
                    .setFieldSorterFeaturerId(create.getSorterFeaturerId())
                    .setFieldSorterParams(sorterParams);
            validateEntityAndThrow(search, EntitySmartService.EntityValidateMode.beforeSave);
            searches.add(search);
        }
        fieldSearchRepository.saveAll(searches);
        return searches;
    }

    /**
     * Batch update with null-keeps-current semantics per field. Predicates are managed via the
     * dedicated predicate API.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassFieldSearchEntity> updateSearchConfigs(List<TwinClassFieldSearchConfigUpdate> updates) throws ServiceException {
        if (CollectionUtils.isEmpty(updates)) {
            return Collections.emptyList();
        }
        Set<UUID> ids = new HashSet<>(updates.size());
        for (var update : updates) {
            if (update.getId() == null || !ids.add(update.getId())) {
                throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_DUPLICATE_ID, "duplicate or empty search id in update batch: " + update.getId());
            }
        }
        Kit<TwinClassFieldSearchEntity, UUID> searchesKit = findEntitiesSafe(new ArrayList<>(ids));
        ChangesHelperMulti<TwinClassFieldSearchEntity> changes = new ChangesHelperMulti<>();
        List<TwinClassFieldSearchEntity> allEntities = new ArrayList<>(updates.size());
        for (var update : updates) {
            var entity = searchesKit.get(update.getId());
            checkSystemReadOnly(entity);
            allEntities.add(entity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByValueIfNotNull(update.getName(), entity,
                    TwinClassFieldSearchEntity::getName, TwinClassFieldSearchEntity::setName, TwinClassFieldSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getForceSorting(), entity,
                    TwinClassFieldSearchEntity::getForceSorting, TwinClassFieldSearchEntity::setForceSorting, TwinClassFieldSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerField(entity, update.getSorterFeaturerId(), update.getSorterParams(),
                    TwinClassFieldSearchEntity::getFieldSorterFeaturerId, TwinClassFieldSearchEntity::setFieldSorterFeaturerId,
                    TwinClassFieldSearchEntity::getFieldSorterParams, TwinClassFieldSearchEntity::setFieldSorterParams,
                    TwinClassFieldSearchEntity.Fields.fieldSorterFeaturerId, TwinClassFieldSearchEntity.Fields.fieldSorterParams,
                    FieldSorter.class, changesHelper);
            changes.add(entity, changesHelper);
        }
        updateSafe(changes);
        return allEntities;
    }

    /**
     * Global rows (domain_id IS NULL) ship with the platform and are read-only via API — the caller
     * is expected to duplicate one into their own domain and edit the copy.
     */
    protected void checkSystemReadOnly(TwinClassFieldSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_SYSTEM_READ_ONLY,
                    entity.logNormal() + " is a system configured search — duplicate it into your domain first");
        }
    }
}
