package org.twins.core.controller.rest.priv.datalist;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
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
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateSearch;
import org.twins.core.dto.rest.datalist.DataListOptionSearchPredicateSearchRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionSearchPredicateSearchRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchPredicateRestDTOMapper;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchPredicateSearchDTOReverseMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.datalist.DataListOptionSearchPredicateSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DATA_LIST_OPTION_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_MANAGE, Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_VIEW})
public class DataListOptionSearchPredicateSearchController extends ApiController {
    private final DataListOptionSearchPredicateSearchService dataListOptionSearchPredicateSearchService;
    private final DataListOptionSearchPredicateRestDTOMapper dataListOptionSearchPredicateRestDTOMapper;
    private final DataListOptionSearchPredicateSearchDTOReverseMapper dataListOptionSearchPredicateSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchPredicateSearchV1", summary = "Data list option search predicate search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Data list option search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionSearchPredicateSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option_search_predicate/search/v1")
    public ResponseEntity<?> dataListOptionSearchPredicateSearchV1(
            @MapperContextBinding(roots = DataListOptionSearchPredicateRestDTOMapper.class, response = DataListOptionSearchPredicateSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody DataListOptionSearchPredicateSearchRqDTOv1 request) {
        DataListOptionSearchPredicateSearchRsDTOv1 rs = new DataListOptionSearchPredicateSearchRsDTOv1();
        try {
            DataListOptionSearchPredicateSearch search = dataListOptionSearchPredicateSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<DataListOptionSearchPredicateEntity> result = dataListOptionSearchPredicateSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setDataListOptionSearchPredicates(dataListOptionSearchPredicateRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
