package org.twins.core.controller.rest.priv.worklog;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.dto.rest.worklog.WorklogListRsDTOv1;
import org.twins.core.dto.rest.worklog.WorklogUpdateRqDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.worklog.WorklogRestDTOMapper;
import org.twins.core.mappers.rest.worklog.WorklogUpdateRestDTOReverseMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogService;

import java.util.List;

@Tag(name = ApiTag.WORKLOG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.WORKLOG_UPDATE)
public class WorklogUpdateController extends ApiController {
    private final WorklogService worklogService;
    private final WorklogRestDTOMapper worklogRestDTOMapper;
    private final WorklogUpdateRestDTOReverseMapper worklogUpdateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogUpdateV1", summary = "Update worklog entries (batch). EDIT is checked per entry: authors edit own entries unless restricted per twin class, alien edits need the configured worklog_action permission/validator. Reassigning to another user requires WORKLOG_MANAGE or the WORKLOG_ADD_ALIEN twin action")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Updated worklog entries", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PutMapping(value = "/private/worklog/v1")
    public ResponseEntity<?> worklogUpdateV1(
            @MapperContextBinding(roots = WorklogRestDTOMapper.class, response = WorklogListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid WorklogUpdateRqDTOv1 request) {
        WorklogListRsDTOv1 rs = new WorklogListRsDTOv1();
        try {
            List<WorklogEntity> worklogs = worklogUpdateRestDTOReverseMapper.convertCollection(request.getWorklogs());
            List<WorklogEntity> updated = worklogService.updateWorklogs(worklogs);
            rs
                    .setWorklogs(worklogRestDTOMapper.convertCollection(updated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
