package org.twins.face.mappers.rest.page.pg002;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.face.dao.page.pg002.FacePG002TabEntity;
import org.twins.face.domain.page.pg002.FacePG002TabConfig;
import org.twins.face.dto.rest.page.pg002.FacePG002TabDTOv1;
import org.twins.face.service.page.FacePG002TabService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;


/**
 * Maps a PG002 tab resolved for the request — a {@link FacePG002TabConfig}, assembled per request by the tab
 * service ({@code FacePG002TabService.getTabConfigs}): the tab row, its widgets, its nested tabs and its counter
 * badge. The DTO is a rendering DTO: it carries what the client renders, nothing of the config management (the
 * validator rules belong to the admin DTOs). The config is rendered the same way on every request; the only show
 * mode here decides whether the icon is added as a related object. Nothing request-dependent is evaluated here;
 * the only load is the entity relation the mapping reads. The widgets and the nested tabs of the tab arrive
 * already resolved for the twin (valid rows; the nested tabs are sorted and carry their own counters); the nested
 * tabs are nested into the tab DTO by a recursive {@code convertCollection} through THIS mapper.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigPG002TabMapper extends RestSimpleDTOMapper<FacePG002TabConfig, FacePG002TabDTOv1> {
    protected final FaceConfigPG002TabWidgetMapper faceConfigPG002TabWidgetMapper;
    protected final FacePG002TabService facePG002TabService;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Override
    public void map(FacePG002TabConfig src, FacePG002TabDTOv1 dst, MapperContext mapperContext) throws Exception {
        FacePG002TabEntity tab = src.getConfig();
        dst
                .setId(tab.getId())
                .setStyleClasses(StringUtils.splitToSet(tab.getStyleClasses(), " "))
                .setTitle(I18nCacheHolder.addId(tab.getTitleI18nId()))
                .setOrder(tab.getOrder())
                .setParentFaceTabId(tab.getParentFaceTabId())
                .setCounterTwinSearchId(tab.getCounterTwinSearchId())
                .setCounterAggregate(Boolean.TRUE.equals(tab.getCounterAggregate()))
                .setFacePG002Id(tab.getFacePG002Id())
                .setIconResourceId(tab.getIconResourceId())
                // the badge is sent only when positive
                .setCounter(src.getCounter() != null && src.getCounter() > 0 ? src.getCounter() : null)
                .setWidgets(faceConfigPG002TabWidgetMapper.convertCollection(src.getWidgets(), mapperContext))
                .setChildren(convertCollection(src.getChildren(), mapperContext));
        if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
            facePG002TabService.loadIconResources(src.getConfig());
            resourceRestDTOMapper.postpone(tab.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FacePG002TabConfig> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
            List<FacePG002TabEntity> tabs = new ArrayList<>(srcCollection.size());
            for (FacePG002TabConfig src : srcCollection)
                tabs.add(src.getConfig());
            facePG002TabService.loadIconResources(tabs);
        }
    }
}
