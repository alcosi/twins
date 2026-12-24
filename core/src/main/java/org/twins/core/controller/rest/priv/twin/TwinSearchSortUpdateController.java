package org.twins.core.controller.rest.priv.twin;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.domain.searchconfig.TwinSearchSortUpdate;
import org.twins.core.dto.rest.twin.TwinSearchSortListRsDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchSortUpdateRqDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchSortRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinSearchSortUpdateRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchSortService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_SEARCH_CONFIG_UPDATE)
public class TwinSearchSortUpdateController extends ApiController {
    private final TwinSearchSortService twinSearchSortService;
    private final TwinSearchSortRestDTOMapper twinSearchSortRestDTOMapper;
    private final TwinSearchSortUpdateRestDTOReverseMapper twinSearchSortUpdateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchSortUpdateV1", summary = "Twin search sort batch update")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search sort list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchSortListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PutMapping(value = "/private/twin_search_sort/v1")
    public ResponseEntity<?> twinSearchSortUpdateV1(
            @MapperContextBinding(roots = TwinSearchSortRestDTOMapper.class, response = TwinSearchSortListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinSearchSortUpdateRqDTOv1 request) {
        TwinSearchSortListRsDTOv1 rs = new TwinSearchSortListRsDTOv1();
        try {
            List<TwinSearchSortUpdate> updateList = twinSearchSortUpdateRestDTOReverseMapper.convertCollection(request.getTwinSearchSorts());
            List<TwinSearchSortEntity> entities = twinSearchSortService.updateTwinSearchSorts(updateList);
            rs
                    .setTwinSearchSorts(twinSearchSortRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
