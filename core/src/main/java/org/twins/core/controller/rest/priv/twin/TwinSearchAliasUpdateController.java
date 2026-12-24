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
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.domain.searchconfig.TwinSearchAliasUpdate;
import org.twins.core.dto.rest.twin.TwinSearchAliasListRsDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchAliasUpdateRqDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchAliasRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinSearchAliasUpdateRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchAliasService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_SEARCH_ALIAS_UPDATE)
public class TwinSearchAliasUpdateController extends ApiController {
    private final TwinSearchAliasService twinSearchAliasService;
    private final TwinSearchAliasRestDTOMapper twinSearchAliasRestDTOMapper;
    private final TwinSearchAliasUpdateRestDTOReverseMapper twinSearchAliasUpdateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchAliasUpdateV1", summary = "Twin search alias batch update")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search alias list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchAliasListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PutMapping(value = "/private/twin_search_alias/v1")
    public ResponseEntity<?> twinSearchAliasUpdateV1(
            @MapperContextBinding(roots = TwinSearchAliasRestDTOMapper.class, response = TwinSearchAliasListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinSearchAliasUpdateRqDTOv1 request) {
        TwinSearchAliasListRsDTOv1 rs = new TwinSearchAliasListRsDTOv1();
        try {
            List<TwinSearchAliasUpdate> updateList = twinSearchAliasUpdateRestDTOReverseMapper.convertCollection(request.getTwinSearchAliases());
            List<TwinSearchAliasEntity> entities = twinSearchAliasService.updateTwinSearchAliases(updateList);
            rs
                    .setTwinSearchAliases(twinSearchAliasRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
