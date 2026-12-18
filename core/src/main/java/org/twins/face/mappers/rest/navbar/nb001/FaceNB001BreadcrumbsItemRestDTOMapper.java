package org.twins.face.mappers.rest.navbar.nb001;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.featurer.FeaturerService;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.featurer.stringifier.Stringifier;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinRestDTOMapperV2;
import org.twins.core.mappers.rest.twinpointer.TwinPointerRestDTOMapper;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceTwinPointerService;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.navbar.nb001.FaceNB001BreadcrumbsItemEntity;
import org.twins.face.dto.rest.navbar.nb001.FaceNB001BreadcrumbsItemDTOv1;
import org.twins.face.service.navbar.FaceNB001BreadcrumbsItemService;

import java.util.Collection;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class FaceNB001BreadcrumbsItemRestDTOMapper extends RestSimpleDTOMapper<FaceNB001BreadcrumbsItemEntity, FaceNB001BreadcrumbsItemDTOv1> {
    private final ResourceService resourceService;
    private final FaceService faceService;
    private final FaceTwinPointerService faceTwinPointerService;
    private final FaceNB001BreadcrumbsItemService faceNB001BreadcrumbsItemService;
    private final FeaturerService featurerService;
    @MapperModePointerBinding(modes = FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.class)
    private final TwinPointerRestDTOMapper twinPointerRestDTOMapper;
    @MapperModePointerBinding(modes = FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinMode.class)
    private final TwinRestDTOMapperV2 twinRestDTOMapper;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(FaceNB001BreadcrumbsItemEntity src, FaceNB001BreadcrumbsItemDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceNB001BreadcrumbsItemService.loadIconResources(src);
        // Contract: an unresolved breadcrumb pointer yields targetTwinId=null (and i18n label),
        // it must not fail the whole NB001 response (see ai/handoff/nb001-breadcrumbs-fe-migration.md).
        TwinEntity twin = resolveTargetTwinOrNull(src.getTargetTwinPointerId());

        // label priority: the stringifier featurer (twin-derived) wins over the static i18n
        // label; a null stringifier result (or no target twin resolved) falls back to i18n
        String stringifiedLabel = null;
        if (twin != null && src.getStringifierFeaturerId() != null) {
            Stringifier stringifier = featurerService.getFeaturer(src.getStringifierFeaturerId(), Stringifier.class);
            stringifiedLabel = stringifier.stringify(twin, src.getStringifierParams());
        }

        dst
                .setId(src.getId())
                .setOrder(src.getOrder())
                .setTargetTwinId(twin != null ? twin.getId() : null)
                .setLabel(stringifiedLabel != null ? stringifiedLabel : I18nCacheHolder.addId(src.getLabelI18nId()))
                .setIconUrl(resourceService.getResourceUri(src.getIconResource()));
        // the twin DTO carries mainAlias - FE builds the link from it (SHORT by default); the twin is already
        // resolved above for the label, no extra loading
        if (twin != null && mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinMode.HIDE)) {
            twinRestDTOMapper.postpone(twin, mapperContext.forkOnPoint(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinMode.SHORT));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFaceNB001BreadcrumbsId(src.getFaceNB001BreadcrumbsId())
                    .setTargetTwinPointerId(src.getTargetTwinPointerId())
                    .setIconResourceId(src.getIconResourceId())
                    .setLabelI18nId(src.getLabelI18nId())
                    .setStringifierFeaturerId(src.getStringifierFeaturerId())
                    .setStringifierParams(src.getStringifierParams());
            if (mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.HIDE)) {
                faceNB001BreadcrumbsItemService.loadTargetTwinPointers(src);
                twinPointerRestDTOMapper.postpone(src.getTargetTwinPointer(), mapperContext.forkOnPoint(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.SHORT));
            }
            if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
                // icon resources are already loaded above (icon url is mapped in every mode)
                resourceRestDTOMapper.postpone(src.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceNB001BreadcrumbsItemEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceNB001BreadcrumbsItemService.loadIconResources(srcCollection);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(FaceNB001Modes.FaceNB001BreadcrumbsItem2TwinPointerMode.HIDE))
            faceNB001BreadcrumbsItemService.loadTargetTwinPointers(srcCollection);
    }

    private TwinEntity resolveTargetTwinOrNull(UUID targetTwinPointerId) {
        if (faceService.getRequestFacePointers().getCurrentTwin() == null || targetTwinPointerId == null) {
            return null;
        }
        try {
            return faceTwinPointerService.getPointer(targetTwinPointerId);
        } catch (Exception e) {
            log.warn("Breadcrumb pointer[{}] unresolved for current twin: {}", targetTwinPointerId, e.getMessage());
            return null;
        }
    }
}
