package org.twins.core.controller.rest.priv.datalist;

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
import org.twins.core.dto.rest.datalist.DataListOptionProjectionCountRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionProjectionCountRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionProjectionSearchDTOReverseMapper;
import org.twins.core.service.datalist.DataListOptionProjectionSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DATA_LIST_OPTION_MANAGE, Permissions.DATA_LIST_OPTION_VIEW})
public class DataListOptionProjectionCountController extends ApiController {
    private final DataListOptionProjectionSearchService dataListOptionProjectionSearchService;
    private final DataListOptionProjectionSearchDTOReverseMapper dataListOptionProjectionSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionProjectionCountV1", summary = "Total data list option projections count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Data list option projections count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionProjectionCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option_projection/count/v1")
    public ResponseEntity<?> dataListOptionProjectionCountV1(
            @RequestBody @Valid DataListOptionProjectionCountRqDTOv1 request) {
        DataListOptionProjectionCountRsDTOv1 rs = new DataListOptionProjectionCountRsDTOv1();
        try {
            rs.setCount(dataListOptionProjectionSearchService.count(dataListOptionProjectionSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
