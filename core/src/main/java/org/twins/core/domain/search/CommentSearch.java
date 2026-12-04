package org.twins.core.domain.search;

import lombok.Data;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.date.DataTimeRange;
import org.twins.core.dao.comment.TwinCommentEntity;
import org.twins.core.dao.comment.TwinCommentSearchEntity;

import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@FieldNameConstants
public class CommentSearch extends EntitySearch<TwinCommentEntity> implements ConfiguredSearchHolder<TwinCommentSearchEntity> {
    @SearchFilter
    private Set<UUID> idList;

    @SearchFilter(exclude = true)
    private Set<UUID> idExcludeList;

    @SearchFilter
    private Set<UUID> twinIdList;

    @SearchFilter(exclude = true)
    private Set<UUID> twinIdExcludeList;

    @SearchFilter
    private Set<UUID> createdByUserIdList;

    @SearchFilter(exclude = true)
    private Set<UUID> createdByUserIdExcludeList;

    @SearchFilter
    private Set<String> textLikeList;

    @SearchFilter(exclude = true)
    private Set<String> textNotLikeList;

    @SearchFilter
    private DataTimeRange createdAt;
    @SearchFilter
    private DataTimeRange updatedAt;
    private TwinCommentSearchEntity configuredSearch;
    private boolean emptySearch = false;
}
