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
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.domain.datalist.DataListOptionSearchPredicateCreate;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateCreateRqDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigPredicateListRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigPredicateCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigPredicateRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.service.datalist.DataListOptionSearchPredicateService;
import org.twins.core.service.permission.Permissions;

import java.util.List;

@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_CREATE)
public class DataListOptionSearchConfigPredicateCreateController extends ApiController {
    private final DataListOptionSearchPredicateService dataListOptionSearchPredicateService;
    private final DataListOptionSearchConfigPredicateRestDTOMapper dataListOptionSearchConfigPredicateRestDTOMapper;
    private final DataListOptionSearchConfigPredicateCreateRestDTOReverseMapper dataListOptionSearchConfigPredicateCreateRestDTOReverseMapper;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchConfigPredicateCreateV1", summary = "Data list option configured search predicate batch create",
            description = "Adds predicates (finder featurers) to existing configured searches. All featurers are "
                    + "validated before any row is written. System searches (domain_id is null) are read-only — "
                    + "duplicate one into your domain first.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Created predicates", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionSearchConfigPredicateListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/data_list_option_search/predicate/v1", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> dataListOptionSearchConfigPredicateCreateV1(
            @MapperContextBinding(roots = DataListOptionSearchConfigPredicateRestDTOMapper.class, response = DataListOptionSearchConfigPredicateListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid DataListOptionSearchConfigPredicateCreateRqDTOv1 request) {
        DataListOptionSearchConfigPredicateListRsDTOv1 rs = new DataListOptionSearchConfigPredicateListRsDTOv1();
        try {
            List<DataListOptionSearchPredicateCreate> createList = dataListOptionSearchConfigPredicateCreateRestDTOReverseMapper.convertCollection(request.getPredicates());
            List<DataListOptionSearchPredicateEntity> created = dataListOptionSearchPredicateService.createPredicates(createList);
            rs.setPredicates(dataListOptionSearchConfigPredicateRestDTOMapper.convertCollection(created, mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
