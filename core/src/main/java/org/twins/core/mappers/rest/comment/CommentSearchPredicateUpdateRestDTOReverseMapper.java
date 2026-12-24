package org.twins.core.mappers.rest.comment;

import org.springframework.stereotype.Component;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.domain.searchconfig.CommentSearchPredicateUpdate;
import org.twins.core.dto.rest.comment.CommentSearchPredicateUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class CommentSearchPredicateUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<CommentSearchPredicateUpdateDTOv1, CommentSearchPredicateUpdate> {

    @Override
    public void map(CommentSearchPredicateUpdateDTOv1 src, CommentSearchPredicateUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setCommentSearchPredicate(new TwinCommentSearchPredicateEntity()
                .setId(src.getId())
                .setCommentFinderFeaturerId(src.getFinderFeaturerId())
                .setCommentFinderParams(src.getFinderParams()));
    }
}
