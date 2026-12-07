package org.twins.core.controller.rest.priv.twinclass;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.file.FileData;
import org.cambium.common.util.MultipartFileUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.twins.core.controller.rest.ApiController;
import org.twins.core.controller.rest.ApiTag;
import org.twins.core.controller.rest.annotation.Loggable;
import org.twins.core.controller.rest.annotation.MapperContextBinding;
import org.twins.core.controller.rest.annotation.ParametersApiUserHeaders;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.domain.twinclass.TwinClassCreate;
import org.twins.core.dto.rest.Response;
import org.twins.core.dto.rest.twinclass.*;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassCreateRestDTOReverseMapperV2;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclass.TwinClassService;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Tag(description = "", name = ApiTag.TWIN_CLASS)
@RestController
@CrossOrigin(origins = "*", maxAge = 3600)
@RequiredArgsConstructor
@ProtectedBy(Permissions.TWIN_CLASS_CREATE)
public class TwinClassCreateController extends ApiController {
    private final TwinClassService twinClassService;
    private final TwinClassRestDTOMapper twinClassRestDTOMapper;
    private final TwinClassCreateRestDTOReverseMapper twinClassCreateRestDTOReverseMapper;
    private final TwinClassCreateRestDTOReverseMapperV2 twinClassCreateRestDTOReverseMapperV2;
    private final RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @Deprecated
    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassCreateV1", summary = "Create new twin class")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin class data", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassCreateRsDTOv1.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class/v1")
    public ResponseEntity<?> twinClassCreateV1(
            @MapperContextBinding(roots = TwinClassRestDTOMapper.class, response = TwinClassCreateRsDTOv1.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinClassCreateRqDTOv1 request) {
        TwinClassCreateRsDTOv1 rs = new TwinClassCreateRsDTOv1();
        try {
            TwinClassEntity twinClassEntity = twinClassService.createInDomainClass(twinClassCreateRestDTOReverseMapper.convert(request));
            rs
                    .setTwinClass(twinClassRestDTOMapper.convert(twinClassEntity, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassCreateV2", summary = "Create twin classes batch")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin classes created successfully", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassCreateRsDTOv2.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class/v2")
    public ResponseEntity<?> twinClassCreateV2(
            @MapperContextBinding(roots = TwinClassRestDTOMapper.class, response = TwinClassCreateRsDTOv2.class) @Schema(hidden = true) MapperContext mapperContext,
            @RequestBody @Valid TwinClassCreateRqDTOv2 request) {
        return processBatch(request, mapperContext, Collections.emptyMap());
    }

    @ParametersApiUserHeaders
    @Operation(operationId = "twinClassCreateV2Multipart", summary = "Create twin classes batch with icons. Each item can reference its own files via iconLightLink/iconDarkLink (multipart://<part_name>); " +
            "iconLight/iconDark parts without an item link are applied to all classes in the batch")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Twin classes created successfully", content = {
                    @Content(mediaType = "application/json", schema =
                    @Schema(implementation = TwinClassCreateRsDTOv2.class))}),
            @ApiResponse(responseCode = "401", description = "Access is denied")})
    @PostMapping(value = "/private/twin_class/v2", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Loggable(value = false, rqBodyThreshold = 0)
    public ResponseEntity<?> twinClassCreateV2Multipart(
            @MapperContextBinding(roots = TwinClassRestDTOMapper.class, response = TwinClassCreateRsDTOv2.class)
            @Schema(hidden = true) MapperContext mapperContext,
            @Schema(hidden = true) MultipartHttpServletRequest request,
            @Schema(implementation = TwinClassCreateRqDTOv2.class, requiredMode = Schema.RequiredMode.REQUIRED, description = "request json")
            @RequestPart("request") byte[] requestBytes) {
        Map<String, MultipartFile> filesMap = MultipartFileUtils.collectFiles(request);
        TwinClassCreateRqDTOv2 rq = mapRequest(requestBytes, TwinClassCreateRqDTOv2.class);
        return processBatch(rq, mapperContext, filesMap);
    }

    protected ResponseEntity<? extends Response> processBatch(TwinClassCreateRqDTOv2 request, MapperContext mapperContext, Map<String, MultipartFile> filesMap) {
        TwinClassCreateRsDTOv2 rs = new TwinClassCreateRsDTOv2();
        try {
            FileData sharedIconLight = MultipartFileUtils.convert(filesMap.get("iconLight"));
            FileData sharedIconDark = MultipartFileUtils.convert(filesMap.get("iconDark"));
            List<TwinClassCreate> twinClassCreates = twinClassCreateRestDTOReverseMapperV2.convertCollection(request.getTwinClassCreates());
            for (int i = 0; i < twinClassCreates.size(); i++) {
                TwinClassCreateDTOv1 twinClassCreateDTO = request.getTwinClassCreates().get(i);
                FileData iconLight = MultipartFileUtils.resolveMultipartFile(twinClassCreateDTO.getIconLightLink(), filesMap);
                twinClassCreates.get(i).setIconLight(iconLight != null ? iconLight : sharedIconLight);
                FileData iconDark = MultipartFileUtils.resolveMultipartFile(twinClassCreateDTO.getIconDarkLink(), filesMap);
                twinClassCreates.get(i).setIconDark(iconDark != null ? iconDark : sharedIconDark);
            }
            List<TwinClassEntity> twinClassEntityList = twinClassService.createInDomainClass(twinClassCreates);
            rs
                    .setTwinClassList(twinClassRestDTOMapper.convertCollection(twinClassEntityList, mapperContext))
                    .setRelatedObjects(relatedObjectsRestDTOMapper.convert(mapperContext));
        } catch (ServiceException se) {
            return createErrorRs(se, rs);
        } catch (Exception e) {
            return createErrorRs(e, rs);
        }
        return new ResponseEntity<>(rs, HttpStatus.OK);
    }
}
