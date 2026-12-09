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
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.dto.rest.user.UserSearchConfigListRsDTOv1;
import org.twins.core.dto.rest.user.UserSearchConfigUpdateRqDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.user.UserSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.user.UserSearchConfigUpdateRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.user.UserSearchConfigService;

import java.util.List;

@Tag(name = ApiTag.USER)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.USER_SEARCH_CONFIG_UPDATE)
public class UserSearchConfigUpdateController extends ApiController {
    private final UserSearchConfigService userSearchConfigService;
    private final UserSearchConfigRestDTOMapper userSearchConfigRestDTOMapper;
    private final UserSearchConfigUpdateRestDTOReverseMapper userSearchConfigUpdateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "userSearchConfigUpdateV1", summary = "User configured search batch update",
            description = "Null fields keep the current values. Predicates are managed via the dedicated "
                    + "predicate API. System searches (domain_id is null) are read-only — duplicate one "
                    + "into your domain first.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Updated configured searches", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PutMapping(value = "/private/user_search/v1", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> userSearchConfigUpdateV1(
            @MapperContextBinding(roots = UserSearchConfigRestDTOMapper.class, response = UserSearchConfigListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid UserSearchConfigUpdateRqDTOv1 request) {
        UserSearchConfigListRsDTOv1 rs = new UserSearchConfigListRsDTOv1();
        try {
            List<UserSearchEntity> updated = userSearchConfigService
                    .updateSearchConfigs(userSearchConfigUpdateRestDTOReverseMapper.convertCollection(request.getSearches()));
            rs
                    .setSearches(userSearchConfigRestDTOMapper.convertCollection(updated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
