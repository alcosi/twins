package org.twins.core.controller.rest.priv.user;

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
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.domain.searchconfig.UserSearchPredicateDuplicate;
import org.twins.core.dto.rest.user.UserSearchPredicateDuplicateRqDTOv1;
import org.twins.core.dto.rest.user.UserSearchPredicateListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.user.UserSearchPredicateDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.user.UserSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.user.UserSearchPredicateDuplicateService;

@Tag(name = ApiTag.USER_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.USER_SEARCH_CONFIG_CREATE)
public class UserSearchPredicateDuplicateController extends ApiController {
    private final UserSearchPredicateDuplicateService userSearchPredicateDuplicateService;
    private final UserSearchPredicateRestDTOMapper userSearchPredicateRestDTOMapper;
    private final UserSearchPredicateDuplicateRestDTOReverseMapper userSearchPredicateDuplicateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "userSearchPredicateDuplicateV1", summary = "Duplicates user search predicates")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User search predicates copy result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserSearchPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/user_search_predicate/duplicate/v1")
    public ResponseEntity<?> userSearchPredicateDuplicateV1(
            @MapperContextBinding(roots = UserSearchPredicateRestDTOMapper.class, response = UserSearchPredicateListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid UserSearchPredicateDuplicateRqDTOv1 request) {
        UserSearchPredicateListRsDTOv1 rs = new UserSearchPredicateListRsDTOv1();
        try {
            List<UserSearchPredicateDuplicate> duplicates = userSearchPredicateDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates());
            Collection<UserSearchPredicateEntity> duplicated = userSearchPredicateDuplicateService.duplicate(duplicates);
            rs
                    .setUserSearchPredicates(userSearchPredicateRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
