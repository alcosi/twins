package org.twins.core.controller.rest.priv.datalist;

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
import org.twins.core.dto.rest.datalist.DataListOptionCountConfiguredRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionCountRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionCountRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchDTOReverseMapper;
import org.twins.core.service.datalist.DataListOptionSearchConfigService;
import org.twins.core.service.datalist.DataListOptionSearchService;
import org.twins.core.service.permission.Permissions;

import java.util.UUID;

@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DATA_LIST_OPTION_MANAGE, Permissions.DATA_LIST_OPTION_VIEW})
public class DataListOptionCountController extends ApiController {
    private final DataListOptionSearchService dataListOptionSearchService;
    private final DataListOptionSearchConfigService dataListOptionSearchConfigService;
    private final DataListOptionSearchDTOReverseMapper dataListOptionSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionCountV1", summary = "Total data list options count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Data list options count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option/count/v1")
    public ResponseEntity<?> dataListOptionCountV1(
            @RequestBody @Valid DataListOptionCountRqDTOv1 request) {
        DataListOptionCountRsDTOv1 rs = new DataListOptionCountRsDTOv1();
        try {
            rs.setCount(dataListOptionSearchService.count(dataListOptionSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionCountBySearchIdV1", summary = "Total data list options count by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Data list options count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option/count/{searchId}/v1")
    public ResponseEntity<?> dataListOptionCountBySearchIdV1(
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid DataListOptionCountConfiguredRqDTOv1 request) {
        DataListOptionCountRsDTOv1 rs = new DataListOptionCountRsDTOv1();
        try {
            rs.setCount(dataListOptionSearchConfigService.countConfigured(searchId, request.getParams(), dataListOptionSearchDTOReverseMapper.convert(request.getNarrow())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
