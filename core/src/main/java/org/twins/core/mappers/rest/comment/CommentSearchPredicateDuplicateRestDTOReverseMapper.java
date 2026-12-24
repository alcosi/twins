package org.twins.core.mappers.rest.comment;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.CommentSearchPredicateDuplicate;
import org.twins.core.dto.rest.comment.CommentSearchPredicateDuplicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class CommentSearchPredicateDuplicateRestDTOReverseMapper extends RestSimpleDTOMapper<CommentSearchPredicateDuplicateDTOv1, CommentSearchPredicateDuplicate> {

    @Override
    public void map(CommentSearchPredicateDuplicateDTOv1 src, CommentSearchPredicateDuplicate dst, MapperContext mapperContext) throws Exception {
        dst
                .setOriginalEntityId(src.getOriginalCommentSearchPredicateId())
                .setNewParentEntityId(src.getNewCommentSearchConfigId());
    }
}
