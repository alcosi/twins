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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.space.SpaceRoleInvolveHeadEntity;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.space.SpaceRoleInvolveHeadViewRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.space.SpaceRoleInvolveHeadDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.space.SpaceRoleInvolveHeadService;

import java.util.UUID;

@Tag(description = "View space role involve head rule", name = ApiTag.SPACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.SPACE_ROLE_INVOLVE_HEAD_MANAGE, Permissions.SPACE_ROLE_INVOLVE_HEAD_VIEW})
public class SpaceRoleInvolveHeadViewController extends ApiController {
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;
    private final SpaceRoleInvolveHeadDTOMapper spaceRoleInvolveHeadDTOMapper;
    private final SpaceRoleInvolveHeadService spaceRoleInvolveHeadService;

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleInvolveHeadViewV1", summary = "View space role involve head rule")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Rule", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleInvolveHeadViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/space_role/involve_head/{spaceRoleInvolveHeadId}/v1")
    public ResponseEntity<?> spaceRoleInvolveHeadViewV1(
            @MapperContextBinding(roots = SpaceRoleInvolveHeadDTOMapper.class, response = SpaceRoleInvolveHeadViewRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.SPACE_ROLE_INVOLVE_HEAD_ID) @PathVariable UUID spaceRoleInvolveHeadId) {
        SpaceRoleInvolveHeadViewRsDTOv1 rs = new SpaceRoleInvolveHeadViewRsDTOv1();
        try {
            SpaceRoleInvolveHeadEntity entity = spaceRoleInvolveHeadService.findEntitySafe(spaceRoleInvolveHeadId);
            rs
                    .setSpaceRoleInvolveHead(spaceRoleInvolveHeadDTOMapper.convert(entity, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
