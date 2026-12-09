package org.twins.core.domain.user;

import lombok.Data;
import lombok.experimental.Accessors;
import org.cambium.common.util.Ternary;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.domain.search.EntitySearch;

import java.util.Set;
import java.util.UUID;

/**
 * Free search over configured search headers (user_search rows) —
 * for the management API, not to be confused with {@link org.twins.core.domain.search.UserSearch}
 * (the domain search over users).
 */
@Data
@Accessors(chain = true)
public class UserSearchConfigSearch extends EntitySearch<UserSearchEntity> {
    private Set<UUID> idList;
    private Set<UUID> idExcludeList;
    private Set<String> nameLikeList;
    private Set<String> nameNotLikeList;
    private Ternary forceSorting;
    private Set<Integer> sorterFeaturerIdList;
    private Set<Integer> sorterFeaturerIdExcludeList;
}
