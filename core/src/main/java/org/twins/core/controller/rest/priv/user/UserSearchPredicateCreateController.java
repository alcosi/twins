package org.twins.core.controller.rest.priv.user;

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
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.domain.searchconfig.UserSearchPredicateCreate;
import org.twins.core.dto.rest.user.UserSearchPredicateCreateRqDTOv1;
import org.twins.core.dto.rest.user.UserSearchPredicateListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.user.UserSearchPredicateCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.user.UserSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.user.UserSearchPredicateService;

@Tag(name = ApiTag.USER_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.USER_SEARCH_CONFIG_CREATE)
public class UserSearchPredicateCreateController extends ApiController {
    private final UserSearchPredicateService userSearchPredicateService;
    private final UserSearchPredicateRestDTOMapper userSearchPredicateRestDTOMapper;
    private final UserSearchPredicateCreateRestDTOReverseMapper userSearchPredicateCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "userSearchPredicateCreateV1", summary = "User search predicate batch create")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserSearchPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/user_search_predicate/v1")
    public ResponseEntity<?> userSearchPredicateCreateV1(
            @MapperContextBinding(roots = UserSearchPredicateRestDTOMapper.class, response = UserSearchPredicateListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid UserSearchPredicateCreateRqDTOv1 request) {
        UserSearchPredicateListRsDTOv1 rs = new UserSearchPredicateListRsDTOv1();
        try {
            List<UserSearchPredicateCreate> createList = userSearchPredicateCreateRestDTOReverseMapper.convertCollection(request.getUserSearchPredicates());
            List<UserSearchPredicateEntity> entities = userSearchPredicateService.createUserSearchPredicates(createList);
            rs
                    .setUserSearchPredicates(userSearchPredicateRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
