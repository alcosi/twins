package org.twins.core.controller.rest.priv.worklog;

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
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.controller.rest.annotation.SimplePaginationParams;
import org.twins.core.domain.search.WorklogSearch;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.worklog.WorklogGroupConfiguredRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogGroupRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogGroupRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.worklog.WorklogGroupRestDTOMapper;
import org.twins.core.mappers.rest.worklog.WorklogRestDTOMapper;
import org.twins.core.mappers.rest.worklog.WorklogSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchConfigService;
import org.twins.core.service.worklog.WorklogSearchService;

import java.util.UUID;

@Tag(name = ApiTag.WORKLOG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.WORKLOG_MANAGE, Permissions.WORKLOG_VIEW})
public class WorklogGroupController extends ApiController {
    private final WorklogSearchService worklogSearchService;
    private final WorklogSearchConfigService worklogSearchConfigService;
    private final WorklogGroupRestDTOMapper worklogGroupRestDTOMapper;
    private final WorklogSearchDTOReverseMapper worklogSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogGroupV1", summary = "Returns worklog entries count grouped by specified fields")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog grouped counts", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog/group/v1")
    public ResponseEntity<?> worklogGroupV1(
            @MapperContextBinding(roots = WorklogRestDTOMapper.class, response = WorklogGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid WorklogGroupRqDTOv1 request) {
        WorklogGroupRsDTOv1 rs = new WorklogGroupRsDTOv1();
        try {
            WorklogSearch search = worklogSearchDTOReverseMapper.convert(request.getSearch());
            var results = worklogSearchService
                    .groupByFields(search, request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(worklogGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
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
    @Operation(operationId = "worklogGroupBySearchIdV1", summary = "Returns worklog entries count grouped by specified fields, by configured search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog grouped counts", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog/group/{searchId}/v1")
    public ResponseEntity<?> worklogGroupBySearchIdV1(
            @MapperContextBinding(roots = WorklogRestDTOMapper.class, response = WorklogGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid WorklogGroupConfiguredRqDTOv1 request) {
        WorklogGroupRsDTOv1 rs = new WorklogGroupRsDTOv1();
        try {
            var results = worklogSearchConfigService
                    .groupConfigured(searchId, request.getParams(), worklogSearchDTOReverseMapper.convert(request.getNarrow()), request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(worklogGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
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
