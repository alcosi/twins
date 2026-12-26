package org.twins.core.service.worklog;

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
import org.twins.core.dao.worklog.WorklogSearchEntity;
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorklogSearchPredicateDuplicateService extends EntityDuplicateService<WorklogSearchPredicateDuplicate, WorklogSearchPredicateEntity, WorklogSearchEntity> {
    @Lazy
    private final WorklogSearchPredicateService worklogSearchPredicateService;
    @Lazy
    private final WorklogSearchConfigService worklogSearchConfigService;

    @Override
    protected EntitySecureFindServiceImpl<WorklogSearchPredicateEntity> entityService() {
        return worklogSearchPredicateService;
    }

    @Override
    protected Class<WorklogSearchPredicateEntity> getEntityClass() {
        return WorklogSearchPredicateEntity.class;
    }

    @Override
    protected WorklogSearchPredicateDuplicate createNewDuplicate() {
        return new WorklogSearchPredicateDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<WorklogSearchPredicateDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (WorklogSearchPredicateDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "worklog search predicate[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
        }
    }

    @Override
    protected EntitySecureFindServiceImpl<WorklogSearchEntity> entityParentService() {
        return worklogSearchConfigService;
    }

    @Override
    protected Set<Class<?>> commitAfter() {
        return Set.of(WorklogSearchEntity.class);
    }

    @Override
    protected void loadFor(Collection<WorklogSearchEntity> parents) {
        worklogSearchConfigService.loadPredicateKit(parents);
    }

    @Override
    protected Kit<WorklogSearchPredicateEntity, UUID> extractorChildren(WorklogSearchEntity parent) {
        return parent.getPredicateKit();
    }

    @Override
    protected UUID extractParentId(WorklogSearchEntity parent) {
        return parent.getId();
    }

    /** No explicit target: duplicate in place, under the worklog search config of the original. */
    @Override
    protected UUID extractOriginalParentId(WorklogSearchPredicateEntity original) {
        return original.getWorklogSearchId();
    }

    @Override
    protected void setNewParentEntity(WorklogSearchPredicateEntity newEntity, WorklogSearchEntity parentEntity) {
        newEntity
                .setWorklogSearchId(parentEntity.getId())
                .setWorklogSearch(parentEntity);
    }

    @Override
    protected WorklogSearchPredicateEntity createNewEntity(WorklogSearchPredicateDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        WorklogSearchPredicateEntity original = duplicate.getOriginalEntity();
        // the target worklog search config must be editable: a copy can not be added to a system (read-only) one
        worklogSearchConfigService.checkEditable(duplicate.getNewParentEntity());
        return new WorklogSearchPredicateEntity()
                .setId(UuidUtils.generate())
                .setWorklogSearchId(original.getWorklogSearchId()) // overwritten by setNewParentEntity
                .setWorklogFinderFeaturerId(original.getWorklogFinderFeaturerId())
                .setWorklogFinderParams(original.getWorklogFinderParams() != null ? new HashMap<>(original.getWorklogFinderParams()) : null);
    }
}
