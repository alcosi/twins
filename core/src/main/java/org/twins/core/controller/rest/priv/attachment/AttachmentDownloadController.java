package org.twins.core.controller.rest.priv.attachment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.Loggable;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.Response;
import org.twins.core.service.attachment.AttachmentService;
import org.twins.core.service.permission.Permissions;

import java.time.Duration;
import java.util.UUID;

@Tag(description = "Download attachment file", name = ApiTag.ATTACHMENT)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.ATTACHMENT_MANAGE, Permissions.ATTACHMENT_VIEW})
@Slf4j
public class AttachmentDownloadController extends ApiController {
    private final AttachmentService attachmentService;
    @Value("${attachment.controller.http-cache-lifetime:7d}")
    Duration httpCacheLifetime;

    @ParametersApiUserHeaders
    @Operation(operationId = "attachmentDownloadV1", summary = "Download attachment file by id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "File", content = {@Content(mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE)}),
            @ApiResponse(responseCode = "401", description = "Access is denied"),
            @ApiResponse(responseCode = "404", description = "File is not exist"),
    })
    @GetMapping(value = "/private/attachment/{attachmentId}/download/v1")
    @Loggable(value = false)
    public ResponseEntity<?> attachmentDownloadV1(
            @Parameter(example = DTOExamples.ATTACHMENT_ID) @PathVariable("attachmentId") UUID attachmentId,
            @Schema(hidden = true) HttpServletResponse serverRs
    ) {
        Long time = System.currentTimeMillis();
        log.info("Started attachment {} download", attachmentId);
        try {
            // attachment is resolved via findEntitySafe: the read is denied unless the current user
            // can read the owner twin (domain / business account / owner isolation)
            var file = attachmentService.getAttachmentFile(attachmentId);
            serverRs.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.maxAge(httpCacheLifetime).cachePrivate().getHeaderValue());
            return ResponseEntity.ok(file);
        } catch (ServiceException se) {
            log.error("Error downloading attachment {}", attachmentId, se);
            return createErrorRs(se, new Response());
        } catch (Exception e) {
            log.error("Error downloading attachment {}", attachmentId, e);
            return createErrorRs(e, new Response());
        } finally {
            log.info("Ended attachment {} download. Took {} ms", attachmentId, System.currentTimeMillis() - time);
        }
    }
}
