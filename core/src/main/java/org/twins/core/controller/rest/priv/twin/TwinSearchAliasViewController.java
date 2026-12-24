package org.twins.core.controller.rest.priv.twin;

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
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.twin.TwinSearchAliasViewRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchAliasRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchAliasService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_SEARCH_ALIAS_MANAGE, Permissions.TWIN_SEARCH_ALIAS_VIEW})
public class TwinSearchAliasViewController extends ApiController {
    private final TwinSearchAliasService twinSearchAliasService;
    private final TwinSearchAliasRestDTOMapper twinSearchAliasRestDTOMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchAliasViewV1", summary = "Twin search alias by id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search alias data", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchAliasViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/twin_search_alias/{twinSearchAliasId}/v1")
    public ResponseEntity<?> twinSearchAliasViewV1(
            @MapperContextBinding(roots = TwinSearchAliasRestDTOMapper.class, response = TwinSearchAliasViewRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.UUID_ID) @PathVariable UUID twinSearchAliasId) {
        TwinSearchAliasViewRsDTOv1 rs = new TwinSearchAliasViewRsDTOv1();
        try {
            TwinSearchAliasEntity entity = twinSearchAliasService.findEntitySafe(twinSearchAliasId);
            rs
                    .setTwinSearchAlias(twinSearchAliasRestDTOMapper.convert(entity, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
