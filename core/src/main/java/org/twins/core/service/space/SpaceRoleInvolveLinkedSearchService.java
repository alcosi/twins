package org.twins.core.service.space;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.link.LinkEntity;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedEntity;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedRepository;
import org.twins.core.domain.search.SpaceRoleInvolveLinkedSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.SpaceRoleInvolveLinkedGroupField;
import org.twins.core.enums.sort.SpaceRoleInvolveLinkedSortField;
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
public class SpaceRoleInvolveLinkedSearchService extends EntitySearchService
        <SpaceRoleInvolveLinkedSearch, SpaceRoleInvolveLinkedEntity, SpaceRoleInvolveLinkedSortField, SpaceRoleInvolveLinkedGroupField> {
    private final SpaceRoleInvolveLinkedRepository repository;

    @Override
    public JpaSpecificationExecutor<SpaceRoleInvolveLinkedEntity> jpaSpecificationExecutor() {
        return repository;
    }

    @Override
    public SpaceRoleInvolveLinkedSearch newSearch() {
        return new SpaceRoleInvolveLinkedSearch();
    }

    @Override
    protected SpaceRoleInvolveLinkedEntity newEntity() {
        return new SpaceRoleInvolveLinkedEntity();
    }

    @Override
    protected Class<SpaceRoleInvolveLinkedEntity> entityClass() {
        return SpaceRoleInvolveLinkedEntity.class;
    }

    @Override
    public Specification<SpaceRoleInvolveLinkedEntity> createFilterSpecification(SpaceRoleInvolveLinkedSearch search, UUID domainId, Locale locale) throws ServiceException {
        Specification<SpaceRoleInvolveLinkedEntity> spec = Specification.allOf(
                checkUuidIn(Set.of(domainId), false, false, SpaceRoleInvolveLinkedEntity.Fields.linkSpecOnly, LinkEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, true, SpaceRoleInvolveLinkedEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, SpaceRoleInvolveLinkedEntity.Fields.id),
                checkUuidIn(search.getPropagationBySpaceRoleIdList(), false, true, SpaceRoleInvolveLinkedEntity.Fields.propagationBySpaceRoleId),
                checkUuidIn(search.getPropagationBySpaceRoleIdExcludeList(), true, false, SpaceRoleInvolveLinkedEntity.Fields.propagationBySpaceRoleId),
                checkUuidIn(search.getSpaceRoleIdList(), false, true, SpaceRoleInvolveLinkedEntity.Fields.spaceRoleId),
                checkUuidIn(search.getSpaceRoleIdExcludeList(), true, false, SpaceRoleInvolveLinkedEntity.Fields.spaceRoleId),
                checkUuidIn(search.getLinkIdList(), false, true, SpaceRoleInvolveLinkedEntity.Fields.linkId),
                checkUuidIn(search.getLinkIdExcludeList(), true, false, SpaceRoleInvolveLinkedEntity.Fields.linkId),
                joinAndSearchByI18NFieldDirect(SpaceRoleInvolveLinkedEntity.Fields.nameI18nTranslationsSpecOnly, search.getNameI18nLikeList(), locale, false, false),
                joinAndSearchByI18NFieldDirect(SpaceRoleInvolveLinkedEntity.Fields.nameI18nTranslationsSpecOnly, search.getNameI18nNotLikeList(), locale, true, true),
                joinAndSearchByI18NFieldDirect(SpaceRoleInvolveLinkedEntity.Fields.descriptionI18nTranslationsSpecOnly, search.getDescriptionI18nLikeList(), locale, false, false),
                joinAndSearchByI18NFieldDirect(SpaceRoleInvolveLinkedEntity.Fields.descriptionI18nTranslationsSpecOnly, search.getDescriptionI18nNotLikeList(), locale, true, true)
        );
        if (search.getForwardElseBackward() != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get(SpaceRoleInvolveLinkedEntity.Fields.forwardElseBackward), search.getForwardElseBackward()));
        }
        return spec;
    }

    @Override
    protected SpaceRoleInvolveLinkedSortField defaultSortField() {
        return SpaceRoleInvolveLinkedSortField.createdAt;
    }

    @Override
    public Specification<SpaceRoleInvolveLinkedEntity> createSortSpecification(SpaceRoleInvolveLinkedSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecificationDirect(ascending, locale, SpaceRoleInvolveLinkedEntity.Fields.nameI18nTranslationsSpecOnly);
            case description -> toSortSpecificationDirect(ascending, locale, SpaceRoleInvolveLinkedEntity.Fields.descriptionI18nTranslationsSpecOnly);
            case createdAt -> toSortSpecification(ascending, SpaceRoleInvolveLinkedEntity.Fields.createdAt);
        };
    }

    @Override
    public String convertToEntityField(SpaceRoleInvolveLinkedGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case propagationBySpaceRoleId -> SpaceRoleInvolveLinkedEntity.Fields.propagationBySpaceRoleId;
            case spaceRoleId -> SpaceRoleInvolveLinkedEntity.Fields.spaceRoleId;
            case linkId -> SpaceRoleInvolveLinkedEntity.Fields.linkId;
            case forwardElseBackward -> SpaceRoleInvolveLinkedEntity.Fields.forwardElseBackward;
        };
    }

    @Override
    public void mapGroupedField(SpaceRoleInvolveLinkedEntity entity, SpaceRoleInvolveLinkedGroupField field, Object o) {
        switch (field) {
            case propagationBySpaceRoleId -> entity.setPropagationBySpaceRoleId((UUID) o);
            case spaceRoleId -> entity.setSpaceRoleId((UUID) o);
            case linkId -> entity.setLinkId((UUID) o);
            case forwardElseBackward -> entity.setForwardElseBackward((Boolean) o);
        }
    }
}
