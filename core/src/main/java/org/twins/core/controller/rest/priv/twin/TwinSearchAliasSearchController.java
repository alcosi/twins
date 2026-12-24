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
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.domain.searchconfig.TwinSearchAliasSearch;
import org.twins.core.dto.rest.twin.TwinSearchAliasSearchRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchAliasSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchAliasRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinSearchAliasSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchAliasSearchService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_SEARCH_ALIAS_MANAGE, Permissions.TWIN_SEARCH_ALIAS_VIEW})
public class TwinSearchAliasSearchController extends ApiController {
    private final TwinSearchAliasSearchService twinSearchAliasSearchService;
    private final TwinSearchAliasRestDTOMapper twinSearchAliasRestDTOMapper;
    private final TwinSearchAliasSearchDTOReverseMapper twinSearchAliasSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchAliasSearchV1", summary = "Twin search alias search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search alias list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchAliasSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search_alias/search/v1")
    public ResponseEntity<?> twinSearchAliasSearchV1(
            @MapperContextBinding(roots = TwinSearchAliasRestDTOMapper.class, response = TwinSearchAliasSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody TwinSearchAliasSearchRqDTOv1 request) {
        TwinSearchAliasSearchRsDTOv1 rs = new TwinSearchAliasSearchRsDTOv1();
        try {
            TwinSearchAliasSearch search = twinSearchAliasSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<TwinSearchAliasEntity> result = twinSearchAliasSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setTwinSearchAliases(twinSearchAliasRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
