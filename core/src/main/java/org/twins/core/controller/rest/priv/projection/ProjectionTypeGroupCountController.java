package org.twins.core.controller.rest.priv.projection;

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
import org.twins.core.dto.rest.projection.ProjectionTypeGroupCountRqDTOv1;
import org.twins.core.dto.rest.projection.ProjectionTypeGroupCountRsDTOv1;
import org.twins.core.mappers.rest.projection.ProjectionTypeGroupSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.projection.ProjectionTypeGroupSearchService;

@Tag(name = ApiTag.PROJECTION)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.PROJECTION_MANAGE, Permissions.PROJECTION_VIEW})
public class ProjectionTypeGroupCountController extends ApiController {
    private final ProjectionTypeGroupSearchService projectionTypeGroupSearchService;
    private final ProjectionTypeGroupSearchDTOReverseMapper projectionTypeGroupSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "projectionTypeGroupCountV1", summary = "Total projection type groups count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Projection type groups count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = ProjectionTypeGroupCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/projection_type_group/count/v1")
    public ResponseEntity<?> projectionTypeGroupCountV1(
            @RequestBody @Valid ProjectionTypeGroupCountRqDTOv1 request) {
        ProjectionTypeGroupCountRsDTOv1 rs = new ProjectionTypeGroupCountRsDTOv1();
        try {
            rs.setCount(projectionTypeGroupSearchService.count(projectionTypeGroupSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
