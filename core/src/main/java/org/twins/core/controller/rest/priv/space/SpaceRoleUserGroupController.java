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
import org.cambium.common.pagination.SimplePagination;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.controller.rest.annotation.SimplePaginationParams;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.space.SpaceRoleUsersGroupConfiguredRqDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleUsersGroupRqDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleUsersGroupRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.space.SpaceRoleUserSearchDTOReverseMapper;
import org.twins.core.mappers.rest.space.SpaceRoleUsersGroupRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.space.SpaceRoleUserSearchConfigService;
import org.twins.core.service.space.SpaceRoleUserSearchService;

import java.util.UUID;

@Tag(name = ApiTag.SPACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.SPACE_ROLE_MANAGE, Permissions.SPACE_ROLE_VIEW})
public class SpaceRoleUserGroupController extends ApiController {
    private final SpaceRoleUserSearchService spaceRoleUserSearchService;
    private final SpaceRoleUserSearchConfigService spaceRoleUserSearchConfigService;
    private final SpaceRoleUserSearchDTOReverseMapper spaceRoleUserSearchDTOReverseMapper;
    private final SpaceRoleUsersGroupRestDTOMapper spaceRoleUsersGroupRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleUserGroupV1", summary = "Return count of space role users grouped by specified fields")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Space role users grouped count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleUsersGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/space_role_user/group/v1")
    public ResponseEntity<?> spaceRoleUserGroupV1(
            @MapperContextBinding(roots = SpaceRoleUsersGroupRestDTOMapper.class, response = SpaceRoleUsersGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid SpaceRoleUsersGroupRqDTOv1 request) {
        SpaceRoleUsersGroupRsDTOv1 rs = new SpaceRoleUsersGroupRsDTOv1();
        try {
            var results = spaceRoleUserSearchService
                    .groupByFields(spaceRoleUserSearchDTOReverseMapper.convert(request.getSearch(), mapperContext), request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(spaceRoleUsersGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
                    .setPagination(paginationMapper.convert(results))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleUserGroupBySearchIdV1", summary = "Returns space role user count grouped by specified fields, by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Space role users grouped count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleUsersGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/space_role_user/group/{searchId}/v1")
    public ResponseEntity<?> spaceRoleUserGroupBySearchIdV1(
            @MapperContextBinding(roots = SpaceRoleUsersGroupRestDTOMapper.class, response = SpaceRoleUsersGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid SpaceRoleUsersGroupConfiguredRqDTOv1 request) {
        SpaceRoleUsersGroupRsDTOv1 rs = new SpaceRoleUsersGroupRsDTOv1();
        try {
            var results = spaceRoleUserSearchConfigService
                    .groupConfigured(searchId, request.getParams(), spaceRoleUserSearchDTOReverseMapper.convert(request.getNarrow()), request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(spaceRoleUsersGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
                    .setPagination(paginationMapper.convert(results))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
