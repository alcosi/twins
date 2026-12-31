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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedEntity;
import org.twins.core.domain.space.SpaceRoleInvolveLinkedUpdate;
import org.twins.core.dto.rest.space.SpaceRoleInvolveLinkedListRsDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleInvolveLinkedUpdateRqDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.space.SpaceRoleInvolveLinkedDTOMapper;
import org.twins.core.mappers.rest.space.SpaceRoleInvolveLinkedUpdateDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.space.SpaceRoleInvolveLinkedService;

import java.util.List;

@Tag(description = "Update space role involve linked rules", name = ApiTag.SPACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.SPACE_ROLE_INVOLVE_LINKED_UPDATE)
public class SpaceRoleInvolveLinkedUpdateController extends ApiController {
    private final SpaceRoleInvolveLinkedUpdateDTOReverseMapper spaceRoleInvolveLinkedUpdateDTOReverseMapper;
    private final SpaceRoleInvolveLinkedDTOMapper spaceRoleInvolveLinkedDTOMapper;
    private final SpaceRoleInvolveLinkedService spaceRoleInvolveLinkedService;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleInvolveLinkedUpdateV1", summary = "Update batch space role involve linked rules")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Rules updated", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleInvolveLinkedListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PutMapping(value = "/private/space_role/involve_linked/v1")
    public ResponseEntity<?> spaceRoleInvolveLinkedUpdateV1(
            @MapperContextBinding(roots = SpaceRoleInvolveLinkedDTOMapper.class, response = SpaceRoleInvolveLinkedListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid SpaceRoleInvolveLinkedUpdateRqDTOv1 request) {
        SpaceRoleInvolveLinkedListRsDTOv1 rs = new SpaceRoleInvolveLinkedListRsDTOv1();
        try {
            List<SpaceRoleInvolveLinkedUpdate> updateList = spaceRoleInvolveLinkedUpdateDTOReverseMapper.convertCollection(request.getSpaceRoleInvolveLinkedList());
            List<SpaceRoleInvolveLinkedEntity> updated = spaceRoleInvolveLinkedService.updateSpaceRoleInvolveLinked(updateList);
            rs
                    .setSpaceRoleInvolveLinkedList(spaceRoleInvolveLinkedDTOMapper.convertCollection(updated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
