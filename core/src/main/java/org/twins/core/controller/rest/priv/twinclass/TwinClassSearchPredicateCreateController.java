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
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateCreate;
import org.twins.core.dto.rest.twinclass.TwinClassSearchPredicateCreateRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassSearchPredicateListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassSearchPredicateCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclass.TwinClassSearchPredicateService;

@Tag(name = ApiTag.TWIN_CLASS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_CLASS_SEARCH_CONFIG_CREATE)
public class TwinClassSearchPredicateCreateController extends ApiController {
    private final TwinClassSearchPredicateService twinClassSearchPredicateService;
    private final TwinClassSearchPredicateRestDTOMapper twinClassSearchPredicateRestDTOMapper;
    private final TwinClassSearchPredicateCreateRestDTOReverseMapper twinClassSearchPredicateCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassSearchPredicateCreateV1", summary = "Twin class search predicate batch create")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassSearchPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_search_predicate/v1")
    public ResponseEntity<?> twinClassSearchPredicateCreateV1(
            @MapperContextBinding(roots = TwinClassSearchPredicateRestDTOMapper.class, response = TwinClassSearchPredicateListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinClassSearchPredicateCreateRqDTOv1 request) {
        TwinClassSearchPredicateListRsDTOv1 rs = new TwinClassSearchPredicateListRsDTOv1();
        try {
            List<TwinClassSearchPredicateCreate> createList = twinClassSearchPredicateCreateRestDTOReverseMapper.convertCollection(request.getTwinClassSearchPredicates());
            List<TwinClassSearchPredicateEntity> entities = twinClassSearchPredicateService.createTwinClassSearchPredicates(createList);
            rs
                    .setTwinClassSearchPredicates(twinClassSearchPredicateRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
