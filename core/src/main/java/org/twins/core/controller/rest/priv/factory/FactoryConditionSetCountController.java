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
import org.twins.core.dto.rest.factory.FactoryConditionSetCountRqDTOv1;
import org.twins.core.dto.rest.factory.FactoryConditionSetCountRsDTOv1;
import org.twins.core.mappers.rest.factory.FactoryConditionSetSearchDTOReverseMapper;
import org.twins.core.service.factory.FactoryConditionSetSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.FACTORY)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACTORY_CONDITION_SET_MANAGE, Permissions.FACTORY_CONDITION_SET_VIEW})
public class FactoryConditionSetCountController extends ApiController {
    private final FactoryConditionSetSearchService factoryConditionSetSearchService;
    private final FactoryConditionSetSearchDTOReverseMapper factoryConditionSetSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "factoryConditionSetCountV1", summary = "Total factory condition sets count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Factory condition sets count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FactoryConditionSetCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/factory_condition_set/count/v1")
    public ResponseEntity<?> factoryConditionSetCountV1(
            @RequestBody @Valid FactoryConditionSetCountRqDTOv1 request) {
        FactoryConditionSetCountRsDTOv1 rs = new FactoryConditionSetCountRsDTOv1();
        try {
            rs.setCount(factoryConditionSetSearchService.count(factoryConditionSetSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
