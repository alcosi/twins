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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.resource.StorageEntity;
import org.twins.core.domain.resource.StorageCreate;
import org.twins.core.dto.rest.storage.StorageCreateRqDTOv1;
import org.twins.core.dto.rest.storage.StorageListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.storage.StorageCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.storage.StorageRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.storage.StorageService;

import java.util.List;

@Tag(name = ApiTag.STORAGE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.STORAGE_CREATE)
public class StorageCreateController extends ApiController {
    private final StorageService storageService;
    private final StorageRestDTOMapper storageRestDTOMapper;
    private final StorageCreateRestDTOReverseMapper storageCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "storageCreateV1", summary = "Storage batch create",
            description = "Creates one or more storages of the DomainId domain. Each item picks a storager "
                    + "featurer and its params; the featurer type is validated before any row is written.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Created storages", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = StorageListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/storage/v1", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> storageCreateV1(
            @MapperContextBinding(roots = StorageRestDTOMapper.class, response = StorageListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid StorageCreateRqDTOv1 request) {
        StorageListRsDTOv1 rs = new StorageListRsDTOv1();
        try {
            List<StorageCreate> createList = storageCreateRestDTOReverseMapper.convertCollection(request.getStorages());
            List<StorageEntity> created = storageService.createStorages(createList);
            rs
                    .setStorages(storageRestDTOMapper.convertCollection(created, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
