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
import org.twins.core.dto.rest.twin.TwinSearchSortCountRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchSortCountRsDTOv1;
import org.twins.core.mappers.rest.twin.TwinSearchSortSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchSortSearchService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_SEARCH_CONFIG_MANAGE, Permissions.TWIN_SEARCH_CONFIG_VIEW})
public class TwinSearchSortCountController extends ApiController {
    private final TwinSearchSortSearchService twinSearchSortSearchService;
    private final TwinSearchSortSearchDTOReverseMapper twinSearchSortSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchSortCountV1", summary = "Total twin search sorts count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search sorts count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchSortCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search_sort/count/v1")
    public ResponseEntity<?> twinSearchSortCountV1(
            @RequestBody @Valid TwinSearchSortCountRqDTOv1 request) {
        TwinSearchSortCountRsDTOv1 rs = new TwinSearchSortCountRsDTOv1();
        try {
            rs.setCount(twinSearchSortSearchService.count(twinSearchSortSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
