package org.twins.core.controller.rest.priv.worklog;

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
import org.twins.core.dao.worklog.WorklogSearchEntity;
import org.twins.core.domain.searchconfig.WorklogSearchConfigSearch;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigSearchRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.worklog.WorklogSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.worklog.WorklogSearchConfigSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchConfigSearchService;

@Tag(name = ApiTag.WORKLOG_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.WORKLOG_SEARCH_CONFIG_MANAGE, Permissions.WORKLOG_SEARCH_CONFIG_VIEW})
public class WorklogSearchConfigSearchController extends ApiController {
    private final WorklogSearchConfigSearchService worklogSearchConfigSearchService;
    private final WorklogSearchConfigRestDTOMapper worklogSearchConfigRestDTOMapper;
    private final WorklogSearchConfigSearchDTOReverseMapper worklogSearchConfigSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchConfigSearchV1", summary = "Worklog search config search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog search config list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogSearchConfigSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog_search_config/search/v1")
    public ResponseEntity<?> worklogSearchConfigSearchV1(
            @MapperContextBinding(roots = WorklogSearchConfigRestDTOMapper.class, response = WorklogSearchConfigSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody WorklogSearchConfigSearchRqDTOv1 request) {
        WorklogSearchConfigSearchRsDTOv1 rs = new WorklogSearchConfigSearchRsDTOv1();
        try {
            WorklogSearchConfigSearch search = worklogSearchConfigSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<WorklogSearchEntity> result = worklogSearchConfigSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setWorklogSearchConfigs(worklogSearchConfigRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
