package org.twins.core.controller.rest.priv.twinclass;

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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigCreate;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigCreateRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchConfigCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigService;

@Tag(name = ApiTag.TWIN_CLASS_FIELD_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_CREATE)
public class TwinClassFieldSearchConfigCreateController extends ApiController {
    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;
    private final TwinClassFieldSearchConfigRestDTOMapper twinClassFieldSearchConfigRestDTOMapper;
    private final TwinClassFieldSearchConfigCreateRestDTOReverseMapper twinClassFieldSearchConfigCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldSearchConfigCreateV1", summary = "Twin class field search config batch create")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class field search config list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_field_search_config/v1")
    public ResponseEntity<?> twinClassFieldSearchConfigCreateV1(
            @MapperContextBinding(roots = TwinClassFieldSearchConfigRestDTOMapper.class, response = TwinClassFieldSearchConfigListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinClassFieldSearchConfigCreateRqDTOv1 request) {
        TwinClassFieldSearchConfigListRsDTOv1 rs = new TwinClassFieldSearchConfigListRsDTOv1();
        try {
            List<TwinClassFieldSearchConfigCreate> createList = twinClassFieldSearchConfigCreateRestDTOReverseMapper.convertCollection(request.getTwinClassFieldSearchConfigs());
            List<TwinClassFieldSearchEntity> entities = twinClassFieldSearchConfigService.createTwinClassFieldSearchConfigs(createList);
            rs
                    .setTwinClassFieldSearchConfigs(twinClassFieldSearchConfigRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
