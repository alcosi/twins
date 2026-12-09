package org.twins.core.service.twin;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.KitUtils;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.search.*;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.twin.TwinSearchConfigDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.search.TwinSearchSortService;

import java.util.*;

/**
 * Duplicates twin configured searches (top-level, no parent entity). The copy always lands in the
 * caller's domain — this is also the escape hatch for editing platform-shipped global rows
 * ({@code domain_id IS NULL}), which are read-only via the update API. Predicate and sort rows are
 * copied verbatim after the header commit.
 */
@Service
@RequiredArgsConstructor
public class TwinSearchConfigDuplicateService extends EntityDuplicateService<TwinSearchConfigDuplicate, TwinSearchEntity, Void> {

    private final TwinSearchConfigService twinSearchConfigService;
    private final TwinSearchPredicateRepository twinSearchPredicateRepository;
    private final TwinSearchSortService twinSearchSortService;
    private final TwinSearchSortRepository twinSearchSortRepository;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<TwinSearchEntity> entityService() {
        return twinSearchConfigService;
    }

    @Override
    protected EntitySecureFindServiceImpl<Void> entityParentService() {
        return null; // top-level entity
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
        return ErrorCodeTwins.CONFIGURED_SEARCH_NAME_DUPLICATED;
    }

    @Override
    protected String generateKey(TwinSearchConfigDuplicate duplicate) {
        return duplicate.getOriginalEntity().getName() + " (copy)";
    }

    @Override
    protected TwinSearchEntity createNewEntity(TwinSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        var original = duplicate.getOriginalEntity();
        return new TwinSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(resolveKey(duplicate))
                .setDescription(original.getDescription())
                .setPermissionId(original.getPermissionId())
                .setTwinSearchAliasId(null) // the alias keeps pointing at the original — a copy must not steal it
                .setForceSorting(original.getForceSorting())
                .setHeadTwinSearchId(original.getHeadTwinSearchId())
                .setCreatedAt(original.getCreatedAt())
                .setTwinSearchExecutorFeaturerId(original.getTwinSearchExecutorFeaturerId())
                .setTwinSearchExecutorParams(original.getTwinSearchExecutorParams() != null ? new HashMap<>(original.getTwinSearchExecutorParams()) : null);
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public Collection<TwinSearchEntity> duplicate(Collection<TwinSearchConfigDuplicate> duplicates) throws ServiceException {
        var result = super.duplicate(duplicates);
        List<TwinSearchPredicateEntity> predicates = new ArrayList<>();
        List<TwinSearchSortEntity> sorts = new ArrayList<>();
        for (var duplicate : duplicates) {
            for (var original : twinSearchConfigService.loadPredicates(duplicate.getOriginalEntity())) {
                predicates.add(new TwinSearchPredicateEntity()
                        .setId(UuidUtils.generate())
                        .setTwinSearchId(duplicate.getNewEntity().getId())
                        .setDescription(original.getDescription())
                        .setTwinFinderFeaturerId(original.getTwinFinderFeaturerId())
                        .setTwinFinderParams(original.getTwinFinderParams() != null ? new HashMap<>(original.getTwinFinderParams()) : null));
            }
            twinSearchSortService.loadSorts(duplicate.getOriginalEntity());
            if (KitUtils.isNotEmpty(duplicate.getOriginalEntity().getSortKit())) {
                for (var original : duplicate.getOriginalEntity().getSortKit().getList()) {
                    sorts.add(new TwinSearchSortEntity()
                            .setId(UuidUtils.generate())
                            .setTwinSearchId(duplicate.getNewEntity().getId())
                            .setOrder(original.getOrder())
                            .setTwinClassFieldId(original.getTwinClassFieldId())
                            .setDirection(original.getDirection()));
                }
            }
        }
        twinSearchPredicateRepository.saveAll(predicates);
        twinSearchSortRepository.saveAll(sorts);
        return result;
    }

    @Override
    protected void loadFor(Collection<Void> parents) {
        // no parents — top-level entity
    }

    @Override
    protected Kit<TwinSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected void setNewParentEntity(TwinSearchEntity newEntity, Void parentEntity) {
        // no parent — top-level entity
    }
}
