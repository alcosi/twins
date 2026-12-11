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
import org.twins.core.dto.rest.factory.FactoryEraserCountRqDTOv1;
import org.twins.core.dto.rest.factory.FactoryEraserCountRsDTOv1;
import org.twins.core.mappers.rest.factory.FactoryEraserSearchDTOReverseMapper;
import org.twins.core.service.factory.FactoryEraserSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.FACTORY)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACTORY_ERASER_MANAGE, Permissions.FACTORY_ERASER_VIEW})
public class FactoryEraserCountController extends ApiController {
    private final FactoryEraserSearchService factoryEraserSearchService;
    private final FactoryEraserSearchDTOReverseMapper factoryEraserSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "factoryEraserCountV1", summary = "Total factory erasers count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Factory erasers count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FactoryEraserCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/factory_eraser/count/v1")
    public ResponseEntity<?> factoryEraserCountV1(
            @RequestBody @Valid FactoryEraserCountRqDTOv1 request) {
        FactoryEraserCountRsDTOv1 rs = new FactoryEraserCountRsDTOv1();
        try {
            rs.setCount(factoryEraserSearchService.count(factoryEraserSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
