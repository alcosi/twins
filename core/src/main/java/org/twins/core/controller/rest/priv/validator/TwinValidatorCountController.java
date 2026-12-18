package org.twins.core.controller.rest.priv.validator;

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
import org.twins.core.dto.rest.validator.TwinValidatorCountRqDTOv1;
import org.twins.core.dto.rest.validator.TwinValidatorCountRsDTOv1;
import org.twins.core.mappers.rest.validator.TwinValidatorSearchRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinvalidator.TwinValidatorSearchService;

@Tag(name = ApiTag.TWIN_VALIDATOR)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_VALIDATOR_MANAGE, Permissions.TWIN_VALIDATOR_VIEW})
public class TwinValidatorCountController extends ApiController {
    private final TwinValidatorSearchService twinValidatorSearchService;
    private final TwinValidatorSearchRestDTOReverseMapper twinValidatorSearchRestDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinValidatorCountV1", summary = "Total twin validators count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin validators count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinValidatorCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_validator/count/v1")
    public ResponseEntity<?> twinValidatorCountV1(
            @RequestBody @Valid TwinValidatorCountRqDTOv1 request) {
        TwinValidatorCountRsDTOv1 rs = new TwinValidatorCountRsDTOv1();
        try {
            rs.setCount(twinValidatorSearchService.count(twinValidatorSearchRestDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
