package org.twins.core.controller.rest.priv.twin;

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
import org.twins.core.dto.rest.twin.TwinSearchConfigCountRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchConfigCountRsDTOv1;
import org.twins.core.mappers.rest.twin.TwinSearchConfigSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchConfigSearchService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_SEARCH_CONFIG_MANAGE, Permissions.TWIN_SEARCH_CONFIG_VIEW})
public class TwinSearchConfigCountController extends ApiController {
    private final TwinSearchConfigSearchService twinSearchConfigSearchService;
    private final TwinSearchConfigSearchDTOReverseMapper twinSearchConfigSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchConfigCountV1", summary = "Total twin search configs count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search configs count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchConfigCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search_config/count/v1")
    public ResponseEntity<?> twinSearchConfigCountV1(
            @RequestBody @Valid TwinSearchConfigCountRqDTOv1 request) {
        TwinSearchConfigCountRsDTOv1 rs = new TwinSearchConfigCountRsDTOv1();
        try {
            rs.setCount(twinSearchConfigSearchService.count(twinSearchConfigSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
