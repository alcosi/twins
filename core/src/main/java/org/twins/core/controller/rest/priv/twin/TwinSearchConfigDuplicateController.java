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
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.domain.searchconfig.TwinSearchConfigDuplicate;
import org.twins.core.dto.rest.twin.TwinSearchConfigDuplicateRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchConfigDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twin.TwinSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchConfigDuplicateService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_SEARCH_CONFIG_CREATE)
public class TwinSearchConfigDuplicateController extends ApiController {
    private final TwinSearchConfigDuplicateService twinSearchConfigDuplicateService;
    private final TwinSearchConfigRestDTOMapper twinSearchConfigRestDTOMapper;
    private final TwinSearchConfigDuplicateRestDTOReverseMapper twinSearchConfigDuplicateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchConfigDuplicateV1", summary = "Duplicates twin search configs")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search configs copy result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search_config/duplicate/v1")
    public ResponseEntity<?> twinSearchConfigDuplicateV1(
            @MapperContextBinding(roots = TwinSearchConfigRestDTOMapper.class, response = TwinSearchConfigListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinSearchConfigDuplicateRqDTOv1 request) {
        TwinSearchConfigListRsDTOv1 rs = new TwinSearchConfigListRsDTOv1();
        try {
            List<TwinSearchConfigDuplicate> duplicates = twinSearchConfigDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates());
            Collection<TwinSearchEntity> duplicated = twinSearchConfigDuplicateService.duplicate(duplicates);
            rs
                    .setTwinSearchConfigs(twinSearchConfigRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
