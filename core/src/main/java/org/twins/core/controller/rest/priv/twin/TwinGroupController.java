package org.twins.core.controller.rest.priv.twin;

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
import org.cambium.common.pagination.SimplePagination;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.*;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.twin.*;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinGroupFieldDTOReverseMapper;
import org.twins.core.mappers.rest.twin.TwinGroupRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinSearchExtendedDTOv2ReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.twins.core.service.twin.TwinSearchService;

import java.util.UUID;

@Tag(description = "", name = ApiTag.TWIN)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_MANAGE, Permissions.TWIN_VIEW})
public class TwinGroupController extends ApiController {
    private final TwinSearchService twinSearchService;
    private final TwinSearchConfigService twinSearchConfigService;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final TwinSearchExtendedDTOv2ReverseMapper twinSearchExtendedDTOv2ReverseMapper;
    private final TwinGroupRestDTOMapper twinGroupRestDTOMapper;
    private final TwinGroupFieldDTOReverseMapper twinGroupFieldDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinGroupV1", summary = "Count twins grouped by TwinClassFieldId")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Group results", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin/group/v1")
    @Loggable(rsBodyThreshold = 2000)
    public ResponseEntity<?> twinGroupV1(
            @MapperContextBinding(roots = TwinGroupRestDTOMapper.class, response = TwinGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid TwinGroupRqDTOv1 request) {
        TwinGroupRsDTOv1 rs = new TwinGroupRsDTOv1();
        try {
            BasicSearch search = twinSearchExtendedDTOv2ReverseMapper.convert(request.getSearch());
            var results = twinSearchService.groupByFields(search, twinGroupFieldDTOReverseMapper.convert(request.getGroupFields(), mapperContext), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(twinGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
                    .setPagination(paginationMapper.convert(results))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    /**
     * @deprecated legacy grouped-count endpoint kept for backward compatibility (returns the
     * legacy {@code counts} field name). Use {@code POST /private/twin/group/v1}
     * ({@code twinGroupV1}) instead.
     */
    @Deprecated
    @ParametersApiUserHeaders
    @Operation(operationId = "twinCountV1", summary = "DEPRECATED — use /private/twin/group/v1. Count twins grouped by TwinClassFieldId")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Count results", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin/count/v1")
    @Loggable(rsBodyThreshold = 2000)
    public ResponseEntity<?> twinCountV1(
            @MapperContextBinding(roots = TwinGroupRestDTOMapper.class, response = TwinCountRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid TwinCountRqDTOv1 request) {
        TwinCountRsDTOv1 rs = new TwinCountRsDTOv1();
        try {
            BasicSearch search = twinSearchExtendedDTOv2ReverseMapper.convert(request.getSearch());
            var results = twinSearchService.groupByFields(search, twinGroupFieldDTOReverseMapper.convert(request.getGroupFields(), mapperContext), null, null, pagination);
            rs
                    .setCounts(twinGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
                    .setPagination(paginationMapper.convert(results))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "twinGroupBySearchIdV1", summary = "Count twins grouped by TwinClassFieldId, by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Group results", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin/group/{searchId}/v1")
    @Loggable(rsBodyThreshold = 2000)
    public ResponseEntity<?> twinGroupBySearchIdV1(
            @MapperContextBinding(roots = TwinGroupRestDTOMapper.class, response = TwinGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid TwinGroupConfiguredRqDTOv1 request) {
        TwinGroupRsDTOv1 rs = new TwinGroupRsDTOv1();
        try {
            var results = twinSearchConfigService.groupConfigured(searchId, request.getParams(), twinSearchExtendedDTOv2ReverseMapper.convert(request.getNarrow()), twinGroupFieldDTOReverseMapper.convert(request.getGroupFields(), mapperContext), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(twinGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
                    .setPagination(paginationMapper.convert(results))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
