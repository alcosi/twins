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
import org.twins.core.dto.rest.twinclass.TwinClassCountConfiguredRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassCountRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassCountRsDTOv1;
import org.twins.core.mappers.rest.twinclass.TwinClassSearchRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclass.TwinClassSearchConfigService;
import org.twins.core.service.twinclass.TwinClassSearchService;

import java.util.UUID;

@Tag(name = ApiTag.TWIN_CLASS)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_CLASS_MANAGE, Permissions.TWIN_CLASS_VIEW})
public class TwinClassCountController extends ApiController {
    private final TwinClassSearchService twinClassSearchService;
    private final TwinClassSearchConfigService twinClassSearchConfigService;
    private final TwinClassSearchRestDTOReverseMapper twinClassSearchRestDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassCountV1", summary = "Total twin classes count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin classes count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class/count/v1")
    public ResponseEntity<?> twinClassCountV1(
            @RequestBody @Valid TwinClassCountRqDTOv1 request) {
        TwinClassCountRsDTOv1 rs = new TwinClassCountRsDTOv1();
        try {
            rs.setCount(twinClassSearchService.count(twinClassSearchRestDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassCountBySearchIdV1", summary = "Total twin classes count by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin classes count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class/count/{searchId}/v1")
    public ResponseEntity<?> twinClassCountBySearchIdV1(
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid TwinClassCountConfiguredRqDTOv1 request) {
        TwinClassCountRsDTOv1 rs = new TwinClassCountRsDTOv1();
        try {
            rs.setCount(twinClassSearchConfigService.countConfigured(searchId, request.getParams(), twinClassSearchRestDTOReverseMapper.convert(request.getNarrow())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
