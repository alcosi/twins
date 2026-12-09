package org.twins.core.mappers.rest.comment;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.comment.CommentSearchConfigGroupDTOv1;
import org.twins.core.enums.sort.CommentSearchConfigGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
@RequiredArgsConstructor
public class CommentSearchConfigGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<TwinCommentSearchEntity, CommentSearchConfigGroupField>, CommentSearchConfigGroupDTOv1> {

    @Override
    public void map(GroupResult<TwinCommentSearchEntity, CommentSearchConfigGroupField> src, CommentSearchConfigGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst.setCount(src.getCount());
        if (src.getGroupFields().contains(CommentSearchConfigGroupField.forceSorting))
            dst.setForceSorting(entity.getForceSorting());
        if (src.getGroupFields().contains(CommentSearchConfigGroupField.sorterFeaturerId))
            dst.setSorterFeaturerId(entity.getCommentSorterFeaturerId());
    }
}
