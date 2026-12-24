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
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.domain.searchconfig.TwinSearchAliasDuplicate;
import org.twins.core.dto.rest.twin.TwinSearchAliasDuplicateRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchAliasListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchAliasDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twin.TwinSearchAliasRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchAliasDuplicateService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_SEARCH_ALIAS_CREATE)
public class TwinSearchAliasDuplicateController extends ApiController {
    private final TwinSearchAliasDuplicateService twinSearchAliasDuplicateService;
    private final TwinSearchAliasRestDTOMapper twinSearchAliasRestDTOMapper;
    private final TwinSearchAliasDuplicateRestDTOReverseMapper twinSearchAliasDuplicateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchAliasDuplicateV1", summary = "Duplicates twin search aliases")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search aliases copy result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchAliasListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search_alias/duplicate/v1")
    public ResponseEntity<?> twinSearchAliasDuplicateV1(
            @MapperContextBinding(roots = TwinSearchAliasRestDTOMapper.class, response = TwinSearchAliasListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinSearchAliasDuplicateRqDTOv1 request) {
        TwinSearchAliasListRsDTOv1 rs = new TwinSearchAliasListRsDTOv1();
        try {
            List<TwinSearchAliasDuplicate> duplicates = twinSearchAliasDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates());
            Collection<TwinSearchAliasEntity> duplicated = twinSearchAliasDuplicateService.duplicate(duplicates);
            rs
                    .setTwinSearchAliases(twinSearchAliasRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
