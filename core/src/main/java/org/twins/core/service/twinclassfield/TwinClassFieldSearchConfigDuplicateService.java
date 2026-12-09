package org.twins.core.service.twinclassfield;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateRepository;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.twinclass.TwinClassFieldSearchConfigDuplicate;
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
public class TwinClassFieldSearchConfigDuplicateService extends EntityDuplicateService<TwinClassFieldSearchConfigDuplicate, TwinClassFieldSearchEntity, Void> {

    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;
    private final TwinClassFieldSearchPredicateRepository fieldSearchPredicateRepository;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<TwinClassFieldSearchEntity> entityService() {
        return twinClassFieldSearchConfigService;
    }

    @Override
    protected EntitySecureFindServiceImpl<Void> entityParentService() {
        return null; // top-level entity
    }

    @Override
    protected Class<TwinClassFieldSearchEntity> getEntityClass() {
        return TwinClassFieldSearchEntity.class;
    }

    @Override
    protected TwinClassFieldSearchConfigDuplicate createNewDuplicate() {
        return new TwinClassFieldSearchConfigDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.CONFIGURED_SEARCH_NAME_DUPLICATED;
    }

    @Override
    protected String generateKey(TwinClassFieldSearchConfigDuplicate duplicate) {
        return duplicate.getOriginalEntity().getName() + " (copy)";
    }

    @Override
    protected TwinClassFieldSearchEntity createNewEntity(TwinClassFieldSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        var original = duplicate.getOriginalEntity();
        return new TwinClassFieldSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(resolveKey(duplicate))
                .setForceSorting(original.getForceSorting())
                .setFieldSorterFeaturerId(original.getFieldSorterFeaturerId())
                .setFieldSorterParams(original.getFieldSorterParams() != null ? new HashMap<>(original.getFieldSorterParams()) : null);
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public Collection<TwinClassFieldSearchEntity> duplicate(Collection<TwinClassFieldSearchConfigDuplicate> duplicates) throws ServiceException {
        var result = super.duplicate(duplicates);
        List<TwinClassFieldSearchPredicateEntity> predicates = new ArrayList<>();
        for (var duplicate : duplicates) {
            for (var original : twinClassFieldSearchConfigService.loadPredicates(duplicate.getOriginalEntity())) {
                predicates.add(new TwinClassFieldSearchPredicateEntity()
                        .setId(UuidUtils.generate())
                        .setTwinClassFieldSearchId(duplicate.getNewEntity().getId())
                        .setFieldFinderFeaturerId(original.getFieldFinderFeaturerId())
                        .setFieldFinderParams(original.getFieldFinderParams() != null ? new HashMap<>(original.getFieldFinderParams()) : null));
            }
        }
        fieldSearchPredicateRepository.saveAll(predicates);
        return result;
    }

    @Override
    protected void loadFor(Collection<Void> parents) {
        // no parents — top-level entity
    }

    @Override
    protected Kit<TwinClassFieldSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected void setNewParentEntity(TwinClassFieldSearchEntity newEntity, Void parentEntity) {
        // no parent — top-level entity
    }
}
