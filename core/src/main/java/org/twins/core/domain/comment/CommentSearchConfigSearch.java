package org.twins.core.domain.comment;

import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.domain.search.EntitySearch;

import java.util.Set;
import java.util.UUID;

/**
 * Free search over configured search headers (twin_comment_search rows) —
 * for the management API, not to be confused with {@link org.twins.core.domain.search.CommentSearch}
 * (the domain search over comments).
 */
@Data
@Accessors(chain = true)
public class CommentSearchConfigSearch extends EntitySearch<TwinCommentSearchEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<String> nameLikeList;
    private Set<String> nameNotLikeList;
    private Ternary forceSorting;
    private Set<Integer> sorterFeaturerIdList;
    private Set<Integer> sorterFeaturerIdExcludeList;
}
