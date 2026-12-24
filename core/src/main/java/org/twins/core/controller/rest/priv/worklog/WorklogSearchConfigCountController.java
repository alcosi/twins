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
import org.twins.core.dto.rest.worklog.WorklogSearchConfigCountRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigCountRsDTOv1;
import org.twins.core.mappers.rest.worklog.WorklogSearchConfigSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchConfigSearchService;

@Tag(name = ApiTag.WORKLOG_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.WORKLOG_SEARCH_CONFIG_MANAGE, Permissions.WORKLOG_SEARCH_CONFIG_VIEW})
public class WorklogSearchConfigCountController extends ApiController {
    private final WorklogSearchConfigSearchService worklogSearchConfigSearchService;
    private final WorklogSearchConfigSearchDTOReverseMapper worklogSearchConfigSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchConfigCountV1", summary = "Total worklog search configs count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog search configs count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogSearchConfigCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog_search_config/count/v1")
    public ResponseEntity<?> worklogSearchConfigCountV1(
            @RequestBody @Valid WorklogSearchConfigCountRqDTOv1 request) {
        WorklogSearchConfigCountRsDTOv1 rs = new WorklogSearchConfigCountRsDTOv1();
        try {
            rs.setCount(worklogSearchConfigSearchService.count(worklogSearchConfigSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
