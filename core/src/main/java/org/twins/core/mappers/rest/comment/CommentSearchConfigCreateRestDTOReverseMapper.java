package org.twins.core.mappers.rest.comment;

import org.springframework.stereotype.Component;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.domain.searchconfig.CommentSearchConfigCreate;
import org.twins.core.dto.rest.comment.CommentSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class CommentSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<CommentSearchConfigCreateDTOv1, CommentSearchConfigCreate> {

    @Override
    public void map(CommentSearchConfigCreateDTOv1 src, CommentSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst.setCommentSearchConfig(new TwinCommentSearchEntity()
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setCommentSorterFeaturerId(src.getSorterFeaturerId())
                .setCommentSorterParams(src.getSorterParams()));
    }
}
