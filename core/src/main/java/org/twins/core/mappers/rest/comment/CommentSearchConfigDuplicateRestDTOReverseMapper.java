package org.twins.core.mappers.rest.comment;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.comment.CommentSearchConfigDuplicate;
import org.twins.core.dto.rest.comment.CommentSearchConfigDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class CommentSearchConfigDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<CommentSearchConfigDuplicateDTOv1, CommentSearchConfigDuplicate> {

    @Override
    public void map(CommentSearchConfigDuplicateDTOv1 src, CommentSearchConfigDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalSearchId())
                .setNewKey(src.getNewName());
    }
}
