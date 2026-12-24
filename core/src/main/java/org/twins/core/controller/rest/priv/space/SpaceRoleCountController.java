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
import org.twins.core.dto.rest.space.SpaceRoleCountConfiguredRqDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleCountRqDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleCountRsDTOv1;
import org.twins.core.mappers.rest.space.SpaceRoleSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.space.SpaceRoleSearchConfigService;
import org.twins.core.service.space.SpaceRoleSearchService;

import java.util.UUID;

@Tag(name = ApiTag.SPACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.SPACE_ROLE_MANAGE, Permissions.SPACE_ROLE_VIEW})
public class SpaceRoleCountController extends ApiController {
    private final SpaceRoleSearchService spaceRoleSearchService;
    private final SpaceRoleSearchConfigService spaceRoleSearchConfigService;
    private final SpaceRoleSearchDTOReverseMapper spaceRoleSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleCountV1", summary = "Total space roles count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Space roles count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/space_role/count/v1")
    public ResponseEntity<?> spaceRoleCountV1(
            @RequestBody @Valid SpaceRoleCountRqDTOv1 request) {
        SpaceRoleCountRsDTOv1 rs = new SpaceRoleCountRsDTOv1();
        try {
            rs.setCount(spaceRoleSearchService.count(spaceRoleSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleCountBySearchIdV1", summary = "Total space roles count by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Space roles count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/space_role/count/{searchId}/v1")
    public ResponseEntity<?> spaceRoleCountBySearchIdV1(
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid SpaceRoleCountConfiguredRqDTOv1 request) {
        SpaceRoleCountRsDTOv1 rs = new SpaceRoleCountRsDTOv1();
        try {
            rs.setCount(spaceRoleSearchConfigService.countConfigured(searchId, request.getParams(), spaceRoleSearchDTOReverseMapper.convert(request.getNarrow())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
