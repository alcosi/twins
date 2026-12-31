package org.twins.core.service.space;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.space.SpaceRoleEntity;
import org.twins.core.dao.space.SpaceRoleInvolveHeadEntity;
import org.twins.core.dao.space.SpaceRoleInvolveHeadRepository;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.domain.search.SpaceRoleInvolveHeadSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.SpaceRoleInvolveHeadGroupField;
import org.twins.core.enums.sort.SpaceRoleInvolveHeadSortField;
import org.twins.core.service.EntitySearchService;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.twins.core.dao.i18n.specifications.I18nSpecification.joinAndSearchByI18NFieldDirect;
import static org.twins.core.dao.i18n.specifications.I18nSpecification.toSortSpecificationDirect;
import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class SpaceRoleInvolveHeadSearchService extends EntitySearchService
        <SpaceRoleInvolveHeadSearch, SpaceRoleInvolveHeadEntity, SpaceRoleInvolveHeadSortField, SpaceRoleInvolveHeadGroupField> {
    private final SpaceRoleInvolveHeadRepository repository;

    @Override
    public JpaSpecificationExecutor<SpaceRoleInvolveHeadEntity> jpaSpecificationExecutor() {
        return repository;
    }

    @Override
    public SpaceRoleInvolveHeadSearch newSearch() {
        return new SpaceRoleInvolveHeadSearch();
    }

    @Override
    protected SpaceRoleInvolveHeadEntity newEntity() {
        return new SpaceRoleInvolveHeadEntity();
    }

    @Override
    protected Class<SpaceRoleInvolveHeadEntity> entityClass() {
        return SpaceRoleInvolveHeadEntity.class;
    }

    @Override
    public Specification<SpaceRoleInvolveHeadEntity> createFilterSpecification(SpaceRoleInvolveHeadSearch search, UUID domainId, Locale locale) throws ServiceException {
        return Specification.allOf(
                checkUuidIn(Set.of(domainId), false, false,
                        SpaceRoleInvolveHeadEntity.Fields.propagationBySpaceRoleSpecOnly,
                        SpaceRoleEntity.Fields.twinClassSpecOnly,
                        TwinClassEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, true, SpaceRoleInvolveHeadEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, SpaceRoleInvolveHeadEntity.Fields.id),
                checkUuidIn(search.getPropagationBySpaceRoleIdList(), false, true, SpaceRoleInvolveHeadEntity.Fields.propagationBySpaceRoleId),
                checkUuidIn(search.getPropagationBySpaceRoleIdExcludeList(), true, false, SpaceRoleInvolveHeadEntity.Fields.propagationBySpaceRoleId),
                checkUuidIn(search.getSpaceRoleIdList(), false, true, SpaceRoleInvolveHeadEntity.Fields.spaceRoleId),
                checkUuidIn(search.getSpaceRoleIdExcludeList(), true, false, SpaceRoleInvolveHeadEntity.Fields.spaceRoleId),
                joinAndSearchByI18NFieldDirect(SpaceRoleInvolveHeadEntity.Fields.nameI18nTranslationsSpecOnly, search.getNameI18nLikeList(), locale, false, false),
                joinAndSearchByI18NFieldDirect(SpaceRoleInvolveHeadEntity.Fields.nameI18nTranslationsSpecOnly, search.getNameI18nNotLikeList(), locale, true, true),
                joinAndSearchByI18NFieldDirect(SpaceRoleInvolveHeadEntity.Fields.descriptionI18nTranslationsSpecOnly, search.getDescriptionI18nLikeList(), locale, false, false),
                joinAndSearchByI18NFieldDirect(SpaceRoleInvolveHeadEntity.Fields.descriptionI18nTranslationsSpecOnly, search.getDescriptionI18nNotLikeList(), locale, true, true)
        );
    }

    @Override
    protected SpaceRoleInvolveHeadSortField defaultSortField() {
        return SpaceRoleInvolveHeadSortField.createdAt;
    }

    @Override
    public Specification<SpaceRoleInvolveHeadEntity> createSortSpecification(SpaceRoleInvolveHeadSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecificationDirect(ascending, locale, SpaceRoleInvolveHeadEntity.Fields.nameI18nTranslationsSpecOnly);
            case description -> toSortSpecificationDirect(ascending, locale, SpaceRoleInvolveHeadEntity.Fields.descriptionI18nTranslationsSpecOnly);
            case createdAt -> toSortSpecification(ascending, SpaceRoleInvolveHeadEntity.Fields.createdAt);
        };
    }

    @Override
    public String convertToEntityField(SpaceRoleInvolveHeadGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case propagationBySpaceRoleId -> SpaceRoleInvolveHeadEntity.Fields.propagationBySpaceRoleId;
            case spaceRoleId -> SpaceRoleInvolveHeadEntity.Fields.spaceRoleId;
        };
    }

    @Override
    public void mapGroupedField(SpaceRoleInvolveHeadEntity entity, SpaceRoleInvolveHeadGroupField field, Object o) {
        switch (field) {
            case propagationBySpaceRoleId -> entity.setPropagationBySpaceRoleId((UUID) o);
            case spaceRoleId -> entity.setSpaceRoleId((UUID) o);
        }
    }
}
