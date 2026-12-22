package org.twins.face.mappers.rest.page.pg002;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.page.pg002.FacePG002TabEntity;
import org.twins.face.domain.page.pg002.FacePG002TabConfig;
import org.twins.face.dto.rest.page.pg002.FacePG002TabDTOv1;
import org.twins.face.service.page.FacePG002TabService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;


/**
 * Maps a PG002 tab resolved for the request — a {@link FacePG002TabConfig}, the model the tab service
 * assembles per request ({@code FacePG002TabService.getTabConfigs}): the tab row, its nested tabs and its
 * counter badge. Nothing request-dependent is evaluated here: the only loads are the entity relations the
 * mapping reads (in MANAGED face mode, the validator rules and the icons), on both conversion paths like in
 * every mapper. The widgets and the nested tabs of the tab arrive already resolved for the twin (valid rows;
 * the nested tabs are sorted and carry their own counters); the nested tabs are nested into the tab DTO by a
 * recursive {@code convertCollection} through THIS mapper.
 */
@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = {FacePG002Modes.FacePG002TabWidgetCollectionMode.class})
public class FacePG002TabRestDTOMapper extends RestSimpleDTOMapper<FacePG002TabConfig, FacePG002TabDTOv1> {
    protected final FacePG002TabWidgetRestDTOMapper facePG002TabWidgetRestDTOMapper;
    protected final FacePG002TabService facePG002TabService;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(FacePG002TabConfig src, FacePG002TabDTOv1 dst, MapperContext mapperContext) throws Exception {
        FacePG002TabEntity tab = src.getConfig();
        loadRelations(List.of(src), mapperContext);
        switch (mapperContext.getModeOrUse(FaceMode.SHORT)) { // perhaps we need some separate mode
            case SHORT -> dst
                    .setId(tab.getId())
                    .setTitle(I18nCacheHolder.addId(tab.getTitleI18nId()));
            case DETAILED, MANAGED -> {
                dst
                        .setId(tab.getId())
                        .setStyleClasses(StringUtils.splitToSet(tab.getStyleClasses(), " "))
                        .setTitle(I18nCacheHolder.addId(tab.getTitleI18nId()))
                        .setOrder(tab.getOrder())
                        .setParentFaceTabId(tab.getParentFaceTabId())
                        .setCounterTwinSearchId(tab.getCounterTwinSearchId())
                        .setCounterAggregate(Boolean.TRUE.equals(tab.getCounterAggregate()))
                        .setChildren(convertCollection(src.getChildren(), mapperContext))
                        .setCounter(src.getCounter() != null && src.getCounter() > 0 ? src.getCounter() : null);
            }
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setFacePG002Id(tab.getFacePG002Id())
                    .setTwinPointerValidatorRuleId(tab.getTwinPointerValidatorRuleId())
                    .setIconResourceId(tab.getIconResourceId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                twinPointerValidatorRuleRestDTOMapper.postpone(tab.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
            if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
                resourceRestDTOMapper.postpone(tab.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
            }
        }
        if (mapperContext.hasModeButNot(FacePG002Modes.FacePG002TabWidgetCollectionMode.HIDE)) {
            dst.setWidgets(facePG002TabWidgetRestDTOMapper.convertCollection(src.getWidgets(), mapperContext));
        }
    }

    /**
     * Loads the entity relations the mapping reads: in MANAGED face mode, the validator rules and the icons of
     * the tabs. They are already loaded for the whole level when the tab configs are converted as a collection;
     * the calls stay for the single path, as in every mapper.
     */
    private void loadRelations(Collection<FacePG002TabConfig> srcCollection, MapperContext mapperContext) throws Exception {
        List<FacePG002TabEntity> tabs = new ArrayList<>(srcCollection.size());
        for (FacePG002TabConfig src : srcCollection)
            tabs.add(src.getConfig());
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
                facePG002TabService.loadTwinPointerValidatorRules(tabs);
            if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE))
                facePG002TabService.loadIconResources(tabs);
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FacePG002TabConfig> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        loadRelations(srcCollection, mapperContext);
    }
}
