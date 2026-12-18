package org.twins.core.controller.rest.priv.twinclass;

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
import org.twins.core.dto.rest.twinclass.TwinClassFieldCountConfiguredRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldCountRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldCountRsDTOv1;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchService;

import java.util.UUID;

@Tag(description = "", name = ApiTag.TWIN_CLASS)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_CLASS_FIELD_MANAGE, Permissions.TWIN_CLASS_FIELD_VIEW})
public class TwinClassFieldCountController extends ApiController {
    private final TwinClassFieldSearchService twinClassFieldSearchService;
    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;
    private final TwinClassFieldSearchDTOReverseMapper twinClassFieldSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldCountV1", summary = "Total twin class fields count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class fields count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_fields/count/v1")
    public ResponseEntity<?> twinClassFieldCountV1(
            @RequestBody @Valid TwinClassFieldCountRqDTOv1 request) {
        TwinClassFieldCountRsDTOv1 rs = new TwinClassFieldCountRsDTOv1();
        try {
            rs.setCount(twinClassFieldSearchService.count(twinClassFieldSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldCountBySearchIdV1", summary = "Total twin class fields count by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class fields count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_fields/count/{searchId}/v1")
    public ResponseEntity<?> twinClassFieldCountBySearchIdV1(
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid TwinClassFieldCountConfiguredRqDTOv1 request) {
        TwinClassFieldCountRsDTOv1 rs = new TwinClassFieldCountRsDTOv1();
        try {
            rs.setCount(twinClassFieldSearchConfigService.countConfigured(searchId, request.getParams(), twinClassFieldSearchDTOReverseMapper.convert(request.getNarrow())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
