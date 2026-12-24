package org.twins.core.controller.rest.priv.twinstatus;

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
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateCreate;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateCreateRqDTOv1;
import org.twins.core.dto.rest.twinstatus.TwinStatusSearchPredicateListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchPredicateCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinstatus.TwinStatusSearchPredicateService;

@Tag(name = ApiTag.TWIN_STATUS_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_STATUS_SEARCH_CONFIG_CREATE)
public class TwinStatusSearchPredicateCreateController extends ApiController {
    private final TwinStatusSearchPredicateService twinStatusSearchPredicateService;
    private final TwinStatusSearchPredicateRestDTOMapper twinStatusSearchPredicateRestDTOMapper;
    private final TwinStatusSearchPredicateCreateRestDTOReverseMapper twinStatusSearchPredicateCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinStatusSearchPredicateCreateV1", summary = "Twin status search predicate batch create")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin status search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinStatusSearchPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_status_search_predicate/v1")
    public ResponseEntity<?> twinStatusSearchPredicateCreateV1(
            @MapperContextBinding(roots = TwinStatusSearchPredicateRestDTOMapper.class, response = TwinStatusSearchPredicateListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinStatusSearchPredicateCreateRqDTOv1 request) {
        TwinStatusSearchPredicateListRsDTOv1 rs = new TwinStatusSearchPredicateListRsDTOv1();
        try {
            List<TwinStatusSearchPredicateCreate> createList = twinStatusSearchPredicateCreateRestDTOReverseMapper.convertCollection(request.getTwinStatusSearchPredicates());
            List<TwinStatusSearchPredicateEntity> entities = twinStatusSearchPredicateService.createTwinStatusSearchPredicates(createList);
            rs
                    .setTwinStatusSearchPredicates(twinStatusSearchPredicateRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
