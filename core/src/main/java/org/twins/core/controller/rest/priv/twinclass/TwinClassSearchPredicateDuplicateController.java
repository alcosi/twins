package org.twins.core.controller.rest.priv.twinclass;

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
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateDuplicate;
import org.twins.core.dto.rest.twinclass.TwinClassSearchPredicateDuplicateRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassSearchPredicateListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassSearchPredicateDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclass.TwinClassSearchPredicateDuplicateService;

@Tag(name = ApiTag.TWIN_CLASS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_CLASS_SEARCH_CONFIG_CREATE)
public class TwinClassSearchPredicateDuplicateController extends ApiController {
    private final TwinClassSearchPredicateDuplicateService twinClassSearchPredicateDuplicateService;
    private final TwinClassSearchPredicateRestDTOMapper twinClassSearchPredicateRestDTOMapper;
    private final TwinClassSearchPredicateDuplicateRestDTOReverseMapper twinClassSearchPredicateDuplicateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassSearchPredicateDuplicateV1", summary = "Duplicates twin class search predicates")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class search predicates copy result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassSearchPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_search_predicate/duplicate/v1")
    public ResponseEntity<?> twinClassSearchPredicateDuplicateV1(
            @MapperContextBinding(roots = TwinClassSearchPredicateRestDTOMapper.class, response = TwinClassSearchPredicateListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinClassSearchPredicateDuplicateRqDTOv1 request) {
        TwinClassSearchPredicateListRsDTOv1 rs = new TwinClassSearchPredicateListRsDTOv1();
        try {
            List<TwinClassSearchPredicateDuplicate> duplicates = twinClassSearchPredicateDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates());
            Collection<TwinClassSearchPredicateEntity> duplicated = twinClassSearchPredicateDuplicateService.duplicate(duplicates);
            rs
                    .setTwinClassSearchPredicates(twinClassSearchPredicateRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
