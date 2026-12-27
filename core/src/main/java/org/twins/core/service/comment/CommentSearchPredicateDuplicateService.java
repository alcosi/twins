package org.twins.core.service.comment;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.CommentSearchPredicateDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommentSearchPredicateDuplicateService extends EntityDuplicateService<CommentSearchPredicateDuplicate, TwinCommentSearchPredicateEntity, TwinCommentSearchEntity> {
    @Lazy
    private final CommentSearchPredicateService commentSearchPredicateService;
    @Lazy
    private final CommentSearchConfigService commentSearchConfigService;

    @Override
    protected EntitySecureFindServiceImpl<TwinCommentSearchPredicateEntity> entityService() {
        return commentSearchPredicateService;
    }

    @Override
    protected Class<TwinCommentSearchPredicateEntity> getEntityClass() {
        return TwinCommentSearchPredicateEntity.class;
    }

    @Override
    protected CommentSearchPredicateDuplicate createNewDuplicate() {
        return new CommentSearchPredicateDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<CommentSearchPredicateDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (CommentSearchPredicateDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "comment search predicate[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
        }
    }

    @Override
    protected EntitySecureFindServiceImpl<TwinCommentSearchEntity> entityParentService() {
        return commentSearchConfigService;
    }

    @Override
    protected Set<Class<?>> commitAfter() {
        return Set.of(TwinCommentSearchEntity.class);
    }

    @Override
    protected void loadFor(Collection<TwinCommentSearchEntity> parents) {
        commentSearchConfigService.loadPredicateKit(parents);
    }

    @Override
    protected Kit<TwinCommentSearchPredicateEntity, UUID> extractorChildren(TwinCommentSearchEntity parent) {
        return parent.getPredicateKit();
    }

    @Override
    protected UUID extractParentId(TwinCommentSearchEntity parent) {
        return parent.getId();
    }

    /** No explicit target: duplicate in place, under the comment search config of the original. */
    @Override
    protected UUID extractOriginalParentId(TwinCommentSearchPredicateEntity original) {
        return original.getTwinCommentSearchId();
    }

    @Override
    protected void setNewParentEntity(TwinCommentSearchPredicateEntity newEntity, TwinCommentSearchEntity parentEntity) {
        newEntity
                .setTwinCommentSearchId(parentEntity.getId())
                .setTwinCommentSearch(parentEntity);
    }

    @Override
    protected TwinCommentSearchPredicateEntity createNewEntity(CommentSearchPredicateDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        TwinCommentSearchPredicateEntity original = duplicate.getOriginalEntity();
        // the target comment search config must be editable: a copy can not be added to a system (read-only) one
        commentSearchConfigService.checkEditable(duplicate.getNewParentEntity());
        return new TwinCommentSearchPredicateEntity()
                .setId(UuidUtils.generate())
                .setTwinCommentSearchId(original.getTwinCommentSearchId()) // overwritten by setNewParentEntity
                .setCommentFinderFeaturerId(original.getCommentFinderFeaturerId())
                .setCommentFinderParams(original.getCommentFinderParams() != null ? new HashMap<>(original.getCommentFinderParams()) : null);
    }
}
