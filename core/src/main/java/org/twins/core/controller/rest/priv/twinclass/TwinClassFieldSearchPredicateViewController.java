package org.twins.core.controller.rest.priv.twinclass;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateViewRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchPredicateService;

@Tag(name = ApiTag.TWIN_CLASS_FIELD_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_MANAGE, Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_VIEW})
public class TwinClassFieldSearchPredicateViewController extends ApiController {
    private final TwinClassFieldSearchPredicateService twinClassFieldSearchPredicateService;
    private final TwinClassFieldSearchPredicateRestDTOMapper twinClassFieldSearchPredicateRestDTOMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldSearchPredicateViewV1", summary = "Twin class field search predicate by id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class field search predicate data", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldSearchPredicateViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/twin_class_field_search_predicate/{twinClassFieldSearchPredicateId}/v1")
    public ResponseEntity<?> twinClassFieldSearchPredicateViewV1(
            @MapperContextBinding(roots = TwinClassFieldSearchPredicateRestDTOMapper.class, response = TwinClassFieldSearchPredicateViewRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.UUID_ID) @PathVariable UUID twinClassFieldSearchPredicateId) {
        TwinClassFieldSearchPredicateViewRsDTOv1 rs = new TwinClassFieldSearchPredicateViewRsDTOv1();
        try {
            TwinClassFieldSearchPredicateEntity entity = twinClassFieldSearchPredicateService.findEntitySafe(twinClassFieldSearchPredicateId);
            rs
                    .setTwinClassFieldSearchPredicate(twinClassFieldSearchPredicateRestDTOMapper.convert(entity, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
