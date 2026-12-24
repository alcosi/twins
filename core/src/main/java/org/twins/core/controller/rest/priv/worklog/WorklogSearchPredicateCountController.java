package org.twins.core.controller.rest.priv.worklog;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateCountRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateCountRsDTOv1;
import org.twins.core.mappers.rest.worklog.WorklogSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchPredicateSearchService;

@Tag(name = ApiTag.WORKLOG_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.WORKLOG_SEARCH_CONFIG_MANAGE, Permissions.WORKLOG_SEARCH_CONFIG_VIEW})
public class WorklogSearchPredicateCountController extends ApiController {
    private final WorklogSearchPredicateSearchService worklogSearchPredicateSearchService;
    private final WorklogSearchPredicateSearchDTOReverseMapper worklogSearchPredicateSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchPredicateCountV1", summary = "Total worklog search predicates count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog search predicates count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogSearchPredicateCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog_search_predicate/count/v1")
    public ResponseEntity<?> worklogSearchPredicateCountV1(
            @RequestBody @Valid WorklogSearchPredicateCountRqDTOv1 request) {
        WorklogSearchPredicateCountRsDTOv1 rs = new WorklogSearchPredicateCountRsDTOv1();
        try {
            rs.setCount(worklogSearchPredicateSearchService.count(worklogSearchPredicateSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
