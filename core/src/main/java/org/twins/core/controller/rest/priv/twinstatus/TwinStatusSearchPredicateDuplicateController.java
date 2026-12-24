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
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateDuplicate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateDuplicateRqDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchPredicateDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinstatus.TwinStatusSearchPredicateDuplicateService;

@Tag(name = ApiTag.TWIN_STATUS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_STATUS_SEARCH_CONFIG_CREATE)
public class TwinStatusSearchPredicateDuplicateController extends ApiController {
    private final TwinStatusSearchPredicateDuplicateService twinStatusSearchPredicateDuplicateService;
    private final TwinStatusSearchPredicateRestDTOMapper twinStatusSearchPredicateRestDTOMapper;
    private final TwinStatusSearchPredicateDuplicateRestDTOReverseMapper twinStatusSearchPredicateDuplicateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusSearchPredicateDuplicateV1", summary = "Duplicates twin status search predicates")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin status search predicates copy result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status_search_predicate/duplicate/v1")
    public ResponseEntity<?> twinStatusSearchPredicateDuplicateV1(
            @MapperContextBinding(roots = TwinStatusSearchPredicateRestDTOMapper.class, response = TwinStatusSearchPredicateListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinStatusSearchPredicateDuplicateRqDTOv1 request) {
        TwinStatusSearchPredicateListRsDTOv1 rs = new TwinStatusSearchPredicateListRsDTOv1();
        try {
            List<TwinStatusSearchPredicateDuplicate> duplicates = twinStatusSearchPredicateDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates());
            Collection<TwinStatusSearchPredicateEntity> duplicated = twinStatusSearchPredicateDuplicateService.duplicate(duplicates);
            rs
                    .setTwinStatusSearchPredicates(twinStatusSearchPredicateRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
