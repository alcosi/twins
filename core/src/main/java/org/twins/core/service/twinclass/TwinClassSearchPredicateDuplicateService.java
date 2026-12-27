package org.twins.core.service.twinclass;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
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
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwinClassSearchPredicateDuplicateService extends EntityDuplicateService<TwinClassSearchPredicateDuplicate, TwinClassSearchPredicateEntity, TwinClassSearchEntity> {
    @Lazy
    private final TwinClassSearchPredicateService twinClassSearchPredicateService;
    @Lazy
    private final TwinClassSearchConfigService twinClassSearchConfigService;

    @Override
    protected EntitySecureFindServiceImpl<TwinClassSearchPredicateEntity> entityService() {
        return twinClassSearchPredicateService;
    }

    @Override
    protected Class<TwinClassSearchPredicateEntity> getEntityClass() {
        return TwinClassSearchPredicateEntity.class;
    }

    @Override
    protected TwinClassSearchPredicateDuplicate createNewDuplicate() {
        return new TwinClassSearchPredicateDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<TwinClassSearchPredicateDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (TwinClassSearchPredicateDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "twin class search predicate[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
        }
    }

    @Override
    protected EntitySecureFindServiceImpl<TwinClassSearchEntity> entityParentService() {
        return twinClassSearchConfigService;
    }

    @Override
    protected Set<Class<?>> commitAfter() {
        return Set.of(TwinClassSearchEntity.class);
    }

    @Override
    protected void loadFor(Collection<TwinClassSearchEntity> parents) {
        twinClassSearchConfigService.loadPredicateKit(parents);
    }

    @Override
    protected Kit<TwinClassSearchPredicateEntity, UUID> extractorChildren(TwinClassSearchEntity parent) {
        return parent.getPredicateKit();
    }

    @Override
    protected UUID extractParentId(TwinClassSearchEntity parent) {
        return parent.getId();
    }

    /** No explicit target: duplicate in place, under the twin class search config of the original. */
    @Override
    protected UUID extractOriginalParentId(TwinClassSearchPredicateEntity original) {
        return original.getTwinClassSearchId();
    }

    @Override
    protected void setNewParentEntity(TwinClassSearchPredicateEntity newEntity, TwinClassSearchEntity parentEntity) {
        newEntity
                .setTwinClassSearchId(parentEntity.getId())
                .setTwinClassSearch(parentEntity);
    }

    @Override
    protected TwinClassSearchPredicateEntity createNewEntity(TwinClassSearchPredicateDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        TwinClassSearchPredicateEntity original = duplicate.getOriginalEntity();
        // the target twin class search config must be editable: a copy can not be added to a system (read-only) one
        twinClassSearchConfigService.checkEditable(duplicate.getNewParentEntity());
        return new TwinClassSearchPredicateEntity()
                .setId(UuidUtils.generate())
                .setTwinClassSearchId(original.getTwinClassSearchId()) // overwritten by setNewParentEntity
                .setClassFinderFeaturerId(original.getClassFinderFeaturerId())
                .setClassFinderParams(original.getClassFinderParams() != null ? new HashMap<>(original.getClassFinderParams()) : null);
    }
}
