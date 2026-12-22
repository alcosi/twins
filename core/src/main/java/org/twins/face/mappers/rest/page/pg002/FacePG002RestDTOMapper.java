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
import org.twins.face.domain.page.pg002.FacePG002Config;
import org.twins.face.dto.rest.page.pg002.FacePG002DTOv1;
import org.twins.face.service.page.FacePG002Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;


/**
 * Maps a PG002 page variant resolved for the request — a {@link FacePG002Config}, assembled per request by
 * {@code FacePG002Service.getConfig}: the page row with its widgets and its tab tree. Nothing request-dependent
 * is evaluated here: the mapper decides only what is rendered (the show modes) and copies the fields; the only
 * loads are the entity relations the mapping reads.
 */
@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = {FacePG002Modes.FacePG002WidgetCollectionMode.class, FacePG002Modes.FacePG002TabCollectionMode.class})
public class FacePG002RestDTOMapper extends RestSimpleDTOMapper<FacePG002Config, FacePG002DTOv1> {
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FacePG002WidgetRestDTOMapper facePG002WidgetRestDTOMapper;
    protected final FacePG002TabRestDTOMapper facePG002TabRestDTOMapper;
    protected final FacePG002Service facePG002Service;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;

    @Override
    public void map(FacePG002Config src, FacePG002DTOv1 dst, MapperContext mapperContext) throws Exception {
        FacePG002Entity config = src.getConfig();
        loadRelations(List.of(src), mapperContext);
        faceRestDTOMapper.map(config.getFace(), dst, mapperContext);
        switch (mapperContext.getModeOrUse(FaceMode.SHORT)) { // perhaps we need some separate mode
            case SHORT -> dst
                    .setTitle(I18nCacheHolder.addId(config.getTitleI18nId()));
            case DETAILED, MANAGED -> dst
                    .setLayout(config.getLayout())
                    .setTitle(I18nCacheHolder.addId(config.getTitleI18nId()));
        }
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst.setTwinPointerValidatorRuleId(config.getTwinPointerValidatorRuleId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                twinPointerValidatorRuleRestDTOMapper.postpone(config.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
        if (mapperContext.hasModeButNot(FacePG002Modes.FacePG002WidgetCollectionMode.HIDE)) {
            dst.setWidgets(facePG002WidgetRestDTOMapper.convertCollection(src.getWidgets(), mapperContext));
        }
        if (mapperContext.hasModeButNot(FacePG002Modes.FacePG002TabCollectionMode.HIDE)) {
            dst.setTabs(facePG002TabRestDTOMapper.convertCollection(src.getTabs(), mapperContext));
        }
    }

    /**
     * Loads the entity relations the mapping reads: the face of the page and, in MANAGED face mode, its
     * validator rule. They are already loaded for the whole collection on the collection path; the calls stay
     * for the single path, as in every mapper.
     */
    private void loadRelations(Collection<FacePG002Config> srcCollection, MapperContext mapperContext) throws Exception {
        List<FacePG002Entity> configs = new ArrayList<>(srcCollection.size());
        for (FacePG002Config src : srcCollection)
            configs.add(src.getConfig());
        facePG002Service.loadFace(configs);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
            facePG002Service.loadTwinPointerValidatorRules(configs);
    }

    @Override
    public void beforeCollectionConversion(Collection<FacePG002Config> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        loadRelations(srcCollection, mapperContext);
    }
}
