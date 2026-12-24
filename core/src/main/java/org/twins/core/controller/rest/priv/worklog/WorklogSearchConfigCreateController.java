package org.twins.core.controller.rest.priv.worklog;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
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
import org.twins.core.dao.worklog.WorklogSearchEntity;
import org.twins.core.domain.searchconfig.WorklogSearchConfigCreate;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigCreateRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.worklog.WorklogSearchConfigCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.worklog.WorklogSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchConfigService;

@Tag(name = ApiTag.WORKLOG_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.WORKLOG_SEARCH_CONFIG_CREATE)
public class WorklogSearchConfigCreateController extends ApiController {
    private final WorklogSearchConfigService worklogSearchConfigService;
    private final WorklogSearchConfigRestDTOMapper worklogSearchConfigRestDTOMapper;
    private final WorklogSearchConfigCreateRestDTOReverseMapper worklogSearchConfigCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchConfigCreateV1", summary = "Worklog search config batch create")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog search config list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog_search_config/v1")
    public ResponseEntity<?> worklogSearchConfigCreateV1(
            @MapperContextBinding(roots = WorklogSearchConfigRestDTOMapper.class, response = WorklogSearchConfigListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid WorklogSearchConfigCreateRqDTOv1 request) {
        WorklogSearchConfigListRsDTOv1 rs = new WorklogSearchConfigListRsDTOv1();
        try {
            List<WorklogSearchConfigCreate> createList = worklogSearchConfigCreateRestDTOReverseMapper.convertCollection(request.getWorklogSearchConfigs());
            List<WorklogSearchEntity> entities = worklogSearchConfigService.createWorklogSearchConfigs(createList);
            rs
                    .setWorklogSearchConfigs(worklogSearchConfigRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
