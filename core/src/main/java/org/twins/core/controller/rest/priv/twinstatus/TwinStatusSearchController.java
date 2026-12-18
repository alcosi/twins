package org.twins.core.controller.rest.priv.twinstatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.web.bind.annotation.*;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.controller.rest.annotation.SimplePaginationParams;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfiguredRqDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchRqDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchRqDTOv2;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinstatus.TwinStatusRestDTOMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchRqRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSortDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinstatus.TwinStatusSearchConfigService;
import org.twins.core.service.twinstatus.TwinStatusSearchService;

import java.util.UUID;

@Tag(name = ApiTag.TWIN_STATUS)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_STATUS_MANAGE, Permissions.TWIN_STATUS_VIEW})
public class TwinStatusSearchController extends ApiController {
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;
    private final TwinStatusSearchRqRestDTOReverseMapper twinStatusSearchRqRestDTOReverseMapper;
    private final TwinStatusSearchRestDTOReverseMapper twinStatusSearchRestDTOReverseMapper;
    private final TwinStatusRestDTOMapper twinStatusRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final TwinStatusSearchService twinStatusSearchService;
    private final TwinStatusSearchConfigService twinStatusSearchConfigService;
    private final TwinStatusSortDTOReverseMapper twinStatusSortDTOReverseMapper;

    @Deprecated
    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusSearchV1", summary = "Returns twin status search result in current domain")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin status list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status/search/v1")
    public ResponseEntity<?> twinStatusSearchV1(
            @MapperContextBinding(roots = TwinStatusRestDTOMapper.class, response = TwinStatusSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody TwinStatusSearchRqDTOv1 request) {
        TwinStatusSearchRsDTOv1 rs = new TwinStatusSearchRsDTOv1();
        try {
            PaginationResult<TwinStatusEntity> twinStatusList = twinStatusSearchService
                    .search(twinStatusSearchRqRestDTOReverseMapper.convert(request), pagination);
            rs
                    .setPagination(paginationMapper.convert(twinStatusList))
                    .setStatuses(twinStatusRestDTOMapper.convertCollection(twinStatusList.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusSearchV2", summary = "Returns twin status search result in current domain")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin status list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status/search/v2")
    public ResponseEntity<?> twinStatusSearchV2(
            @MapperContextBinding(roots = TwinStatusRestDTOMapper.class, response = TwinStatusSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody TwinStatusSearchRqDTOv2 request) {
        TwinStatusSearchRsDTOv1 rs = new TwinStatusSearchRsDTOv1();
        try {
            PaginationResult<TwinStatusEntity> twinStatusList = twinStatusSearchService
                    .search(twinStatusSearchRestDTOReverseMapper.convert(request.getSearch()), pagination,
                            request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(twinStatusList))
                    .setStatuses(twinStatusRestDTOMapper.convertCollection(twinStatusList.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusSearchConfiguredV1", summary = "Twin statuses by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin status list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status/search/{searchId}/v1")
    public ResponseEntity<?> twinStatusSearchConfiguredV1(
            @MapperContextBinding(roots = TwinStatusRestDTOMapper.class, response = TwinStatusSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid TwinStatusSearchConfiguredRqDTOv1 request) {
        TwinStatusSearchRsDTOv1 rs = new TwinStatusSearchRsDTOv1();
        try {
            PaginationResult<TwinStatusEntity> twinStatusList = twinStatusSearchConfigService
                    .findConfigured(searchId, request.getParams(), twinStatusSearchRestDTOReverseMapper.convert(request.getNarrow()),
                            twinStatusSortDTOReverseMapper.convert(request.getSorts()), pagination);
            rs
                    .setPagination(paginationMapper.convert(twinStatusList))
                    .setStatuses(twinStatusRestDTOMapper.convertCollection(twinStatusList.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
