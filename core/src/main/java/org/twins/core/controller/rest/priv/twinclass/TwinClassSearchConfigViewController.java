package org.twins.core.controller.rest.priv.twinclass;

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
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigViewRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclass.TwinClassSearchConfigService;

@Tag(name = ApiTag.TWIN_CLASS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_CLASS_SEARCH_CONFIG_MANAGE, Permissions.TWIN_CLASS_SEARCH_CONFIG_VIEW})
public class TwinClassSearchConfigViewController extends ApiController {
    private final TwinClassSearchConfigService twinClassSearchConfigService;
    private final TwinClassSearchConfigRestDTOMapper twinClassSearchConfigRestDTOMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassSearchConfigViewV1", summary = "Twin class search config by id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class search config data", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassSearchConfigViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/twin_class_search_config/{twinClassSearchConfigId}/v1")
    public ResponseEntity<?> twinClassSearchConfigViewV1(
            @MapperContextBinding(roots = TwinClassSearchConfigRestDTOMapper.class, response = TwinClassSearchConfigViewRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.UUID_ID) @PathVariable UUID twinClassSearchConfigId) {
        TwinClassSearchConfigViewRsDTOv1 rs = new TwinClassSearchConfigViewRsDTOv1();
        try {
            TwinClassSearchEntity entity = twinClassSearchConfigService.findEntitySafe(twinClassSearchConfigId);
            rs
                    .setTwinClassSearchConfig(twinClassSearchConfigRestDTOMapper.convert(entity, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
