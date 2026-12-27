package org.twins.core.service.twinstatus;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;
import org.twins.core.service.auth.AuthService;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwinStatusSearchConfigDuplicateService extends EntityDuplicateService<TwinStatusSearchConfigDuplicate, TwinStatusSearchEntity, Void> {
    @Lazy
    private final TwinStatusSearchConfigService twinStatusSearchConfigService;
    @Lazy
    private final TwinStatusSearchPredicateDuplicateService twinStatusSearchPredicateDuplicateService;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<TwinStatusSearchEntity> entityService() {
        return twinStatusSearchConfigService;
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
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<TwinStatusSearchConfigDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (TwinStatusSearchConfigDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "twin status search config[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
        }
    }

    @Override
    protected EntitySecureFindServiceImpl<Void> entityParentService() {
        return null; // top-level entity
    }

    @Override
    protected void loadFor(Collection<Void> parents) {
        // top-level entity — no parent, nothing to load
    }

    @Override
    protected Kit<TwinStatusSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected void setNewParentEntity(TwinStatusSearchEntity newEntity, Void parentEntity) {
        // no parent
    }

    @Override
    protected List<ChildCascade<TwinStatusSearchConfigDuplicate, TwinStatusSearchEntity>> childCascades() {
        return List.of(
                new ChildCascade<>(TwinStatusSearchConfigDuplicate::isDuplicatePredicates, twinStatusSearchPredicateDuplicateService)
        );
    }

    @Override
    protected TwinStatusSearchEntity createNewEntity(TwinStatusSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        TwinStatusSearchEntity original = duplicate.getOriginalEntity();
        // the copy always lands in the current domain, also when the original is a system (domain-less) row
        return new TwinStatusSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(StringUtils.isNotBlank(duplicate.getNewName()) ? duplicate.getNewName() : original.getName())
                .setForceSorting(original.getForceSorting())
                .setStatusSorterFeaturerId(original.getStatusSorterFeaturerId())
                .setStatusSorterParams(original.getStatusSorterParams() != null ? new HashMap<>(original.getStatusSorterParams()) : null);
    }
}
