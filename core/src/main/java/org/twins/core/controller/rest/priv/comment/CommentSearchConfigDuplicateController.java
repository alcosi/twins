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
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.comment.CommentSearchConfigDuplicateRqDTOv1;
import org.twins.core.dto.rest.comment.CommentSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.comment.CommentSearchConfigDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.comment.CommentSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.comment.CommentSearchConfigDuplicateService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.COMMENT)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.COMMENT_SEARCH_CONFIG_CREATE)
public class CommentSearchConfigDuplicateController extends ApiController {
    private final CommentSearchConfigDuplicateService commentSearchConfigDuplicateService;
    private final CommentSearchConfigDuplicateRestDTOReverseMapper commentSearchConfigDuplicateRestDTOReverseMapper;
    private final CommentSearchConfigRestDTOMapper commentSearchConfigRestDTOMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "commentSearchConfigDuplicateV1", summary = "Duplicates configured searches",
            description = "Copies each search (with its predicates) into the caller's domain. A missing newName "
                    + "defaults to \"<original name> (copy)\". Duplicating a global search is the way to get an "
                    + "editable copy of a platform-shipped configuration.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Duplicated configured searches", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = CommentSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/comment_search/duplicate/v1")
    public ResponseEntity<?> commentSearchConfigDuplicateV1(
            @MapperContextBinding(roots = CommentSearchConfigRestDTOMapper.class, response = CommentSearchConfigListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @Valid @RequestBody CommentSearchConfigDuplicateRqDTOv1 request) {
        CommentSearchConfigListRsDTOv1 rs = new CommentSearchConfigListRsDTOv1();
        try {
            var duplicates = commentSearchConfigDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates(), mapperContext);
            var duplicated = commentSearchConfigDuplicateService.duplicate(duplicates);
            rs
                    .setSearches(commentSearchConfigRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
