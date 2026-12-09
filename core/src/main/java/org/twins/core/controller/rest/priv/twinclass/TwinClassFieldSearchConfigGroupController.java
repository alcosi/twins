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
import org.cambium.common.pagination.SimplePagination;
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
import org.twins.core.controller.rest.annotation.SimplePaginationParams;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigGroupRqDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassFieldSearchConfigGroupRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchConfigGroupRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldSearchConfigSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigSearchService;

@Tag(name = ApiTag.TWIN_CLASS)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_MANAGE, Permissions.TWIN_CLASS_FIELD_SEARCH_CONFIG_VIEW})
public class TwinClassFieldSearchConfigGroupController extends ApiController {
    private final TwinClassFieldSearchConfigSearchService twinClassFieldSearchConfigSearchService;
    private final TwinClassFieldSearchConfigSearchDTOReverseMapper twinClassFieldSearchConfigSearchDTOReverseMapper;
    private final TwinClassFieldSearchConfigGroupRestDTOMapper twinClassFieldSearchConfigGroupRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassFieldSearchConfigGroupV1", summary = "Return count of configured searches grouped by specified fields")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassFieldSearchConfigGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class_field_search/group/v1")
    public ResponseEntity<?> twinClassFieldSearchConfigGroupV1(
            @MapperContextBinding(roots = TwinClassFieldSearchConfigGroupRestDTOMapper.class, response = TwinClassFieldSearchConfigGroupRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid TwinClassFieldSearchConfigGroupRqDTOv1 request) {
        TwinClassFieldSearchConfigGroupRsDTOv1 rs = new TwinClassFieldSearchConfigGroupRsDTOv1();
        try {
            var results = twinClassFieldSearchConfigSearchService.groupByFields(
                    twinClassFieldSearchConfigSearchDTOReverseMapper.convert(request.getSearch(), mapperContext),
                    request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(twinClassFieldSearchConfigGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
                    .setPagination(paginationMapper.convert(results))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
