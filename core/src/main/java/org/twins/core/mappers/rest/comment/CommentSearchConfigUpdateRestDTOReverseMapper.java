package org.twins.core.mappers.rest.comment;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.comment.CommentSearchConfigUpdate;
import org.twins.core.dto.rest.comment.CommentSearchConfigUpdateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class CommentSearchConfigUpdateRestDTOReverseMapper extends RestSimpleDTOMapper<CommentSearchConfigUpdateDTOv1, CommentSearchConfigUpdate> {

    @Override
    public void map(CommentSearchConfigUpdateDTOv1 src, CommentSearchConfigUpdate dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getSorterFeaturerId())
                .setSorterParams(src.getSorterParams() != null ? new HashMap<>(src.getSorterParams()) : null);
    }
}
