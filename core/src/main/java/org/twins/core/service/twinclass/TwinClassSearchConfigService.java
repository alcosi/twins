package org.twins.core.service.twinclass;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.*;
import org.twins.core.domain.search.TwinClassSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.TwinClassGroupField;
import org.twins.core.enums.sort.TwinClassSortField;
import org.twins.core.featurer.classfinder.ClassFinder;
import org.twins.core.featurer.classfinder.sorter.ClassSorter;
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
import org.twins.core.domain.searchconfig.TwinClassSearchConfigCreate;
import org.twins.core.domain.searchconfig.TwinClassSearchConfigUpdate;
import org.twins.core.exception.ErrorCodeTwins;

@Slf4j
@Service
@RequiredArgsConstructor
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

    /** System rows (domain_id IS NULL, incl. UNLIMITED) are readable from every domain but never editable. */
    public void checkEditable(TwinClassSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " is a system configured search and can not be changed");
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassSearchEntity> createTwinClassSearchConfigs(List<TwinClassSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        UUID domainId = authService.getApiUser().getDomainId();
        List<TwinClassSearchEntity> entities = new ArrayList<>(createList.size());
        for (TwinClassSearchConfigCreate create : createList) {
            TwinClassSearchEntity entity = create.getTwinClassSearchConfig();
            HashMap<String, String> classSorterParams = entity.getClassSorterParams() != null ? entity.getClassSorterParams() : new HashMap<>();
            featurerService.checkValid(entity.getClassSorterFeaturerId(), classSorterParams, ClassSorter.class);
            entity.setClassSorterParams(featurerService.prepareForStore(entity.getClassSorterFeaturerId(), classSorterParams));
            entity.setForceSorting(BooleanUtils.isTrue(entity.getForceSorting()));
            entity.setId(UuidUtils.generate());
            entity.setDomainId(domainId);
            entities.add(entity);
        }
        List<TwinClassSearchEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassSearchEntity> updateTwinClassSearchConfigs(List<TwinClassSearchConfigUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<TwinClassSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getTwinClassSearchConfig().getId())
                .collect(Collectors.toList()));
        ChangesHelperMulti<TwinClassSearchEntity> changes = new ChangesHelperMulti<>();
        for (TwinClassSearchConfigUpdate update : updateList) {
            TwinClassSearchEntity src = update.getTwinClassSearchConfig();
            TwinClassSearchEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByEntity(src, dbEntity, TwinClassSearchEntity::getName, TwinClassSearchEntity::setName, TwinClassSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, TwinClassSearchEntity::getForceSorting, TwinClassSearchEntity::setForceSorting, TwinClassSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerFieldStrict(dbEntity, src.getClassSorterFeaturerId(), src.getClassSorterParams(),
                    TwinClassSearchEntity::getClassSorterFeaturerId, TwinClassSearchEntity::setClassSorterFeaturerId,
                    TwinClassSearchEntity::getClassSorterParams, TwinClassSearchEntity::setClassSorterParams,
                    TwinClassSearchEntity.Fields.classSorterFeaturerId, TwinClassSearchEntity.Fields.classSorterParams,
                    ClassSorter.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteTwinClassSearchConfigs(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<TwinClassSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        for (TwinClassSearchEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        // children first: the FK to the header is not ON DELETE CASCADE in every table
        classSearchPredicateRepository.deleteByTwinClassSearchIdIn(dbEntitiesKit.getIdSet());
        deleteSafeOrInUse(dbEntitiesKit.getIdSet(), "twin class search config is still referenced by other settings and can not be deleted");
    }

    public void loadPredicateKit(TwinClassSearchEntity entity) {
        loadPredicateKit(Collections.singletonList(entity));
    }

    public void loadPredicateKit(Collection<TwinClassSearchEntity> entities) {
        loadKit(entities,
                TwinClassSearchEntity::getId,
                TwinClassSearchEntity::getPredicateKit,
                TwinClassSearchEntity::setPredicateKit,
                classSearchPredicateRepository::findByTwinClassSearchIdIn,
                TwinClassSearchPredicateEntity::getId,
                TwinClassSearchPredicateEntity::getTwinClassSearchId,
                TwinClassSearchPredicateEntity::setTwinClassSearch);
    }
}
