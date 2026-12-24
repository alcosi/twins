package org.twins.core.mappers.rest.comment;

import org.springframework.stereotype.Component;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.domain.searchconfig.CommentSearchPredicateCreate;
import org.twins.core.dto.rest.comment.CommentSearchPredicateCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class CommentSearchPredicateCreateRestDTOReverseMapper extends RestSimpleDTOMapper<CommentSearchPredicateCreateDTOv1, CommentSearchPredicateCreate> {

    @Override
    public void map(CommentSearchPredicateCreateDTOv1 src, CommentSearchPredicateCreate dst, MapperContext mapperContext) throws Exception {
        dst.setCommentSearchPredicate(new TwinCommentSearchPredicateEntity()
                .setTwinCommentSearchId(src.getSearchId())
                .setCommentFinderFeaturerId(src.getFinderFeaturerId())
                .setCommentFinderParams(src.getFinderParams()));
    }
}
