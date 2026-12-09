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
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateSearchRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateSearchRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigPredicateRestDTOMapper;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigPredicateSearchDTOReverseMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.service.datalist.DataListOptionSearchPredicateSearchService;
import org.twins.core.service.permission.Permissions;

/**
 * Lists predicates of the caller's domain configured searches plus the platform-shipped global ones —
 * backs the configured-search management screens.
 */
@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_MANAGE, Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_VIEW})
public class DataListOptionSearchConfigPredicateSearchController extends ApiController {
    private final PaginationMapper paginationMapper;
    private final DataListOptionSearchPredicateSearchService dataListOptionSearchPredicateSearchService;
    private final DataListOptionSearchConfigPredicateSearchDTOReverseMapper dataListOptionSearchConfigPredicateSearchDTOReverseMapper;
    private final DataListOptionSearchConfigPredicateRestDTOMapper dataListOptionSearchConfigPredicateRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchConfigPredicateSearchV1", summary = "Data list option configured search predicates search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Configured search predicates", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionSearchConfigPredicateSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option_search/predicate/search/v1")
    public ResponseEntity<?> dataListOptionSearchConfigPredicateSearchV1(
            @MapperContextBinding(roots = DataListOptionSearchConfigPredicateRestDTOMapper.class, response = DataListOptionSearchConfigPredicateSearchRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid DataListOptionSearchConfigPredicateSearchRqDTOv1 request) {
        DataListOptionSearchConfigPredicateSearchRsDTOv1 rs = new DataListOptionSearchConfigPredicateSearchRsDTOv1();
        try {
            PaginationResult<DataListOptionSearchPredicateEntity> predicatesList = dataListOptionSearchPredicateSearchService
                    .search(dataListOptionSearchConfigPredicateSearchDTOReverseMapper.convert(request.getSearch(), mapperContext), pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(predicatesList))
                    .setPredicates(dataListOptionSearchConfigPredicateRestDTOMapper.convertCollection(predicatesList.getList(), mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
