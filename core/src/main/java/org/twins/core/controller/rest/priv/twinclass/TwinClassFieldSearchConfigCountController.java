package org.twins.core.controller.rest.priv.twinclass;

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
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigCountRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigCountRsDTOv1;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchConfigSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigSearchService;

@Tag(name = ApiTag.TWIN_CLASS_FIELD_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_MANAGE, Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_VIEW})
public class TwinClassFieldSearchConfigCountController extends ApiController {
    private final TwinClassFieldSearchConfigSearchService twinClassFieldSearchConfigSearchService;
    private final TwinClassFieldSearchConfigSearchDTOReverseMapper twinClassFieldSearchConfigSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldSearchConfigCountV1", summary = "Total twin class field search configs count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class field search configs count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldSearchConfigCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_field_search_config/count/v1")
    public ResponseEntity<?> twinClassFieldSearchConfigCountV1(
            @RequestBody @Valid TwinClassFieldSearchConfigCountRqDTOv1 request) {
        TwinClassFieldSearchConfigCountRsDTOv1 rs = new TwinClassFieldSearchConfigCountRsDTOv1();
        try {
            rs.setCount(twinClassFieldSearchConfigSearchService.count(twinClassFieldSearchConfigSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
