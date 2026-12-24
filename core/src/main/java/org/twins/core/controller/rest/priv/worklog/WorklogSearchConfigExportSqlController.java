package org.twins.core.controller.rest.priv.worklog;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.http.HttpHeaders;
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
import org.twins.core.dto.rest.worklog.WorklogSearchConfigExportSqlRqDTOv1;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchConfigExportService;

@Tag(name = ApiTag.WORKLOG_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.WORKLOG_SEARCH_CONFIG_MANAGE)
public class WorklogSearchConfigExportSqlController extends ApiController {
    private final WorklogSearchConfigExportService worklogSearchConfigExportService;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchConfigExportSqlV1", summary = "Exports worklog search configs as SQL INSERT statements")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "SQL file"),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog_search_config/export/sql/v1", produces = "text/sql;charset=UTF-8")
    public ResponseEntity<byte[]> worklogSearchConfigExportSqlV1(
            @RequestBody @Valid WorklogSearchConfigExportSqlRqDTOv1 request) throws ServiceException {
        String sql = worklogSearchConfigExportService.exportToSql(request.getWorklogSearchConfigIds(), !Boolean.FALSE.equals(request.getIncludePredicates()));
        String filename = "worklog_search_config_" + System.currentTimeMillis() + ".sql";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDispositionFormData("attachment", filename);
        return new ResponseEntity<>(sql.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
    }
}
