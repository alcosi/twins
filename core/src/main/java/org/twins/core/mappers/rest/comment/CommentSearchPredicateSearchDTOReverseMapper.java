package org.twins.core.mappers.rest.comment;

import org.springframework.stereotype.Component;
import org.twins.core.domain.searchconfig.CommentSearchPredicateSearch;
import org.twins.core.dto.rest.comment.CommentSearchPredicateSearchDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;

@Component
public class CommentSearchPredicateSearchDTOReverseMapper extends RestSimpleDTOMapper<CommentSearchPredicateSearchDTOv1, CommentSearchPredicateSearch> {

    @Override
    public void map(CommentSearchPredicateSearchDTOv1 src, CommentSearchPredicateSearch dst, MapperContext mapperContext) throws Exception {
        dst
                .setIdList(src.getIdList())
                .setIdExcludeList(src.getIdExcludeList())
                .setSearchIdList(src.getSearchIdList())
                .setSearchIdExcludeList(src.getSearchIdExcludeList())
                .setFinderFeaturerIdList(src.getFinderFeaturerIdList())
                .setFinderFeaturerIdExcludeList(src.getFinderFeaturerIdExcludeList());
    }
}
