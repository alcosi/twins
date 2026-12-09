package org.twins.core.controller.rest.priv.twin;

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
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.domain.twin.TwinSearchConfigCreate;
import org.twins.core.dto.rest.twin.TwinSearchConfigCreateRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchConfigCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twin.TwinSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twin.TwinSearchConfigService;

import java.util.List;

@Tag(name = ApiTag.TWIN)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_SEARCH_CONFIG_CREATE)
public class TwinSearchConfigCreateController extends ApiController {
    private final TwinSearchConfigService twinSearchConfigService;
    private final TwinSearchConfigRestDTOMapper twinSearchConfigRestDTOMapper;
    private final TwinSearchConfigCreateRestDTOReverseMapper twinSearchConfigCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchConfigCreateV1", summary = "Twin configured search batch create",
            description = "Creates one or more configured searches in the DomainId domain, each with its "
                    + "executor featurer (default: by-predicates executor), finder predicates and sort rows. "
                    + "All featurers are validated before any row is written.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Created configured searches", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search/v1", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> twinSearchConfigCreateV1(
            @MapperContextBinding(roots = TwinSearchConfigRestDTOMapper.class, response = TwinSearchConfigListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinSearchConfigCreateRqDTOv1 request) {
        TwinSearchConfigListRsDTOv1 rs = new TwinSearchConfigListRsDTOv1();
        try {
            List<TwinSearchConfigCreate> createList = twinSearchConfigCreateRestDTOReverseMapper.convertCollection(request.getSearches());
            List<TwinSearchEntity> created = twinSearchConfigService.createSearchConfigs(createList);
            rs
                    .setSearches(twinSearchConfigRestDTOMapper.convertCollection(created, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
