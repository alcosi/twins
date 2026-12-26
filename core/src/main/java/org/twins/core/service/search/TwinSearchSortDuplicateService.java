package org.twins.core.service.search;

import java.util.Collection;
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
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.TwinSearchSortDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;
import org.twins.core.service.twin.TwinSearchConfigService;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwinSearchSortDuplicateService extends EntityDuplicateService<TwinSearchSortDuplicate, TwinSearchSortEntity, TwinSearchEntity> {
    @Lazy
    private final TwinSearchSortService twinSearchSortService;
    @Lazy
    private final TwinSearchConfigService twinSearchConfigService;

    @Override
    protected EntitySecureFindServiceImpl<TwinSearchSortEntity> entityService() {
        return twinSearchSortService;
    }

    @Override
    protected Class<TwinSearchSortEntity> getEntityClass() {
        return TwinSearchSortEntity.class;
    }

    @Override
    protected TwinSearchSortDuplicate createNewDuplicate() {
        return new TwinSearchSortDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<TwinSearchSortDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (TwinSearchSortDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "twin search sort[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
        }
    }

    @Override
    protected EntitySecureFindServiceImpl<TwinSearchEntity> entityParentService() {
        return twinSearchConfigService;
    }

    @Override
    protected Set<Class<?>> commitAfter() {
        return Set.of(TwinSearchEntity.class);
    }

    @Override
    protected void loadFor(Collection<TwinSearchEntity> parents) {
        twinSearchSortService.loadSorts(parents);
    }

    @Override
    protected Kit<TwinSearchSortEntity, UUID> extractorChildren(TwinSearchEntity parent) {
        return parent.getSortKit();
    }

    @Override
    protected UUID extractParentId(TwinSearchEntity parent) {
        return parent.getId();
    }

    /** No explicit target: duplicate in place, under the twin search config of the original. */
    @Override
    protected UUID extractOriginalParentId(TwinSearchSortEntity original) {
        return original.getTwinSearchId();
    }

    @Override
    protected void setNewParentEntity(TwinSearchSortEntity newEntity, TwinSearchEntity parentEntity) {
        newEntity
                .setTwinSearchId(parentEntity.getId())
                .setSearch(parentEntity);
    }

    @Override
    protected TwinSearchSortEntity createNewEntity(TwinSearchSortDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        TwinSearchSortEntity original = duplicate.getOriginalEntity();
        // the target twin search config must be editable: a copy can not be added to a system (read-only) one
        twinSearchConfigService.checkEditable(duplicate.getNewParentEntity());
        return new TwinSearchSortEntity()
                .setId(UuidUtils.generate())
                .setTwinSearchId(original.getTwinSearchId()) // overwritten by setNewParentEntity
                .setOrder(original.getOrder())
                .setTwinClassFieldId(original.getTwinClassFieldId())
                .setDirection(original.getDirection());
    }
}
