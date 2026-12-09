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
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateCountRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateCountRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigPredicateSearchDTOReverseMapper;
import org.twins.core.service.datalist.DataListOptionSearchPredicateSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_MANAGE, Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_VIEW})
public class DataListOptionSearchConfigPredicateCountController extends ApiController {
    private final DataListOptionSearchPredicateSearchService dataListOptionSearchPredicateSearchService;
    private final DataListOptionSearchConfigPredicateSearchDTOReverseMapper dataListOptionSearchConfigPredicateSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchConfigPredicateCountV1", summary = "Total configured search predicates count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Configured search predicates count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionSearchConfigPredicateCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option_search/predicate/count/v1")
    public ResponseEntity<?> dataListOptionSearchConfigPredicateCountV1(
            @RequestBody @Valid DataListOptionSearchConfigPredicateCountRqDTOv1 request) {
        DataListOptionSearchConfigPredicateCountRsDTOv1 rs = new DataListOptionSearchConfigPredicateCountRsDTOv1();
        try {
            rs.setCount(dataListOptionSearchPredicateSearchService.count(dataListOptionSearchConfigPredicateSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
