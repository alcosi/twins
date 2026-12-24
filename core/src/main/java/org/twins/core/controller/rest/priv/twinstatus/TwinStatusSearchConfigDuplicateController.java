package org.twins.core.controller.rest.priv.twinstatus;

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
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigDuplicate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigDuplicateRqDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchConfigDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinstatus.TwinStatusSearchConfigDuplicateService;

@Tag(name = ApiTag.TWIN_STATUS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_STATUS_SEARCH_CONFIG_CREATE)
public class TwinStatusSearchConfigDuplicateController extends ApiController {
    private final TwinStatusSearchConfigDuplicateService twinStatusSearchConfigDuplicateService;
    private final TwinStatusSearchConfigRestDTOMapper twinStatusSearchConfigRestDTOMapper;
    private final TwinStatusSearchConfigDuplicateRestDTOReverseMapper twinStatusSearchConfigDuplicateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusSearchConfigDuplicateV1", summary = "Duplicates twin status search configs")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin status search configs copy result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status_search_config/duplicate/v1")
    public ResponseEntity<?> twinStatusSearchConfigDuplicateV1(
            @MapperContextBinding(roots = TwinStatusSearchConfigRestDTOMapper.class, response = TwinStatusSearchConfigListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinStatusSearchConfigDuplicateRqDTOv1 request) {
        TwinStatusSearchConfigListRsDTOv1 rs = new TwinStatusSearchConfigListRsDTOv1();
        try {
            List<TwinStatusSearchConfigDuplicate> duplicates = twinStatusSearchConfigDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates());
            Collection<TwinStatusSearchEntity> duplicated = twinStatusSearchConfigDuplicateService.duplicate(duplicates);
            rs
                    .setTwinStatusSearchConfigs(twinStatusSearchConfigRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
