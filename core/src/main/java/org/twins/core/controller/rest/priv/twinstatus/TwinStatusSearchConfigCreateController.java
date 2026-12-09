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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.domain.twinstatus.TwinStatusSearchConfigCreate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigCreateRqDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchConfigCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinstatus.TwinStatusSearchConfigService;

import java.util.List;

@Tag(name = ApiTag.TWIN_STATUS)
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
    @Operation(operationId = "twinStatusSearchConfigCreateV1", summary = "Twin status configured search batch create",
            description = "Creates one or more configured searches in the DomainId domain, each with its "
                    + "sorter featurer. All featurers are validated before any row is written. "
                    + "Predicates are managed via the dedicated predicate API.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Created configured searches", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status_search/v1", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> twinStatusSearchConfigCreateV1(
            @MapperContextBinding(roots = TwinStatusSearchConfigRestDTOMapper.class, response = TwinStatusSearchConfigListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinStatusSearchConfigCreateRqDTOv1 request) {
        TwinStatusSearchConfigListRsDTOv1 rs = new TwinStatusSearchConfigListRsDTOv1();
        try {
            List<TwinStatusSearchConfigCreate> createList = twinStatusSearchConfigCreateRestDTOReverseMapper.convertCollection(request.getSearches());
            List<TwinStatusSearchEntity> created = twinStatusSearchConfigService.createSearchConfigs(createList);
            rs
                    .setSearches(twinStatusSearchConfigRestDTOMapper.convertCollection(created, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
