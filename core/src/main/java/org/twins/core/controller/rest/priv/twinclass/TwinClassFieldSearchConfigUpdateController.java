package org.twins.core.controller.rest.priv.twinclass;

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
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigListRsDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigUpdateRqDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchConfigUpdateRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigService;

import java.util.List;

@Tag(name = ApiTag.TWIN_CLASS)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_UPDATE)
public class TwinClassFieldSearchConfigUpdateController extends ApiController {
    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;
    private final TwinClassFieldSearchConfigRestDTOMapper twinClassFieldSearchConfigRestDTOMapper;
    private final TwinClassFieldSearchConfigUpdateRestDTOReverseMapper twinClassFieldSearchConfigUpdateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldSearchConfigUpdateV1", summary = "Twin class field configured search batch update",
            description = "Null fields keep the current values. Predicates are managed via the dedicated "
                    + "predicate API. System searches (domain_id is null) are read-only — duplicate one "
                    + "into your domain first.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Updated configured searches", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PutMapping(value = "/private/twin_class_field_search/v1", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> twinClassFieldSearchConfigUpdateV1(
            @MapperContextBinding(roots = TwinClassFieldSearchConfigRestDTOMapper.class, response = TwinClassFieldSearchConfigListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinClassFieldSearchConfigUpdateRqDTOv1 request) {
        TwinClassFieldSearchConfigListRsDTOv1 rs = new TwinClassFieldSearchConfigListRsDTOv1();
        try {
            List<TwinClassFieldSearchEntity> updated = twinClassFieldSearchConfigService
                    .updateSearchConfigs(twinClassFieldSearchConfigUpdateRestDTOReverseMapper.convertCollection(request.getSearches()));
            rs
                    .setSearches(twinClassFieldSearchConfigRestDTOMapper.convertCollection(updated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
