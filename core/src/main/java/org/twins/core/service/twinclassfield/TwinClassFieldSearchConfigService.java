package org.twins.core.service.twinclassfield;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.*;
import org.twins.core.domain.search.TwinClassFieldSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.TwinClassFieldGroupField;
import org.twins.core.enums.sort.TwinClassFieldSortField;
import org.twins.core.featurer.classfield.finder.FieldFinder;
import org.twins.core.featurer.classfield.sorter.FieldSorter;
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
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigCreate;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigUpdate;
import org.twins.core.exception.ErrorCodeTwins;

@Slf4j
@Service
@RequiredArgsConstructor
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

    /** Public view of the configured predicates (related-objects rendering); the protected loadPredicates stays the search-execution path. */
    public List<TwinClassFieldSearchPredicateEntity> getPredicates(TwinClassFieldSearchEntity searchEntity) {
        return loadPredicates(searchEntity);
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

    /** System rows (domain_id IS NULL, incl. UNLIMITED) are readable from every domain but never editable. */
    public void checkEditable(TwinClassFieldSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " is a system configured search and can not be changed");
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassFieldSearchEntity> createTwinClassFieldSearchConfigs(List<TwinClassFieldSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        UUID domainId = authService.getApiUser().getDomainId();
        List<TwinClassFieldSearchEntity> entities = new ArrayList<>(createList.size());
        for (TwinClassFieldSearchConfigCreate create : createList) {
            TwinClassFieldSearchEntity entity = create.getTwinClassFieldSearchConfig();
            HashMap<String, String> fieldSorterParams = entity.getFieldSorterParams() != null ? entity.getFieldSorterParams() : new HashMap<>();
            featurerService.checkValid(entity.getFieldSorterFeaturerId(), fieldSorterParams, FieldSorter.class);
            entity.setFieldSorterParams(featurerService.prepareForStore(entity.getFieldSorterFeaturerId(), fieldSorterParams));
            entity.setForceSorting(BooleanUtils.isTrue(entity.getForceSorting()));
            entity.setId(UuidUtils.generate());
            entity.setDomainId(domainId);
            entities.add(entity);
        }
        List<TwinClassFieldSearchEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassFieldSearchEntity> updateTwinClassFieldSearchConfigs(List<TwinClassFieldSearchConfigUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<TwinClassFieldSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getTwinClassFieldSearchConfig().getId())
                .collect(Collectors.toList()));
        ChangesHelperMulti<TwinClassFieldSearchEntity> changes = new ChangesHelperMulti<>();
        for (TwinClassFieldSearchConfigUpdate update : updateList) {
            TwinClassFieldSearchEntity src = update.getTwinClassFieldSearchConfig();
            TwinClassFieldSearchEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByEntity(src, dbEntity, TwinClassFieldSearchEntity::getName, TwinClassFieldSearchEntity::setName, TwinClassFieldSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, TwinClassFieldSearchEntity::getForceSorting, TwinClassFieldSearchEntity::setForceSorting, TwinClassFieldSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerFieldStrict(dbEntity, src.getFieldSorterFeaturerId(), src.getFieldSorterParams(),
                    TwinClassFieldSearchEntity::getFieldSorterFeaturerId, TwinClassFieldSearchEntity::setFieldSorterFeaturerId,
                    TwinClassFieldSearchEntity::getFieldSorterParams, TwinClassFieldSearchEntity::setFieldSorterParams,
                    TwinClassFieldSearchEntity.Fields.fieldSorterFeaturerId, TwinClassFieldSearchEntity.Fields.fieldSorterParams,
                    FieldSorter.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteTwinClassFieldSearchConfigs(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<TwinClassFieldSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        for (TwinClassFieldSearchEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        // children first: the FK to the header is not ON DELETE CASCADE in every table
        fieldSearchPredicateRepository.deleteByTwinClassFieldSearchIdIn(dbEntitiesKit.getIdSet());
        deleteSafeOrInUse(dbEntitiesKit.getIdSet(), "twin class field search config is still referenced by other settings and can not be deleted");
    }

    public void loadPredicateKit(TwinClassFieldSearchEntity entity) {
        loadPredicateKit(Collections.singletonList(entity));
    }

    public void loadPredicateKit(Collection<TwinClassFieldSearchEntity> entities) {
        loadKit(entities,
                TwinClassFieldSearchEntity::getId,
                TwinClassFieldSearchEntity::getPredicateKit,
                TwinClassFieldSearchEntity::setPredicateKit,
                fieldSearchPredicateRepository::findByTwinClassFieldSearchIdIn,
                TwinClassFieldSearchPredicateEntity::getId,
                TwinClassFieldSearchPredicateEntity::getTwinClassFieldSearchId,
                TwinClassFieldSearchPredicateEntity::setTwinClassFieldSearch);
    }
}
