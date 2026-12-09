package org.twins.core.service.datalist;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateRepository;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.datalist.DataListOptionSearchConfigDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;
import org.twins.core.service.auth.AuthService;

import java.util.*;

/**
 * Duplicates configured searches (top-level, no parent entity). The copy always lands in the
 * caller's domain — this is also the escape hatch for editing platform-shipped global rows
 * ({@code domain_id IS NULL}), which are read-only via the update API. Predicate rows are copied
 * verbatim after the header commit.
 */
@Service
@RequiredArgsConstructor
public class DataListOptionSearchConfigDuplicateService extends EntityDuplicateService<DataListOptionSearchConfigDuplicate, DataListOptionSearchEntity, Void> {

    private final DataListOptionSearchConfigService dataListOptionSearchConfigService;
    private final DataListOptionSearchPredicateRepository dataListOptionSearchPredicateRepository;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<DataListOptionSearchEntity> entityService() {
        return dataListOptionSearchConfigService;
    }

    @Override
    protected EntitySecureFindServiceImpl<Void> entityParentService() {
        return null; // top-level entity
    }

    @Override
    protected Class<DataListOptionSearchEntity> getEntityClass() {
        return DataListOptionSearchEntity.class;
    }

    @Override
    protected DataListOptionSearchConfigDuplicate createNewDuplicate() {
        return new DataListOptionSearchConfigDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.CONFIGURED_SEARCH_NAME_DUPLICATED;
    }

    @Override
    protected String generateKey(DataListOptionSearchConfigDuplicate duplicate) {
        return duplicate.getOriginalEntity().getName() + " (copy)";
    }

    @Override
    protected DataListOptionSearchEntity createNewEntity(DataListOptionSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        var original = duplicate.getOriginalEntity();
        return new DataListOptionSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(resolveKey(duplicate))
                .setForceSorting(original.getForceSorting())
                .setOptionSorterFeaturerId(original.getOptionSorterFeaturerId())
                .setOptionSorterParams(original.getOptionSorterParams() != null ? new HashMap<>(original.getOptionSorterParams()) : null);
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public Collection<DataListOptionSearchEntity> duplicate(Collection<DataListOptionSearchConfigDuplicate> duplicates) throws ServiceException {
        var result = super.duplicate(duplicates);
        List<DataListOptionSearchPredicateEntity> predicates = new ArrayList<>();
        for (var duplicate : duplicates) {
            for (var original : dataListOptionSearchConfigService.loadPredicates(duplicate.getOriginalEntity())) {
                predicates.add(new DataListOptionSearchPredicateEntity()
                        .setId(UuidUtils.generate())
                        .setDataListOptionSearchId(duplicate.getNewEntity().getId())
                        .setOptionFinderFeaturerId(original.getOptionFinderFeaturerId())
                        .setOptionFinderParams(original.getOptionFinderParams() != null ? new HashMap<>(original.getOptionFinderParams()) : null));
            }
        }
        dataListOptionSearchPredicateRepository.saveAll(predicates);
        return result;
    }

    @Override
    protected void loadFor(Collection<Void> parents) {
        // no parents — top-level entity
    }

    @Override
    protected Kit<DataListOptionSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected void setNewParentEntity(DataListOptionSearchEntity newEntity, Void parentEntity) {
        // no parent — top-level entity
    }
}
