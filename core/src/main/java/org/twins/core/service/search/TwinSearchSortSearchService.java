package org.twins.core.service.search;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.dao.search.TwinSearchSortRepository;
import org.twins.core.domain.searchconfig.TwinSearchSortSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinSearchSortSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinSearchSortSearchService extends EntitySearchService<TwinSearchSortSearch, TwinSearchSortEntity, TwinSearchSortSortField, Void> {
    private final TwinSearchSortRepository twinSearchSortRepository;

    @Override
    public JpaSpecificationExecutor<TwinSearchSortEntity> jpaSpecificationExecutor() {
        return twinSearchSortRepository;
    }

    @Override
    public TwinSearchSortSearch newSearch() {
        return new TwinSearchSortSearch();
    }

    @Override
    protected TwinSearchSortEntity newEntity() {
        return new TwinSearchSortEntity();
    }

    @Override
    protected Class<TwinSearchSortEntity> entityClass() {
        return TwinSearchSortEntity.class;
    }

    @Override
    public Specification<TwinSearchSortEntity> createFilterSpecification(TwinSearchSortSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // the row has no domain of its own: visibility follows its twin search config (own domain + system rows)
                checkUuid(domainId, false, true, TwinSearchSortEntity.Fields.searchSpecOnly, TwinSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinSearchSortEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinSearchSortEntity.Fields.id),
                checkUuidIn(search.getSearchIdList(), false, false, TwinSearchSortEntity.Fields.twinSearchId),
                checkUuidIn(search.getSearchIdExcludeList(), true, false, TwinSearchSortEntity.Fields.twinSearchId),
                checkUuidIn(search.getTwinClassFieldIdList(), false, false, TwinSearchSortEntity.Fields.twinClassFieldId),
                checkUuidIn(search.getTwinClassFieldIdExcludeList(), true, false, TwinSearchSortEntity.Fields.twinClassFieldId)
        );
    }

    @Override
    protected TwinSearchSortSortField defaultSortField() {
        return TwinSearchSortSortField.order;
    }

    @Override
    public Specification<TwinSearchSortEntity> createSortSpecification(TwinSearchSortSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case searchId -> toSortSpecification(ascending, TwinSearchSortEntity.Fields.twinSearchId);
            case order -> toSortSpecification(ascending, TwinSearchSortEntity.Fields.order);
            case direction -> toSortSpecification(ascending, TwinSearchSortEntity.Fields.direction);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for twin search sort
        return null;
    }

    @Override
    public void mapGroupedField(TwinSearchSortEntity entity, Void field, Object o) {
        // grouping is not supported for twin search sort
    }
}
