package org.twins.core.controller.rest.priv.storage;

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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.resource.StorageEntity;
import org.twins.core.dto.rest.storage.StorageListRsDTOv1;
import org.twins.core.dto.rest.storage.StorageUpdateRqDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.storage.StorageRestDTOMapper;
import org.twins.core.mappers.rest.storage.StorageUpdateRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.storage.StorageService;

import java.util.Collection;

@Tag(name = ApiTag.STORAGE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.STORAGE_UPDATE)
public class StorageUpdateController extends ApiController {
    private final StorageService storageService;
    private final StorageRestDTOMapper storageRestDTOMapper;
    private final StorageUpdateRestDTOReverseMapper storageUpdateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "storageUpdateV1", summary = "Storage batch update",
            description = "Updates editable storage attributes: description and storager params. "
                    + "Null or empty fields keep the current values. A non-empty params map replaces all "
                    + "non-secret params; secret (encrypted) params absent from the map keep their current "
                    + "values, and the merged params are validated (400 on missing required params). "
                    + "The storager featurer is immutable — a featurer change means a new storage.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Updated storages", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = StorageListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PutMapping(value = "/private/storage/v1", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> storageUpdateV1(
            @MapperContextBinding(roots = StorageRestDTOMapper.class, response = StorageListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid StorageUpdateRqDTOv1 request) {
        StorageListRsDTOv1 rs = new StorageListRsDTOv1();
        try {
            Collection<StorageEntity> storages = storageService.updateStorages(storageUpdateRestDTOReverseMapper.convertCollection(request.getStorages()));
            rs
                    .setStorages(storageRestDTOMapper.convertCollection(storages, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
