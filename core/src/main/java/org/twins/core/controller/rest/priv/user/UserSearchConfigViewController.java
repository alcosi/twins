package org.twins.core.controller.rest.priv.user;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.user.UserSearchConfigViewRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.user.UserSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.user.UserSearchConfigService;

@Tag(name = ApiTag.USER_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.USER_SEARCH_CONFIG_MANAGE, Permissions.USER_SEARCH_CONFIG_VIEW})
public class UserSearchConfigViewController extends ApiController {
    private final UserSearchConfigService userSearchConfigService;
    private final UserSearchConfigRestDTOMapper userSearchConfigRestDTOMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "userSearchConfigViewV1", summary = "User search config by id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "User search config data", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserSearchConfigViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/user_search_config/{userSearchConfigId}/v1")
    public ResponseEntity<?> userSearchConfigViewV1(
            @MapperContextBinding(roots = UserSearchConfigRestDTOMapper.class, response = UserSearchConfigViewRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.UUID_ID) @PathVariable UUID userSearchConfigId) {
        UserSearchConfigViewRsDTOv1 rs = new UserSearchConfigViewRsDTOv1();
        try {
            UserSearchEntity entity = userSearchConfigService.findEntitySafe(userSearchConfigId);
            rs
                    .setUserSearchConfig(userSearchConfigRestDTOMapper.convert(entity, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
