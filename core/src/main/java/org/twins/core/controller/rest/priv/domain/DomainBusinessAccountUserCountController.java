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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.domain.DomainBusinessAccountUserCountRqDTOv1;
import org.twins.core.dto.rest.domain.DomainBusinessAccountUserCountRsDTOv1;
import org.twins.core.mappers.rest.domain.DomainBusinessAccountUserSearchDTOReverseMapper;
import org.twins.core.service.domain.DomainBusinessAccountUserSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DOMAIN)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DOMAIN_USER_MANAGE, Permissions.DOMAIN_USER_VIEW})
public class DomainBusinessAccountUserCountController extends ApiController {
    private final DomainBusinessAccountUserSearchService domainBusinessAccountUserSearchService;
    private final DomainBusinessAccountUserSearchDTOReverseMapper domainBusinessAccountUserSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "domainBusinessAccountUserCountV1", summary = "Total domain business account users count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Domain business account users count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DomainBusinessAccountUserCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/domain/business_account_user/count/v1")
    public ResponseEntity<?> domainBusinessAccountUserCountV1(
            @RequestBody @Valid DomainBusinessAccountUserCountRqDTOv1 request) {
        DomainBusinessAccountUserCountRsDTOv1 rs = new DomainBusinessAccountUserCountRsDTOv1();
        try {
            rs.setCount(domainBusinessAccountUserSearchService.count(domainBusinessAccountUserSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
