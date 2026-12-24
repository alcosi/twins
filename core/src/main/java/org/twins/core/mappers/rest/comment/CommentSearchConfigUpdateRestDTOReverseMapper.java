package org.twins.core.mappers.rest.comment;

import org.springframework.stereotype.Component;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.domain.searchconfig.CommentSearchConfigUpdate;
import org.twins.core.dto.rest.comment.CommentSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class CommentSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<CommentSearchConfigUpdateDTOv1, CommentSearchConfigUpdate> {

    @Override
    public void map(CommentSearchConfigUpdateDTOv1 src, CommentSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst.setCommentSearchConfig(new TwinCommentSearchEntity()
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setCommentSorterFeaturerId(src.getSorterFeaturerId())
                .setCommentSorterParams(src.getSorterParams()));
    }
}
