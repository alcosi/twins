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
import org.twins.core.dto.rest.domain.DomainBusinessAccountCountRqDTOv1;
import org.twins.core.dto.rest.domain.DomainBusinessAccountCountRsDTOv1;
import org.twins.core.mappers.rest.domain.DomainBusinessAccountSearchRestDTOReverseMapper;
import org.twins.core.service.domain.DomainBusinessAccountSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(description = "", name = ApiTag.DOMAIN)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DOMAIN_BUSINESS_ACCOUNT_MANAGE, Permissions.DOMAIN_BUSINESS_ACCOUNT_VIEW})
public class DomainBusinessAccountCountController extends ApiController {
    private final DomainBusinessAccountSearchService domainBusinessAccountSearchService;
    private final DomainBusinessAccountSearchRestDTOReverseMapper domainBusinessAccountSearchRestDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "domainBusinessAccountCountV1", summary = "Total domain business accounts count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Domain business accounts count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DomainBusinessAccountCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/domain/business_account/count/v1")
    public ResponseEntity<?> domainBusinessAccountCountV1(
            @RequestBody @Valid DomainBusinessAccountCountRqDTOv1 request) {
        DomainBusinessAccountCountRsDTOv1 rs = new DomainBusinessAccountCountRsDTOv1();
        try {
            rs.setCount(domainBusinessAccountSearchService.count(domainBusinessAccountSearchRestDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
