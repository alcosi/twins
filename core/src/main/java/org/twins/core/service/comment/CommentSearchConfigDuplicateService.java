package org.twins.core.service.comment;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.CommentSearchConfigDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;
import org.twins.core.service.auth.AuthService;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommentSearchConfigDuplicateService extends EntityDuplicateService<CommentSearchConfigDuplicate, TwinCommentSearchEntity, Void> {
    @Lazy
    private final CommentSearchConfigService commentSearchConfigService;
    @Lazy
    private final CommentSearchPredicateDuplicateService commentSearchPredicateDuplicateService;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<TwinCommentSearchEntity> entityService() {
        return commentSearchConfigService;
    }

    @Override
    protected Class<TwinCommentSearchEntity> getEntityClass() {
        return TwinCommentSearchEntity.class;
    }

    @Override
    protected CommentSearchConfigDuplicate createNewDuplicate() {
        return new CommentSearchConfigDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<CommentSearchConfigDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (CommentSearchConfigDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "comment search config[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
        }
    }

    @Override
    protected EntitySecureFindServiceImpl<Void> entityParentService() {
        return null; // top-level entity
    }

    @Override
    protected void loadFor(Collection<Void> parents) {
        // top-level entity — no parent, nothing to load
    }

    @Override
    protected Kit<TwinCommentSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected void setNewParentEntity(TwinCommentSearchEntity newEntity, Void parentEntity) {
        // no parent
    }

    @Override
    protected List<ChildCascade<CommentSearchConfigDuplicate, TwinCommentSearchEntity>> childCascades() {
        return List.of(
                new ChildCascade<>(CommentSearchConfigDuplicate::isDuplicatePredicates, commentSearchPredicateDuplicateService)
        );
    }

    @Override
    protected TwinCommentSearchEntity createNewEntity(CommentSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        TwinCommentSearchEntity original = duplicate.getOriginalEntity();
        // the copy always lands in the current domain, also when the original is a system (domain-less) row
        return new TwinCommentSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(StringUtils.isNotBlank(duplicate.getNewName()) ? duplicate.getNewName() : original.getName())
                .setForceSorting(original.getForceSorting())
                .setCommentSorterFeaturerId(original.getCommentSorterFeaturerId())
                .setCommentSorterParams(original.getCommentSorterParams() != null ? new HashMap<>(original.getCommentSorterParams()) : null);
    }
}
