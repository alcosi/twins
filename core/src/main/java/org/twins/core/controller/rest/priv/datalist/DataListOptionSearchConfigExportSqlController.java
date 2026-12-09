package org.twins.core.controller.rest.priv.datalist;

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
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigExportSqlRqDTOv1;
import org.twins.core.service.datalist.DataListOptionSearchConfigExportService;
import org.twins.core.service.datalist.DataListOptionSearchConfigService;
import org.twins.core.service.permission.Permissions;

import java.nio.charset.StandardCharsets;

@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@Slf4j
@RequiredArgsConstructor
@ProtectedBy(Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_MANAGE)
public class DataListOptionSearchConfigExportSqlController extends ApiController {
    private final DataListOptionSearchConfigService dataListOptionSearchConfigService;
    private final DataListOptionSearchConfigExportService dataListOptionSearchConfigExportService;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchConfigExportSqlV1",
            summary = "Exports configured searches (with predicates) as SQL INSERT statements")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "SQL file"),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option_search/export/sql/v1", produces = "text/sql;charset=UTF-8")
    public ResponseEntity<byte[]> dataListOptionSearchConfigExportSqlV1(
            @RequestBody @Valid DataListOptionSearchConfigExportSqlRqDTOv1 request) throws ServiceException {
        String sql = dataListOptionSearchConfigExportService.exportCollectionToSql(
                dataListOptionSearchConfigService.findEntitiesSafe(request.getSearchIds()).getCollection());

        String filename = "data_list_option_searches_" + System.currentTimeMillis() + ".sql";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDispositionFormData("attachment", filename);

        return new ResponseEntity<>(sql.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
    }
}
