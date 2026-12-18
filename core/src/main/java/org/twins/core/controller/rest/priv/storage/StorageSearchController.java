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
import org.cambium.common.pagination.PaginationResult;
import org.cambium.common.pagination.SimplePagination;
import org.springframework.http.HttpStatus;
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
import org.twins.core.controller.rest.annotation.SimplePaginationParams;
import org.twins.core.dao.resource.StorageEntity;
import org.twins.core.dto.rest.storage.StorageSearchRqDTOv1;
import org.twins.core.dto.rest.storage.StorageSearchRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.pagination.PaginationMapper;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.storage.StorageRestDTOMapper;
import org.twins.core.mappers.rest.storage.StorageSearchRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.storage.StorageSearchService;

/**
 * Lists storages of the caller's domain (DomainId header, standard ApiUser flow) — backs the
 * storage picker inputs. Guarded by STORAGE_MANAGE or STORAGE_VIEW; encrypted storager params
 * (credentials) are never exposed (see StorageRestDTOMapper).
 */
@Tag(name = ApiTag.STORAGE)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.STORAGE_MANAGE, Permissions.STORAGE_VIEW})
public class StorageSearchController extends ApiController {
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;
    private final PaginationMapper paginationMapper;
    private final StorageSearchService storageSearchService;
    private final StorageSearchRestDTOReverseMapper storageSearchRestDTOReverseMapper;
    private final StorageRestDTOMapper storageRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "storageSearchV1", summary = "Domain storages search")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Domain storages", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = StorageSearchRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/storage/search/v1")
    public ResponseEntity<?> storageSearchV1(
            @MapperContextBinding(roots = StorageRestDTOMapper.class, response = StorageSearchRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @SimplePaginationParams SimplePagination pagination,
            @RequestBody @Valid StorageSearchRqDTOv1 request) {
        StorageSearchRsDTOv1 rs = new StorageSearchRsDTOv1();
        try {
            PaginationResult<StorageEntity> storagesList = storageSearchService
                    .search(storageSearchRestDTOReverseMapper.convert(request.getSearch(), mapperContext), pagination, request.getSortField(), request.getSortDirection());
            rs
                    .setPagination(paginationMapper.convert(storagesList))
                    .setStorages(storageRestDTOMapper.convertCollection(storagesList.getList(), mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
