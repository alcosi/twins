package org.twins.core.mappers.rest.comment;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.dto.rest.comment.CommentSearchConfigDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.CommentSearchConfigMode;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = CommentSearchConfigMode.class)
public class CommentSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinCommentSearchEntity, CommentSearchConfigDTOv1> {
    @MapperModePointerBinding(modes = FeaturerMode.TwinCommentSearch2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Override
    public void map(TwinCommentSearchEntity src, CommentSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(CommentSearchConfigMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setGlobal(src.getDomainId() == null)
                        .setName(src.getName())
                        .setForceSorting(src.getForceSorting())
                        .setSorterFeaturerId(src.getCommentSorterFeaturerId())
                        .setSorterParams(src.getCommentSorterParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setName(src.getName());
        }
        if (src.getCommentSorterFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.TwinCommentSearch2FeaturerMode.HIDE)) {
            dst.setSorterFeaturerId(src.getCommentSorterFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getCommentSorterFeaturerId(), src.getCommentSorterParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinCommentSearch2FeaturerMode.SHORT)));
        }
    }
}
