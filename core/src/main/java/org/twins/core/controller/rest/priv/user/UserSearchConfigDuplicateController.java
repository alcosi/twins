package org.twins.core.controller.rest.priv.user;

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
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.user.UserSearchConfigDuplicateRqDTOv1;
import org.twins.core.dto.rest.user.UserSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.user.UserSearchConfigDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.user.UserSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.user.UserSearchConfigDuplicateService;

@Tag(name = ApiTag.USER)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.USER_SEARCH_CONFIG_CREATE)
public class UserSearchConfigDuplicateController extends ApiController {
    private final UserSearchConfigDuplicateService userSearchConfigDuplicateService;
    private final UserSearchConfigDuplicateRestDTOReverseMapper userSearchConfigDuplicateRestDTOReverseMapper;
    private final UserSearchConfigRestDTOMapper userSearchConfigRestDTOMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "userSearchConfigDuplicateV1", summary = "Duplicates configured searches",
            description = "Copies each search (with its predicates) into the caller's domain. A missing newName "
                    + "defaults to \"<original name> (copy)\". Duplicating a global search is the way to get an "
                    + "editable copy of a platform-shipped configuration.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Duplicated configured searches", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/user_search/duplicate/v1")
    public ResponseEntity<?> userSearchConfigDuplicateV1(
            @MapperContextBinding(roots = UserSearchConfigRestDTOMapper.class, response = UserSearchConfigListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @Valid @RequestBody UserSearchConfigDuplicateRqDTOv1 request) {
        UserSearchConfigListRsDTOv1 rs = new UserSearchConfigListRsDTOv1();
        try {
            var duplicates = userSearchConfigDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates(), mapperContext);
            var duplicated = userSearchConfigDuplicateService.duplicate(duplicates);
            rs
                    .setSearches(userSearchConfigRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
