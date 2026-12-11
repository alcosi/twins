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
import org.twins.core.dto.rest.factory.FactoryMultiplierCountRqDTOv1;
import org.twins.core.dto.rest.factory.FactoryMultiplierCountRsDTOv1;
import org.twins.core.mappers.rest.factory.FactoryMultiplierSearchDTOReverseMapper;
import org.twins.core.service.factory.FactoryMultiplierSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.FACTORY)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACTORY_MULTIPLIER_MANAGE, Permissions.FACTORY_MULTIPLIER_VIEW})
public class FactoryMultiplierCountController extends ApiController {
    private final FactoryMultiplierSearchService factoryMultiplierSearchService;
    private final FactoryMultiplierSearchDTOReverseMapper factoryMultiplierSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "factoryMultiplierCountV1", summary = "Total factory multipliers count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Factory multipliers count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FactoryMultiplierCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/factory_multiplier/count/v1")
    public ResponseEntity<?> factoryMultiplierCountV1(
            @RequestBody @Valid FactoryMultiplierCountRqDTOv1 request) {
        FactoryMultiplierCountRsDTOv1 rs = new FactoryMultiplierCountRsDTOv1();
        try {
            rs.setCount(factoryMultiplierSearchService.count(factoryMultiplierSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
