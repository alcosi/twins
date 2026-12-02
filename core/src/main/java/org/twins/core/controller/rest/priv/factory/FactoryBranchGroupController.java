package org.twins.core.controller.rest.priv.factory;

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
import org.twins.core.dao.factory.TwinFactoryBranchEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.factory.FactoryBranchGroupRqDTOv1;
import org.twins.core.dto.rest.factory.FactoryBranchGroupRsDTOv1;
import org.twins.core.enums.sort.FactoryBranchGroupField;
import org.twins.core.mappers.rest.factory.FactoryBranchGroupRestDTOMapper;
import org.twins.core.mappers.rest.factory.FactoryBranchSearchDTOReverseMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.factory.FactoryBranchSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.FACTORY)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACTORY_BRANCH_MANAGE, Permissions.FACTORY_BRANCH_VIEW})
public class FactoryBranchGroupController extends ApiController {
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final FactoryBranchSearchDTOReverseMapper factoryBranchSearchDTOReverseMapper;
    private final FactoryBranchGroupRestDTOMapper factoryBranchGroupRestDTOMapper;
    private final FactoryBranchSearchService factoryBranchSearchService;

    @ParametersApiUserHeaders
    @Operation(operationId = "factoryBranchGroupV1", summary = "Count factory branches by group fields")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Factory branch count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FactoryBranchGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/factory_branch/group/v1")
    public ResponseEntity<?> factoryBranchGroupV1(
            @MapperContextBinding(roots = FactoryBranchGroupRestDTOMapper.class, response = FactoryBranchGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid FactoryBranchGroupRqDTOv1 request) {
        FactoryBranchGroupRsDTOv1 rs = new FactoryBranchGroupRsDTOv1();
        try {
            PaginationResult<GroupResult<TwinFactoryBranchEntity, FactoryBranchGroupField>> result = factoryBranchSearchService
                    .groupByFields(factoryBranchSearchDTOReverseMapper.convert(request.getSearch()), request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(factoryBranchGroupRestDTOMapper.convertCollection(result.getList(), mapperContext))
                    .setPagination(paginationMapper.convert(result))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
