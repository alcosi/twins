package org.twins.core.controller.rest.priv.twinclass;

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
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigDuplicate;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigDuplicateRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchConfigDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigDuplicateService;

@Tag(name = ApiTag.TWIN_CLASS_FIELD_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_CREATE)
public class TwinClassFieldSearchConfigDuplicateController extends ApiController {
    private final TwinClassFieldSearchConfigDuplicateService twinClassFieldSearchConfigDuplicateService;
    private final TwinClassFieldSearchConfigRestDTOMapper twinClassFieldSearchConfigRestDTOMapper;
    private final TwinClassFieldSearchConfigDuplicateRestDTOReverseMapper twinClassFieldSearchConfigDuplicateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldSearchConfigDuplicateV1", summary = "Duplicates twin class field search configs")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class field search configs copy result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_field_search_config/duplicate/v1")
    public ResponseEntity<?> twinClassFieldSearchConfigDuplicateV1(
            @MapperContextBinding(roots = TwinClassFieldSearchConfigRestDTOMapper.class, response = TwinClassFieldSearchConfigListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinClassFieldSearchConfigDuplicateRqDTOv1 request) {
        TwinClassFieldSearchConfigListRsDTOv1 rs = new TwinClassFieldSearchConfigListRsDTOv1();
        try {
            List<TwinClassFieldSearchConfigDuplicate> duplicates = twinClassFieldSearchConfigDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates());
            Collection<TwinClassFieldSearchEntity> duplicated = twinClassFieldSearchConfigDuplicateService.duplicate(duplicates);
            rs
                    .setTwinClassFieldSearchConfigs(twinClassFieldSearchConfigRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
