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
import org.twins.core.dto.rest.factory.FactoryTriggerCountRqDTOv1;
import org.twins.core.dto.rest.factory.FactoryTriggerCountRsDTOv1;
import org.twins.core.mappers.rest.factory.FactoryTriggerSearchDTOReverseMapper;
import org.twins.core.service.factory.FactoryTriggerSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.FACTORY)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_TRIGGER_MANAGE, Permissions.TWIN_TRIGGER_VIEW})
public class FactoryTriggerCountController extends ApiController {
    private final FactoryTriggerSearchService factoryTriggerSearchService;
    private final FactoryTriggerSearchDTOReverseMapper factoryTriggerSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinFactoryTriggerCountV1", summary = "Total factory triggers count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Factory triggers count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FactoryTriggerCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_factory/trigger/count/v1")
    public ResponseEntity<?> twinFactoryTriggerCountV1(
            @RequestBody @Valid FactoryTriggerCountRqDTOv1 request) {
        FactoryTriggerCountRsDTOv1 rs = new FactoryTriggerCountRsDTOv1();
        try {
            rs.setCount(factoryTriggerSearchService.count(factoryTriggerSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
