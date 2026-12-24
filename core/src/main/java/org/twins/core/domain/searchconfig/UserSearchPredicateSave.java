package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.user.UserSearchPredicateEntity;

@Data
@Accessors(chain = true)
public class UserSearchPredicateSave {
    private UserSearchPredicateEntity userSearchPredicate;
}
