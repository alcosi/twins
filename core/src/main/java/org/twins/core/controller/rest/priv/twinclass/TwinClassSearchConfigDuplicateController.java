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
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigDuplicateRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassSearchConfigDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclass.TwinClassSearchConfigDuplicateService;

@Tag(name = ApiTag.TWIN_CLASS)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_CLASS_SEARCH_CONFIG_CREATE)
public class TwinClassSearchConfigDuplicateController extends ApiController {
    private final TwinClassSearchConfigDuplicateService twinClassSearchConfigDuplicateService;
    private final TwinClassSearchConfigDuplicateRestDTOReverseMapper twinClassSearchConfigDuplicateRestDTOReverseMapper;
    private final TwinClassSearchConfigRestDTOMapper twinClassSearchConfigRestDTOMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassSearchConfigDuplicateV1", summary = "Duplicates configured searches",
            description = "Copies each search (with its predicates) into the caller's domain. A missing newName "
                    + "defaults to \"<original name> (copy)\". Duplicating a global search is the way to get an "
                    + "editable copy of a platform-shipped configuration.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Duplicated configured searches", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_search/duplicate/v1")
    public ResponseEntity<?> twinClassSearchConfigDuplicateV1(
            @MapperContextBinding(roots = TwinClassSearchConfigRestDTOMapper.class, response = TwinClassSearchConfigListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @Valid @RequestBody TwinClassSearchConfigDuplicateRqDTOv1 request) {
        TwinClassSearchConfigListRsDTOv1 rs = new TwinClassSearchConfigListRsDTOv1();
        try {
            var duplicates = twinClassSearchConfigDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates(), mapperContext);
            var duplicated = twinClassSearchConfigDuplicateService.duplicate(duplicates);
            rs
                    .setSearches(twinClassSearchConfigRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
