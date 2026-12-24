package org.twins.core.controller.rest.priv.comment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Collection;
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
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.domain.searchconfig.CommentSearchPredicateDuplicate;
import org.twins.core.dto.rest.comment.CommentSearchPredicateDuplicateRqDTOv1;
import org.twins.core.dto.rest.comment.CommentSearchPredicateListRsDTOv1;
import org.twins.core.mappers.rest.comment.CommentSearchPredicateDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.comment.CommentSearchPredicateRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.comment.CommentSearchPredicateDuplicateService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.COMMENT_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.COMMENT_SEARCH_CONFIG_CREATE)
public class CommentSearchPredicateDuplicateController extends ApiController {
    private final CommentSearchPredicateDuplicateService commentSearchPredicateDuplicateService;
    private final CommentSearchPredicateRestDTOMapper commentSearchPredicateRestDTOMapper;
    private final CommentSearchPredicateDuplicateRestDTOReverseMapper commentSearchPredicateDuplicateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "commentSearchPredicateDuplicateV1", summary = "Duplicates comment search predicates")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Comment search predicates copy result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = CommentSearchPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/comment_search_predicate/duplicate/v1")
    public ResponseEntity<?> commentSearchPredicateDuplicateV1(
            @MapperContextBinding(roots = CommentSearchPredicateRestDTOMapper.class, response = CommentSearchPredicateListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid CommentSearchPredicateDuplicateRqDTOv1 request) {
        CommentSearchPredicateListRsDTOv1 rs = new CommentSearchPredicateListRsDTOv1();
        try {
            List<CommentSearchPredicateDuplicate> duplicates = commentSearchPredicateDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates());
            Collection<TwinCommentSearchPredicateEntity> duplicated = commentSearchPredicateDuplicateService.duplicate(duplicates);
            rs
                    .setCommentSearchPredicates(commentSearchPredicateRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
