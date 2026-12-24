package org.twins.core.controller.rest.priv.worklog;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Collection;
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
import org.twins.core.domain.searchconfig.WorklogSearchConfigDuplicate;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigDuplicateRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogSearchConfigListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.worklog.WorklogSearchConfigDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.worklog.WorklogSearchConfigRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchConfigDuplicateService;

@Tag(name = ApiTag.WORKLOG_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.WORKLOG_SEARCH_CONFIG_CREATE)
public class WorklogSearchConfigDuplicateController extends ApiController {
    private final WorklogSearchConfigDuplicateService worklogSearchConfigDuplicateService;
    private final WorklogSearchConfigRestDTOMapper worklogSearchConfigRestDTOMapper;
    private final WorklogSearchConfigDuplicateRestDTOReverseMapper worklogSearchConfigDuplicateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchConfigDuplicateV1", summary = "Duplicates worklog search configs")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog search configs copy result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog_search_config/duplicate/v1")
    public ResponseEntity<?> worklogSearchConfigDuplicateV1(
            @MapperContextBinding(roots = WorklogSearchConfigRestDTOMapper.class, response = WorklogSearchConfigListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid WorklogSearchConfigDuplicateRqDTOv1 request) {
        WorklogSearchConfigListRsDTOv1 rs = new WorklogSearchConfigListRsDTOv1();
        try {
            List<WorklogSearchConfigDuplicate> duplicates = worklogSearchConfigDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates());
            Collection<WorklogSearchEntity> duplicated = worklogSearchConfigDuplicateService.duplicate(duplicates);
            rs
                    .setWorklogSearchConfigs(worklogSearchConfigRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
