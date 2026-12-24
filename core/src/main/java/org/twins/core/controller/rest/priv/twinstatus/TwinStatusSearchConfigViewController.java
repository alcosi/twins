package org.twins.core.controller.rest.priv.twinstatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigViewRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinstatus.TwinStatusSearchConfigService;

@Tag(name = ApiTag.TWIN_STATUS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_STATUS_SEARCH_CONFIG_MANAGE, Permissions.TWIN_STATUS_SEARCH_CONFIG_VIEW})
public class TwinStatusSearchConfigViewController extends ApiController {
    private final TwinStatusSearchConfigService twinStatusSearchConfigService;
    private final TwinStatusSearchConfigRestDTOMapper twinStatusSearchConfigRestDTOMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusSearchConfigViewV1", summary = "Twin status search config by id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin status search config data", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchConfigViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/twin_status_search_config/{twinStatusSearchConfigId}/v1")
    public ResponseEntity<?> twinStatusSearchConfigViewV1(
            @MapperContextBinding(roots = TwinStatusSearchConfigRestDTOMapper.class, response = TwinStatusSearchConfigViewRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.UUID_ID) @PathVariable UUID twinStatusSearchConfigId) {
        TwinStatusSearchConfigViewRsDTOv1 rs = new TwinStatusSearchConfigViewRsDTOv1();
        try {
            TwinStatusSearchEntity entity = twinStatusSearchConfigService.findEntitySafe(twinStatusSearchConfigId);
            rs
                    .setTwinStatusSearchConfig(twinStatusSearchConfigRestDTOMapper.convert(entity, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
