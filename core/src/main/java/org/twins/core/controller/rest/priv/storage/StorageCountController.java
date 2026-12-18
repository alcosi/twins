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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.storage.StorageCountRqDTOv1;
import org.twins.core.dto.rest.storage.StorageCountRsDTOv1;
import org.twins.core.mappers.rest.storage.StorageSearchRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.storage.StorageSearchService;

@Tag(name = ApiTag.STORAGE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.STORAGE_MANAGE, Permissions.STORAGE_VIEW})
public class StorageCountController extends ApiController {
    private final StorageSearchService storageSearchService;
    private final StorageSearchRestDTOReverseMapper storageSearchRestDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "storageCountV1", summary = "Total storages count by search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Storages count", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = StorageCountRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/storage/count/v1")
    public ResponseEntity<?> storageCountV1(
            @RequestBody @Valid StorageCountRqDTOv1 request) {
        StorageCountRsDTOv1 rs = new StorageCountRsDTOv1();
        try {
            rs.setCount(storageSearchService.count(storageSearchRestDTOReverseMapper.convert(request.getSearch())));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
