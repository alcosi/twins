package org.twins.core.controller.rest.priv.twinclass;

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
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateCountRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateCountRsDTOv1;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchPredicateSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchPredicateSearchService;

@Tag(name = ApiTag.TWIN_CLASS_FIELD_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_MANAGE, Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_VIEW})
public class TwinClassFieldSearchPredicateCountController extends ApiController {
    private final TwinClassFieldSearchPredicateSearchService twinClassFieldSearchPredicateSearchService;
    private final TwinClassFieldSearchPredicateSearchDTOReverseMapper twinClassFieldSearchPredicateSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldSearchPredicateCountV1", summary = "Total twin class field search predicates count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class field search predicates count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldSearchPredicateCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_field_search_predicate/count/v1")
    public ResponseEntity<?> twinClassFieldSearchPredicateCountV1(
            @RequestBody @Valid TwinClassFieldSearchPredicateCountRqDTOv1 request) {
        TwinClassFieldSearchPredicateCountRsDTOv1 rs = new TwinClassFieldSearchPredicateCountRsDTOv1();
        try {
            rs.setCount(twinClassFieldSearchPredicateSearchService.count(twinClassFieldSearchPredicateSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
