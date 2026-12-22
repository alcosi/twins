package org.twins.face.mappers.rest.page.pg002;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.page.pg002.FacePG002Entity;
import org.twins.face.dto.rest.page.pg002.FacePG002DTOv1;
import org.twins.face.service.page.FacePG002Service;
import org.twins.face.service.page.FacePG002TabService;
import org.twins.face.service.page.FacePG002WidgetService;

import java.util.Collection;


@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = {FacePG002Modes.FacePG002WidgetCollectionMode.class, FacePG002Modes.FacePG002TabCollectionMode.class})
public class FacePG002RestDTOMapper extends RestSimpleDTOMapper<FacePG002Entity, FacePG002DTOv1> {
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FacePG002WidgetRestDTOMapper facePG002WidgetRestDTOMapper;
    protected final FacePG002TabRestDTOMapper facePG002TabRestDTOMapper;
    protected final FacePG002Service facePG002Service;
    protected final FacePG002TabService facePG002TabService;
    protected final FacePG002WidgetService facePG002WidgetService;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;

    @Override
    public void map(FacePG002Entity src, FacePG002DTOv1 dst, MapperContext mapperContext) throws Exception {
        facePG002Service.loadFace(src);
        faceRestDTOMapper.map(src.getFace(), dst, mapperContext);
        switch (mapperContext.getModeOrUse(FaceMode.SHORT)) { // perhaps we need some separate mode
            case SHORT -> dst
                    .setTitle(I18nCacheHolder.addId(src.getTitleI18nId()));
            case DETAILED, MANAGED -> dst
                    .setLayout(src.getLayout())
                    .setTitle(I18nCacheHolder.addId(src.getTitleI18nId()));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst.setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                facePG002Service.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
        if (mapperContext.hasModeButNot(FacePG002Modes.FacePG002WidgetCollectionMode.HIDE)) {
            facePG002WidgetService.loadWidgets(src);
            dst.setWidgets(facePG002WidgetRestDTOMapper.convertCollection(facePG002WidgetService.filterVariants(src.getWidgets()), mapperContext));
        }
        if (mapperContext.hasModeButNot(FacePG002Modes.FacePG002TabCollectionMode.HIDE)) {
            facePG002TabService.loadTabs(src);
            var tabs = facePG002TabService.filterVariantsSorted(src.getTabs());
            dst.setTabs(facePG002TabRestDTOMapper.convertCollection(tabs, mapperContext));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FacePG002Entity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        facePG002Service.loadFace(srcCollection);
        if (mapperContext.hasModeButNot(FacePG002Modes.FacePG002WidgetCollectionMode.HIDE)) {
            facePG002WidgetService.loadWidgets(srcCollection);
        }
        if (mapperContext.hasModeButNot(FacePG002Modes.FacePG002TabCollectionMode.HIDE)) {
            facePG002TabService.loadTabs(srcCollection);
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
            facePG002Service.loadTwinPointerValidatorRules(srcCollection);
    }
}
