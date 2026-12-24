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
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateDuplicate;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateDuplicateRqDTOv1;
import org.twins.core.dto.rest.worklog.WorklogSearchPredicateListRsDTOv1;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.worklog.WorklogSearchPredicateDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.worklog.WorklogSearchPredicateRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.worklog.WorklogSearchPredicateDuplicateService;

@Tag(name = ApiTag.WORKLOG_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.WORKLOG_SEARCH_CONFIG_CREATE)
public class WorklogSearchPredicateDuplicateController extends ApiController {
    private final WorklogSearchPredicateDuplicateService worklogSearchPredicateDuplicateService;
    private final WorklogSearchPredicateRestDTOMapper worklogSearchPredicateRestDTOMapper;
    private final WorklogSearchPredicateDuplicateRestDTOReverseMapper worklogSearchPredicateDuplicateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "worklogSearchPredicateDuplicateV1", summary = "Duplicates worklog search predicates")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Worklog search predicates copy result", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = WorklogSearchPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/worklog_search_predicate/duplicate/v1")
    public ResponseEntity<?> worklogSearchPredicateDuplicateV1(
            @MapperContextBinding(roots = WorklogSearchPredicateRestDTOMapper.class, response = WorklogSearchPredicateListRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid WorklogSearchPredicateDuplicateRqDTOv1 request) {
        WorklogSearchPredicateListRsDTOv1 rs = new WorklogSearchPredicateListRsDTOv1();
        try {
            List<WorklogSearchPredicateDuplicate> duplicates = worklogSearchPredicateDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates());
            Collection<WorklogSearchPredicateEntity> duplicated = worklogSearchPredicateDuplicateService.duplicate(duplicates);
            rs
                    .setWorklogSearchPredicates(worklogSearchPredicateRestDTOMapper.convertCollection(duplicated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
