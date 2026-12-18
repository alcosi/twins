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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.worklog.WorklogCountConfiguredRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogCountRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogCountRsDTOv1;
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
public class WorklogCountController extends ApiController {
    private final WorklogSearchService worklogSearchService;
    private final WorklogSearchConfigService worklogSearchConfigService;
    private final WorklogSearchDTOReverseMapper worklogSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogCountV1", summary = "Returns total worklog entries count matching the search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog entries count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog/count/v1")
    public ResponseEntity<?> worklogCountV1(
            @RequestBody @Valid WorklogCountRqDTOv1 request) {
        WorklogCountRsDTOv1 rs = new WorklogCountRsDTOv1();
        try {
            rs.setCount(worklogSearchService.count(worklogSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogCountBySearchIdV1", summary = "Total worklog entries count by configured search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog entries count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog/count/{searchId}/v1")
    public ResponseEntity<?> worklogCountBySearchIdV1(
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid WorklogCountConfiguredRqDTOv1 request) {
        WorklogCountRsDTOv1 rs = new WorklogCountRsDTOv1();
        try {
            rs.setCount(worklogSearchConfigService.countConfigured(searchId, request.getParams(), worklogSearchDTOReverseMapper.convert(request.getNarrow())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
