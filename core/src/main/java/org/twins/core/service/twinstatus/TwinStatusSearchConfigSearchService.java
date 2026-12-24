package org.twins.core.service.twinstatus;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dao.twin.TwinStatusSearchRepository;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinStatusSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinStatusSearchConfigSearchService extends EntitySearchService<TwinStatusSearchConfigSearch, TwinStatusSearchEntity, TwinStatusSearchConfigSortField, Void> {
    private final TwinStatusSearchRepository twinStatusSearchRepository;

    @Override
    public JpaSpecificationExecutor<TwinStatusSearchEntity> jpaSpecificationExecutor() {
        return twinStatusSearchRepository;
    }

    @Override
    public TwinStatusSearchConfigSearch newSearch() {
        return new TwinStatusSearchConfigSearch();
    }

    @Override
    protected TwinStatusSearchEntity newEntity() {
        return new TwinStatusSearchEntity();
    }

    @Override
    protected Class<TwinStatusSearchEntity> entityClass() {
        return TwinStatusSearchEntity.class;
    }

    @Override
    public Specification<TwinStatusSearchEntity> createFilterSpecification(TwinStatusSearchConfigSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // own domain rows + system (domain_id IS NULL) rows: the latter are readable from every domain, never editable
                checkUuid(domainId, false, true, TwinStatusSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinStatusSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinStatusSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, TwinStatusSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, TwinStatusSearchEntity.Fields.name),
                checkTernary(search.getForceSorting(), TwinStatusSearchEntity.Fields.forceSorting),
                checkIntegerIn(search.getSorterFeaturerIdList(), false, TwinStatusSearchEntity.Fields.statusSorterFeaturerId),
                checkIntegerIn(search.getSorterFeaturerIdExcludeList(), true, TwinStatusSearchEntity.Fields.statusSorterFeaturerId)
        );
    }

    @Override
    protected TwinStatusSearchConfigSortField defaultSortField() {
        return TwinStatusSearchConfigSortField.name;
    }

    @Override
    public Specification<TwinStatusSearchEntity> createSortSpecification(TwinStatusSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, TwinStatusSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, TwinStatusSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, TwinStatusSearchEntity.Fields.statusSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for twin status search config
        return null;
    }

    @Override
    public void mapGroupedField(TwinStatusSearchEntity entity, Void field, Object o) {
        // grouping is not supported for twin status search config
    }
}
