package org.twins.core.mappers.rest.comment;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.dto.rest.comment.CommentSearchPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.CommentSearchConfigMode;
import org.twins.core.mappers.rest.mappercontext.modes.CommentSearchPredicateMode;
import org.twins.core.mappers.rest.mappercontext.modes.FeaturerMode;
import org.twins.core.service.comment.CommentSearchPredicateService;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = CommentSearchPredicateMode.class)
public class CommentSearchPredicateRestDTOMapper extends RestSimpleDTOMapper<TwinCommentSearchPredicateEntity, CommentSearchPredicateDTOv1> {
    private final CommentSearchPredicateService commentSearchPredicateService;

    @MapperModePointerBinding(modes = FeaturerMode.TwinCommentSearchPredicate2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @Lazy
    @MapperModePointerBinding(modes = CommentSearchConfigMode.TwinCommentSearchPredicate2CommentSearchMode.class)
    private final CommentSearchConfigRestDTOMapper commentSearchConfigRestDTOMapper;

    @Override
    public void map(TwinCommentSearchPredicateEntity src, CommentSearchPredicateDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(CommentSearchPredicateMode.DETAILED)) {
            case DETAILED -> {
                dst
                        .setId(src.getId())
                        .setSearchId(src.getTwinCommentSearchId())
                        .setFinderFeaturerId(src.getCommentFinderFeaturerId())
                        .setFinderParams(src.getCommentFinderParams());
            }
            case SHORT ->
                    dst
                            .setId(src.getId())
                            .setSearchId(src.getTwinCommentSearchId());
        }
        if (src.getCommentFinderFeaturerId() != null && mapperContext.hasModeButNot(FeaturerMode.TwinCommentSearchPredicate2FeaturerMode.HIDE)) {
            dst.setFinderFeaturerId(src.getCommentFinderFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getCommentFinderFeaturerId(), src.getCommentFinderParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinCommentSearchPredicate2FeaturerMode.SHORT)));
        }
        if (mapperContext.hasModeButNot(CommentSearchConfigMode.TwinCommentSearchPredicate2CommentSearchMode.HIDE) && src.getTwinCommentSearchId() != null) {
            commentSearchPredicateService.loadTwinCommentSearch(src);
            commentSearchConfigRestDTOMapper.postpone(src.getTwinCommentSearch(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(CommentSearchConfigMode.TwinCommentSearchPredicate2CommentSearchMode.SHORT)));
        }
    }
}
