package org.twins.core.controller.rest.priv.twinflow;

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
import org.twins.core.dto.rest.twinflow.TwinflowFactoryCountRqDTOv1;
import org.twins.core.dto.rest.twinflow.TwinflowFactoryCountRsDTOv1;
import org.twins.core.mappers.rest.twinflow.TwinflowFactorySearchRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinflow.TwinflowFactorySearchService;

@Tag(name = ApiTag.TWINFLOW)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWINFLOW_FACTORY_MANAGE, Permissions.TWINFLOW_FACTORY_VIEW})
public class TwinflowFactoryCountController extends ApiController {
    private final TwinflowFactorySearchService twinflowFactorySearchService;
    private final TwinflowFactorySearchRestDTOReverseMapper twinflowFactorySearchRestDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinflowFactoryCountV1", summary = "Total twinflow factories count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twinflow factories count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinflowFactoryCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twinflow/factory/count/v1")
    public ResponseEntity<?> twinflowFactoryCountV1(
            @RequestBody @Valid TwinflowFactoryCountRqDTOv1 request) {
        TwinflowFactoryCountRsDTOv1 rs = new TwinflowFactoryCountRsDTOv1();
        try {
            rs.setCount(twinflowFactorySearchService.count(twinflowFactorySearchRestDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
