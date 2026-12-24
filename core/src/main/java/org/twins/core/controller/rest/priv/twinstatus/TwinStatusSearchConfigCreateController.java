package org.twins.core.controller.rest.priv.twinstatus;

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
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigCreate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigCreateRqDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchConfigCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinstatus.TwinStatusSearchConfigService;

@Tag(name = ApiTag.TWIN_STATUS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_STATUS_SEARCH_CONFIG_CREATE)
public class TwinStatusSearchConfigCreateController extends ApiController {
    private final TwinStatusSearchConfigService twinStatusSearchConfigService;
    private final TwinStatusSearchConfigRestDTOMapper twinStatusSearchConfigRestDTOMapper;
    private final TwinStatusSearchConfigCreateRestDTOReverseMapper twinStatusSearchConfigCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusSearchConfigCreateV1", summary = "Twin status search config batch create")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin status search config list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status_search_config/v1")
    public ResponseEntity<?> twinStatusSearchConfigCreateV1(
            @MapperContextBinding(roots = TwinStatusSearchConfigRestDTOMapper.class, response = TwinStatusSearchConfigListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinStatusSearchConfigCreateRqDTOv1 request) {
        TwinStatusSearchConfigListRsDTOv1 rs = new TwinStatusSearchConfigListRsDTOv1();
        try {
            List<TwinStatusSearchConfigCreate> createList = twinStatusSearchConfigCreateRestDTOReverseMapper.convertCollection(request.getTwinStatusSearchConfigs());
            List<TwinStatusSearchEntity> entities = twinStatusSearchConfigService.createTwinStatusSearchConfigs(createList);
            rs
                    .setTwinStatusSearchConfigs(twinStatusSearchConfigRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
