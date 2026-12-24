package org.twins.core.service.twinclassfield;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchRepository;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.TwinClassFieldSearchConfigSortField;
import org.twins.core.service.EntitySearchService;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinClassFieldSearchConfigSearchService extends EntitySearchService<TwinClassFieldSearchConfigSearch, TwinClassFieldSearchEntity, TwinClassFieldSearchConfigSortField, Void> {
    private final TwinClassFieldSearchRepository twinClassFieldSearchRepository;

    @Override
    public JpaSpecificationExecutor<TwinClassFieldSearchEntity> jpaSpecificationExecutor() {
        return twinClassFieldSearchRepository;
    }

    @Override
    public TwinClassFieldSearchConfigSearch newSearch() {
        return new TwinClassFieldSearchConfigSearch();
    }

    @Override
    protected TwinClassFieldSearchEntity newEntity() {
        return new TwinClassFieldSearchEntity();
    }

    @Override
    protected Class<TwinClassFieldSearchEntity> entityClass() {
        return TwinClassFieldSearchEntity.class;
    }

    @Override
    public Specification<TwinClassFieldSearchEntity> createFilterSpecification(TwinClassFieldSearchConfigSearch search, UUID domainId, Locale locale) {
        if (search == null)
            search = newSearch();
        return Specification.allOf(
                // own domain rows + system (domain_id IS NULL) rows: the latter are readable from every domain, never editable
                checkUuid(domainId, false, true, TwinClassFieldSearchEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, TwinClassFieldSearchEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, TwinClassFieldSearchEntity.Fields.id),
                checkFieldLikeIn(search.getNameLikeList(), false, true, TwinClassFieldSearchEntity.Fields.name),
                checkFieldLikeIn(search.getNameNotLikeList(), true, true, TwinClassFieldSearchEntity.Fields.name),
                checkTernary(search.getForceSorting(), TwinClassFieldSearchEntity.Fields.forceSorting),
                checkIntegerIn(search.getSorterFeaturerIdList(), false, TwinClassFieldSearchEntity.Fields.fieldSorterFeaturerId),
                checkIntegerIn(search.getSorterFeaturerIdExcludeList(), true, TwinClassFieldSearchEntity.Fields.fieldSorterFeaturerId)
        );
    }

    @Override
    protected TwinClassFieldSearchConfigSortField defaultSortField() {
        return TwinClassFieldSearchConfigSortField.name;
    }

    @Override
    public Specification<TwinClassFieldSearchEntity> createSortSpecification(TwinClassFieldSearchConfigSortField sortField, SortDirection sortDirection, Locale locale) {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case name -> toSortSpecification(ascending, TwinClassFieldSearchEntity.Fields.name);
            case forceSorting -> toSortSpecification(ascending, TwinClassFieldSearchEntity.Fields.forceSorting);
            case sorterFeaturerId -> toSortSpecification(ascending, TwinClassFieldSearchEntity.Fields.fieldSorterFeaturerId);
        };
    }

    @Override
    public String convertToEntityField(Void groupField) {
        // grouping is not supported for twin class field search config
        return null;
    }

    @Override
    public void mapGroupedField(TwinClassFieldSearchEntity entity, Void field, Object o) {
        // grouping is not supported for twin class field search config
    }
}
