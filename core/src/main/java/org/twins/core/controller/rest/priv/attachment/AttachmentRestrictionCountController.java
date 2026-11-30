package org.twins.core.controller.rest.priv.attachment;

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
import org.twins.core.dto.rest.attachment.AttachmentRestrictionCountRqDTOv1;
import org.twins.core.dto.rest.attachment.AttachmentRestrictionCountRsDTOv1;
import org.twins.core.mappers.rest.attachment.AttachmentRestrictionSearchDTOReverseMapper;
import org.twins.core.service.attachment.AttachmentRestrictionSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.ATTACHMENT)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.ATTACHMENT_RESTRICTION_MANAGE, Permissions.ATTACHMENT_RESTRICTION_VIEW})
public class AttachmentRestrictionCountController extends ApiController {
    private final AttachmentRestrictionSearchService attachmentRestrictionSearchService;
    private final AttachmentRestrictionSearchDTOReverseMapper attachmentRestrictionSearchDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "attachmentRestrictionCountV1", summary = "Total attachment restrictions count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Attachment restrictions count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = AttachmentRestrictionCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/attachment_restriction/count/v1")
    public ResponseEntity<?> attachmentRestrictionCountV1(
            @RequestBody @Valid AttachmentRestrictionCountRqDTOv1 request) {
        AttachmentRestrictionCountRsDTOv1 rs = new AttachmentRestrictionCountRsDTOv1();
        try {
            rs.setCount(attachmentRestrictionSearchService.count(attachmentRestrictionSearchDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
