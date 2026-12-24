package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.comment.TwinCommentSearchEntity;

@Data
@Accessors(chain = true)
public class CommentSearchConfigSave {
    private TwinCommentSearchEntity commentSearchConfig;
}
