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
import org.twins.core.dto.rest.attachment.AttachmentCountRqDTOv1;
import org.twins.core.dto.rest.attachment.AttachmentCountRsDTOv1;
import org.twins.core.mappers.rest.attachment.AttachmentSearchDTOv1ReverseMapper;
import org.twins.core.service.attachment.AttachmentSearchService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.ATTACHMENT)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.ATTACHMENT_MANAGE, Permissions.ATTACHMENT_VIEW})
public class AttachmentCountController extends ApiController {
    private final AttachmentSearchService attachmentSearchService;
    private final AttachmentSearchDTOv1ReverseMapper attachmentSearchDTOv1ReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "attachmentCountV1", summary = "Total attachments count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Attachments count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = AttachmentCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/attachment/count/v1")
    public ResponseEntity<?> attachmentCountV1(
            @RequestBody @Valid AttachmentCountRqDTOv1 request) {
        AttachmentCountRsDTOv1 rs = new AttachmentCountRsDTOv1();
        try {
            rs.setCount(attachmentSearchService.count(attachmentSearchDTOv1ReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
