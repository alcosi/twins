package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.user.UserSearchEntity;

@Data
@Accessors(chain = true)
public class UserSearchConfigSave {
    private UserSearchEntity userSearchConfig;
}
