package org.twins.core.service.domain;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.domain.DomainLocaleEntity;
import org.twins.core.dao.domain.DomainLocaleRepository;
import org.twins.core.dao.i18n.I18nLocaleEntity;
import org.twins.core.dao.i18n.I18nLocaleRepository;
import org.twins.core.exception.ErrorCodeTwins;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@RequiredArgsConstructor
public class DomainLocaleService extends EntitySecureFindServiceImpl<DomainLocaleEntity> {
    private final DomainLocaleRepository domainLocaleRepository;
    private final I18nLocaleRepository i18nLocaleRepository;
    @Override
    public CrudRepository<DomainLocaleEntity, UUID> entityRepository() {
        return domainLocaleRepository;
    }

    @Override
    public Function<DomainLocaleEntity, UUID> entityGetIdFunction() {
        return DomainLocaleEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(DomainLocaleEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(DomainLocaleEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    public void addDomainLocale(UUID domainId, Locale locale) throws ServiceException {
        I18nLocaleEntity localeEntity = i18nLocaleRepository.getByLocale(locale.toLanguageTag());
        if (localeEntity == null || !localeEntity.isActive())
            throw new ServiceException(ErrorCodeTwins.DOMAIN_LOCALE_INACTIVE, "locale is not active in system");
        DomainLocaleEntity domainLocaleEntity = new DomainLocaleEntity()
                .setDomainId(domainId)
                .setLocale(locale)
                .setActive(true)
                .setI18nLocale(localeEntity);
        saveSafe(domainLocaleEntity);
    }

    /**
     * Manual implementation instead of the base {@code EntitySecureFindServiceImpl.load()}:
     * {@link I18nLocaleEntity} has a String PK (locale tag), not UUID (precedent: loadUserGroupType).
     */
    public void loadI18nLocale(DomainLocaleEntity src) throws ServiceException {
        if (src == null || src.getI18nLocale() != null)
            return;
        loadI18nLocale(Collections.singletonList(src));
    }

    public void loadI18nLocale(Collection<DomainLocaleEntity> srcCollection) throws ServiceException {
        Set<String> localeTags = srcCollection.stream()
                .map(el -> el.getLocale().toLanguageTag())
                .collect(Collectors.toSet());
        Map<String, I18nLocaleEntity> localeEntityMap = StreamSupport.stream(i18nLocaleRepository.findAllById(localeTags).spliterator(), false)
                .collect(Collectors.toMap(I18nLocaleEntity::getLocale, Function.identity()));
        for (DomainLocaleEntity src : srcCollection) {
            if (src.getI18nLocale() != null) // already loaded
                continue;
            I18nLocaleEntity localeEntity = localeEntityMap.get(src.getLocale().toLanguageTag());
            if (localeEntity == null)
                throw new ServiceException(ErrorCodeTwins.DOMAIN_LOCALE_INACTIVE, src.logShort() + " references unknown i18n locale");
            src.setI18nLocale(localeEntity);
        }
    }
}
