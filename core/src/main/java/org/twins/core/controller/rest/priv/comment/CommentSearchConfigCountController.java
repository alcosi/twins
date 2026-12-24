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
import org.twins.core.dto.rest.comment.CommentSearchConfigCountRqDTOv1;
import org.twins.core.dto.rest.comment.CommentSearchConfigCountRsDTOv1;
import org.twins.core.mappers.rest.comment.CommentSearchConfigSearchDTOReverseMapper;
import org.twins.core.service.comment.CommentSearchConfigSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.COMMENT_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.COMMENT_SEARCH_CONFIG_MANAGE, Permissions.COMMENT_SEARCH_CONFIG_VIEW})
public class CommentSearchConfigCountController extends ApiController {
    private final CommentSearchConfigSearchService commentSearchConfigSearchService;
    private final CommentSearchConfigSearchDTOReverseMapper commentSearchConfigSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "commentSearchConfigCountV1", summary = "Total comment search configs count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Comment search configs count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = CommentSearchConfigCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/comment_search_config/count/v1")
    public ResponseEntity<?> commentSearchConfigCountV1(
            @RequestBody @Valid CommentSearchConfigCountRqDTOv1 request) {
        CommentSearchConfigCountRsDTOv1 rs = new CommentSearchConfigCountRsDTOv1();
        try {
            rs.setCount(commentSearchConfigSearchService.count(commentSearchConfigSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
