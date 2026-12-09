package org.twins.core.mappers.rest.comment;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.domain.comment.CommentSearchConfigCreate;
import org.twins.core.dto.rest.comment.CommentSearchConfigCreateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

import java.util.HashMap;

@Component
@RequiredArgsConstructor
public class CommentSearchConfigCreateRestDTOReverseMapper extends RestSimpleDTOMapper<CommentSearchConfigCreateDTOv1, CommentSearchConfigCreate> {

    @Override
    public void map(CommentSearchConfigCreateDTOv1 src, CommentSearchConfigCreate dst, MapperContext mapperContext) throws Exception {
        dst
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getSorterFeaturerId())
                .setSorterParams(src.getSorterParams() != null ? new HashMap<>(src.getSorterParams()) : null);
    }
}
