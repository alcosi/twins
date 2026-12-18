package org.twins.core.service.storage;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.resource.StorageEntity;
import org.twins.core.dao.resource.StorageRepository;
import org.twins.core.domain.search.StorageSearch;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.StorageGroupField;
import org.twins.core.enums.sort.StorageSortField;
import org.twins.core.service.EntitySearchService;

import java.util.Locale;
import java.util.UUID;

import static org.twins.core.dao.specifications.CommonSpecification.*;

@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@Service
@RequiredArgsConstructor
public class StorageSearchService extends EntitySearchService<StorageSearch, StorageEntity, StorageSortField, StorageGroupField> {
    private final StorageRepository storageRepository;

    @Override
    public JpaSpecificationExecutor<StorageEntity> jpaSpecificationExecutor() {
        return storageRepository;
    }

    @Override
    public StorageSearch newSearch() {
        return new StorageSearch();
    }

    @Override
    protected StorageEntity newEntity() {
        return new StorageEntity();
    }

    @Override
    protected Class<StorageEntity> entityClass() {
        return StorageEntity.class;
    }

    @Override
    public Specification<StorageEntity> createFilterSpecification(StorageSearch search, UUID domainId, Locale locale) throws ServiceException {
        // Domain isolation: the caller's domain comes from the DomainId header via EntitySearchService
        return Specification.allOf(
                checkFieldUuid(domainId, StorageEntity.Fields.domainId),
                checkUuidIn(search.getIdList(), false, false, StorageEntity.Fields.id),
                checkUuidIn(search.getIdExcludeList(), true, false, StorageEntity.Fields.id),
                checkFieldLikeIn(search.getDescriptionLikeList(), false, true, StorageEntity.Fields.description),
                checkFieldLikeIn(search.getDescriptionNotLikeList(), true, true, StorageEntity.Fields.description),
                checkIntegerIn(search.getStoragerFeaturerIdList(), false, StorageEntity.Fields.storagerFeaturerId),
                checkIntegerIn(search.getStoragerFeaturerIdExcludeList(), true, StorageEntity.Fields.storagerFeaturerId),
                checkFieldLocalDateTimeBetween(search.getCreatedAt(), StorageEntity.Fields.createdAt),
                checkFieldLocalDateTimeBetween(search.getUpdatedAt(), StorageEntity.Fields.updatedAt)
        );
    }

    @Override
    protected StorageSortField defaultSortField() {
        return StorageSortField.createdAt;
    }

    @Override
    public Specification<StorageEntity> createSortSpecification(StorageSortField sortField, SortDirection sortDirection, Locale locale) throws ServiceException {
        boolean ascending = sortDirection != SortDirection.DESC;
        return switch (sortField) {
            case description -> toSortSpecification(ascending, StorageEntity.Fields.description);
            case createdAt -> toSortSpecification(ascending, StorageEntity.Fields.createdAt);
            case updatedAt -> toSortSpecification(ascending, StorageEntity.Fields.updatedAt);
        };
    }

    @Override
    public String convertToEntityField(StorageGroupField groupField) {
        return switch (groupField) {
            case storagerFeaturerId -> StorageEntity.Fields.storagerFeaturerId;
        };
    }

    @Override
    public void mapGroupedField(StorageEntity entity, StorageGroupField field, Object o) {
        switch (field) {
            case storagerFeaturerId -> entity.setStoragerFeaturerId((Integer) o);
        }
    }
}
