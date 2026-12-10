package org.twins.core.service.worklog;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.dao.worklog.WorklogRepository;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.WorklogSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.WorklogGroupField;
import org.twins.core.enums.sort.WorklogSortField;
import org.twins.core.service.EntitySearchService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.twin.TwinAccessSpecificationFactory;

import java.util.Locale;
import java.util.UUID;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Service
@Lazy
@RequiredArgsConstructor
public class WorklogSearchService extends EntitySearchService<WorklogSearch, WorklogEntity, WorklogSortField, WorklogGroupField> {

    private final AuthService authService;
    private final TwinAccessSpecificationFactory twinAccessSpecificationFactory;
    private final WorklogRepository worklogRepository;

    @Override
    public JpaSpecificationExecutor<WorklogEntity> jpaSpecificationExecutor() {
        return worklogRepository;
    }

    @Override
    public WorklogSearch newSearch() {
        return new WorklogSearch();
    }

    @Override
    protected Class<WorklogEntity> entityClass() {
        return WorklogEntity.class;
    }

    @Override
    protected WorklogEntity newEntity() {
        return new WorklogEntity();
    }

    @Override
    public Specification<WorklogEntity> createFilterSpecification(
            WorklogSearch search, UUID domainId, Locale locale) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        return Specification.allOf(
                // worklog has no domain_id; isolation is enforced via the referenced twin
                twinAccessSpecificationFactory.checkTwinAccess(apiUser, WorklogEntity.Fields.twinSpecOnly),
                checkUuidIn(search.getIdList(), false, false, WorklogEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, true, WorklogEntity.Fields.id),
                checkUuidIn(search.getTwinIdList(), false, false, WorklogEntity.Fields.twinId),
                checkUuidIn(search.getTwinIdExcludeList(), true, true, WorklogEntity.Fields.twinId),
                checkUuidIn(search.getUserIdList(), false, false, WorklogEntity.Fields.userId),
                checkUuidIn(search.getUserIdExcludeList(), true, true, WorklogEntity.Fields.userId),
                checkUuidIn(search.getAuthorUserIdList(), false, false, WorklogEntity.Fields.authorUserId),
                checkUuidIn(search.getAuthorUserIdExcludeList(), true, true, WorklogEntity.Fields.authorUserId),
                checkFieldLikeIn(search.getDescriptionLikeList(), false, false, WorklogEntity.Fields.description),
                checkFieldLikeIn(search.getDescriptionNotLikeList(), true, false, WorklogEntity.Fields.description),
                checkFieldLocalDateBetween(search.getLoggedAt(), WorklogEntity.Fields.loggedAt),
                checkFieldLocalDateTimeBetween(search.getChangedAt(), WorklogEntity.Fields.changedAt),
                checkFieldIntegerRange(search.getMinutesSpent(), WorklogEntity.Fields.minutesSpent)
        );
    }

    @Override
    protected WorklogSortField defaultSortField() {
        return WorklogSortField.loggedAt;
    }

    @Override
    public Specification<WorklogEntity> createSortSpecification(
            WorklogSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case loggedAt -> toSortSpecification(ascending, WorklogEntity.Fields.loggedAt);
            case changedAt -> toSortSpecification(ascending, WorklogEntity.Fields.changedAt);
            case minutesSpent -> toSortSpecification(ascending, WorklogEntity.Fields.minutesSpent);
            case twinName -> toSortSpecification(ascending, WorklogEntity.Fields.twinSpecOnly, TwinEntity.Fields.name);
            case userName -> toSortSpecification(ascending, WorklogEntity.Fields.userSpecOnly, UserEntity.Fields.name);
            case authorUserName -> toSortSpecification(ascending, WorklogEntity.Fields.authorUserSpecOnly, UserEntity.Fields.name);
        };
    }

    @Override
    public String convertToEntityField(WorklogGroupField groupField) throws ServiceException {
        return switch (groupField) {
            case twinId -> WorklogEntity.Fields.twinId;
            case userId -> WorklogEntity.Fields.userId;
            case authorUserId -> WorklogEntity.Fields.authorUserId;
        };
    }

    @Override
    public void mapGroupedField(WorklogEntity entity, WorklogGroupField field, Object o) {
        switch (field) {
            case twinId -> entity.setTwinId((UUID) o);
            case userId -> entity.setUserId((UUID) o);
            case authorUserId -> entity.setAuthorUserId((UUID) o);
        }
    }
}
