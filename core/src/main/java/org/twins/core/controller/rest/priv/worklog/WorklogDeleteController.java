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
import org.twins.core.dto.rest.Response;
import org.twins.core.dto.rest.worklog.WorklogDeleteRqDTOv1;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogService;

@Tag(name = ApiTag.WORKLOG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.WORKLOG_DELETE)
public class WorklogDeleteController extends ApiController {
    private final WorklogService worklogService;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogDeleteV1", summary = "Delete worklog entries (batch). DELETE is checked per entry: authors delete own entries unless restricted per twin class, alien deletes need the configured worklog_action permission/validator")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog entries deleted", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = Response.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog/delete/v1")
    public ResponseEntity<?> worklogDeleteV1(
            @RequestBody @Valid WorklogDeleteRqDTOv1 request) {
        Response rs = new Response();
        try {
            worklogService.deleteWorklogs(request.getWorklogIdList());
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
