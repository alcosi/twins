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
import org.twins.core.dto.rest.factory.FactoryBranchCountRqDTOv1;
import org.twins.core.dto.rest.factory.FactoryBranchCountRsDTOv1;
import org.twins.core.mappers.rest.factory.FactoryBranchSearchDTOReverseMapper;
import org.twins.core.service.factory.FactoryBranchSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.FACTORY)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACTORY_BRANCH_MANAGE, Permissions.FACTORY_BRANCH_VIEW})
public class FactoryBranchCountController extends ApiController {
    private final FactoryBranchSearchService factoryBranchSearchService;
    private final FactoryBranchSearchDTOReverseMapper factoryBranchSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "factoryBranchCountV1", summary = "Total factory branches count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Factory branches count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FactoryBranchCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/factory_branch/count/v1")
    public ResponseEntity<?> factoryBranchCountV1(
            @RequestBody @Valid FactoryBranchCountRqDTOv1 request) {
        FactoryBranchCountRsDTOv1 rs = new FactoryBranchCountRsDTOv1();
        try {
            rs.setCount(factoryBranchSearchService.count(factoryBranchSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
