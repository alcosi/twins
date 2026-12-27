package org.twins.core.service.search;

import java.sql.Timestamp;
import java.time.Instant;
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
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.TwinSearchConfigDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.twin.TwinSearchConfigService;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwinSearchConfigDuplicateService extends EntityDuplicateService<TwinSearchConfigDuplicate, TwinSearchEntity, Void> {
    @Lazy
    private final TwinSearchConfigService twinSearchConfigService;
    @Lazy
    private final TwinSearchPredicateDuplicateService twinSearchPredicateDuplicateService;
    @Lazy
    private final TwinSearchSortDuplicateService twinSearchSortDuplicateService;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<TwinSearchEntity> entityService() {
        return twinSearchConfigService;
    }

    @Override
    protected Class<TwinSearchEntity> getEntityClass() {
        return TwinSearchEntity.class;
    }

    @Override
    protected TwinSearchConfigDuplicate createNewDuplicate() {
        return new TwinSearchConfigDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<TwinSearchConfigDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (TwinSearchConfigDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "twin search config[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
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
    protected Kit<TwinSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected void setNewParentEntity(TwinSearchEntity newEntity, Void parentEntity) {
        // no parent
    }

    @Override
    protected List<ChildCascade<TwinSearchConfigDuplicate, TwinSearchEntity>> childCascades() {
        return List.of(
                new ChildCascade<>(TwinSearchConfigDuplicate::isDuplicatePredicates, twinSearchPredicateDuplicateService),
                new ChildCascade<>(TwinSearchConfigDuplicate::isDuplicateSorts, twinSearchSortDuplicateService)
        );
    }

    @Override
    protected TwinSearchEntity createNewEntity(TwinSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        TwinSearchEntity original = duplicate.getOriginalEntity();
        // twinSearchAliasId is deliberately not copied: a second search under the same alias would change what the alias resolves to
        // the copy always lands in the current domain, also when the original is a system (domain-less) row
        return new TwinSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(StringUtils.isNotBlank(duplicate.getNewName()) ? duplicate.getNewName() : original.getName())
                .setDescription(original.getDescription())
                .setPermissionId(original.getPermissionId())
                .setForceSorting(original.getForceSorting())
                .setHeadTwinSearchId(original.getHeadTwinSearchId())
                .setCreatedAt(Timestamp.from(Instant.now()))
                .setTwinSearchExecutorFeaturerId(original.getTwinSearchExecutorFeaturerId())
                .setTwinSearchExecutorParams(original.getTwinSearchExecutorParams() != null ? new HashMap<>(original.getTwinSearchExecutorParams()) : null);
    }
}
