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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigListRsDTOv1;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigUpdateRqDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigUpdateRestDTOReverseMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.datalist.DataListOptionSearchConfigService;
import org.twins.core.service.permission.Permissions;

import java.util.List;

@Tag(name = ApiTag.DATA_LIST)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_UPDATE)
public class DataListOptionSearchConfigUpdateController extends ApiController {
    private final DataListOptionSearchConfigService dataListOptionSearchConfigService;
    private final DataListOptionSearchConfigRestDTOMapper dataListOptionSearchConfigRestDTOMapper;
    private final DataListOptionSearchConfigUpdateRestDTOReverseMapper dataListOptionSearchConfigUpdateRestDTOReverseMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchConfigUpdateV1", summary = "Data list option configured search batch update",
            description = "Null fields keep the current values. Predicates are managed via the dedicated "
                    + "predicate API. System searches (domain_id is null) are read-only — duplicate one "
                    + "into your domain first.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Updated configured searches", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionSearchConfigListRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PutMapping(value = "/private/data_list_option_search/v1", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> dataListOptionSearchConfigUpdateV1(
            @MapperContextBinding(roots = DataListOptionSearchConfigRestDTOMapper.class, response = DataListOptionSearchConfigListRsDTOv1.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid DataListOptionSearchConfigUpdateRqDTOv1 request) {
        DataListOptionSearchConfigListRsDTOv1 rs = new DataListOptionSearchConfigListRsDTOv1();
        try {
            List<DataListOptionSearchEntity> updated = dataListOptionSearchConfigService
                    .updateSearchConfigs(dataListOptionSearchConfigUpdateRestDTOReverseMapper.convertCollection(request.getSearches()));
            rs
                    .setSearches(dataListOptionSearchConfigRestDTOMapper.convertCollection(updated, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
