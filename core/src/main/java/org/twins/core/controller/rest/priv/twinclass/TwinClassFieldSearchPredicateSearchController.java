package org.twins.core.controller.rest.priv.twinclass;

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
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateSearch;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateSearchRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchPredicateRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchPredicateSearchService;

@Tag(name = ApiTag.TWIN_CLASS_FIELD_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_MANAGE, Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_VIEW})
public class TwinClassFieldSearchPredicateSearchController extends ApiController {
    private final TwinClassFieldSearchPredicateSearchService twinClassFieldSearchPredicateSearchService;
    private final TwinClassFieldSearchPredicateRestDTOMapper twinClassFieldSearchPredicateRestDTOMapper;
    private final TwinClassFieldSearchPredicateSearchDTOReverseMapper twinClassFieldSearchPredicateSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldSearchPredicateSearchV1", summary = "Twin class field search predicate search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class field search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldSearchPredicateSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_field_search_predicate/search/v1")
    public ResponseEntity<?> twinClassFieldSearchPredicateSearchV1(
            @MapperContextBinding(roots = TwinClassFieldSearchPredicateRestDTOMapper.class, response = TwinClassFieldSearchPredicateSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody TwinClassFieldSearchPredicateSearchRqDTOv1 request) {
        TwinClassFieldSearchPredicateSearchRsDTOv1 rs = new TwinClassFieldSearchPredicateSearchRsDTOv1();
        try {
            TwinClassFieldSearchPredicateSearch search = twinClassFieldSearchPredicateSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<TwinClassFieldSearchPredicateEntity> result = twinClassFieldSearchPredicateSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setTwinClassFieldSearchPredicates(twinClassFieldSearchPredicateRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
