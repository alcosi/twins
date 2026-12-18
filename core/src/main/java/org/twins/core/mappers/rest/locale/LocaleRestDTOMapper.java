package org.twins.core.mappers.rest.locale;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.dao.domain.DomainLocaleEntity;
import org.twins.core.dto.rest.domain.LocaleDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.service.domain.DomainLocaleService;

import java.util.Collection;

@Component
@RequiredArgsConstructor
public class LocaleRestDTOMapper extends RestSimpleDTOMapper<DomainLocaleEntity, LocaleDTOv1> {
    private final DomainLocaleService domainLocaleService;

    @Override
    public void map(DomainLocaleEntity src, LocaleDTOv1 dst, MapperContext mapperContext) throws Exception {
        domainLocaleService.loadI18nLocale(src); // self-contained single-load, no-op when already loaded
        dst
                .setId(src.getLocale().toLanguageTag())
                .setName(src.getI18nLocale().getName())
                .setNativeName(src.getI18nLocale().getNativeName())
                .setIcon(src.getIcon());
    }

    @Override
    public void beforeCollectionConversion(Collection<DomainLocaleEntity> srcCollection, MapperContext mapperContext) throws Exception {
        if (srcCollection.isEmpty()) {
            return;
        }
        domainLocaleService.loadI18nLocale(srcCollection); // batch N+1 optimization, no-op per entity when already loaded
    }
}
