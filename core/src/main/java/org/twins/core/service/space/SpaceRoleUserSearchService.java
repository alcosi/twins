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
import org.twins.core.dao.space.SpaceRoleUserEntity;
import org.twins.core.dao.space.SpaceRoleUserRepository;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.search.SpaceRoleUserSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.SpaceRoleUserGroupField;
import org.twins.core.enums.sort.SpaceRoleUserSortField;
import org.twins.core.service.EntitySearchService;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.twins.core.dao.i18n.specifications.I18nSpecification.toSortSpecificationDirect;
import static org.twins.core.dao.specifications.CommonSpecification.*;


@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class SpaceRoleUserSearchService extends EntitySearchService
        <SpaceRoleUserSearch, SpaceRoleUserEntity, SpaceRoleUserSortField, SpaceRoleUserGroupField> {
    private final SpaceRoleUserRepository spaceRoleUserRepository;

    @Override
    public JpaSpecificationExecutor<SpaceRoleUserEntity> jpaSpecificationExecutor() {
        return spaceRoleUserRepository;
    }

    @Override
    public SpaceRoleUserSearch newSearch() {
        return new SpaceRoleUserSearch();
    }

    @Override
    protected SpaceRoleUserEntity newEntity() {
        return new SpaceRoleUserEntity();
    }

    @Override
    protected Class<SpaceRoleUserEntity> entityClass() {
        return SpaceRoleUserEntity.class;
    }

    @Override
    public Specification<SpaceRoleUserEntity> createFilterSpecification(SpaceRoleUserSearch search, UUID domainId, Locale locale) throws ServiceException {
        return Specification.allOf(
                // a membership row is visible through its space twin's class domain (the legacy space search does the same)
                checkUuidIn(Set.of(domainId), false, false, SpaceRoleUserEntity.Fields.twinSpecOnly, TwinEntity.Fields.twinClass, TwinClassEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, true, SpaceRoleUserEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, SpaceRoleUserEntity.Fields.id),
                checkUuidIn(search.getTwinIdList(), false, true, SpaceRoleUserEntity.Fields.twinId),
                checkUuidIn(search.getTwinIdExcludeList(), true, false, SpaceRoleUserEntity.Fields.twinId),
                checkUuidIn(search.getSpaceRoleIdList(), false, true, SpaceRoleUserEntity.Fields.spaceRoleId),
                checkUuidIn(search.getSpaceRoleIdExcludeList(), true, false, SpaceRoleUserEntity.Fields.spaceRoleId),
                checkUuidIn(search.getUserIdList(), false, true, SpaceRoleUserEntity.Fields.userId),
                checkUuidIn(search.getUserIdExcludeList(), true, false, SpaceRoleUserEntity.Fields.userId),
                checkFieldLikeIn(search.getUserNameLikeList(), false, true, SpaceRoleUserEntity.Fields.userSpecOnly, UserEntity.Fields.name),
                checkFieldLikeIn(search.getUserNameNotLikeList(), true, true, SpaceRoleUserEntity.Fields.userSpecOnly, UserEntity.Fields.name)
        );
    }

    @Override
    protected SpaceRoleUserSortField defaultSortField() {
        return SpaceRoleUserSortField.createdAt;
    }

    @Override
    protected SortDirection defaultSortDirection() {
        return SortDirection.DESC;
    }

    @Override
    public Specification<SpaceRoleUserEntity> createSortSpecification(SpaceRoleUserSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case createdAt -> toSortSpecification(ascending, SpaceRoleUserEntity.Fields.createdAt);
            case twinName -> toSortSpecification(ascending, SpaceRoleUserEntity.Fields.twinSpecOnly, TwinEntity.Fields.name);
            case spaceRoleName -> toSortSpecificationDirect(ascending, locale, SpaceRoleUserEntity.Fields.spaceRoleSpecOnly, SpaceRoleEntity.Fields.nameI18nTranslationsSpecOnly);
            case userName -> toSortSpecification(ascending, SpaceRoleUserEntity.Fields.userSpecOnly, UserEntity.Fields.name);
        };
    }

    @Override
    public String convertToEntityField(SpaceRoleUserGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case twinId -> SpaceRoleUserEntity.Fields.twinId;
            case spaceRoleId -> SpaceRoleUserEntity.Fields.spaceRoleId;
            case userId -> SpaceRoleUserEntity.Fields.userId;
        };
    }

    @Override
    public void mapGroupedField(SpaceRoleUserEntity entity, SpaceRoleUserGroupField field, Object o) {
        switch (field) {
            case twinId -> entity.setTwinId((UUID) o);
            case spaceRoleId -> entity.setSpaceRoleId((UUID) o);
            case userId -> entity.setUserId((UUID) o);
        }
    }
}
