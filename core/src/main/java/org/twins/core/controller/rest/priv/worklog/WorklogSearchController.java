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
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.domain.search.WorklogSearch;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.worklog.WorklogSearchConfiguredRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogSearchRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.worklog.WorklogRestDTOMapper;
import org.twins.core.mappers.rest.worklog.WorklogSearchDTOReverseMapper;
import org.twins.core.mappers.rest.worklog.WorklogSortDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchConfigService;
import org.twins.core.service.worklog.WorklogSearchService;

import java.util.UUID;

@Tag(name = ApiTag.WORKLOG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.WORKLOG_MANAGE, Permissions.WORKLOG_VIEW})
public class WorklogSearchController extends ApiController {
    private final WorklogSearchService worklogSearchService;
    private final WorklogSearchConfigService worklogSearchConfigService;
    private final WorklogRestDTOMapper worklogRestDTOMapper;
    private final WorklogSearchDTOReverseMapper worklogSearchDTOReverseMapper;
    private final WorklogSortDTOReverseMapper worklogSortDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchV1", summary = "Returns worklog search result with pagination and sorting")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog search result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog/search/v1")
    public ResponseEntity<?> worklogSearchV1(
            @MapperContextBinding(roots = WorklogRestDTOMapper.class, response = WorklogSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody WorklogSearchRqDTOv1 request) {
        WorklogSearchRsDTOv1 rs = new WorklogSearchRsDTOv1();
        try {
            WorklogSearch search = worklogSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<WorklogEntity> result = worklogSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setWorklogs(worklogRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchConfiguredV1", summary = "Worklog entries by configured search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog search result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog/search/{searchId}/v1")
    public ResponseEntity<?> worklogSearchConfiguredV1(
            @MapperContextBinding(roots = WorklogRestDTOMapper.class, response = WorklogSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid WorklogSearchConfiguredRqDTOv1 request) {
        WorklogSearchRsDTOv1 rs = new WorklogSearchRsDTOv1();
        try {
            PaginationResult<WorklogEntity> result = worklogSearchConfigService
                    .findConfigured(searchId, request.getParams(), worklogSearchDTOReverseMapper.convert(request.getNarrow()),
                            worklogSortDTOReverseMapper.convert(request.getSorts()), pagination);
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setWorklogs(worklogRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
