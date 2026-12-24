package org.twins.core.controller.rest.priv.twinstatus;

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
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateCountRqDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateCountRsDTOv1;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinstatus.TwinStatusSearchPredicateSearchService;

@Tag(name = ApiTag.TWIN_STATUS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_STATUS_SEARCH_CONFIG_MANAGE, Permissions.TWIN_STATUS_SEARCH_CONFIG_VIEW})
public class TwinStatusSearchPredicateCountController extends ApiController {
    private final TwinStatusSearchPredicateSearchService twinStatusSearchPredicateSearchService;
    private final TwinStatusSearchPredicateSearchDTOReverseMapper twinStatusSearchPredicateSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusSearchPredicateCountV1", summary = "Total twin status search predicates count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin status search predicates count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchPredicateCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status_search_predicate/count/v1")
    public ResponseEntity<?> twinStatusSearchPredicateCountV1(
            @RequestBody @Valid TwinStatusSearchPredicateCountRqDTOv1 request) {
        TwinStatusSearchPredicateCountRsDTOv1 rs = new TwinStatusSearchPredicateCountRsDTOv1();
        try {
            rs.setCount(twinStatusSearchPredicateSearchService.count(twinStatusSearchPredicateSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
