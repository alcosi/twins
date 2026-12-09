package org.twins.core.controller.rest.priv.twinclass;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigExportSqlRqDTOv1;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclass.TwinClassSearchConfigExportService;
import org.twins.core.service.twinclass.TwinClassSearchConfigService;

import java.nio.charset.StandardCharsets;

@Tag(name = ApiTag.TWIN_CLASS)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@Slf4j
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_CLASS_SEARCH_CONFIG_MANAGE)
public class TwinClassSearchConfigExportSqlController extends ApiController {
    private final TwinClassSearchConfigService twinClassSearchConfigService;
    private final TwinClassSearchConfigExportService twinClassSearchConfigExportService;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassSearchConfigExportSqlV1",
            summary = "Exports configured searches (with predicates) as SQL INSERT statements")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "SQL file"),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_search/export/sql/v1", produces = "text/sql;charset=UTF-8")
    public ResponseEntity<byte[]> twinClassSearchConfigExportSqlV1(
            @RequestBody @Valid TwinClassSearchConfigExportSqlRqDTOv1 request) throws ServiceException {
        String sql = twinClassSearchConfigExportService.exportCollectionToSql(
                twinClassSearchConfigService.findEntitiesSafe(request.getSearchIds()).getCollection());

        String filename = "twin_class_searches_" + System.currentTimeMillis() + ".sql";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDispositionFormData("attachment", filename);

        return new ResponseEntity<>(sql.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
    }
}
