package org.twins.core.controller.rest.priv.domain;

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
import org.twins.core.dto.rest.domain.DomainBusinessAccountUserGroupRqDTOv1;
import org.twins.core.dto.rest.domain.DomainBusinessAccountUserGroupRsDTOv1;
import org.twins.core.mappers.rest.domain.DomainBusinessAccountUserGroupRestDTOMapper;
import org.twins.core.mappers.rest.domain.DomainBusinessAccountUserSearchDTOReverseMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.domain.DomainBusinessAccountUserSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DOMAIN)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DOMAIN_USER_MANAGE, Permissions.DOMAIN_USER_VIEW})
public class DomainBusinessAccountUserGroupController extends ApiController {
    private final DomainBusinessAccountUserSearchService domainBusinessAccountUserSearchService;
    private final DomainBusinessAccountUserSearchDTOReverseMapper domainBusinessAccountUserSearchDTOReverseMapper;
    private final DomainBusinessAccountUserGroupRestDTOMapper domainBusinessAccountUserGroupRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "domainBusinessAccountUserGroupV1", summary = "Return count of domain business account users grouped by specified fields")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DomainBusinessAccountUserGroupRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/domain/business_account_user/group/v1")
    public ResponseEntity<?> domainBusinessAccountUserGroupV1(
            @MapperContextBinding(roots = DomainBusinessAccountUserGroupRestDTOMapper.class, response = DomainBusinessAccountUserGroupRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid DomainBusinessAccountUserGroupRqDTOv1 request) {
        DomainBusinessAccountUserGroupRsDTOv1 rs = new DomainBusinessAccountUserGroupRsDTOv1();
        try {
            var results =
                    domainBusinessAccountUserSearchService.groupByFields(domainBusinessAccountUserSearchDTOReverseMapper
                            .convert(request.getSearch(), mapperContext), request.getGroupFields(), request.getSort(), request.getSortDirection(), pagination);
            rs
                    .setGroups(domainBusinessAccountUserGroupRestDTOMapper.convertCollection(results.getList(), mapperContext))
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
