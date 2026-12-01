package org.twins.core.controller.rest.priv.twinclass;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.SimplePagination;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.controller.rest.annotation.SimplePaginationParams;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.twinclass.TwinClassFieldGroupConfiguredRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldGroupRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldGroupRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldGroupRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchService;

import java.util.UUID;

@Tag(description = "", name = ApiTag.TWIN_CLASS)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_CLASS_FIELD_MANAGE, Permissions.TWIN_CLASS_FIELD_VIEW})
public class TwinClassFieldGroupController extends ApiController {
    private final PaginationMapper paginationMapper;
    private final TwinClassFieldSearchDTOReverseMapper twinClassFieldSearchDTOReverseMapper;
    private final TwinClassFieldGroupRestDTOMapper twinClassFieldGroupRestDTOMapper;
    private final TwinClassFieldSearchService twinClassFieldSearchService;
    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldGroupV1", summary = "Returns twin class field count grouped by specified fields")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_fields/group/v1")
    public ResponseEntity<?> twinClassFieldGroupV1(
            @MapperContextBinding(roots = TwinClassFieldGroupRestDTOMapper.class, response = TwinClassFieldGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid TwinClassFieldGroupRqDTOv1 request) {
        TwinClassFieldGroupRsDTOv1 rs = new TwinClassFieldGroupRsDTOv1();
        try {
            var results = twinClassFieldSearchService
                    .groupByFields(twinClassFieldSearchDTOReverseMapper.convert(request.getSearch()), request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(twinClassFieldGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
                    .setPagination(paginationMapper.convert(results))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldGroupBySearchIdV1", summary = "Returns twin class field count grouped by specified fields, by saved search id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_fields/group/{searchId}/v1")
    public ResponseEntity<?> twinClassFieldGroupBySearchIdV1(
            @MapperContextBinding(roots = TwinClassFieldGroupRestDTOMapper.class, response = TwinClassFieldGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @Parameter(example = DTOExamples.SEARCH_ID) @PathVariable UUID searchId,
            @RequestBody @Valid TwinClassFieldGroupConfiguredRqDTOv1 request) {
        TwinClassFieldGroupRsDTOv1 rs = new TwinClassFieldGroupRsDTOv1();
        try {
            var results = twinClassFieldSearchConfigService
                    .groupConfigured(searchId, request.getParams(), twinClassFieldSearchDTOReverseMapper.convert(request.getNarrow()), request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(twinClassFieldGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
                    .setPagination(paginationMapper.convert(results))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
