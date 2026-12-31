package org.twins.core.controller.rest.priv.space;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.Response;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.space.SpaceRoleInvolveHeadService;

import java.util.UUID;

@Tag(description = "Delete space role involve head rule", name = ApiTag.SPACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.SPACE_ROLE_INVOLVE_HEAD_DELETE)
public class SpaceRoleInvolveHeadDeleteController extends ApiController {
    private final SpaceRoleInvolveHeadService spaceRoleInvolveHeadService;

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleInvolveHeadDeleteV1", summary = "Delete space role involve head rule by id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = Response.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @DeleteMapping(value = "/private/space_role/involve_head/{spaceRoleInvolveHeadId}/v1")
    public ResponseEntity<?> spaceRoleInvolveHeadDeleteV1(
            @Parameter(example = DTOExamples.SPACE_ROLE_INVOLVE_HEAD_ID) @PathVariable UUID spaceRoleInvolveHeadId) {
        Response rs = new Response();
        try {
            spaceRoleInvolveHeadService.deleteById(spaceRoleInvolveHeadId);
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
