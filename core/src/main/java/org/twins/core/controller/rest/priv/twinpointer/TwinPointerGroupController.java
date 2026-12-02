package org.twins.core.controller.rest.priv.twinpointer;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.PaginationResult;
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
import org.twins.core.dao.twin.TwinPointerEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.domain.twin.TwinPointerSearch;
import org.twins.core.dto.rest.twinpointer.TwinPointerGroupRqDTOv1;
import org.twins.core.dto.rest.twinpointer.TwinPointerGroupRsDTOv1;
import org.twins.core.enums.sort.TwinPointerGroupField;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinpointer.TwinPointerGroupRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerSearchDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinpointer.TwinPointerSearchService;

@Tag(name = ApiTag.TWIN_POINTER)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.TWIN_POINTER_MANAGE, Permissions.TWIN_POINTER_VIEW})
public class TwinPointerGroupController extends ApiController {
    private final TwinPointerSearchService twinPointerSearchService;
    private final TwinPointerGroupRestDTOMapper twinPointerGroupRestDTOMapper;
    private final TwinPointerSearchDTOReverseMapper twinPointerSearchDTOReverseMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "twinPointerGroupV1", summary = "Count twin pointers by group fields")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin pointer count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinPointerGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_pointer/group/v1")
    public ResponseEntity<?> twinPointerGroupV1(
            @MapperContextBinding(roots = TwinPointerGroupRestDTOMapper.class, response = TwinPointerGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid TwinPointerGroupRqDTOv1 request) {
        TwinPointerGroupRsDTOv1 rs = new TwinPointerGroupRsDTOv1();
        try {
            TwinPointerSearch search = twinPointerSearchDTOReverseMapper.convert(request.getSearch());
            PaginationResult<GroupResult<TwinPointerEntity, TwinPointerGroupField>> result =
                    twinPointerSearchService.groupByFields(search, request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(twinPointerGroupRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setPagination(paginationMapper.convert(result))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
