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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.domain.user.UserSearchConfigCreate;
import org.twins.core.dto.rest.user.UserSearchConfigCreateRqDTOv1;
import org.twins.core.dto.rest.user.UserSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.user.UserSearchConfigCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.user.UserSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.user.UserSearchConfigService;

import java.util.List;

@Tag(name = ApiTag.USER)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.USER_SEARCH_CONFIG_CREATE)
public class UserSearchConfigCreateController extends ApiController {
    private final UserSearchConfigService userSearchConfigService;
    private final UserSearchConfigRestDTOMapper userSearchConfigRestDTOMapper;
    private final UserSearchConfigCreateRestDTOReverseMapper userSearchConfigCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "userSearchConfigCreateV1", summary = "User configured search batch create",
            description = "Creates one or more configured searches in the DomainId domain, each with its "
                    + "sorter featurer. All featurers are validated before any row is written. "
                    + "Predicates are managed via the dedicated predicate API.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Created configured searches", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = UserSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/user_search/v1", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> userSearchConfigCreateV1(
            @MapperContextBinding(roots = UserSearchConfigRestDTOMapper.class, response = UserSearchConfigListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid UserSearchConfigCreateRqDTOv1 request) {
        UserSearchConfigListRsDTOv1 rs = new UserSearchConfigListRsDTOv1();
        try {
            List<UserSearchConfigCreate> createList = userSearchConfigCreateRestDTOReverseMapper.convertCollection(request.getSearches());
            List<UserSearchEntity> created = userSearchConfigService.createSearchConfigs(createList);
            rs
                    .setSearches(userSearchConfigRestDTOMapper.convertCollection(created, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
