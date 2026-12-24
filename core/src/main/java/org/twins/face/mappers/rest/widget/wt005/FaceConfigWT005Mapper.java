package org.twins.face.mappers.rest.widget.wt005;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceConfigRootPointedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.face.dao.widget.wt005.FaceWT005Entity;
import org.twins.face.domain.widget.wt005.FaceWT005Config;
import org.twins.face.dto.rest.widget.wt005.FaceWT005DTOv1;
import org.twins.face.service.widget.FaceWT005Service;

import java.util.Collection;


/**
 * Maps a WT005 i18n accordion widget resolved for the request — a {@link FaceWT005Config}, assembled per request
 * by {@code FaceWT005Service.getConfig}: the pointed config row with its accordion item rows. The DTO is a
 * rendering DTO: it carries what the client renders, nothing of the config management (the validator rules belong
 * to the admin DTOs). The config is rendered the same way on every request; the show mode here decides whether
 * the i18n twin class field is added as a related object. Nothing request-dependent is evaluated here; the only
 * loads are the entity relations the mapping reads.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigWT005Mapper extends FaceConfigMapper<FaceWT005Config, FaceWT005DTOv1, FaceWT005Entity> {
    protected final FaceConfigRootPointedRestDTOMapper<FaceWT005Entity> faceWidgetRestDTOMapper;
    private final FaceWT005Service faceWT005Service;
    private final FaceConfigWT005AccordionItemMapper faceConfigWT005AccordionItemMapper;
    @MapperModePointerBinding(modes = FaceWT005Modes.FaceWT0052TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;


    @Override
    public void map(FaceWT005Config src, FaceWT005DTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);
        FaceWT005Entity config = src.getConfigEntity();
        faceWT005Service.loadI18nTwinClassFields(config);
        dst
                .setKey(config.getKey())
                .setLabel(I18nCacheHolder.addId(config.getLabelI18nId() != null ?
                        config.getLabelI18nId() : config.getI18nTwinClassField().getNameI18nId()))
                .setI18nTwinClassFieldId(config.getI18nTwinClassFieldId())
                .setAccordionItems(faceConfigWT005AccordionItemMapper.convertCollection(src.getAccordionItems(), mapperContext));
        if (mapperContext.hasModeButNot(FaceWT005Modes.FaceWT0052TwinClassFieldMode.HIDE)) {
            twinClassFieldRestDTOMapper.postpone(config.getI18nTwinClassField(), mapperContext.forkOnPoint(FaceWT005Modes.FaceWT0052TwinClassFieldMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT005Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(faceConfigRootPointeds(srcCollection), mapperContext);
        faceWT005Service.loadI18nTwinClassFields(configs(srcCollection));
    }
}
