package org.twins.core.controller.rest.priv.space;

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
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.space.SpaceRoleInvolveHeadEntity;
import org.twins.core.domain.space.SpaceRoleInvolveHeadCreate;
import org.twins.core.dto.rest.space.SpaceRoleInvolveHeadCreateRqDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleInvolveHeadListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.space.SpaceRoleInvolveHeadCreateDTOReverseMapper;
import org.twins.core.mappers.rest.space.SpaceRoleInvolveHeadDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.space.SpaceRoleInvolveHeadService;

import java.util.List;

@Tag(description = "Create space role involve head rules", name = ApiTag.SPACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.SPACE_ROLE_INVOLVE_HEAD_CREATE)
public class SpaceRoleInvolveHeadCreateController extends ApiController {
    private final SpaceRoleInvolveHeadService spaceRoleInvolveHeadService;
    private final SpaceRoleInvolveHeadDTOMapper spaceRoleInvolveHeadDTOMapper;
    private final SpaceRoleInvolveHeadCreateDTOReverseMapper spaceRoleInvolveHeadCreateDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleInvolveHeadCreateV1", summary = "Create batch space role involve head rules")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Rules created", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleInvolveHeadListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/space_role/involve_head/v1")
    public ResponseEntity<?> spaceRoleInvolveHeadCreateV1(
            @MapperContextBinding(roots = SpaceRoleInvolveHeadDTOMapper.class, response = SpaceRoleInvolveHeadListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid SpaceRoleInvolveHeadCreateRqDTOv1 request) {
        SpaceRoleInvolveHeadListRsDTOv1 rs = new SpaceRoleInvolveHeadListRsDTOv1();
        try {
            List<SpaceRoleInvolveHeadCreate> createList = spaceRoleInvolveHeadCreateDTOReverseMapper.convertCollection(request.getSpaceRoleInvolveHeadList());
            List<SpaceRoleInvolveHeadEntity> created = spaceRoleInvolveHeadService.createSpaceRoleInvolveHead(createList);
            rs
                    .setSpaceRoleInvolveHeadList(spaceRoleInvolveHeadDTOMapper.convertCollection(created, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
