package org.twins.core.controller.rest.priv.comment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.web.bind.annotation.*;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.comment.CommentCountConfiguredRqDTOv1;
import org.twins.core.dto.rest.comment.CommentCountRqDTOv1;
import org.twins.core.dto.rest.comment.CommentCountRsDTOv1;
import org.twins.core.mappers.rest.comment.CommentSearchDTORestDTOMapper;
import org.twins.core.service.comment.CommentSearchConfigService;
import org.twins.core.service.comment.CommentSearchService;
import org.twins.core.service.permission.Permissions;

import java.util.UUID;

@Tag(name = ApiTag.COMMENT)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.COMMENT_MANAGE, Permissions.COMMENT_VIEW})
public class CommentCountController extends ApiController {
    private final CommentSearchService commentSearchService;
    private final CommentSearchConfigService commentSearchConfigService;
    private final CommentSearchDTORestDTOMapper commentSearchDTORestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "commentCountV1", summary = "Total comments count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Comments count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = CommentCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/comment/count/v1")
    public ResponseEntity<?> commentCountV1(
            @RequestBody @Valid CommentCountRqDTOv1 request) {
        CommentCountRsDTOv1 rs = new CommentCountRsDTOv1();
        try {
            rs.setCount(commentSearchService.count(commentSearchDTORestDTOMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "commentCountBySearchIdV1", summary = "Total comments count by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Comments count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = CommentCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/comment/count/{searchId}/v1")
    public ResponseEntity<?> commentCountBySearchIdV1(
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid CommentCountConfiguredRqDTOv1 request) {
        CommentCountRsDTOv1 rs = new CommentCountRsDTOv1();
        try {
            rs.setCount(commentSearchConfigService.countConfigured(searchId, request.getParams(), commentSearchDTORestDTOMapper.convert(request.getNarrow())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
