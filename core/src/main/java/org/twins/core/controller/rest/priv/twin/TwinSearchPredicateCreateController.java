package org.twins.core.controller.rest.priv.twin;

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
import org.twins.core.dao.search.TwinSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinSearchPredicateCreate;
import org.twins.core.dto.rest.twin.TwinSearchPredicateCreateRqDTOv1;
import org.twins.core.dto.rest.twin.TwinSearchPredicateListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twin.TwinSearchPredicateCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twin.TwinSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.search.TwinSearchPredicateService;

@Tag(name = ApiTag.TWIN_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_SEARCH_CONFIG_CREATE)
public class TwinSearchPredicateCreateController extends ApiController {
    private final TwinSearchPredicateService twinSearchPredicateService;
    private final TwinSearchPredicateRestDTOMapper twinSearchPredicateRestDTOMapper;
    private final TwinSearchPredicateCreateRestDTOReverseMapper twinSearchPredicateCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinSearchPredicateCreateV1", summary = "Twin search predicate batch create")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinSearchPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_search_predicate/v1")
    public ResponseEntity<?> twinSearchPredicateCreateV1(
            @MapperContextBinding(roots = TwinSearchPredicateRestDTOMapper.class, response = TwinSearchPredicateListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinSearchPredicateCreateRqDTOv1 request) {
        TwinSearchPredicateListRsDTOv1 rs = new TwinSearchPredicateListRsDTOv1();
        try {
            List<TwinSearchPredicateCreate> createList = twinSearchPredicateCreateRestDTOReverseMapper.convertCollection(request.getTwinSearchPredicates());
            List<TwinSearchPredicateEntity> entities = twinSearchPredicateService.createTwinSearchPredicates(createList);
            rs
                    .setTwinSearchPredicates(twinSearchPredicateRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
