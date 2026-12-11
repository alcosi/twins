package org.twins.core.controller.rest.priv.resource;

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
import org.twins.core.dto.rest.resource.ResourceCountRqDTOv1;
import org.twins.core.dto.rest.resource.ResourceCountRsDTOv1;
import org.twins.core.mappers.rest.resource.ResourceSearchRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.resource.ResourceSearchService;

@Tag(name = ApiTag.RESOURCE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.RESOURCE_MANAGE, Permissions.RESOURCE_VIEW})
public class ResourceCountController extends ApiController {
    private final ResourceSearchService resourceSearchService;
    private final ResourceSearchRestDTOReverseMapper resourceSearchRestDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "resourceCountV1", summary = "Total resources count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Resources count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = ResourceCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/resource/count/v1")
    public ResponseEntity<?> resourceCountV1(
            @RequestBody @Valid ResourceCountRqDTOv1 request) {
        ResourceCountRsDTOv1 rs = new ResourceCountRsDTOv1();
        try {
            rs.setCount(resourceSearchService.count(resourceSearchRestDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
