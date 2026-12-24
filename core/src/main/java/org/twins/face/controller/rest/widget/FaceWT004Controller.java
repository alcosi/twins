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
import org.twins.face.dao.widget.wt004.FaceWT004Entity;
import org.twins.face.dto.rest.widget.wt004.FaceConfigWT004ViewRsDTOv1;
import org.twins.face.mappers.rest.widget.wt004.FaceConfigWT004Mapper;
import org.twins.face.service.widget.FaceWT004Service;

import java.util.UUID;

@Tag(description = "Get WT004 config by id", name = ApiTag.FACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACE_MANAGE, Permissions.FACE_VIEW})
public class FaceWT004Controller extends ApiController {
    private final FaceWT004Service faceWT004Service;
    private final FaceConfigWT004Mapper faceConfigWT004Mapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "faceWT004ViewV1", summary = "Returns WT004 widget config: image gallery")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "WT004 face config", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FaceConfigWT004ViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/face/wt004/{faceId}/v1")
    public ResponseEntity<?> faceWT004ViewV1(
            // the config is rendered the same way on every request: the face detail mode is not accepted here
            @MapperContextBinding(roots = FaceConfigWT004Mapper.class, response = FaceConfigWT004ViewRsDTOv1.class, block = FaceMode.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.FACE_ID) @PathVariable UUID faceId,
            @RequestParam UUID twinId) {
        FaceConfigWT004ViewRsDTOv1 rs = new FaceConfigWT004ViewRsDTOv1();
        try {
            FaceConfigPointed<FaceWT004Entity> config = faceWT004Service.findPointedFace(faceId, twinId);
            rs
                    .setWidget(faceConfigWT004Mapper.convert(config, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

}
