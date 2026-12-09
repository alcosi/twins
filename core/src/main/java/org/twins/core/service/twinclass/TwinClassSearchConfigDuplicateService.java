package org.twins.core.service.twinclass;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateRepository;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.twinclass.TwinClassSearchConfigDuplicate;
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
public class TwinClassSearchConfigDuplicateService extends EntityDuplicateService<TwinClassSearchConfigDuplicate, TwinClassSearchEntity, Void> {

    private final TwinClassSearchConfigService twinClassSearchConfigService;
    private final TwinClassSearchPredicateRepository classSearchPredicateRepository;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<TwinClassSearchEntity> entityService() {
        return twinClassSearchConfigService;
    }

    @Override
    protected EntitySecureFindServiceImpl<Void> entityParentService() {
        return null; // top-level entity
    }

    @Override
    protected Class<TwinClassSearchEntity> getEntityClass() {
        return TwinClassSearchEntity.class;
    }

    @Override
    protected TwinClassSearchConfigDuplicate createNewDuplicate() {
        return new TwinClassSearchConfigDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.CONFIGURED_SEARCH_NAME_DUPLICATED;
    }

    @Override
    protected String generateKey(TwinClassSearchConfigDuplicate duplicate) {
        return duplicate.getOriginalEntity().getName() + " (copy)";
    }

    @Override
    protected TwinClassSearchEntity createNewEntity(TwinClassSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        var original = duplicate.getOriginalEntity();
        return new TwinClassSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(resolveKey(duplicate))
                .setForceSorting(original.getForceSorting())
                .setClassSorterFeaturerId(original.getClassSorterFeaturerId())
                .setClassSorterParams(original.getClassSorterParams() != null ? new HashMap<>(original.getClassSorterParams()) : null);
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public Collection<TwinClassSearchEntity> duplicate(Collection<TwinClassSearchConfigDuplicate> duplicates) throws ServiceException {
        var result = super.duplicate(duplicates);
        List<TwinClassSearchPredicateEntity> predicates = new ArrayList<>();
        for (var duplicate : duplicates) {
            for (var original : twinClassSearchConfigService.loadPredicates(duplicate.getOriginalEntity())) {
                predicates.add(new TwinClassSearchPredicateEntity()
                        .setId(UuidUtils.generate())
                        .setTwinClassSearchId(duplicate.getNewEntity().getId())
                        .setClassFinderFeaturerId(original.getClassFinderFeaturerId())
                        .setClassFinderParams(original.getClassFinderParams() != null ? new HashMap<>(original.getClassFinderParams()) : null));
            }
        }
        classSearchPredicateRepository.saveAll(predicates);
        return result;
    }

    @Override
    protected void loadFor(Collection<Void> parents) {
        // no parents — top-level entity
    }

    @Override
    protected Kit<TwinClassSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected void setNewParentEntity(TwinClassSearchEntity newEntity, Void parentEntity) {
        // no parent — top-level entity
    }
}
