package org.twins.core.mappers.rest.comment;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.dto.rest.comment.CommentSearchConfigDTOv1;
import org.twins.core.dto.rest.comment.CommentSearchConfigPredicateDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.service.comment.TwinCommentSearchPredicateService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class CommentSearchConfigRestDTOMapper extends RestSimpleDTOMapper<TwinCommentSearchEntity, CommentSearchConfigDTOv1> {
    private final TwinCommentSearchPredicateService twinCommentSearchPredicateService;

    @Override
    public void map(TwinCommentSearchEntity src, CommentSearchConfigDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setForceSorting(src.getForceSorting())
                .setSorterFeaturerId(src.getCommentSorterFeaturerId())
                .setSorterParams(src.getCommentSorterParams());
        if (src.getPredicateKit() != null) {
            dst.setPredicates(src.getPredicateKit().getList().stream()
                    .map(p -> new CommentSearchConfigPredicateDTOv1()
                            .setId(p.getId())
                            .setSearchId(p.getTwinCommentSearchId())
                            .setFinderFeaturerId(p.getCommentFinderFeaturerId())
                            .setFinderParams(p.getCommentFinderParams()))
                    .toList());
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<TwinCommentSearchEntity> srcCollection, MapperContext mapperContext) throws Exception {
        twinCommentSearchPredicateService.loadPredicates(srcCollection);
    }

    @Override
    public String getObjectCacheId(TwinCommentSearchEntity src) {
        return src.getId().toString();
    }
}
