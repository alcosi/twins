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
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.permission.Permissions;
import org.twins.face.domain.widget.wt006.FaceWT006Config;
import org.twins.face.dto.rest.widget.wt006.FaceConfigWT006ViewRsDTOv1;
import org.twins.face.dto.rest.widget.wt006.FaceConfigWT006ViewRsDTOv2;
import org.twins.face.mappers.rest.widget.wt006.FaceConfigWT006Mapper;
import org.twins.face.mappers.rest.widget.wt006.FaceConfigWT006v2Mapper;
import org.twins.face.service.widget.FaceWT006Service;

import java.util.UUID;

@Tag(description = "Get WT006 config by id", name = ApiTag.FACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACE_MANAGE, Permissions.FACE_VIEW})
public class FaceWT006Controller extends ApiController {
    private final FaceWT006Service faceWT006Service;
    private final FaceConfigWT006Mapper faceConfigWT006Mapper;
    private final FaceConfigWT006v2Mapper faceConfigWT006v2Mapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @Deprecated
    @ParametersApiUserHeaders
    @Operation(operationId = "faceWT006ViewV1", summary = "Returns WT006 widget config: twins single field view/edit widget")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "WT006 face config", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FaceConfigWT006ViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/face/wt006/{faceId}/v1")
    public ResponseEntity<?> faceWT006ViewV1(
            // the config is rendered the same way on every request: the face detail mode is not accepted here
            @MapperContextBinding(roots = FaceConfigWT006Mapper.class, response = FaceConfigWT006ViewRsDTOv1.class, block = FaceMode.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.FACE_ID) @PathVariable UUID faceId,
            @RequestParam UUID twinId) {
        FaceConfigWT006ViewRsDTOv1 rs = new FaceConfigWT006ViewRsDTOv1();
        try {
            FaceWT006Config config = faceWT006Service.getConfig(faceId, twinId);
            rs
                    .setWidget(faceConfigWT006Mapper.convert(config, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "faceWT006ViewV2", summary = "Returns WT006 widget config: twins multi field view/edit widget")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "WT006 face config", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FaceConfigWT006ViewRsDTOv2.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/face/wt006/{faceId}/v2")
    public ResponseEntity<?> faceWT006ViewV2(
            // the config is rendered the same way on every request: the face detail mode is not accepted here
            @MapperContextBinding(roots = FaceConfigWT006v2Mapper.class, response = FaceConfigWT006ViewRsDTOv2.class, block = FaceMode.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.FACE_ID) @PathVariable UUID faceId,
            @RequestParam UUID twinId) {
        FaceConfigWT006ViewRsDTOv2 rs = new FaceConfigWT006ViewRsDTOv2();
        try {
            FaceWT006Config config = faceWT006Service.getConfig(faceId, twinId);
            rs
                    .setWidget(faceConfigWT006v2Mapper.convert(config, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

}
