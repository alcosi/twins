package org.twins.core.service.comment;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.dao.comment.TwinCommentSearchPredicateRepository;
import org.twins.core.domain.searchconfig.CommentSearchPredicateSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.CommentSearchPredicateSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class CommentSearchPredicateSearchService extends EntitySearchService<CommentSearchPredicateSearch, TwinCommentSearchPredicateEntity, CommentSearchPredicateSortField, Void> {
    private final TwinCommentSearchPredicateRepository twinCommentSearchPredicateRepository;

    @Override
    public JpaSpecificationExecutor<TwinCommentSearchPredicateEntity> jpaSpecificationExecutor() {
        return twinCommentSearchPredicateRepository;
    }

    @Override
    public CommentSearchPredicateSearch newSearch() {
        return new CommentSearchPredicateSearch();
    }

    @Override
    protected TwinCommentSearchPredicateEntity newEntity() {
        return new TwinCommentSearchPredicateEntity();
    }

    @Override
    protected Class<TwinCommentSearchPredicateEntity> entityClass() {
        return TwinCommentSearchPredicateEntity.class;
    }

    @Override
    public Specification<TwinCommentSearchPredicateEntity> createFilterSpecification(CommentSearchPredicateSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // the row has no domain of its own: visibility follows its comment search config (own domain + system rows)
                checkUuid(domainId, false, true, TwinCommentSearchPredicateEntity.Fields.twinCommentSearchSpecOnly, TwinCommentSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinCommentSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinCommentSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getSearchIdList(), false, false, TwinCommentSearchPredicateEntity.Fields.twinCommentSearchId),
                checkUuidIn(search.getSearchIdExcludeList(), true, false, TwinCommentSearchPredicateEntity.Fields.twinCommentSearchId),
                checkIntegerIn(search.getFinderFeaturerIdList(), false, TwinCommentSearchPredicateEntity.Fields.commentFinderFeaturerId),
                checkIntegerIn(search.getFinderFeaturerIdExcludeList(), true, TwinCommentSearchPredicateEntity.Fields.commentFinderFeaturerId)
        );
    }

    @Override
    protected CommentSearchPredicateSortField defaultSortField() {
        return CommentSearchPredicateSortField.searchId;
    }

    @Override
    public Specification<TwinCommentSearchPredicateEntity> createSortSpecification(CommentSearchPredicateSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case searchId -> toSortSpecification(ascending, TwinCommentSearchPredicateEntity.Fields.twinCommentSearchId);
            case finderFeaturerId -> toSortSpecification(ascending, TwinCommentSearchPredicateEntity.Fields.commentFinderFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for comment search predicate
        return null;
    }

    @Override
    public void mapGroupedField(TwinCommentSearchPredicateEntity entity, Void field, Object o) {
        // grouping is not supported for comment search predicate
    }
}
