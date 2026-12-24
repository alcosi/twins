package org.twins.core.controller.rest.priv.twin;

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
import org.twins.core.dto.rest.twin.TwinSearchPredicateCountRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchPredicateCountRsDTOv1;
import org.twins.core.mappers.rest.twin.TwinSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchPredicateSearchService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_SEARCH_CONFIG_MANAGE, Permissions.TWIN_SEARCH_CONFIG_VIEW})
public class TwinSearchPredicateCountController extends ApiController {
    private final TwinSearchPredicateSearchService twinSearchPredicateSearchService;
    private final TwinSearchPredicateSearchDTOReverseMapper twinSearchPredicateSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchPredicateCountV1", summary = "Total twin search predicates count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search predicates count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchPredicateCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search_predicate/count/v1")
    public ResponseEntity<?> twinSearchPredicateCountV1(
            @RequestBody @Valid TwinSearchPredicateCountRqDTOv1 request) {
        TwinSearchPredicateCountRsDTOv1 rs = new TwinSearchPredicateCountRsDTOv1();
        try {
            rs.setCount(twinSearchPredicateSearchService.count(twinSearchPredicateSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
