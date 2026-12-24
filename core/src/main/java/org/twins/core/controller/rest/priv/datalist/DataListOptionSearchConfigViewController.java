package org.twins.core.controller.rest.priv.datalist;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import lombok.Data;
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
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.datalist.DataListOptionSearchConfigViewRsDTOv1;
import org.twins.core.mappers.rest.datalist.DataListOptionSearchConfigRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.service.datalist.DataListOptionSearchConfigService;
import org.twins.core.service.permission.Permissions;

@Tag(name = ApiTag.DATA_LIST_OPTION_SEARCH_CONFIG)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy({Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_MANAGE, Permissions.DATA_LIST_OPTION_SEARCH_CONFIG_VIEW})
public class DataListOptionSearchConfigViewController extends ApiController {
    private final DataListOptionSearchConfigService dataListOptionSearchConfigService;
    private final DataListOptionSearchConfigRestDTOMapper dataListOptionSearchConfigRestDTOMapper;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOConverter;

    @ParametersApiUserHeaders
    @Operation(operationId = "dataListOptionSearchConfigViewV1", summary = "Data list option search config by id")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Data list option search config data", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = DataListOptionSearchConfigViewRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @GetMapping(value = "/private/data_list_option_search_config/{dataListOptionSearchConfigId}/v1")
    public ResponseEntity<?> dataListOptionSearchConfigViewV1(
            @MapperContextBinding(roots = DataListOptionSearchConfigRestDTOMapper.class, response = DataListOptionSearchConfigViewRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @Parameter(example = DTOExamples.UUID_ID) @PathVariable UUID dataListOptionSearchConfigId) {
        DataListOptionSearchConfigViewRsDTOv1 rs = new DataListOptionSearchConfigViewRsDTOv1();
        try {
            DataListOptionSearchEntity entity = dataListOptionSearchConfigService.findEntitySafe(dataListOptionSearchConfigId);
            rs
                    .setDataListOptionSearchConfig(dataListOptionSearchConfigRestDTOMapper.convert(entity, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOConverter.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
