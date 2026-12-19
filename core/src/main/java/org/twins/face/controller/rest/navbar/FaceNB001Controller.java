package org.twins.face.controller.rest.navbar;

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
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.permission.Permissions;
import org.twins.face.dao.navbar.nb001.FaceNB001Entity;
import org.twins.face.dto.rest.navbar.nb001.FaceNB001ViewRsDTOv1;
import org.twins.face.mappers.rest.navbar.nb001.FaceNB001RestDTOMapper;
import org.twins.face.service.navbar.FaceNB001Service;

import java.util.UUID;

@Tag(description = "Get face by id", name = ApiTag.FACE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.FACE_MANAGE, Permissions.FACE_VIEW})
public class FaceNB001Controller extends ApiController {
    private final FaceNB001Service faceNB001Service;
    private final FaceNB001RestDTOMapper faceNB001RestDTOMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "faceNB001ViewV1", summary = "Returns NB001 navbar config (menu items via showFaceNB001MenuItemCollectionMode); " +
            "when the twinId param is given, the breadcrumbs variant for that twin is also resolved " +
            "(showFaceNB001BreadcrumbsCollectionMode) together with the active menu item")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "NB001 face config", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = FaceNB001ViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/face/nb001/{faceId}/v1")
    public ResponseEntity<?> faceNB001ViewV1(
            @MapperContextBinding(roots = FaceNB001RestDTOMapper.class, response = FaceNB001ViewRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.FACE_ID) @PathVariable UUID faceId,
            @Parameter(description = "current twin: enables breadcrumbs + active menu item resolution (also selects the navbar variant when several are configured)") @RequestParam(required = false) UUID twinId) {
        FaceNB001ViewRsDTOv1 rs = new FaceNB001ViewRsDTOv1();
        try {
            FaceNB001Entity faceNB001Entity = faceNB001Service.findSingleVariant(faceId, twinId);
            rs.setNavbar(faceNB001RestDTOMapper.convert(faceNB001Entity, mapperContext));
            rs.setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
