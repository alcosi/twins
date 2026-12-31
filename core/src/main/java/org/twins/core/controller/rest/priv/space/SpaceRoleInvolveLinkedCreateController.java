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
import org.twins.core.dao.space.SpaceRoleInvolveLinkedEntity;
import org.twins.core.domain.space.SpaceRoleInvolveLinkedCreate;
import org.twins.core.dto.rest.space.SpaceRoleInvolveLinkedCreateRqDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleInvolveLinkedListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.space.SpaceRoleInvolveLinkedCreateDTOReverseMapper;
import org.twins.core.mappers.rest.space.SpaceRoleInvolveLinkedDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.space.SpaceRoleInvolveLinkedService;

import java.util.List;

@Tag(description = "Create space role involve linked rules", name = ApiTag.SPACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.SPACE_ROLE_INVOLVE_LINKED_CREATE)
public class SpaceRoleInvolveLinkedCreateController extends ApiController {
    private final SpaceRoleInvolveLinkedService spaceRoleInvolveLinkedService;
    private final SpaceRoleInvolveLinkedDTOMapper spaceRoleInvolveLinkedDTOMapper;
    private final SpaceRoleInvolveLinkedCreateDTOReverseMapper spaceRoleInvolveLinkedCreateDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleInvolveLinkedCreateV1", summary = "Create batch space role involve linked rules")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Rules created", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleInvolveLinkedListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/space_role/involve_linked/v1")
    public ResponseEntity<?> spaceRoleInvolveLinkedCreateV1(
            @MapperContextBinding(roots = SpaceRoleInvolveLinkedDTOMapper.class, response = SpaceRoleInvolveLinkedListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid SpaceRoleInvolveLinkedCreateRqDTOv1 request) {
        SpaceRoleInvolveLinkedListRsDTOv1 rs = new SpaceRoleInvolveLinkedListRsDTOv1();
        try {
            List<SpaceRoleInvolveLinkedCreate> createList = spaceRoleInvolveLinkedCreateDTOReverseMapper.convertCollection(request.getSpaceRoleInvolveLinkedList());
            List<SpaceRoleInvolveLinkedEntity> created = spaceRoleInvolveLinkedService.createSpaceRoleInvolveLinked(createList);
            rs
                    .setSpaceRoleInvolveLinkedList(spaceRoleInvolveLinkedDTOMapper.convertCollection(created, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
