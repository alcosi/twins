package org.twins.core.controller.rest.priv.factory;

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
import org.twins.core.dto.rest.factory.FactoryPipelineStepCountRqDTOv1;
import org.twins.core.dto.rest.factory.FactoryPipelineStepCountRsDTOv1;
import org.twins.core.mappers.rest.factory.FactoryPipelineStepSearchDTOReverseMapper;
import org.twins.core.service.factory.FactoryPipelineStepSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.FACTORY)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACTORY_PIPELINE_STEP_MANAGE, Permissions.FACTORY_PIPELINE_STEP_VIEW})
public class FactoryPipelineStepCountController extends ApiController {
    private final FactoryPipelineStepSearchService factoryPipelineStepSearchService;
    private final FactoryPipelineStepSearchDTOReverseMapper factoryPipelineStepSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "factoryPipelineStepCountV1", summary = "Total factory pipeline steps count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Factory pipeline steps count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FactoryPipelineStepCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/factory_pipeline_step/count/v1")
    public ResponseEntity<?> factoryPipelineStepCountV1(
            @RequestBody @Valid FactoryPipelineStepCountRqDTOv1 request) {
        FactoryPipelineStepCountRsDTOv1 rs = new FactoryPipelineStepCountRsDTOv1();
        try {
            rs.setCount(factoryPipelineStepSearchService.count(factoryPipelineStepSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
