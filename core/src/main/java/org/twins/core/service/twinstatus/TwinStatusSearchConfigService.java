package org.twins.core.service.twinstatus;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.*;
import org.twins.core.domain.search.TwinStatusSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.TwinStatusGroupField;
import org.twins.core.enums.sort.TwinStatusSortField;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.featurer.twinstatus.finder.TwinStatusFinder;
import org.twins.core.featurer.twinstatus.sorter.TwinStatusSorter;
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
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigCreate;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigUpdate;
import org.twins.core.exception.ErrorCodeTwins;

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

    /** System rows (domain_id IS NULL, incl. UNLIMITED) are readable from every domain but never editable. */
    public void checkEditable(TwinStatusSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " is a system configured search and can not be changed");
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinStatusSearchEntity> createTwinStatusSearchConfigs(List<TwinStatusSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        UUID domainId = authService.getApiUser().getDomainId();
        List<TwinStatusSearchEntity> entities = new ArrayList<>(createList.size());
        for (TwinStatusSearchConfigCreate create : createList) {
            TwinStatusSearchEntity entity = create.getTwinStatusSearchConfig();
            HashMap<String, String> statusSorterParams = entity.getStatusSorterParams() != null ? entity.getStatusSorterParams() : new HashMap<>();
            featurerService.checkValid(entity.getStatusSorterFeaturerId(), statusSorterParams, TwinStatusSorter.class);
            entity.setStatusSorterParams(featurerService.prepareForStore(entity.getStatusSorterFeaturerId(), statusSorterParams));
            entity.setForceSorting(BooleanUtils.isTrue(entity.getForceSorting()));
            entity.setId(UuidUtils.generate());
            entity.setDomainId(domainId);
            entities.add(entity);
        }
        List<TwinStatusSearchEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinStatusSearchEntity> updateTwinStatusSearchConfigs(List<TwinStatusSearchConfigUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<TwinStatusSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getTwinStatusSearchConfig().getId())
                .collect(Collectors.toList()));
        ChangesHelperMulti<TwinStatusSearchEntity> changes = new ChangesHelperMulti<>();
        for (TwinStatusSearchConfigUpdate update : updateList) {
            TwinStatusSearchEntity src = update.getTwinStatusSearchConfig();
            TwinStatusSearchEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByEntity(src, dbEntity, TwinStatusSearchEntity::getName, TwinStatusSearchEntity::setName, TwinStatusSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, TwinStatusSearchEntity::getForceSorting, TwinStatusSearchEntity::setForceSorting, TwinStatusSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerFieldStrict(dbEntity, src.getStatusSorterFeaturerId(), src.getStatusSorterParams(),
                    TwinStatusSearchEntity::getStatusSorterFeaturerId, TwinStatusSearchEntity::setStatusSorterFeaturerId,
                    TwinStatusSearchEntity::getStatusSorterParams, TwinStatusSearchEntity::setStatusSorterParams,
                    TwinStatusSearchEntity.Fields.statusSorterFeaturerId, TwinStatusSearchEntity.Fields.statusSorterParams,
                    TwinStatusSorter.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteTwinStatusSearchConfigs(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<TwinStatusSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        for (TwinStatusSearchEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        // children first: the FK to the header is not ON DELETE CASCADE in every table
        twinStatusSearchPredicateRepository.deleteByTwinStatusSearchIdIn(dbEntitiesKit.getIdSet());
        deleteSafeOrInUse(dbEntitiesKit.getIdSet(), "twin status search config is still referenced by other settings and can not be deleted");
    }

    public void loadPredicateKit(TwinStatusSearchEntity entity) {
        loadPredicateKit(Collections.singletonList(entity));
    }

    public void loadPredicateKit(Collection<TwinStatusSearchEntity> entities) {
        loadKit(entities,
                TwinStatusSearchEntity::getId,
                TwinStatusSearchEntity::getPredicateKit,
                TwinStatusSearchEntity::setPredicateKit,
                twinStatusSearchPredicateRepository::findByTwinStatusSearchIdIn,
                TwinStatusSearchPredicateEntity::getId,
                TwinStatusSearchPredicateEntity::getTwinStatusSearchId,
                TwinStatusSearchPredicateEntity::setTwinStatusSearch);
    }
}
