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
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateCreate;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateCreateRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchPredicateListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchPredicateCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchPredicateService;

@Tag(name = ApiTag.TWIN_CLASS_FIELD_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_CREATE)
public class TwinClassFieldSearchPredicateCreateController extends ApiController {
    private final TwinClassFieldSearchPredicateService twinClassFieldSearchPredicateService;
    private final TwinClassFieldSearchPredicateRestDTOMapper twinClassFieldSearchPredicateRestDTOMapper;
    private final TwinClassFieldSearchPredicateCreateRestDTOReverseMapper twinClassFieldSearchPredicateCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldSearchPredicateCreateV1", summary = "Twin class field search predicate batch create")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class field search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldSearchPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_field_search_predicate/v1")
    public ResponseEntity<?> twinClassFieldSearchPredicateCreateV1(
            @MapperContextBinding(roots = TwinClassFieldSearchPredicateRestDTOMapper.class, response = TwinClassFieldSearchPredicateListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinClassFieldSearchPredicateCreateRqDTOv1 request) {
        TwinClassFieldSearchPredicateListRsDTOv1 rs = new TwinClassFieldSearchPredicateListRsDTOv1();
        try {
            List<TwinClassFieldSearchPredicateCreate> createList = twinClassFieldSearchPredicateCreateRestDTOReverseMapper.convertCollection(request.getTwinClassFieldSearchPredicates());
            List<TwinClassFieldSearchPredicateEntity> entities = twinClassFieldSearchPredicateService.createTwinClassFieldSearchPredicates(createList);
            rs
                    .setTwinClassFieldSearchPredicates(twinClassFieldSearchPredicateRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
