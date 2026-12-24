package org.twins.core.service.user;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.dao.user.UserSearchRepository;
import org.twins.core.domain.searchconfig.UserSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.UserSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class UserSearchConfigSearchService extends EntitySearchService<UserSearchConfigSearch, UserSearchEntity, UserSearchConfigSortField, Void> {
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
    public Specification<UserSearchEntity> createFilterSpecification(UserSearchConfigSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // own domain rows + system (domain_id IS NULL) rows: the latter are readable from every domain, never editable
                checkUuid(domainId, false, true, UserSearchEntity.Fields.domainId),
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
    public Specification<UserSearchEntity> createSortSpecification(UserSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, UserSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, UserSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, UserSearchEntity.Fields.userSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for user search config
        return null;
    }

    @Override
    public void mapGroupedField(UserSearchEntity entity, Void field, Object o) {
        // grouping is not supported for user search config
    }
}
