package org.twins.core.controller.rest.priv.comment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.comment.CommentSearchPredicateCountRqDTOv1;
import org.twins.core.dto.rest.comment.CommentSearchPredicateCountRsDTOv1;
import org.twins.core.mappers.rest.comment.CommentSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.comment.CommentSearchPredicateSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.COMMENT_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.COMMENT_SEARCH_CONFIG_MANAGE, Permissions.COMMENT_SEARCH_CONFIG_VIEW})
public class CommentSearchPredicateCountController extends ApiController {
    private final CommentSearchPredicateSearchService commentSearchPredicateSearchService;
    private final CommentSearchPredicateSearchDTOReverseMapper commentSearchPredicateSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "commentSearchPredicateCountV1", summary = "Total comment search predicates count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Comment search predicates count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = CommentSearchPredicateCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/comment_search_predicate/count/v1")
    public ResponseEntity<?> commentSearchPredicateCountV1(
            @RequestBody @Valid CommentSearchPredicateCountRqDTOv1 request) {
        CommentSearchPredicateCountRsDTOv1 rs = new CommentSearchPredicateCountRsDTOv1();
        try {
            rs.setCount(commentSearchPredicateSearchService.count(commentSearchPredicateSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
