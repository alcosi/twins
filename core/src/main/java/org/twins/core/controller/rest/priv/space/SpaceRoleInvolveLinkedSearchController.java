package org.twins.core.controller.rest.priv.space;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.PaginationResult;
import org.cambium.common.pagination.SimplePagination;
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
import org.twins.core.controller.rest.annotation.SimplePaginationParams;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedEntity;
import org.twins.core.dto.rest.space.SpaceRoleInvolveLinkedSearchRqDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleInvolveLinkedSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.space.SpaceRoleInvolveLinkedDTOMapper;
import org.twins.core.mappers.rest.space.SpaceRoleInvolveLinkedSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.space.SpaceRoleInvolveLinkedSearchService;

@Tag(name = ApiTag.SPACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.SPACE_ROLE_INVOLVE_LINKED_MANAGE, Permissions.SPACE_ROLE_INVOLVE_LINKED_VIEW})
public class SpaceRoleInvolveLinkedSearchController extends ApiController {
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;
    private final SpaceRoleInvolveLinkedSearchDTOReverseMapper spaceRoleInvolveLinkedSearchDTOReverseMapper;
    private final SpaceRoleInvolveLinkedSearchService spaceRoleInvolveLinkedSearchService;
    private final SpaceRoleInvolveLinkedDTOMapper spaceRoleInvolveLinkedDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleInvolveLinkedSearchListV1", summary = "Search space role involve linked rules")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Rule list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleInvolveLinkedSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/space_role/involve_linked/search/v1")
    public ResponseEntity<?> spaceRoleInvolveLinkedSearchListV1(
            @MapperContextBinding(roots = SpaceRoleInvolveLinkedDTOMapper.class, response = SpaceRoleInvolveLinkedSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody SpaceRoleInvolveLinkedSearchRqDTOv1 request,
            @SimplePaginationParams SimplePagination pagination) {
        SpaceRoleInvolveLinkedSearchRsDTOv1 rs = new SpaceRoleInvolveLinkedSearchRsDTOv1();
        try {
            PaginationResult<SpaceRoleInvolveLinkedEntity> result = spaceRoleInvolveLinkedSearchService
                    .search(spaceRoleInvolveLinkedSearchDTOReverseMapper.convert(request.getSearch(), mapperContext),
                            pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setSpaceRoleInvolveLinkedList(spaceRoleInvolveLinkedDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
