package org.twins.core.controller.rest.priv.worklog;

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
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateViewRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.worklog.WorklogSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchPredicateService;

@Tag(name = ApiTag.WORKLOG_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.WORKLOG_SEARCH_CONFIG_MANAGE, Permissions.WORKLOG_SEARCH_CONFIG_VIEW})
public class WorklogSearchPredicateViewController extends ApiController {
    private final WorklogSearchPredicateService worklogSearchPredicateService;
    private final WorklogSearchPredicateRestDTOMapper worklogSearchPredicateRestDTOMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchPredicateViewV1", summary = "Worklog search predicate by id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog search predicate data", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogSearchPredicateViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/worklog_search_predicate/{worklogSearchPredicateId}/v1")
    public ResponseEntity<?> worklogSearchPredicateViewV1(
            @MapperContextBinding(roots = WorklogSearchPredicateRestDTOMapper.class, response = WorklogSearchPredicateViewRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.UUID_ID) @PathVariable UUID worklogSearchPredicateId) {
        WorklogSearchPredicateViewRsDTOv1 rs = new WorklogSearchPredicateViewRsDTOv1();
        try {
            WorklogSearchPredicateEntity entity = worklogSearchPredicateService.findEntitySafe(worklogSearchPredicateId);
            rs
                    .setWorklogSearchPredicate(worklogSearchPredicateRestDTOMapper.convert(entity, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
