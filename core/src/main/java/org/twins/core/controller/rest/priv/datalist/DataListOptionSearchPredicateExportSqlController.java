package org.twins.core.controller.rest.priv.datalist;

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
import org.twins.core.dto.rest.datalist.DataListOptionSearchPredicateExportSqlRqDTOv1;
import org.twins.core.service.datalist.DataListOptionSearchPredicateExportService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DATA_LIST_OPTION_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_MANAGE)
public class DataListOptionSearchPredicateExportSqlController extends ApiController {
    private final DataListOptionSearchPredicateExportService dataListOptionSearchPredicateExportService;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchPredicateExportSqlV1", summary = "Exports data list option search predicates as SQL INSERT statements")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "SQL file"),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option_search_predicate/export/sql/v1", produces = "text/sql;charset=UTF-8")
    public ResponseEntity<byte[]> dataListOptionSearchPredicateExportSqlV1(
            @RequestBody @Valid DataListOptionSearchPredicateExportSqlRqDTOv1 request) throws ServiceException {
        String sql = dataListOptionSearchPredicateExportService.exportToSql(request.getDataListOptionSearchPredicateIds());
        String filename = "data_list_option_search_predicate_" + System.currentTimeMillis() + ".sql";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDispositionFormData("attachment", filename);
        return new ResponseEntity<>(sql.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
    }
}
