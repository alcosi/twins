package org.twins.face.mappers.rest.page.pg002;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.core.service.face.FaceCounterBadgeService;
import org.twins.face.dao.page.pg002.FacePG002TabEntity;
import org.twins.face.dto.rest.page.pg002.FacePG002TabDTOv1;
import org.twins.face.service.page.FacePG002TabService;
import org.twins.face.service.page.FacePG002TabWidgetService;

import java.util.Collection;
import java.util.List;


@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = {FacePG002Modes.FacePG002TabWidgetCollectionMode.class})
public class FacePG002TabRestDTOMapper extends RestSimpleDTOMapper<FacePG002TabEntity, FacePG002TabDTOv1> {
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FacePG002TabWidgetRestDTOMapper facePG002TabWidgetRestDTOMapper;
    protected final FacePG002TabWidgetService facePG002TabWidgetService;
    protected final FacePG002TabService facePG002TabService;
    protected final FaceCounterBadgeService faceCounterBadgeService;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(FacePG002TabEntity src, FacePG002TabDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(FaceMode.SHORT)) { // perhaps we need some separate mode
            case SHORT -> dst
                    .setId(src.getId())
                    .setTitle(I18nCacheHolder.addId(src.getTitleI18nId()));
            case DETAILED, MANAGED -> {
                dst
                        .setId(src.getId())
                        .setStyleClasses(StringUtils.splitToSet(src.getStyleClasses(), " "))
                        .setTitle(I18nCacheHolder.addId(src.getTitleI18nId()))
                        .setOrder(src.getOrder())
                        .setParentFaceTabId(src.getParentFaceTabId())
                        .setCounterTwinSearchId(src.getCounterTwinSearchId())
                        .setCounterAggregate(Boolean.TRUE.equals(src.getCounterAggregate()));
                facePG002TabService.loadChildren(src);
                faceCounterBadgeService.loadCounters(src);
                // endless looping is impossible: parent cycles are rejected by the face_pg002_tab hierarchy tree triggers
                List<FacePG002TabDTOv1> children = src.getChildren() == null ? null
                        : convertCollection(facePG002TabService.filterVariantsSorted(src.getChildren()), mapperContext);
                faceCounterBadgeService.aggregateCounter(src); // after children counters are filled
                dst.setChildren(children)
                        .setCounter(src.getCounter() != null && src.getCounter() > 0 ? src.getCounter() : null);
            }
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFacePG002Id(src.getFacePG002Id())
                    .setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId())
                    .setIconResourceId(src.getIconResourceId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                facePG002TabService.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
            if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
                facePG002TabService.loadIconResources(src);
                resourceRestDTOMapper.postpone(src.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
            }
        }
        if (mapperContext.hasModeButNot(FacePG002Modes.FacePG002TabWidgetCollectionMode.HIDE)) {
            facePG002TabWidgetService.loadWidgets(src);
            dst.setWidgets(facePG002TabWidgetRestDTOMapper.convertCollection(facePG002TabWidgetService.filterVariants(src.getWidgets()), mapperContext));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FacePG002TabEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        FaceMode faceMode = mapperContext.getModeOrUse(FaceMode.SHORT);
        if (faceMode == FaceMode.DETAILED || faceMode == FaceMode.MANAGED) {
            facePG002TabService.loadChildren(srcCollection);
            faceCounterBadgeService.loadCounters(srcCollection);
        }
        if (mapperContext.hasModeButNot(FacePG002Modes.FacePG002TabWidgetCollectionMode.HIDE)) {
            facePG002TabWidgetService.loadWidgets(srcCollection);
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
                facePG002TabService.loadTwinPointerValidatorRules(srcCollection);
            if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE))
                facePG002TabService.loadIconResources(srcCollection);
        }
    }
}
