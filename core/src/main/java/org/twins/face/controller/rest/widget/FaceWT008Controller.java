package org.twins.face.controller.rest.widget;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.permission.Permissions;
import org.twins.face.dao.widget.wt008.FaceWT008Entity;
import org.twins.face.dto.rest.widget.wt008.FaceConfigWT008ViewRsDTOv1;
import org.twins.face.mappers.rest.widget.wt008.FaceConfigWT008Mapper;
import org.twins.face.service.widget.FaceWT008Service;

import java.util.UUID;

@Tag(description = "Get WT008 config by id", name = ApiTag.FACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACE_MANAGE, Permissions.FACE_VIEW})
public class FaceWT008Controller extends ApiController {
    private final FaceWT008Service faceWT008Service;
    private final FaceConfigWT008Mapper faceConfigWT008Mapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "faceWT008ViewV1", summary = "Returns WT008 widget config: twins comments widget")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "WT008 face config", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FaceConfigWT008ViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/face/wt008/{faceId}/v1")
    public ResponseEntity<?> faceWT008ViewV1(
            // the config is rendered the same way on every request: the face detail mode is not accepted here
            @MapperContextBinding(roots = FaceConfigWT008Mapper.class, response = FaceConfigWT008ViewRsDTOv1.class, block = FaceMode.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.FACE_ID) @PathVariable UUID faceId,
            @RequestParam UUID twinId) {
        FaceConfigWT008ViewRsDTOv1 rs = new FaceConfigWT008ViewRsDTOv1();
        try {
            FaceConfigPointed<FaceWT008Entity> faceConfigRootPointed = faceWT008Service.findPointedFace(faceId, twinId);
            rs
                    .setWidget(faceConfigWT008Mapper.convert(faceConfigRootPointed, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
