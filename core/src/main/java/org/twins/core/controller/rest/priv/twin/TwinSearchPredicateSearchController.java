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
import org.twins.core.dao.search.TwinSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinSearchPredicateSearch;
import org.twins.core.dto.rest.twin.TwinSearchPredicateSearchRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchPredicateSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchPredicateRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchPredicateSearchService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_SEARCH_CONFIG_MANAGE, Permissions.TWIN_SEARCH_CONFIG_VIEW})
public class TwinSearchPredicateSearchController extends ApiController {
    private final TwinSearchPredicateSearchService twinSearchPredicateSearchService;
    private final TwinSearchPredicateRestDTOMapper twinSearchPredicateRestDTOMapper;
    private final TwinSearchPredicateSearchDTOReverseMapper twinSearchPredicateSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchPredicateSearchV1", summary = "Twin search predicate search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchPredicateSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search_predicate/search/v1")
    public ResponseEntity<?> twinSearchPredicateSearchV1(
            @MapperContextBinding(roots = TwinSearchPredicateRestDTOMapper.class, response = TwinSearchPredicateSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody TwinSearchPredicateSearchRqDTOv1 request) {
        TwinSearchPredicateSearchRsDTOv1 rs = new TwinSearchPredicateSearchRsDTOv1();
        try {
            TwinSearchPredicateSearch search = twinSearchPredicateSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<TwinSearchPredicateEntity> result = twinSearchPredicateSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setTwinSearchPredicates(twinSearchPredicateRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
