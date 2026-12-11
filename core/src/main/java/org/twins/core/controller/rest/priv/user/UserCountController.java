package org.twins.core.controller.rest.priv.user;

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
import org.twins.core.dto.rest.user.UserCountConfiguredRqDTOv1;
import org.twins.core.dto.rest.user.UserCountRqDTOv1;
import org.twins.core.dto.rest.user.UserCountRsDTOv1;
import org.twins.core.mappers.rest.user.UserSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.user.UserSearchConfigService;
import org.twins.core.service.user.UserSearchService;

import java.util.UUID;

@Tag(name = ApiTag.USER)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.USER_MANAGE, Permissions.USER_VIEW})
public class UserCountController extends ApiController {
    private final UserSearchService userSearchService;
    private final UserSearchConfigService userSearchConfigService;
    private final UserSearchDTOReverseMapper userSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "userCountV1", summary = "Total users count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Users count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/user/count/v1")
    public ResponseEntity<?> userCountV1(
            @RequestBody @Valid UserCountRqDTOv1 request) {
        UserCountRsDTOv1 rs = new UserCountRsDTOv1();
        try {
            rs.setCount(userSearchService.count(userSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "userCountBySearchIdV1", summary = "Total users count by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Users count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/user/count/{searchId}/v1")
    public ResponseEntity<?> userCountBySearchIdV1(
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid UserCountConfiguredRqDTOv1 request) {
        UserCountRsDTOv1 rs = new UserCountRsDTOv1();
        try {
            rs.setCount(userSearchConfigService.countConfigured(searchId, request.getParams(), userSearchDTOReverseMapper.convert(request.getNarrow())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
