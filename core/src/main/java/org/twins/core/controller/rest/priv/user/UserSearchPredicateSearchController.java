package org.twins.core.controller.rest.priv.user;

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
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.domain.searchconfig.UserSearchPredicateSearch;
import org.twins.core.dto.rest.user.UserSearchPredicateSearchRqDTOv1;
import org.twins.core.dto.rest.user.UserSearchPredicateSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.user.UserSearchPredicateRestDTOMapper;
import org.twins.core.mappers.rest.user.UserSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.user.UserSearchPredicateSearchService;

@Tag(name = ApiTag.USER_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.USER_SEARCH_CONFIG_MANAGE, Permissions.USER_SEARCH_CONFIG_VIEW})
public class UserSearchPredicateSearchController extends ApiController {
    private final UserSearchPredicateSearchService userSearchPredicateSearchService;
    private final UserSearchPredicateRestDTOMapper userSearchPredicateRestDTOMapper;
    private final UserSearchPredicateSearchDTOReverseMapper userSearchPredicateSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "userSearchPredicateSearchV1", summary = "User search predicate search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserSearchPredicateSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/user_search_predicate/search/v1")
    public ResponseEntity<?> userSearchPredicateSearchV1(
            @MapperContextBinding(roots = UserSearchPredicateRestDTOMapper.class, response = UserSearchPredicateSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody UserSearchPredicateSearchRqDTOv1 request) {
        UserSearchPredicateSearchRsDTOv1 rs = new UserSearchPredicateSearchRsDTOv1();
        try {
            UserSearchPredicateSearch search = userSearchPredicateSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<UserSearchPredicateEntity> result = userSearchPredicateSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setUserSearchPredicates(userSearchPredicateRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
