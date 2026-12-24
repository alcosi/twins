package org.twins.core.controller.rest.priv.twinstatus;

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
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateSearch;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateSearchRqDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchPredicateRestDTOMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinstatus.TwinStatusSearchPredicateSearchService;

@Tag(name = ApiTag.TWIN_STATUS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_STATUS_SEARCH_CONFIG_MANAGE, Permissions.TWIN_STATUS_SEARCH_CONFIG_VIEW})
public class TwinStatusSearchPredicateSearchController extends ApiController {
    private final TwinStatusSearchPredicateSearchService twinStatusSearchPredicateSearchService;
    private final TwinStatusSearchPredicateRestDTOMapper twinStatusSearchPredicateRestDTOMapper;
    private final TwinStatusSearchPredicateSearchDTOReverseMapper twinStatusSearchPredicateSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusSearchPredicateSearchV1", summary = "Twin status search predicate search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin status search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchPredicateSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status_search_predicate/search/v1")
    public ResponseEntity<?> twinStatusSearchPredicateSearchV1(
            @MapperContextBinding(roots = TwinStatusSearchPredicateRestDTOMapper.class, response = TwinStatusSearchPredicateSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody TwinStatusSearchPredicateSearchRqDTOv1 request) {
        TwinStatusSearchPredicateSearchRsDTOv1 rs = new TwinStatusSearchPredicateSearchRsDTOv1();
        try {
            TwinStatusSearchPredicateSearch search = twinStatusSearchPredicateSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<TwinStatusSearchPredicateEntity> result = twinStatusSearchPredicateSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setTwinStatusSearchPredicates(twinStatusSearchPredicateRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
