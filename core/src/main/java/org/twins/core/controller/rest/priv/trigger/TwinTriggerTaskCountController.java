package org.twins.core.controller.rest.priv.trigger;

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
import org.twins.core.dto.rest.trigger.TwinTriggerTaskCountRqDTOv1;
import org.twins.core.dto.rest.trigger.TwinTriggerTaskCountRsDTOv1;
import org.twins.core.mappers.rest.trigger.TwinTriggerTaskSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twintrigger.TwinTriggerTaskSearchService;

@Tag(description = "", name = ApiTag.TRIGGER)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_TRIGGER_MANAGE, Permissions.TWIN_TRIGGER_VIEW})
public class TwinTriggerTaskCountController extends ApiController {
    private final TwinTriggerTaskSearchService twinTriggerTaskSearchService;
    private final TwinTriggerTaskSearchDTOReverseMapper twinTriggerTaskSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinTriggerTaskCountV1", summary = "Total twin trigger tasks count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin trigger tasks count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinTriggerTaskCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_trigger_task/count/v1")
    public ResponseEntity<?> twinTriggerTaskCountV1(
            @RequestBody @Valid TwinTriggerTaskCountRqDTOv1 request) {
        TwinTriggerTaskCountRsDTOv1 rs = new TwinTriggerTaskCountRsDTOv1();
        try {
            rs.setCount(twinTriggerTaskSearchService.count(twinTriggerTaskSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
