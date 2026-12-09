package org.twins.core.service.twinstatus;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.dao.twin.TwinStatusSearchPredicateRepository;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.twinstatus.TwinStatusSearchConfigDuplicate;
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
public class TwinStatusSearchConfigDuplicateService extends EntityDuplicateService<TwinStatusSearchConfigDuplicate, TwinStatusSearchEntity, Void> {

    private final TwinStatusSearchConfigService twinStatusSearchConfigService;
    private final TwinStatusSearchPredicateRepository twinStatusSearchPredicateRepository;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<TwinStatusSearchEntity> entityService() {
        return twinStatusSearchConfigService;
    }

    @Override
    protected EntitySecureFindServiceImpl<Void> entityParentService() {
        return null; // top-level entity
    }

    @Override
    protected Class<TwinStatusSearchEntity> getEntityClass() {
        return TwinStatusSearchEntity.class;
    }

    @Override
    protected TwinStatusSearchConfigDuplicate createNewDuplicate() {
        return new TwinStatusSearchConfigDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.CONFIGURED_SEARCH_NAME_DUPLICATED;
    }

    @Override
    protected String generateKey(TwinStatusSearchConfigDuplicate duplicate) {
        return duplicate.getOriginalEntity().getName() + " (copy)";
    }

    @Override
    protected TwinStatusSearchEntity createNewEntity(TwinStatusSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        var original = duplicate.getOriginalEntity();
        return new TwinStatusSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(resolveKey(duplicate))
                .setForceSorting(original.getForceSorting())
                .setStatusSorterFeaturerId(original.getStatusSorterFeaturerId())
                .setStatusSorterParams(original.getStatusSorterParams() != null ? new HashMap<>(original.getStatusSorterParams()) : null);
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public Collection<TwinStatusSearchEntity> duplicate(Collection<TwinStatusSearchConfigDuplicate> duplicates) throws ServiceException {
        var result = super.duplicate(duplicates);
        List<TwinStatusSearchPredicateEntity> predicates = new ArrayList<>();
        for (var duplicate : duplicates) {
            for (var original : twinStatusSearchConfigService.loadPredicates(duplicate.getOriginalEntity())) {
                predicates.add(new TwinStatusSearchPredicateEntity()
                        .setId(UuidUtils.generate())
                        .setTwinStatusSearchId(duplicate.getNewEntity().getId())
                        .setStatusFinderFeaturerId(original.getStatusFinderFeaturerId())
                        .setStatusFinderParams(original.getStatusFinderParams() != null ? new HashMap<>(original.getStatusFinderParams()) : null));
            }
        }
        twinStatusSearchPredicateRepository.saveAll(predicates);
        return result;
    }

    @Override
    protected void loadFor(Collection<Void> parents) {
        // no parents — top-level entity
    }

    @Override
    protected Kit<TwinStatusSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected void setNewParentEntity(TwinStatusSearchEntity newEntity, Void parentEntity) {
        // no parent — top-level entity
    }
}
