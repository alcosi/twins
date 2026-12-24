package org.twins.core.controller.rest.priv.comment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.comment.CommentSearchPredicateExportSqlRqDTOv1;
import org.twins.core.service.comment.CommentSearchPredicateExportService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.COMMENT_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.COMMENT_SEARCH_CONFIG_MANAGE)
public class CommentSearchPredicateExportSqlController extends ApiController {
    private final CommentSearchPredicateExportService commentSearchPredicateExportService;

    @ParametersApiUserHeaders
    @Operation(operationId = "commentSearchPredicateExportSqlV1", summary = "Exports comment search predicates as SQL INSERT statements")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "SQL file"),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/comment_search_predicate/export/sql/v1", produces = "text/sql;charset=UTF-8")
    public ResponseEntity<byte[]> commentSearchPredicateExportSqlV1(
            @RequestBody @Valid CommentSearchPredicateExportSqlRqDTOv1 request) throws ServiceException {
        String sql = commentSearchPredicateExportService.exportToSql(request.getCommentSearchPredicateIds());
        String filename = "comment_search_predicate_" + System.currentTimeMillis() + ".sql";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDispositionFormData("attachment", filename);
        return new ResponseEntity<>(sql.getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
    }
}
