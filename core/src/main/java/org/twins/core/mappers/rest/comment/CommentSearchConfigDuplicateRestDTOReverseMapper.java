package org.twins.core.mappers.rest.comment;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.CommentSearchConfigDuplicate;
import org.twins.core.dto.rest.comment.CommentSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class CommentSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<CommentSearchConfigDuplicateDTOv1, CommentSearchConfigDuplicate> {

    @Override
    public void map(CommentSearchConfigDuplicateDTOv1 src, CommentSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setNewName(src.getNewName())
                .setDuplicatePredicates(!Boolean.FALSE.equals(src.getDuplicatePredicates()));
        dst
                .setOriginalEntityId(src.getOriginalCommentSearchConfigId());
    }
}
