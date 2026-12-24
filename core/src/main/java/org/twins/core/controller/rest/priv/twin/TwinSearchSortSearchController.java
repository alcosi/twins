package org.twins.core.controller.rest.priv.twin;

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
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.domain.searchconfig.TwinSearchSortSearch;
import org.twins.core.dto.rest.twin.TwinSearchSortSearchRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchSortSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchSortRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinSearchSortSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchSortSearchService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_SEARCH_CONFIG_MANAGE, Permissions.TWIN_SEARCH_CONFIG_VIEW})
public class TwinSearchSortSearchController extends ApiController {
    private final TwinSearchSortSearchService twinSearchSortSearchService;
    private final TwinSearchSortRestDTOMapper twinSearchSortRestDTOMapper;
    private final TwinSearchSortSearchDTOReverseMapper twinSearchSortSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchSortSearchV1", summary = "Twin search sort search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search sort list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchSortSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search_sort/search/v1")
    public ResponseEntity<?> twinSearchSortSearchV1(
            @MapperContextBinding(roots = TwinSearchSortRestDTOMapper.class, response = TwinSearchSortSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody TwinSearchSortSearchRqDTOv1 request) {
        TwinSearchSortSearchRsDTOv1 rs = new TwinSearchSortSearchRsDTOv1();
        try {
            TwinSearchSortSearch search = twinSearchSortSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<TwinSearchSortEntity> result = twinSearchSortSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setTwinSearchSorts(twinSearchSortRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
