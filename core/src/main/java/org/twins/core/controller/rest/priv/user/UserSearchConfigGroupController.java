package org.twins.core.controller.rest.priv.user;

import io.swagger.v3.oas.annotations.Operation;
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
import org.twins.core.dto.rest.user.UserSearchConfigGroupRqDTOv1;
import org.twins.core.dto.rest.user.UserSearchConfigGroupRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.user.UserSearchConfigGroupRestDTOMapper;
import org.twins.core.mappers.rest.user.UserSearchConfigSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.user.UserSearchConfigSearchService;

@Tag(name = ApiTag.USER)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.USER_SEARCH_CONFIG_MANAGE, Permissions.USER_SEARCH_CONFIG_VIEW})
public class UserSearchConfigGroupController extends ApiController {
    private final UserSearchConfigSearchService userSearchConfigSearchService;
    private final UserSearchConfigSearchDTOReverseMapper userSearchConfigSearchDTOReverseMapper;
    private final UserSearchConfigGroupRestDTOMapper userSearchConfigGroupRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "userSearchConfigGroupV1", summary = "Return count of configured searches grouped by specified fields")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserSearchConfigGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/user_search/group/v1")
    public ResponseEntity<?> userSearchConfigGroupV1(
            @MapperContextBinding(roots = UserSearchConfigGroupRestDTOMapper.class, response = UserSearchConfigGroupRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid UserSearchConfigGroupRqDTOv1 request) {
        UserSearchConfigGroupRsDTOv1 rs = new UserSearchConfigGroupRsDTOv1();
        try {
            var results = userSearchConfigSearchService.groupByFields(
                    userSearchConfigSearchDTOReverseMapper.convert(request.getSearch(), mapperContext),
                    request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(userSearchConfigGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
                    .setPagination(paginationMapper.convert(results))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
