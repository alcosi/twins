package org.twins.core.service.comment;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.comment.*;
import org.twins.core.domain.search.CommentSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.CommentGroupField;
import org.twins.core.enums.sort.CommentSortField;
import org.twins.core.featurer.comment.finder.CommentFinder;
import org.twins.core.featurer.comment.sorter.CommentSorter;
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
import org.twins.core.domain.searchconfig.CommentSearchConfigCreate;
import org.twins.core.domain.searchconfig.CommentSearchConfigUpdate;
import org.twins.core.exception.ErrorCodeTwins;

@RequiredArgsConstructor
@Service
public class CommentSearchConfigService extends ConfiguredSearchService<TwinCommentSearchEntity, TwinCommentSearchPredicateEntity, CommentSearch, TwinCommentEntity, CommentSortField, CommentGroupField> {
    private final TwinCommentSearchRepository twinCommentSearchRepository;
    private final TwinCommentSearchPredicateRepository twinCommentSearchPredicateRepository;
    private final TwinCommentRepository twinCommentRepository;
    private final CommentSearchService commentSearchService;

    @Override
    public CrudRepository<TwinCommentSearchEntity, UUID> entityRepository() {
        return twinCommentSearchRepository;
    }

    @Override
    public Function<TwinCommentSearchEntity, UUID> entityGetIdFunction() {
        return TwinCommentSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinCommentSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logShort(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(TwinCommentSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.TwinCommentSearch.UNLIMITED;
    }

    @Override
    protected List<TwinCommentSearchPredicateEntity> loadPredicates(TwinCommentSearchEntity searchEntity) {
        return twinCommentSearchPredicateRepository.findByTwinCommentSearchId(searchEntity.getId());
    }

    @Override
    protected Class<? extends SearchFinder<CommentSearch>> finderClass() {
        return CommentFinder.class;
    }

    @Override
    protected Class<? extends SearchSorter<TwinCommentEntity>> sorterClass() {
        return CommentSorter.class;
    }

    @Override
    protected JpaSpecificationExecutor<TwinCommentEntity> searchExecutor() {
        return twinCommentRepository;
    }

    @Override
    protected CommentSearchService entitySearchService() {
        return commentSearchService;
    }

    /** System rows (domain_id IS NULL, incl. UNLIMITED) are readable from every domain but never editable. */
    public void checkEditable(TwinCommentSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " is a system configured search and can not be changed");
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinCommentSearchEntity> createCommentSearchConfigs(List<CommentSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        UUID domainId = authService.getApiUser().getDomainId();
        List<TwinCommentSearchEntity> entities = new ArrayList<>(createList.size());
        for (CommentSearchConfigCreate create : createList) {
            TwinCommentSearchEntity entity = create.getCommentSearchConfig();
            HashMap<String, String> commentSorterParams = entity.getCommentSorterParams() != null ? entity.getCommentSorterParams() : new HashMap<>();
            featurerService.checkValid(entity.getCommentSorterFeaturerId(), commentSorterParams, CommentSorter.class);
            entity.setCommentSorterParams(featurerService.prepareForStore(entity.getCommentSorterFeaturerId(), commentSorterParams));
            entity.setForceSorting(BooleanUtils.isTrue(entity.getForceSorting()));
            entity.setId(UuidUtils.generate());
            entity.setDomainId(domainId);
            entities.add(entity);
        }
        List<TwinCommentSearchEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinCommentSearchEntity> updateCommentSearchConfigs(List<CommentSearchConfigUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<TwinCommentSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getCommentSearchConfig().getId())
                .collect(Collectors.toList()));
        ChangesHelperMulti<TwinCommentSearchEntity> changes = new ChangesHelperMulti<>();
        for (CommentSearchConfigUpdate update : updateList) {
            TwinCommentSearchEntity src = update.getCommentSearchConfig();
            TwinCommentSearchEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByEntity(src, dbEntity, TwinCommentSearchEntity::getName, TwinCommentSearchEntity::setName, TwinCommentSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, TwinCommentSearchEntity::getForceSorting, TwinCommentSearchEntity::setForceSorting, TwinCommentSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerFieldStrict(dbEntity, src.getCommentSorterFeaturerId(), src.getCommentSorterParams(),
                    TwinCommentSearchEntity::getCommentSorterFeaturerId, TwinCommentSearchEntity::setCommentSorterFeaturerId,
                    TwinCommentSearchEntity::getCommentSorterParams, TwinCommentSearchEntity::setCommentSorterParams,
                    TwinCommentSearchEntity.Fields.commentSorterFeaturerId, TwinCommentSearchEntity.Fields.commentSorterParams,
                    CommentSorter.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteCommentSearchConfigs(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<TwinCommentSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        for (TwinCommentSearchEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        // children first: the FK to the header is not ON DELETE CASCADE in every table
        twinCommentSearchPredicateRepository.deleteByTwinCommentSearchIdIn(dbEntitiesKit.getIdSet());
        deleteSafeOrInUse(dbEntitiesKit.getIdSet(), "comment search config is still referenced by other settings and can not be deleted");
    }

    public void loadPredicateKit(TwinCommentSearchEntity entity) {
        loadPredicateKit(Collections.singletonList(entity));
    }

    public void loadPredicateKit(Collection<TwinCommentSearchEntity> entities) {
        loadKit(entities,
                TwinCommentSearchEntity::getId,
                TwinCommentSearchEntity::getPredicateKit,
                TwinCommentSearchEntity::setPredicateKit,
                twinCommentSearchPredicateRepository::findByTwinCommentSearchIdIn,
                TwinCommentSearchPredicateEntity::getId,
                TwinCommentSearchPredicateEntity::getTwinCommentSearchId,
                TwinCommentSearchPredicateEntity::setTwinCommentSearch);
    }
}
