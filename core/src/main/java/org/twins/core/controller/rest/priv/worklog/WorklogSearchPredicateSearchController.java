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
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateSearch;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateSearchRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.worklog.WorklogSearchPredicateRestDTOMapper;
import org.twins.core.mappers.rest.worklog.WorklogSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchPredicateSearchService;

@Tag(name = ApiTag.WORKLOG_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.WORKLOG_SEARCH_CONFIG_MANAGE, Permissions.WORKLOG_SEARCH_CONFIG_VIEW})
public class WorklogSearchPredicateSearchController extends ApiController {
    private final WorklogSearchPredicateSearchService worklogSearchPredicateSearchService;
    private final WorklogSearchPredicateRestDTOMapper worklogSearchPredicateRestDTOMapper;
    private final WorklogSearchPredicateSearchDTOReverseMapper worklogSearchPredicateSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchPredicateSearchV1", summary = "Worklog search predicate search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogSearchPredicateSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog_search_predicate/search/v1")
    public ResponseEntity<?> worklogSearchPredicateSearchV1(
            @MapperContextBinding(roots = WorklogSearchPredicateRestDTOMapper.class, response = WorklogSearchPredicateSearchRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody WorklogSearchPredicateSearchRqDTOv1 request) {
        WorklogSearchPredicateSearchRsDTOv1 rs = new WorklogSearchPredicateSearchRsDTOv1();
        try {
            WorklogSearchPredicateSearch search = worklogSearchPredicateSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<WorklogSearchPredicateEntity> result = worklogSearchPredicateSearchService
                    .search(search, pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(result))
                    .setWorklogSearchPredicates(worklogSearchPredicateRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
