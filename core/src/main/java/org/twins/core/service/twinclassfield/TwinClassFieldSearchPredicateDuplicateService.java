package org.twins.core.service.twinclassfield;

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
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwinClassFieldSearchPredicateDuplicateService extends EntityDuplicateService<TwinClassFieldSearchPredicateDuplicate, TwinClassFieldSearchPredicateEntity, TwinClassFieldSearchEntity> {
    @Lazy
    private final TwinClassFieldSearchPredicateService twinClassFieldSearchPredicateService;
    @Lazy
    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;

    @Override
    protected EntitySecureFindServiceImpl<TwinClassFieldSearchPredicateEntity> entityService() {
        return twinClassFieldSearchPredicateService;
    }

    @Override
    protected Class<TwinClassFieldSearchPredicateEntity> getEntityClass() {
        return TwinClassFieldSearchPredicateEntity.class;
    }

    @Override
    protected TwinClassFieldSearchPredicateDuplicate createNewDuplicate() {
        return new TwinClassFieldSearchPredicateDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<TwinClassFieldSearchPredicateDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (TwinClassFieldSearchPredicateDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "twin class field search predicate[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
        }
    }

    @Override
    protected EntitySecureFindServiceImpl<TwinClassFieldSearchEntity> entityParentService() {
        return twinClassFieldSearchConfigService;
    }

    @Override
    protected Set<Class<?>> commitAfter() {
        return Set.of(TwinClassFieldSearchEntity.class);
    }

    @Override
    protected void loadFor(Collection<TwinClassFieldSearchEntity> parents) {
        twinClassFieldSearchConfigService.loadPredicateKit(parents);
    }

    @Override
    protected Kit<TwinClassFieldSearchPredicateEntity, UUID> extractorChildren(TwinClassFieldSearchEntity parent) {
        return parent.getPredicateKit();
    }

    @Override
    protected UUID extractParentId(TwinClassFieldSearchEntity parent) {
        return parent.getId();
    }

    /** No explicit target: duplicate in place, under the twin class field search config of the original. */
    @Override
    protected UUID extractOriginalParentId(TwinClassFieldSearchPredicateEntity original) {
        return original.getTwinClassFieldSearchId();
    }

    @Override
    protected void setNewParentEntity(TwinClassFieldSearchPredicateEntity newEntity, TwinClassFieldSearchEntity parentEntity) {
        newEntity
                .setTwinClassFieldSearchId(parentEntity.getId())
                .setTwinClassFieldSearch(parentEntity);
    }

    @Override
    protected TwinClassFieldSearchPredicateEntity createNewEntity(TwinClassFieldSearchPredicateDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        TwinClassFieldSearchPredicateEntity original = duplicate.getOriginalEntity();
        // the target twin class field search config must be editable: a copy can not be added to a system (read-only) one
        twinClassFieldSearchConfigService.checkEditable(duplicate.getNewParentEntity());
        return new TwinClassFieldSearchPredicateEntity()
                .setId(UuidUtils.generate())
                .setTwinClassFieldSearchId(original.getTwinClassFieldSearchId()) // overwritten by setNewParentEntity
                .setFieldFinderFeaturerId(original.getFieldFinderFeaturerId())
                .setFieldFinderParams(original.getFieldFinderParams() != null ? new HashMap<>(original.getFieldFinderParams()) : null);
    }
}
