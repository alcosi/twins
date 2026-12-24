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
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigCountRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigCountRsDTOv1;
import org.twins.core.mappers.rest.twinclass.TwinClassSearchConfigSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclass.TwinClassSearchConfigSearchService;

@Tag(name = ApiTag.TWIN_CLASS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_CLASS_SEARCH_CONFIG_MANAGE, Permissions.TWIN_CLASS_SEARCH_CONFIG_VIEW})
public class TwinClassSearchConfigCountController extends ApiController {
    private final TwinClassSearchConfigSearchService twinClassSearchConfigSearchService;
    private final TwinClassSearchConfigSearchDTOReverseMapper twinClassSearchConfigSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassSearchConfigCountV1", summary = "Total twin class search configs count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class search configs count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassSearchConfigCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_search_config/count/v1")
    public ResponseEntity<?> twinClassSearchConfigCountV1(
            @RequestBody @Valid TwinClassSearchConfigCountRqDTOv1 request) {
        TwinClassSearchConfigCountRsDTOv1 rs = new TwinClassSearchConfigCountRsDTOv1();
        try {
            rs.setCount(twinClassSearchConfigSearchService.count(twinClassSearchConfigSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
