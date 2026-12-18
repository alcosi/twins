package org.twins.core.controller.rest.priv.twinpointer;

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
import org.twins.core.dto.rest.twinpointer.TwinPointerCountRqDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerCountRsDTOv1;
import org.twins.core.mappers.rest.twinpointer.TwinPointerSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinpointer.TwinPointerSearchService;

@Tag(name = ApiTag.TWIN_POINTER)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_POINTER_MANAGE, Permissions.TWIN_POINTER_VIEW})
public class TwinPointerCountController extends ApiController {
    private final TwinPointerSearchService twinPointerSearchService;
    private final TwinPointerSearchDTOReverseMapper twinPointerSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinPointerCountV1", summary = "Total twin pointers count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin pointers count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinPointerCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_pointer/count/v1")
    public ResponseEntity<?> twinPointerCountV1(
            @RequestBody @Valid TwinPointerCountRqDTOv1 request) {
        TwinPointerCountRsDTOv1 rs = new TwinPointerCountRsDTOv1();
        try {
            rs.setCount(twinPointerSearchService.count(twinPointerSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
