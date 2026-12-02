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
import org.twins.core.dto.rest.datalist.DataListSubsetCountRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListSubsetCountRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListSubsetSearchDTOReverseMapper;
import org.twins.core.service.datalist.DataListSubsetSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DATA_LIST_SUBSET_MANAGE, Permissions.DATA_LIST_SUBSET_VIEW})
public class DataListSubsetCountController extends ApiController {
    private final DataListSubsetSearchService dataListSubsetSearchService;
    private final DataListSubsetSearchDTOReverseMapper dataListSubsetSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListSubsetCountV1", summary = "Total data list subsets count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Data list subsets count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListSubsetCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_subset/count/v1")
    public ResponseEntity<?> dataListSubsetCountV1(
            @RequestBody @Valid DataListSubsetCountRqDTOv1 request) {
        DataListSubsetCountRsDTOv1 rs = new DataListSubsetCountRsDTOv1();
        try {
            rs.setCount(dataListSubsetSearchService.count(dataListSubsetSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
