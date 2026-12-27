package org.twins.core.service.comment;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.dao.comment.TwinCommentSearchPredicateRepository;
import org.twins.core.domain.searchconfig.CommentSearchPredicateCreate;
import org.twins.core.domain.searchconfig.CommentSearchPredicateUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.comment.finder.CommentFinder;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class CommentSearchPredicateService extends EntitySecureFindServiceImpl<TwinCommentSearchPredicateEntity> {
    private final TwinCommentSearchPredicateRepository twinCommentSearchPredicateRepository;
    @Lazy
    private final CommentSearchConfigService commentSearchConfigService;

    @Override
    public CrudRepository<TwinCommentSearchPredicateEntity, UUID> entityRepository() {
        return twinCommentSearchPredicateRepository;
    }

    @Override
    public Function<TwinCommentSearchPredicateEntity, UUID> entityGetIdFunction() {
        return TwinCommentSearchPredicateEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinCommentSearchPredicateEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // the row has no domain of its own: it is readable only when its comment search config is (the load runs the parent read check)
        loadTwinCommentSearch(entity);
        if (entity.getTwinCommentSearch() == null) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logNormal() + " has no accessible comment search config");
            return true;
        }
        return false;
    }

    @Override
    public boolean validateEntity(TwinCommentSearchPredicateEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getTwinCommentSearchId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty twinCommentSearchId");
        if (entity.getCommentFinderFeaturerId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty commentFinderFeaturerId");
        return true;
    }

    public void loadTwinCommentSearch(TwinCommentSearchPredicateEntity entity) throws ServiceException {
        loadTwinCommentSearch(Collections.singletonList(entity));
    }

    public void loadTwinCommentSearch(Collection<TwinCommentSearchPredicateEntity> entities) throws ServiceException {
        commentSearchConfigService.load(entities,
                TwinCommentSearchPredicateEntity::getTwinCommentSearchId,
                TwinCommentSearchPredicateEntity::getTwinCommentSearch,
                TwinCommentSearchPredicateEntity::setTwinCommentSearch);
    }

    /** The row is editable only when its comment search config is (system rows are read-only). */
    private void checkEditable(TwinCommentSearchPredicateEntity entity) throws ServiceException {
        if (entity.getTwinCommentSearch() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " has no accessible comment search config");
        commentSearchConfigService.checkEditable(entity.getTwinCommentSearch());
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinCommentSearchPredicateEntity> createCommentSearchPredicates(List<CommentSearchPredicateCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        // one bulk read of the parents: also the domain read check for every referenced comment search config
        Kit<TwinCommentSearchEntity, UUID> parentKit = commentSearchConfigService.findEntitiesSafe(createList.stream()
                .map(create -> create.getCommentSearchPredicate().getTwinCommentSearchId())
                .collect(Collectors.toSet()));
        List<TwinCommentSearchPredicateEntity> entities = new ArrayList<>(createList.size());
        for (CommentSearchPredicateCreate create : createList) {
            TwinCommentSearchPredicateEntity entity = create.getCommentSearchPredicate();
            entity.setTwinCommentSearch(parentKit.get(entity.getTwinCommentSearchId()));
            checkEditable(entity);
            HashMap<String, String> commentFinderParams = entity.getCommentFinderParams() != null ? entity.getCommentFinderParams() : new HashMap<>();
            featurerService.checkValid(entity.getCommentFinderFeaturerId(), commentFinderParams, CommentFinder.class);
            entity.setCommentFinderParams(featurerService.prepareForStore(entity.getCommentFinderFeaturerId(), commentFinderParams));
            entity.setId(UuidUtils.generate());
            entities.add(entity);
        }
        List<TwinCommentSearchPredicateEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinCommentSearchPredicateEntity> updateCommentSearchPredicates(List<CommentSearchPredicateUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<TwinCommentSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getCommentSearchPredicate().getId())
                .collect(Collectors.toList()));
        loadTwinCommentSearch(dbEntitiesKit.getList());
        ChangesHelperMulti<TwinCommentSearchPredicateEntity> changes = new ChangesHelperMulti<>();
        for (CommentSearchPredicateUpdate update : updateList) {
            TwinCommentSearchPredicateEntity src = update.getCommentSearchPredicate();
            TwinCommentSearchPredicateEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFeaturerFieldStrict(dbEntity, src.getCommentFinderFeaturerId(), src.getCommentFinderParams(),
                    TwinCommentSearchPredicateEntity::getCommentFinderFeaturerId, TwinCommentSearchPredicateEntity::setCommentFinderFeaturerId,
                    TwinCommentSearchPredicateEntity::getCommentFinderParams, TwinCommentSearchPredicateEntity::setCommentFinderParams,
                    TwinCommentSearchPredicateEntity.Fields.commentFinderFeaturerId, TwinCommentSearchPredicateEntity.Fields.commentFinderParams,
                    CommentFinder.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteCommentSearchPredicates(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<TwinCommentSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        loadTwinCommentSearch(dbEntitiesKit.getList());
        for (TwinCommentSearchPredicateEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        deleteSafe(dbEntitiesKit.getIdSet());
    }
}
