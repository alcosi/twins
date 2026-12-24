package org.twins.core.service.twinstatus;

import java.util.Collection;
import java.util.HashMap;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwinStatusSearchPredicateDuplicateService extends EntityDuplicateService<TwinStatusSearchPredicateDuplicate, TwinStatusSearchPredicateEntity, TwinStatusSearchEntity> {
    @Lazy
    private final TwinStatusSearchPredicateService twinStatusSearchPredicateService;
    @Lazy
    private final TwinStatusSearchConfigService twinStatusSearchConfigService;

    @Override
    protected EntitySecureFindServiceImpl<TwinStatusSearchPredicateEntity> entityService() {
        return twinStatusSearchPredicateService;
    }

    @Override
    protected Class<TwinStatusSearchPredicateEntity> getEntityClass() {
        return TwinStatusSearchPredicateEntity.class;
    }

    @Override
    protected TwinStatusSearchPredicateDuplicate createNewDuplicate() {
        return new TwinStatusSearchPredicateDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<TwinStatusSearchPredicateDuplicate> duplicates) throws ServiceException {
        // twin status search predicate has no key concept
    }

    @Override
    protected EntitySecureFindServiceImpl<TwinStatusSearchEntity> entityParentService() {
        return twinStatusSearchConfigService;
    }

    @Override
    protected Set<Class<?>> commitAfter() {
        return Set.of(TwinStatusSearchEntity.class);
    }

    @Override
    protected void loadFor(Collection<TwinStatusSearchEntity> parents) {
        twinStatusSearchConfigService.loadPredicateKit(parents);
    }

    @Override
    protected Kit<TwinStatusSearchPredicateEntity, UUID> extractorChildren(TwinStatusSearchEntity parent) {
        return parent.getPredicateKit();
    }

    @Override
    protected UUID extractParentId(TwinStatusSearchEntity parent) {
        return parent.getId();
    }

    /** No explicit target: duplicate in place, under the twin status search config of the original. */
    @Override
    protected UUID extractOriginalParentId(TwinStatusSearchPredicateEntity original) {
        return original.getTwinStatusSearchId();
    }

    @Override
    protected void setNewParentEntity(TwinStatusSearchPredicateEntity newEntity, TwinStatusSearchEntity parentEntity) {
        newEntity
                .setTwinStatusSearchId(parentEntity.getId())
                .setTwinStatusSearch(parentEntity);
    }

    @Override
    protected TwinStatusSearchPredicateEntity createNewEntity(TwinStatusSearchPredicateDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        TwinStatusSearchPredicateEntity original = duplicate.getOriginalEntity();
        // the target twin status search config must be editable: a copy can not be added to a system (read-only) one
        twinStatusSearchConfigService.checkEditable(duplicate.getNewParentEntity());
        return new TwinStatusSearchPredicateEntity()
                .setId(UuidUtils.generate())
                .setTwinStatusSearchId(original.getTwinStatusSearchId()) // overwritten by setNewParentEntity
                .setStatusFinderFeaturerId(original.getStatusFinderFeaturerId())
                .setStatusFinderParams(original.getStatusFinderParams() != null ? new HashMap<>(original.getStatusFinderParams()) : null);
    }
}
