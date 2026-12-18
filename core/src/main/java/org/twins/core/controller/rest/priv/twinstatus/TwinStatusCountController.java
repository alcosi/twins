package org.twins.core.controller.rest.priv.twinstatus;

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
import org.twins.core.dto.rest.twinstatus.TwinStatusCountConfiguredRqDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusCountRqDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusCountRsDTOv1;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinstatus.TwinStatusSearchConfigService;
import org.twins.core.service.twinstatus.TwinStatusSearchService;

import java.util.UUID;

@Tag(name = ApiTag.TWIN_STATUS)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_STATUS_MANAGE, Permissions.TWIN_STATUS_VIEW})
public class TwinStatusCountController extends ApiController {
    private final TwinStatusSearchService twinStatusSearchService;
    private final TwinStatusSearchConfigService twinStatusSearchConfigService;
    private final TwinStatusSearchRestDTOReverseMapper twinStatusSearchRestDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusCountV1", summary = "Total twin statuses count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin statuses count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status/count/v1")
    public ResponseEntity<?> twinStatusCountV1(
            @RequestBody @Valid TwinStatusCountRqDTOv1 request) {
        TwinStatusCountRsDTOv1 rs = new TwinStatusCountRsDTOv1();
        try {
            rs.setCount(twinStatusSearchService.count(twinStatusSearchRestDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusCountBySearchIdV1", summary = "Total twin statuses count by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin statuses count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status/count/{searchId}/v1")
    public ResponseEntity<?> twinStatusCountBySearchIdV1(
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid TwinStatusCountConfiguredRqDTOv1 request) {
        TwinStatusCountRsDTOv1 rs = new TwinStatusCountRsDTOv1();
        try {
            rs.setCount(twinStatusSearchConfigService.countConfigured(searchId, request.getParams(), twinStatusSearchRestDTOReverseMapper.convert(request.getNarrow())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
