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
import org.twins.core.dto.rest.datalist.DataListSubsetGroupRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListSubsetGroupRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListSubsetGroupRestDTOMapper;
import org.twins.core.mappers.rest.datalist.DataListSubsetSearchDTOReverseMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.datalist.DataListSubsetSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DATA_LIST_SUBSET_MANAGE, Permissions.DATA_LIST_SUBSET_VIEW})
public class DataListSubsetGroupController extends ApiController {
    private final DataListSubsetSearchService dataListSubsetSearchService;
    private final DataListSubsetSearchDTOReverseMapper dataListSubsetSearchDTOReverseMapper;
    private final DataListSubsetGroupRestDTOMapper dataListSubsetGroupRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListSubsetGroupV1", summary = "Return count of data list subsets grouped by specified fields")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListSubsetGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_subset/group/v1")
    public ResponseEntity<?> dataListSubsetGroupV1(
            @MapperContextBinding(roots = DataListSubsetGroupRestDTOMapper.class, response = DataListSubsetGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid DataListSubsetGroupRqDTOv1 request) {
        DataListSubsetGroupRsDTOv1 rs = new DataListSubsetGroupRsDTOv1();
        try {
            var results = dataListSubsetSearchService
                    .groupByFields(dataListSubsetSearchDTOReverseMapper.convert(request.getSearch(), mapperContext), request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(dataListSubsetGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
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
