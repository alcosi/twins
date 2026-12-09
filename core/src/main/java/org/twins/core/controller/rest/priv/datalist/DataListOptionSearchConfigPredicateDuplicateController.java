package org.twins.core.controller.rest.priv.datalist;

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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateDuplicateRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateListRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigPredicateDuplicateRestDTOReverseMapper;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigPredicateRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.service.datalist.DataListOptionSearchPredicateService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_CREATE)
public class DataListOptionSearchConfigPredicateDuplicateController extends ApiController {
    private final DataListOptionSearchPredicateService dataListOptionSearchPredicateService;
    private final DataListOptionSearchConfigPredicateDuplicateRestDTOReverseMapper dataListOptionSearchConfigPredicateDuplicateRestDTOReverseMapper;
    private final DataListOptionSearchConfigPredicateRestDTOMapper dataListOptionSearchConfigPredicateRestDTOMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchConfigPredicateDuplicateV1", summary = "Duplicates configured search predicates",
            description = "Copies each predicate with a new id. A null targetSearchId copies within the "
                    + "original search. System searches (domain_id is null) are read-only targets — duplicate "
                    + "the search into your domain first.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Duplicated predicates", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionSearchConfigPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option_search/predicate/duplicate/v1")
    public ResponseEntity<?> dataListOptionSearchConfigPredicateDuplicateV1(
            @MapperContextBinding(roots = DataListOptionSearchConfigPredicateRestDTOMapper.class, response = DataListOptionSearchConfigPredicateListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @Valid @RequestBody DataListOptionSearchConfigPredicateDuplicateRqDTOv1 request) {
        DataListOptionSearchConfigPredicateListRsDTOv1 rs = new DataListOptionSearchConfigPredicateListRsDTOv1();
        try {
            var duplicates = dataListOptionSearchConfigPredicateDuplicateRestDTOReverseMapper.convertCollection(request.getDuplicates(), mapperContext);
            var duplicated = dataListOptionSearchPredicateService.duplicatePredicates(duplicates);
            rs.setPredicates(dataListOptionSearchConfigPredicateRestDTOMapper.convertCollection(duplicated, mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
