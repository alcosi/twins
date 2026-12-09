package org.twins.core.service.user;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.dao.user.UserSearchRepository;
import org.twins.core.domain.user.UserSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.UserSearchConfigGroupField;
import org.twins.core.enums.sort.UserSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import java.util.Locale;
import java.util.UUID;

import static org.twins.core.dao.specifications.CommonSpecification.*;

/**
 * Search over the configured-search headers ({@code user_search}) themselves — used by
 * the management API. Domain isolation widens to global rows ({@code domain_id IS NULL}), which are
 * readable from every domain.
 */
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@Service
@RequiredArgsConstructor
public class UserSearchConfigSearchService extends EntitySearchService<UserSearchConfigSearch, UserSearchEntity, UserSearchConfigSortField, UserSearchConfigGroupField> {
    private final UserSearchRepository userSearchRepository;

    @Override
    public JpaSpecificationExecutor<UserSearchEntity> jpaSpecificationExecutor() {
        return userSearchRepository;
    }

    @Override
    public UserSearchConfigSearch newSearch() {
        return new UserSearchConfigSearch();
    }

    @Override
    protected UserSearchEntity newEntity() {
        return new UserSearchEntity();
    }

    @Override
    protected Class<UserSearchEntity> entityClass() {
        return UserSearchEntity.class;
    }

    @Override
    public Specification<UserSearchEntity> createFilterSpecification(UserSearchConfigSearch search, UUID domainId, Locale locale) throws ServiceException {
        return Specification.allOf(
                checkFieldUuidOrNull(domainId, UserSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, UserSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, UserSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, UserSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, UserSearchEntity.Fields.name),
                checkTernary(search.getForceSorting(), UserSearchEntity.Fields.forceSorting),
                checkIntegerIn(search.getSorterFeaturerIdList(), false, UserSearchEntity.Fields.userSorterFeaturerId),
                checkIntegerIn(search.getSorterFeaturerIdExcludeList(), true, UserSearchEntity.Fields.userSorterFeaturerId)
        );
    }

    @Override
    protected UserSearchConfigSortField defaultSortField() {
        return UserSearchConfigSortField.name;
    }

    @Override
    public Specification<UserSearchEntity> createSortSpecification(UserSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, UserSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, UserSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, UserSearchEntity.Fields.userSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(UserSearchConfigGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case forceSorting -> UserSearchEntity.Fields.forceSorting;
            case sorterFeaturerId -> UserSearchEntity.Fields.userSorterFeaturerId;
        };
    }

    @Override
    public void mapGroupedField(UserSearchEntity entity, UserSearchConfigGroupField field, Object o) throws ServiceException {
        switch (field) {
            case forceSorting -> entity.setForceSorting((Boolean) o);
            case sorterFeaturerId -> entity.setUserSorterFeaturerId((Integer) o);
        }
    }
}
