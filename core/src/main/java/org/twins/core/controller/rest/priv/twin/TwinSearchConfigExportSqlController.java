package org.twins.core.controller.rest.priv.twin;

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
import org.twins.core.dto.rest.twin.TwinSearchConfigExportSqlRqDTOv1;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twin.TwinSearchConfigExportService;
import org.twins.core.service.twin.TwinSearchConfigService;

import java.nio.charset.StandardCharsets;

@Tag(name = ApiTag.TWIN)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@Slf4j
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_SEARCH_CONFIG_MANAGE)
public class TwinSearchConfigExportSqlController extends ApiController {
    private final TwinSearchConfigService twinSearchConfigService;
    private final TwinSearchConfigExportService twinSearchConfigExportService;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchConfigExportSqlV1",
            summary = "Exports configured searches (with predicates and sorts) as SQL INSERT statements")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "SQL file"),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search/export/sql/v1", produces = "text/sql;charset=UTF-8")
    public ResponseEntity<byte[]> twinSearchConfigExportSqlV1(
            @RequestBody @Valid TwinSearchConfigExportSqlRqDTOv1 request) throws ServiceException {
        String sql = twinSearchConfigExportService.exportCollectionToSql(
                twinSearchConfigService.findEntitiesSafe(request.getSearchIds()).getCollection());

        String filename = "twin_searches_" + System.currentTimeMillis() + ".sql";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDispositionFormData("attachment", filename);

        return new ResponseEntity<>(sql.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
    }
}
