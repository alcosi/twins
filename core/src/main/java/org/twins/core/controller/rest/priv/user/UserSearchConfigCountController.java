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
import org.twins.core.dto.rest.user.UserSearchConfigCountRqDTOv1;
import org.twins.core.dto.rest.user.UserSearchConfigCountRsDTOv1;
import org.twins.core.mappers.rest.user.UserSearchConfigSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.user.UserSearchConfigSearchService;

@Tag(name = ApiTag.USER_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.USER_SEARCH_CONFIG_MANAGE, Permissions.USER_SEARCH_CONFIG_VIEW})
public class UserSearchConfigCountController extends ApiController {
    private final UserSearchConfigSearchService userSearchConfigSearchService;
    private final UserSearchConfigSearchDTOReverseMapper userSearchConfigSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "userSearchConfigCountV1", summary = "Total user search configs count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User search configs count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserSearchConfigCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/user_search_config/count/v1")
    public ResponseEntity<?> userSearchConfigCountV1(
            @RequestBody @Valid UserSearchConfigCountRqDTOv1 request) {
        UserSearchConfigCountRsDTOv1 rs = new UserSearchConfigCountRsDTOv1();
        try {
            rs.setCount(userSearchConfigSearchService.count(userSearchConfigSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
