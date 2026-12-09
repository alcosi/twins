package org.twins.core.service.comment;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.dao.comment.TwinCommentSearchPredicateRepository;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.comment.CommentSearchConfigDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;
import org.twins.core.service.auth.AuthService;

import java.util.*;

/**
 * Duplicates configured searches (top-level, no parent entity). The copy always lands in the
 * caller's domain — this is also the escape hatch for editing platform-shipped global rows
 * ({@code domain_id IS NULL}), which are read-only via the update API. Predicate rows are copied
 * verbatim after the header commit.
 */
@Service
@RequiredArgsConstructor
public class CommentSearchConfigDuplicateService extends EntityDuplicateService<CommentSearchConfigDuplicate, TwinCommentSearchEntity, Void> {

    private final CommentSearchConfigService commentSearchConfigService;
    private final TwinCommentSearchPredicateRepository twinCommentSearchPredicateRepository;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<TwinCommentSearchEntity> entityService() {
        return commentSearchConfigService;
    }

    @Override
    protected EntitySecureFindServiceImpl<Void> entityParentService() {
        return null; // top-level entity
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
        return ErrorCodeTwins.CONFIGURED_SEARCH_NAME_DUPLICATED;
    }

    @Override
    protected String generateKey(CommentSearchConfigDuplicate duplicate) {
        return duplicate.getOriginalEntity().getName() + " (copy)";
    }

    @Override
    protected TwinCommentSearchEntity createNewEntity(CommentSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        var original = duplicate.getOriginalEntity();
        return new TwinCommentSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(resolveKey(duplicate))
                .setForceSorting(original.getForceSorting())
                .setCommentSorterFeaturerId(original.getCommentSorterFeaturerId())
                .setCommentSorterParams(original.getCommentSorterParams() != null ? new HashMap<>(original.getCommentSorterParams()) : null);
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public Collection<TwinCommentSearchEntity> duplicate(Collection<CommentSearchConfigDuplicate> duplicates) throws ServiceException {
        var result = super.duplicate(duplicates);
        List<TwinCommentSearchPredicateEntity> predicates = new ArrayList<>();
        for (var duplicate : duplicates) {
            for (var original : commentSearchConfigService.loadPredicates(duplicate.getOriginalEntity())) {
                predicates.add(new TwinCommentSearchPredicateEntity()
                        .setId(UuidUtils.generate())
                        .setTwinCommentSearchId(duplicate.getNewEntity().getId())
                        .setCommentFinderFeaturerId(original.getCommentFinderFeaturerId())
                        .setCommentFinderParams(original.getCommentFinderParams() != null ? new HashMap<>(original.getCommentFinderParams()) : null));
            }
        }
        twinCommentSearchPredicateRepository.saveAll(predicates);
        return result;
    }

    @Override
    protected void loadFor(Collection<Void> parents) {
        // no parents — top-level entity
    }

    @Override
    protected Kit<TwinCommentSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected void setNewParentEntity(TwinCommentSearchEntity newEntity, Void parentEntity) {
        // no parent — top-level entity
    }
}
