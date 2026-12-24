package org.twins.core.controller.rest.priv.comment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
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
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.domain.searchconfig.CommentSearchConfigCreate;
import org.twins.core.dto.rest.comment.CommentSearchConfigCreateRqDTOv1;
import org.twins.core.dto.rest.comment.CommentSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.comment.CommentSearchConfigCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.comment.CommentSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.comment.CommentSearchConfigService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.COMMENT_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.COMMENT_SEARCH_CONFIG_CREATE)
public class CommentSearchConfigCreateController extends ApiController {
    private final CommentSearchConfigService commentSearchConfigService;
    private final CommentSearchConfigRestDTOMapper commentSearchConfigRestDTOMapper;
    private final CommentSearchConfigCreateRestDTOReverseMapper commentSearchConfigCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "commentSearchConfigCreateV1", summary = "Comment search config batch create")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Comment search config list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = CommentSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/comment_search_config/v1")
    public ResponseEntity<?> commentSearchConfigCreateV1(
            @MapperContextBinding(roots = CommentSearchConfigRestDTOMapper.class, response = CommentSearchConfigListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid CommentSearchConfigCreateRqDTOv1 request) {
        CommentSearchConfigListRsDTOv1 rs = new CommentSearchConfigListRsDTOv1();
        try {
            List<CommentSearchConfigCreate> createList = commentSearchConfigCreateRestDTOReverseMapper.convertCollection(request.getCommentSearchConfigs());
            List<TwinCommentSearchEntity> entities = commentSearchConfigService.createCommentSearchConfigs(createList);
            rs
                    .setCommentSearchConfigs(commentSearchConfigRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
