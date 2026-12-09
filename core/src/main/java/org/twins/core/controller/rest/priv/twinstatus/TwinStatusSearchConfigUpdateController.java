package org.twins.core.controller.rest.priv.twinstatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigListRsDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigUpdateRqDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchConfigUpdateRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinstatus.TwinStatusSearchConfigService;

import java.util.List;

@Tag(name = ApiTag.TWIN_STATUS)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_STATUS_SEARCH_CONFIG_UPDATE)
public class TwinStatusSearchConfigUpdateController extends ApiController {
    private final TwinStatusSearchConfigService twinStatusSearchConfigService;
    private final TwinStatusSearchConfigRestDTOMapper twinStatusSearchConfigRestDTOMapper;
    private final TwinStatusSearchConfigUpdateRestDTOReverseMapper twinStatusSearchConfigUpdateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusSearchConfigUpdateV1", summary = "Twin status configured search batch update",
            description = "Null fields keep the current values. Predicates are managed via the dedicated "
                    + "predicate API. System searches (domain_id is null) are read-only — duplicate one "
                    + "into your domain first.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Updated configured searches", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PutMapping(value = "/private/twin_status_search/v1", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> twinStatusSearchConfigUpdateV1(
            @MapperContextBinding(roots = TwinStatusSearchConfigRestDTOMapper.class, response = TwinStatusSearchConfigListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinStatusSearchConfigUpdateRqDTOv1 request) {
        TwinStatusSearchConfigListRsDTOv1 rs = new TwinStatusSearchConfigListRsDTOv1();
        try {
            List<TwinStatusSearchEntity> updated = twinStatusSearchConfigService
                    .updateSearchConfigs(twinStatusSearchConfigUpdateRestDTOReverseMapper.convertCollection(request.getSearches()));
            rs
                    .setSearches(twinStatusSearchConfigRestDTOMapper.convertCollection(updated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
