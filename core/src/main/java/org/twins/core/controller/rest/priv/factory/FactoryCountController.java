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
import org.twins.core.dto.rest.factory.FactoryCountRqDTOv1;
import org.twins.core.dto.rest.factory.FactoryCountRsDTOv1;
import org.twins.core.mappers.rest.factory.FactorySearchDTOReverseMapper;
import org.twins.core.service.factory.FactorySearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.FACTORY)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACTORY_MANAGE, Permissions.FACTORY_VIEW})
public class FactoryCountController extends ApiController {
    private final FactorySearchService factorySearchService;
    private final FactorySearchDTOReverseMapper factorySearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "factoryCountV1", summary = "Total factories count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Factories count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FactoryCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/factory/count/v1")
    public ResponseEntity<?> factoryCountV1(
            @RequestBody @Valid FactoryCountRqDTOv1 request) {
        FactoryCountRsDTOv1 rs = new FactoryCountRsDTOv1();
        try {
            rs.setCount(factorySearchService.count(factorySearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
