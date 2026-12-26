package org.twins.core.service.search;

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
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.TwinSearchAliasDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;
import org.twins.core.service.auth.AuthService;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwinSearchAliasDuplicateService extends EntityDuplicateService<TwinSearchAliasDuplicate, TwinSearchAliasEntity, Void> {
    @Lazy
    private final TwinSearchAliasService twinSearchAliasService;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<TwinSearchAliasEntity> entityService() {
        return twinSearchAliasService;
    }

    @Override
    protected Class<TwinSearchAliasEntity> getEntityClass() {
        return TwinSearchAliasEntity.class;
    }

    @Override
    protected TwinSearchAliasDuplicate createNewDuplicate() {
        return new TwinSearchAliasDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.TWIN_SEARCH_ALIAS_ALREADY_IN_USE;
    }

    @Override
    protected void validateKeyUniqueness(Collection<TwinSearchAliasDuplicate> duplicates) throws ServiceException {
        super.validateKeyUniqueness(duplicates);
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (TwinSearchAliasDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "twin search alias[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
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
    protected Kit<TwinSearchAliasEntity, UUID> extractorChildren(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected void setNewParentEntity(TwinSearchAliasEntity newEntity, Void parentEntity) {
        // no parent
    }

    @Override
    protected TwinSearchAliasEntity createNewEntity(TwinSearchAliasDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        TwinSearchAliasEntity original = duplicate.getOriginalEntity();
        UUID domainId = authService.getApiUser().getDomainId();
        String alias = resolveKey(duplicate);
        twinSearchAliasService.checkAliasFree(domainId, alias, null);
        // the copy always lands in the current domain, also when the original is a system (domain-less) row
        return new TwinSearchAliasEntity()
                .setId(UuidUtils.generate())
                .setDomainId(domainId)
                .setAlias(alias)
                .setTwinSearchDetectorFeaturerId(original.getTwinSearchDetectorFeaturerId())
                .setTwinSearchDetectorParams(original.getTwinSearchDetectorParams() != null ? new HashMap<>(original.getTwinSearchDetectorParams()) : null);
    }
}
