package org.twins.core.controller.rest.priv.user;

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
import org.twins.core.dto.rest.user.UserSearchPredicateCountRqDTOv1;
import org.twins.core.dto.rest.user.UserSearchPredicateCountRsDTOv1;
import org.twins.core.mappers.rest.user.UserSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.user.UserSearchPredicateSearchService;

@Tag(name = ApiTag.USER_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.USER_SEARCH_CONFIG_MANAGE, Permissions.USER_SEARCH_CONFIG_VIEW})
public class UserSearchPredicateCountController extends ApiController {
    private final UserSearchPredicateSearchService userSearchPredicateSearchService;
    private final UserSearchPredicateSearchDTOReverseMapper userSearchPredicateSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "userSearchPredicateCountV1", summary = "Total user search predicates count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User search predicates count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserSearchPredicateCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/user_search_predicate/count/v1")
    public ResponseEntity<?> userSearchPredicateCountV1(
            @RequestBody @Valid UserSearchPredicateCountRqDTOv1 request) {
        UserSearchPredicateCountRsDTOv1 rs = new UserSearchPredicateCountRsDTOv1();
        try {
            rs.setCount(userSearchPredicateSearchService.count(userSearchPredicateSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
