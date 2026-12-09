package org.twins.core.controller.rest.priv.datalist;

import io.swagger.v3.oas.annotations.Operation;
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
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigSearchRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigSearchRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigSearchDTOReverseMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.datalist.DataListOptionSearchConfigSearchService;
import org.twins.core.service.permission.Permissions;

/**
 * Lists the caller's domain configured searches plus the platform-shipped global ones — backs the
 * configured-search management screens.
 */
@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_MANAGE, Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_VIEW})
public class DataListOptionSearchConfigSearchController extends ApiController {
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final DataListOptionSearchConfigSearchService dataListOptionSearchConfigSearchService;
    private final DataListOptionSearchConfigSearchDTOReverseMapper dataListOptionSearchConfigSearchDTOReverseMapper;
    private final DataListOptionSearchConfigRestDTOMapper dataListOptionSearchConfigRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchConfigSearchV1", summary = "Data list option configured searches search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Configured searches", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionSearchConfigSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option_search/search/v1")
    public ResponseEntity<?> dataListOptionSearchConfigSearchV1(
            @MapperContextBinding(roots = DataListOptionSearchConfigRestDTOMapper.class, response = DataListOptionSearchConfigSearchRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid DataListOptionSearchConfigSearchRqDTOv1 request) {
        DataListOptionSearchConfigSearchRsDTOv1 rs = new DataListOptionSearchConfigSearchRsDTOv1();
        try {
            PaginationResult<DataListOptionSearchEntity> searchesList = dataListOptionSearchConfigSearchService
                    .search(dataListOptionSearchConfigSearchDTOReverseMapper.convert(request.getSearch(), mapperContext), pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(searchesList))
                    .setSearches(dataListOptionSearchConfigRestDTOMapper.convertCollection(searchesList.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
