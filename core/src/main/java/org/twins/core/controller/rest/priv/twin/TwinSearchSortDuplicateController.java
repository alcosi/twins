package org.twins.core.controller.rest.priv.twin;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Collection;
import java.util.List;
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
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.domain.searchconfig.TwinSearchSortDuplicate;
import org.twins.core.dto.rest.twin.TwinSearchSortDuplicateRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchSortListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchSortDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twin.TwinSearchSortRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchSortDuplicateService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_SEARCH_CONFIG_CREATE)
public class TwinSearchSortDuplicateController extends ApiController {
    private final TwinSearchSortDuplicateService twinSearchSortDuplicateService;
    private final TwinSearchSortRestDTOMapper twinSearchSortRestDTOMapper;
    private final TwinSearchSortDuplicateRestDTOReverseMapper twinSearchSortDuplicateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchSortDuplicateV1", summary = "Duplicates twin search sorts")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search sorts copy result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchSortListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search_sort/duplicate/v1")
    public ResponseEntity<?> twinSearchSortDuplicateV1(
            @MapperContextBinding(roots = TwinSearchSortRestDTOMapper.class, response = TwinSearchSortListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinSearchSortDuplicateRqDTOv1 request) {
        TwinSearchSortListRsDTOv1 rs = new TwinSearchSortListRsDTOv1();
        try {
            List<TwinSearchSortDuplicate> duplicates = twinSearchSortDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates());
            Collection<TwinSearchSortEntity> duplicated = twinSearchSortDuplicateService.duplicate(duplicates);
            rs
                    .setTwinSearchSorts(twinSearchSortRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
