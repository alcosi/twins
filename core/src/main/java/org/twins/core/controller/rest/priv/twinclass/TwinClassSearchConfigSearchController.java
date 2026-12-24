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
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.domain.searchconfig.TwinClassSearchConfigSearch;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigSearchRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassSearchConfigSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclass.TwinClassSearchConfigSearchService;

@Tag(name = ApiTag.TWIN_CLASS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_CLASS_SEARCH_CONFIG_MANAGE, Permissions.TWIN_CLASS_SEARCH_CONFIG_VIEW})
public class TwinClassSearchConfigSearchController extends ApiController {
    private final TwinClassSearchConfigSearchService twinClassSearchConfigSearchService;
    private final TwinClassSearchConfigRestDTOMapper twinClassSearchConfigRestDTOMapper;
    private final TwinClassSearchConfigSearchDTOReverseMapper twinClassSearchConfigSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassSearchConfigSearchV1", summary = "Twin class search config search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class search config list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassSearchConfigSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_search_config/search/v1")
    public ResponseEntity<?> twinClassSearchConfigSearchV1(
            @MapperContextBinding(roots = TwinClassSearchConfigRestDTOMapper.class, response = TwinClassSearchConfigSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody TwinClassSearchConfigSearchRqDTOv1 request) {
        TwinClassSearchConfigSearchRsDTOv1 rs = new TwinClassSearchConfigSearchRsDTOv1();
        try {
            TwinClassSearchConfigSearch search = twinClassSearchConfigSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<TwinClassSearchEntity> result = twinClassSearchConfigSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setTwinClassSearchConfigs(twinClassSearchConfigRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
