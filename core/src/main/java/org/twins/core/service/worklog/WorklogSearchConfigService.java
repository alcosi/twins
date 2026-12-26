package org.twins.core.service.worklog;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.worklog.*;
import org.twins.core.domain.search.WorklogSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.WorklogGroupField;
import org.twins.core.enums.sort.WorklogSortField;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.featurer.worklog.finder.WorklogFinder;
import org.twins.core.featurer.worklog.sorter.WorklogSorter;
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
import org.twins.core.domain.searchconfig.WorklogSearchConfigCreate;
import org.twins.core.domain.searchconfig.WorklogSearchConfigUpdate;
import org.twins.core.exception.ErrorCodeTwins;

@RequiredArgsConstructor
@Service
public class WorklogSearchConfigService extends ConfiguredSearchService<WorklogSearchEntity, WorklogSearchPredicateEntity, WorklogSearch, WorklogEntity, WorklogSortField, WorklogGroupField> {
    private final WorklogSearchRepository worklogSearchRepository;
    private final WorklogSearchPredicateRepository worklogSearchPredicateRepository;
    private final WorklogRepository worklogRepository;
    private final WorklogSearchService worklogSearchService;

    @Override
    public CrudRepository<WorklogSearchEntity, UUID> entityRepository() {
        return worklogSearchRepository;
    }

    @Override
    public Function<WorklogSearchEntity, UUID> entityGetIdFunction() {
        return WorklogSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(WorklogSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logShort(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(WorklogSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.WorklogSearch.UNLIMITED;
    }

    @Override
    protected List<WorklogSearchPredicateEntity> loadPredicates(WorklogSearchEntity searchEntity) {
        return worklogSearchPredicateRepository.findByWorklogSearchId(searchEntity.getId());
    }

    @Override
    protected Class<? extends SearchFinder<WorklogSearch>> finderClass() {
        return WorklogFinder.class;
    }

    @Override
    protected Class<? extends SearchSorter<WorklogEntity>> sorterClass() {
        return WorklogSorter.class;
    }

    @Override
    protected JpaSpecificationExecutor<WorklogEntity> searchExecutor() {
        return worklogRepository;
    }

    @Override
    protected WorklogSearchService entitySearchService() {
        return worklogSearchService;
    }

    /** System rows (domain_id IS NULL, incl. UNLIMITED) are readable from every domain but never editable. */
    public void checkEditable(WorklogSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " is a system configured search and can not be changed");
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<WorklogSearchEntity> createWorklogSearchConfigs(List<WorklogSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        UUID domainId = authService.getApiUser().getDomainId();
        List<WorklogSearchEntity> entities = new ArrayList<>(createList.size());
        for (WorklogSearchConfigCreate create : createList) {
            WorklogSearchEntity entity = create.getWorklogSearchConfig();
            HashMap<String, String> worklogSorterParams = entity.getWorklogSorterParams() != null ? entity.getWorklogSorterParams() : new HashMap<>();
            featurerService.checkValid(entity.getWorklogSorterFeaturerId(), worklogSorterParams, WorklogSorter.class);
            entity.setWorklogSorterParams(featurerService.prepareForStore(entity.getWorklogSorterFeaturerId(), worklogSorterParams));
            entity.setForceSorting(BooleanUtils.isTrue(entity.getForceSorting()));
            entity.setId(UuidUtils.generate());
            entity.setDomainId(domainId);
            entities.add(entity);
        }
        List<WorklogSearchEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<WorklogSearchEntity> updateWorklogSearchConfigs(List<WorklogSearchConfigUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<WorklogSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getWorklogSearchConfig().getId())
                .collect(Collectors.toList()));
        ChangesHelperMulti<WorklogSearchEntity> changes = new ChangesHelperMulti<>();
        for (WorklogSearchConfigUpdate update : updateList) {
            WorklogSearchEntity src = update.getWorklogSearchConfig();
            WorklogSearchEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByEntity(src, dbEntity, WorklogSearchEntity::getName, WorklogSearchEntity::setName, WorklogSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, WorklogSearchEntity::getForceSorting, WorklogSearchEntity::setForceSorting, WorklogSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerFieldStrict(dbEntity, src.getWorklogSorterFeaturerId(), src.getWorklogSorterParams(),
                    WorklogSearchEntity::getWorklogSorterFeaturerId, WorklogSearchEntity::setWorklogSorterFeaturerId,
                    WorklogSearchEntity::getWorklogSorterParams, WorklogSearchEntity::setWorklogSorterParams,
                    WorklogSearchEntity.Fields.worklogSorterFeaturerId, WorklogSearchEntity.Fields.worklogSorterParams,
                    WorklogSorter.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteWorklogSearchConfigs(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<WorklogSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        for (WorklogSearchEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        // children first: the FK to the header is not ON DELETE CASCADE in every table
        worklogSearchPredicateRepository.deleteByWorklogSearchIdIn(dbEntitiesKit.getIdSet());
        deleteSafeOrInUse(dbEntitiesKit.getIdSet(), "worklog search config is still referenced by other settings and can not be deleted");
    }

    public void loadPredicateKit(WorklogSearchEntity entity) {
        loadPredicateKit(Collections.singletonList(entity));
    }

    public void loadPredicateKit(Collection<WorklogSearchEntity> entities) {
        loadKit(entities,
                WorklogSearchEntity::getId,
                WorklogSearchEntity::getPredicateKit,
                WorklogSearchEntity::setPredicateKit,
                worklogSearchPredicateRepository::findByWorklogSearchIdIn,
                WorklogSearchPredicateEntity::getId,
                WorklogSearchPredicateEntity::getWorklogSearchId,
                WorklogSearchPredicateEntity::setWorklogSearch);
    }
}
