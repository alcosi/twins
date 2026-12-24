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
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.domain.searchconfig.TwinSearchConfigSearch;
import org.twins.core.dto.rest.twin.TwinSearchConfigSearchRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchConfigSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinSearchConfigSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchConfigSearchService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_SEARCH_CONFIG_MANAGE, Permissions.TWIN_SEARCH_CONFIG_VIEW})
public class TwinSearchConfigSearchController extends ApiController {
    private final TwinSearchConfigSearchService twinSearchConfigSearchService;
    private final TwinSearchConfigRestDTOMapper twinSearchConfigRestDTOMapper;
    private final TwinSearchConfigSearchDTOReverseMapper twinSearchConfigSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchConfigSearchV1", summary = "Twin search config search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search config list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchConfigSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search_config/search/v1")
    public ResponseEntity<?> twinSearchConfigSearchV1(
            @MapperContextBinding(roots = TwinSearchConfigRestDTOMapper.class, response = TwinSearchConfigSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody TwinSearchConfigSearchRqDTOv1 request) {
        TwinSearchConfigSearchRsDTOv1 rs = new TwinSearchConfigSearchRsDTOv1();
        try {
            TwinSearchConfigSearch search = twinSearchConfigSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<TwinSearchEntity> result = twinSearchConfigSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setTwinSearchConfigs(twinSearchConfigRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
