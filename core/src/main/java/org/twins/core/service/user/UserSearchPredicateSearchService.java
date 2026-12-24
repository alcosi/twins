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
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.dao.user.UserSearchPredicateRepository;
import org.twins.core.domain.searchconfig.UserSearchPredicateSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.UserSearchPredicateSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class UserSearchPredicateSearchService extends EntitySearchService<UserSearchPredicateSearch, UserSearchPredicateEntity, UserSearchPredicateSortField, Void> {
    private final UserSearchPredicateRepository userSearchPredicateRepository;

    @Override
    public JpaSpecificationExecutor<UserSearchPredicateEntity> jpaSpecificationExecutor() {
        return userSearchPredicateRepository;
    }

    @Override
    public UserSearchPredicateSearch newSearch() {
        return new UserSearchPredicateSearch();
    }

    @Override
    protected UserSearchPredicateEntity newEntity() {
        return new UserSearchPredicateEntity();
    }

    @Override
    protected Class<UserSearchPredicateEntity> entityClass() {
        return UserSearchPredicateEntity.class;
    }

    @Override
    public Specification<UserSearchPredicateEntity> createFilterSpecification(UserSearchPredicateSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // the row has no domain of its own: visibility follows its user search config (own domain + system rows)
                checkUuid(domainId, false, true, UserSearchPredicateEntity.Fields.userSearchSpecOnly, UserSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, UserSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, UserSearchPredicateEntity.Fields.id),
                checkUuidIn(search.getSearchIdList(), false, false, UserSearchPredicateEntity.Fields.userSearchId),
                checkUuidIn(search.getSearchIdExcludeList(), true, false, UserSearchPredicateEntity.Fields.userSearchId),
                checkIntegerIn(search.getFinderFeaturerIdList(), false, UserSearchPredicateEntity.Fields.userFinderFeaturerId),
                checkIntegerIn(search.getFinderFeaturerIdExcludeList(), true, UserSearchPredicateEntity.Fields.userFinderFeaturerId)
        );
    }

    @Override
    protected UserSearchPredicateSortField defaultSortField() {
        return UserSearchPredicateSortField.searchId;
    }

    @Override
    public Specification<UserSearchPredicateEntity> createSortSpecification(UserSearchPredicateSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case searchId -> toSortSpecification(ascending, UserSearchPredicateEntity.Fields.userSearchId);
            case finderFeaturerId -> toSortSpecification(ascending, UserSearchPredicateEntity.Fields.userFinderFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for user search predicate
        return null;
    }

    @Override
    public void mapGroupedField(UserSearchPredicateEntity entity, Void field, Object o) {
        // grouping is not supported for user search predicate
    }
}
