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
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateCreate;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateCreateRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.worklog.WorklogSearchPredicateCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.worklog.WorklogSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchPredicateService;

@Tag(name = ApiTag.WORKLOG_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.WORKLOG_SEARCH_CONFIG_CREATE)
public class WorklogSearchPredicateCreateController extends ApiController {
    private final WorklogSearchPredicateService worklogSearchPredicateService;
    private final WorklogSearchPredicateRestDTOMapper worklogSearchPredicateRestDTOMapper;
    private final WorklogSearchPredicateCreateRestDTOReverseMapper worklogSearchPredicateCreateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchPredicateCreateV1", summary = "Worklog search predicate batch create")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog search predicate list", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogSearchPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog_search_predicate/v1")
    public ResponseEntity<?> worklogSearchPredicateCreateV1(
            @MapperContextBinding(roots = WorklogSearchPredicateRestDTOMapper.class, response = WorklogSearchPredicateListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid WorklogSearchPredicateCreateRqDTOv1 request) {
        WorklogSearchPredicateListRsDTOv1 rs = new WorklogSearchPredicateListRsDTOv1();
        try {
            List<WorklogSearchPredicateCreate> createList = worklogSearchPredicateCreateRestDTOReverseMapper.convertCollection(request.getWorklogSearchPredicates());
            List<WorklogSearchPredicateEntity> entities = worklogSearchPredicateService.createWorklogSearchPredicates(createList);
            rs
                    .setWorklogSearchPredicates(worklogSearchPredicateRestDTOMapper.convertCollection(entities, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
