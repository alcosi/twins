package org.twins.core.controller.rest.priv.space;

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
import org.twins.core.dto.rest.space.SpaceRoleUserCountConfiguredRqDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleUserCountRqDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleUserCountRsDTOv1;
import org.twins.core.mappers.rest.space.SpaceRoleUserSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.space.SpaceRoleUserSearchConfigService;
import org.twins.core.service.space.SpaceRoleUserSearchService;

import java.util.UUID;

@Tag(name = ApiTag.SPACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.SPACE_ROLE_MANAGE, Permissions.SPACE_ROLE_VIEW})
public class SpaceRoleUserCountController extends ApiController {
    private final SpaceRoleUserSearchService spaceRoleUserSearchService;
    private final SpaceRoleUserSearchConfigService spaceRoleUserSearchConfigService;
    private final SpaceRoleUserSearchDTOReverseMapper spaceRoleUserSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleUserCountV1", summary = "Total space role users count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Space role users count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleUserCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/space_role_user/count/v1")
    public ResponseEntity<?> spaceRoleUserCountV1(
            @RequestBody @Valid SpaceRoleUserCountRqDTOv1 request) {
        SpaceRoleUserCountRsDTOv1 rs = new SpaceRoleUserCountRsDTOv1();
        try {
            rs.setCount(spaceRoleUserSearchService.count(spaceRoleUserSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleUserCountBySearchIdV1", summary = "Total space role users count by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Space role users count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleUserCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/space_role_user/count/{searchId}/v1")
    public ResponseEntity<?> spaceRoleUserCountBySearchIdV1(
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid SpaceRoleUserCountConfiguredRqDTOv1 request) {
        SpaceRoleUserCountRsDTOv1 rs = new SpaceRoleUserCountRsDTOv1();
        try {
            rs.setCount(spaceRoleUserSearchConfigService.countConfigured(searchId, request.getParams(), spaceRoleUserSearchDTOReverseMapper.convert(request.getNarrow())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
