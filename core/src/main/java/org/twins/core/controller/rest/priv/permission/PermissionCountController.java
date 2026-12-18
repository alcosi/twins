package org.twins.core.controller.rest.priv.permission;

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
import org.twins.core.dto.rest.permission.PermissionCountRqDTOv1;
import org.twins.core.dto.rest.permission.PermissionCountRsDTOv1;
import org.twins.core.mappers.rest.permission.PermissionSearchDTOReverseMapper;
import org.twins.core.service.permission.PermissionSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.PERMISSION)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.PERMISSION_MANAGE, Permissions.PERMISSION_VIEW})
public class PermissionCountController extends ApiController {
    private final PermissionSearchService permissionSearchService;
    private final PermissionSearchDTOReverseMapper permissionSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "permissionCountV1", summary = "Total permissions count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Permissions count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = PermissionCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/permission/count/v1")
    public ResponseEntity<?> permissionCountV1(
            @RequestBody @Valid PermissionCountRqDTOv1 request) {
        PermissionCountRsDTOv1 rs = new PermissionCountRsDTOv1();
        try {
            rs.setCount(permissionSearchService.count(permissionSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
