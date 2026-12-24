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
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.domain.searchconfig.TwinSearchConfigUpdate;
import org.twins.core.dto.rest.twin.TwinSearchConfigListRsDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchConfigUpdateRqDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinSearchConfigUpdateRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twin.TwinSearchConfigService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_SEARCH_CONFIG_UPDATE)
public class TwinSearchConfigUpdateController extends ApiController {
    private final TwinSearchConfigService twinSearchConfigService;
    private final TwinSearchConfigRestDTOMapper twinSearchConfigRestDTOMapper;
    private final TwinSearchConfigUpdateRestDTOReverseMapper twinSearchConfigUpdateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchConfigUpdateV1", summary = "Twin search config batch update")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search config list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PutMapping(value = "/private/twin_search_config/v1")
    public ResponseEntity<?> twinSearchConfigUpdateV1(
            @MapperContextBinding(roots = TwinSearchConfigRestDTOMapper.class, response = TwinSearchConfigListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinSearchConfigUpdateRqDTOv1 request) {
        TwinSearchConfigListRsDTOv1 rs = new TwinSearchConfigListRsDTOv1();
        try {
            List<TwinSearchConfigUpdate> updateList = twinSearchConfigUpdateRestDTOReverseMapper.convertCollection(request.getTwinSearchConfigs());
            List<TwinSearchEntity> entities = twinSearchConfigService.updateTwinSearchConfigs(updateList);
            rs
                    .setTwinSearchConfigs(twinSearchConfigRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
