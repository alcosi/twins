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
import org.twins.face.domain.widget.wt007.FaceWT007Config;
import org.twins.face.dto.rest.widget.wt007.FaceConfigWT007ViewRsDTOv1;
import org.twins.face.mappers.rest.widget.wt007.FaceConfigWT007Mapper;
import org.twins.face.service.widget.FaceWT007Service;

import java.util.UUID;

@Tag(description = "Get WT007 config by id", name = ApiTag.FACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACE_MANAGE, Permissions.FACE_VIEW})
public class FaceWT007Controller extends ApiController {
    private final FaceWT007Service faceWT007Service;
    private final FaceConfigWT007Mapper faceConfigWT007Mapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "faceWT007ViewV1", summary = "Returns WT007 widget config: transitions buttons widget")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "WT007 face config", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FaceConfigWT007ViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/face/wt007/{faceId}/v1")
    public ResponseEntity<?> faceWT007ViewV1(
            // the config is rendered the same way on every request: the face detail mode is not accepted here
            @MapperContextBinding(roots = FaceConfigWT007Mapper.class, response = FaceConfigWT007ViewRsDTOv1.class, block = FaceMode.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.FACE_ID) @PathVariable UUID faceId,
            @RequestParam UUID twinId) {
        FaceConfigWT007ViewRsDTOv1 rs = new FaceConfigWT007ViewRsDTOv1();
        try {
            FaceWT007Config config = faceWT007Service.getConfig(faceId, twinId);
            rs
                    .setWidget(faceConfigWT007Mapper.convert(config, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

}
