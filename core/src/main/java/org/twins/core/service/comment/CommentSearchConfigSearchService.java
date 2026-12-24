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
import org.twins.core.dao.comment.TwinCommentSearchRepository;
import org.twins.core.domain.searchconfig.CommentSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.CommentSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class CommentSearchConfigSearchService extends EntitySearchService<CommentSearchConfigSearch, TwinCommentSearchEntity, CommentSearchConfigSortField, Void> {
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
    public Specification<TwinCommentSearchEntity> createFilterSpecification(CommentSearchConfigSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // own domain rows + system (domain_id IS NULL) rows: the latter are readable from every domain, never editable
                checkUuid(domainId, false, true, TwinCommentSearchEntity.Fields.domainId),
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
    public Specification<TwinCommentSearchEntity> createSortSpecification(CommentSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, TwinCommentSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, TwinCommentSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, TwinCommentSearchEntity.Fields.commentSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for comment search config
        return null;
    }

    @Override
    public void mapGroupedField(TwinCommentSearchEntity entity, Void field, Object o) {
        // grouping is not supported for comment search config
    }
}
