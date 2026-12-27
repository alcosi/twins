package org.twins.face.mappers.rest.tc.tc001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.tc.tc001.FaceTC001OptionEntity;
import org.twins.face.domain.tc.tc001.FaceTC001OptionConfig;
import org.twins.face.dto.rest.tc.tc001.FaceConfigTC001OptionDTOv1;


/**
 * Maps a TC001 option resolved for the request — a {@link FaceTC001OptionConfig}, assembled per request by
 * {@code FaceTC001Service.getConfig}: the option row with its head twin resolved by the pointer. The DTO is a
 * rendering DTO: it carries what the client renders, nothing of the config management (the validator rules and the
 * head twin pointer belong to the admin DTOs). The config is rendered the same way on every request. Nothing
 * request-dependent is evaluated here.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigTC001OptionMapper extends RestSimpleDTOMapper<FaceTC001OptionConfig, FaceConfigTC001OptionDTOv1> {

    @Override
    public void map(FaceTC001OptionConfig src, FaceConfigTC001OptionDTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceTC001OptionEntity option = src.getConfigEntity();
        dst
                .setId(option.getId())
                .setClassSelectorLabel(I18nCacheHolder.addId(option.getClassSelectorLabelI18nId()))
                .setTwinClassSearchId(option.getTwinClassSearchId())
                .setTwinClassSearchParams(src.getTwinClassSearchParams())
                .setPointedHeadTwinId(src.getHeadTwin() == null ? null : src.getHeadTwin().getId())
                .setTwinClassFieldSearchId(option.getTwinClassFieldSearchId())
                .setTwinClassFieldsSearchParams(src.getTwinClassFieldsSearchParams())
                .setTwinClassId(option.getTwinClassId())
                .setLabel(I18nCacheHolder.addId(option.getLabelI18nId()))
                .setFaceTC001Id(option.getFaceTC001Id());
    }
}
