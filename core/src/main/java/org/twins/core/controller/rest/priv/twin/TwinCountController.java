package org.twins.core.controller.rest.priv.twin;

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
import org.twins.core.controller.rest.annotation.Loggable;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.twin.TwinCountConfiguredRqDTOv1;
import org.twins.core.dto.rest.twin.TwinCountRqDTOv1;
import org.twins.core.dto.rest.twin.TwinCountRsDTOv1;
import org.twins.core.mappers.rest.twin.TwinSearchExtendedDTOReverseMapper;
import org.twins.core.mappers.rest.twin.TwinSearchExtendedDTOv2ReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.twins.core.service.twin.TwinSearchService;

import java.util.UUID;

@Tag(description = "", name = ApiTag.TWIN)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_MANAGE, Permissions.TWIN_VIEW})
public class TwinCountController extends ApiController {
    private final TwinSearchService twinSearchService;
    private final TwinSearchConfigService twinSearchConfigService;
    private final TwinSearchExtendedDTOv2ReverseMapper twinSearchExtendedDTOv2ReverseMapper;
    private final TwinSearchExtendedDTOReverseMapper twinSearchExtendedDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinCountV1", summary = "Total twins count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twins count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin/count/v1")
    @Loggable(rsBodyThreshold = 2000)
    public ResponseEntity<?> twinCountV1(
            @RequestBody @Valid TwinCountRqDTOv1 request) {
        TwinCountRsDTOv1 rs = new TwinCountRsDTOv1();
        try {
            BasicSearch search = twinSearchExtendedDTOv2ReverseMapper.convert(request.getSearch());
            rs.setCount(twinSearchService.count(search));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "twinCountBySearchIdV1", summary = "Total twins count by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twins count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin/count/{searchId}/v1")
    @Loggable(rsBodyThreshold = 2000)
    public ResponseEntity<?> twinCountBySearchIdV1(
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid TwinCountConfiguredRqDTOv1 request) {
        TwinCountRsDTOv1 rs = new TwinCountRsDTOv1();
        try {
            rs.setCount(twinSearchConfigService.countConfigured(searchId, request.getParams(), twinSearchExtendedDTOReverseMapper.convert(request.getNarrow())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
