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
import org.cambium.common.pagination.PaginationResult;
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
import org.twins.core.dao.space.SpaceRoleUserEntity;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.space.SpaceRoleUserSearchConfiguredRqDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleUserSearchRqDTOv1;
import org.twins.core.dto.rest.space.SpaceRoleUserSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.space.SpaceRoleUserDTOMapper;
import org.twins.core.mappers.rest.space.SpaceRoleUserSearchDTOReverseMapper;
import org.twins.core.mappers.rest.space.SpaceRoleUserSortDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.space.SpaceRoleUserSearchConfigService;
import org.twins.core.service.space.SpaceRoleUserSearchService;

import java.util.UUID;

@Tag(name = ApiTag.SPACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.SPACE_ROLE_MANAGE, Permissions.SPACE_ROLE_VIEW})
public class SpaceRoleUserSearchController extends ApiController {
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;
    private final SpaceRoleUserSearchDTOReverseMapper spaceRoleUserSearchDTOReverseMapper;
    private final SpaceRoleUserSortDTOReverseMapper spaceRoleUserSortDTOReverseMapper;
    private final SpaceRoleUserSearchService spaceRoleUserSearchService;
    private final SpaceRoleUserSearchConfigService spaceRoleUserSearchConfigService;
    private final SpaceRoleUserDTOMapper spaceRoleUserDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleUserSearchListV1", summary = "Return a list of space role users matching the search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Space role user list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleUserSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/space_role_user/search/v1")
    public ResponseEntity<?> spaceRoleUserSearchListV1(
            @MapperContextBinding(roots = SpaceRoleUserDTOMapper.class, response = SpaceRoleUserSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody SpaceRoleUserSearchRqDTOv1 request,
            @SimplePaginationParams SimplePagination pagination) {
        SpaceRoleUserSearchRsDTOv1 rs = new SpaceRoleUserSearchRsDTOv1();
        try {
            PaginationResult<SpaceRoleUserEntity> spaceRoleUserList = spaceRoleUserSearchService
                    .search(spaceRoleUserSearchDTOReverseMapper.convert(request.getSearch(), mapperContext), pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(spaceRoleUserList))
                    .setSpaceRoleUsers(spaceRoleUserDTOMapper.convertCollection(spaceRoleUserList.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "spaceRoleUserSearchConfiguredV1", summary = "Space role users by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Space role user list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = SpaceRoleUserSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/space_role_user/search/{searchId}/v1")
    public ResponseEntity<?> spaceRoleUserSearchConfiguredV1(
            @MapperContextBinding(roots = SpaceRoleUserDTOMapper.class, response = SpaceRoleUserSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid SpaceRoleUserSearchConfiguredRqDTOv1 request) {
        SpaceRoleUserSearchRsDTOv1 rs = new SpaceRoleUserSearchRsDTOv1();
        try {
            PaginationResult<SpaceRoleUserEntity> spaceRoleUserList = spaceRoleUserSearchConfigService
                    .findConfigured(searchId, request.getParams(), spaceRoleUserSearchDTOReverseMapper.convert(request.getNarrow()),
                            spaceRoleUserSortDTOReverseMapper.convert(request.getSorts()), pagination);
            rs
                    .setPagination(paginationMapper.convert(spaceRoleUserList))
                    .setSpaceRoleUsers(spaceRoleUserDTOMapper.convertCollection(spaceRoleUserList.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
