package org.twins.core.controller.rest.priv.featurer;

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
import org.twins.core.dto.rest.featurer.FeaturerGroupRqDTOv1;
import org.twins.core.dto.rest.featurer.FeaturerGroupRsDTOv1;
import org.twins.core.mappers.rest.featurer.FeaturerGroupRestDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerSearchDTOReverseMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.system.FeaturerSearchService;

@Tag(description = "", name = ApiTag.SYSTEM)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FEATURER_MANAGE, Permissions.FEATURER_VIEW})
public class FeaturerGroupController extends ApiController {
    private final FeaturerSearchService featurerSearchService;
    private final FeaturerSearchDTOReverseMapper featurerSearchDTOReverseMapper;
    private final FeaturerGroupRestDTOMapper featurerGroupRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "featurerGroupV1", summary = "Return count of featurers grouped by specified fields")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Featurer count result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FeaturerGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/featurer/group/v1")
    public ResponseEntity<?> featurerGroupV1(
            @MapperContextBinding(roots = FeaturerGroupRestDTOMapper.class, response = FeaturerGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid FeaturerGroupRqDTOv1 request) {
        FeaturerGroupRsDTOv1 rs = new FeaturerGroupRsDTOv1();
        try {
            var results =
                    featurerSearchService.groupByFields(featurerSearchDTOReverseMapper
                            .convert(request.getSearch(), mapperContext), request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(featurerGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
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
