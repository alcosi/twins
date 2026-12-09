package org.twins.core.controller.rest.priv.datalist;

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
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigGroupRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigGroupRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigGroupRestDTOMapper;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigSearchDTOReverseMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.datalist.DataListOptionSearchConfigSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_MANAGE, Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_VIEW})
public class DataListOptionSearchConfigGroupController extends ApiController {
    private final DataListOptionSearchConfigSearchService dataListOptionSearchConfigSearchService;
    private final DataListOptionSearchConfigSearchDTOReverseMapper dataListOptionSearchConfigSearchDTOReverseMapper;
    private final DataListOptionSearchConfigGroupRestDTOMapper dataListOptionSearchConfigGroupRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchConfigGroupV1", summary = "Return count of configured searches grouped by specified fields")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionSearchConfigGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option_search/group/v1")
    public ResponseEntity<?> dataListOptionSearchConfigGroupV1(
            @MapperContextBinding(roots = DataListOptionSearchConfigGroupRestDTOMapper.class, response = DataListOptionSearchConfigGroupRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid DataListOptionSearchConfigGroupRqDTOv1 request) {
        DataListOptionSearchConfigGroupRsDTOv1 rs = new DataListOptionSearchConfigGroupRsDTOv1();
        try {
            var results = dataListOptionSearchConfigSearchService.groupByFields(
                    dataListOptionSearchConfigSearchDTOReverseMapper.convert(request.getSearch(), mapperContext),
                    request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(dataListOptionSearchConfigGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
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
