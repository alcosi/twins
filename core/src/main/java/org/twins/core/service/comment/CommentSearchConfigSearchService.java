package org.twins.core.service.comment;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.dao.comment.TwinCommentSearchRepository;
import org.twins.core.domain.comment.CommentSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.CommentSearchConfigGroupField;
import org.twins.core.enums.sort.CommentSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import java.util.Locale;
import java.util.UUID;

import static org.twins.core.dao.specifications.CommonSpecification.*;

/**
 * Search over the configured-search headers ({@code twin_comment_search}) themselves — used by
 * the management API. Domain isolation widens to global rows ({@code domain_id IS NULL}), which are
 * readable from every domain.
 */
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@Service
@RequiredArgsConstructor
public class CommentSearchConfigSearchService extends EntitySearchService<CommentSearchConfigSearch, TwinCommentSearchEntity, CommentSearchConfigSortField, CommentSearchConfigGroupField> {
    private final TwinCommentSearchRepository twinCommentSearchRepository;

    @Override
    public JpaSpecificationExecutor<TwinCommentSearchEntity> jpaSpecificationExecutor() {
        return twinCommentSearchRepository;
    }

    @Override
    public CommentSearchConfigSearch newSearch() {
        return new CommentSearchConfigSearch();
    }

    @Override
    protected TwinCommentSearchEntity newEntity() {
        return new TwinCommentSearchEntity();
    }

    @Override
    protected Class<TwinCommentSearchEntity> entityClass() {
        return TwinCommentSearchEntity.class;
    }

    @Override
    public Specification<TwinCommentSearchEntity> createFilterSpecification(CommentSearchConfigSearch search, UUID domainId, Locale locale) throws ServiceException {
        return Specification.allOf(
                checkFieldUuidOrNull(domainId, TwinCommentSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinCommentSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinCommentSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, TwinCommentSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, TwinCommentSearchEntity.Fields.name),
                checkTernary(search.getForceSorting(), TwinCommentSearchEntity.Fields.forceSorting),
                checkIntegerIn(search.getSorterFeaturerIdList(), false, TwinCommentSearchEntity.Fields.commentSorterFeaturerId),
                checkIntegerIn(search.getSorterFeaturerIdExcludeList(), true, TwinCommentSearchEntity.Fields.commentSorterFeaturerId)
        );
    }

    @Override
    protected CommentSearchConfigSortField defaultSortField() {
        return CommentSearchConfigSortField.name;
    }

    @Override
    public Specification<TwinCommentSearchEntity> createSortSpecification(CommentSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, TwinCommentSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, TwinCommentSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, TwinCommentSearchEntity.Fields.commentSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(CommentSearchConfigGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case forceSorting -> TwinCommentSearchEntity.Fields.forceSorting;
            case sorterFeaturerId -> TwinCommentSearchEntity.Fields.commentSorterFeaturerId;
        };
    }

    @Override
    public void mapGroupedField(TwinCommentSearchEntity entity, CommentSearchConfigGroupField field, Object o) throws ServiceException {
        switch (field) {
            case forceSorting -> entity.setForceSorting((Boolean) o);
            case sorterFeaturerId -> entity.setCommentSorterFeaturerId((Integer) o);
        }
    }
}
