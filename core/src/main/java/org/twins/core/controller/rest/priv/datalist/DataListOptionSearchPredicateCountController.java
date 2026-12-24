package org.twins.core.controller.rest.priv.datalist;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.Data;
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
import org.twins.core.dto.rest.datalist.DataListOptionSearchPredicateCountRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionSearchPredicateCountRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.datalist.DataListOptionSearchPredicateSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DATA_LIST_OPTION_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_MANAGE, Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_VIEW})
public class DataListOptionSearchPredicateCountController extends ApiController {
    private final DataListOptionSearchPredicateSearchService dataListOptionSearchPredicateSearchService;
    private final DataListOptionSearchPredicateSearchDTOReverseMapper dataListOptionSearchPredicateSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchPredicateCountV1", summary = "Total data list option search predicates count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Data list option search predicates count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionSearchPredicateCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option_search_predicate/count/v1")
    public ResponseEntity<?> dataListOptionSearchPredicateCountV1(
            @RequestBody @Valid DataListOptionSearchPredicateCountRqDTOv1 request) {
        DataListOptionSearchPredicateCountRsDTOv1 rs = new DataListOptionSearchPredicateCountRsDTOv1();
        try {
            rs.setCount(dataListOptionSearchPredicateSearchService.count(dataListOptionSearchPredicateSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
