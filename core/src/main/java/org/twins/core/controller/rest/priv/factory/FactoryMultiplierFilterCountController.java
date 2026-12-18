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
import org.twins.core.dto.rest.factory.FactoryMultiplierFilterCountRqDTOv1;
import org.twins.core.dto.rest.factory.FactoryMultiplierFilterCountRsDTOv1;
import org.twins.core.mappers.rest.factory.FactoryMultiplierFilterSearchDTOReverseMapper;
import org.twins.core.service.factory.FactoryMultiplierFilterSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.FACTORY)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACTORY_MULTIPLIER_MANAGE, Permissions.FACTORY_MULTIPLIER_VIEW})
public class FactoryMultiplierFilterCountController extends ApiController {
    private final FactoryMultiplierFilterSearchService factoryMultiplierFilterSearchService;
    private final FactoryMultiplierFilterSearchDTOReverseMapper factoryMultiplierFilterSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "factoryMultiplierFilterCountV1", summary = "Total factory multiplier filters count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Factory multiplier filters count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FactoryMultiplierFilterCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/factory_multiplier_filter/count/v1")
    public ResponseEntity<?> factoryMultiplierFilterCountV1(
            @RequestBody @Valid FactoryMultiplierFilterCountRqDTOv1 request) {
        FactoryMultiplierFilterCountRsDTOv1 rs = new FactoryMultiplierFilterCountRsDTOv1();
        try {
            rs.setCount(factoryMultiplierFilterSearchService.count(factoryMultiplierFilterSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
