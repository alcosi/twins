package org.twins.core.controller.rest.priv.comment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.PaginationResult;
import org.cambium.common.pagination.SimplePagination;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.controller.rest.annotation.SimplePaginationParams;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.domain.searchconfig.CommentSearchConfigSearch;
import org.twins.core.dto.rest.comment.CommentSearchConfigSearchRqDTOv1;
import org.twins.core.dto.rest.comment.CommentSearchConfigSearchRsDTOv1;
import org.twins.core.mappers.rest.comment.CommentSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.comment.CommentSearchConfigSearchDTOReverseMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.comment.CommentSearchConfigSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.COMMENT_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.COMMENT_SEARCH_CONFIG_MANAGE, Permissions.COMMENT_SEARCH_CONFIG_VIEW})
public class CommentSearchConfigSearchController extends ApiController {
    private final CommentSearchConfigSearchService commentSearchConfigSearchService;
    private final CommentSearchConfigRestDTOMapper commentSearchConfigRestDTOMapper;
    private final CommentSearchConfigSearchDTOReverseMapper commentSearchConfigSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "commentSearchConfigSearchV1", summary = "Comment search config search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Comment search config list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = CommentSearchConfigSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/comment_search_config/search/v1")
    public ResponseEntity<?> commentSearchConfigSearchV1(
            @MapperContextBinding(roots = CommentSearchConfigRestDTOMapper.class, response = CommentSearchConfigSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody CommentSearchConfigSearchRqDTOv1 request) {
        CommentSearchConfigSearchRsDTOv1 rs = new CommentSearchConfigSearchRsDTOv1();
        try {
            CommentSearchConfigSearch search = commentSearchConfigSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<TwinCommentSearchEntity> result = commentSearchConfigSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setCommentSearchConfigs(commentSearchConfigRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
