package org.twins.core.service.user;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.dao.user.UserSearchPredicateRepository;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.user.UserSearchConfigDuplicate;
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
public class UserSearchConfigDuplicateService extends EntityDuplicateService<UserSearchConfigDuplicate, UserSearchEntity, Void> {

    private final UserSearchConfigService userSearchConfigService;
    private final UserSearchPredicateRepository userSearchPredicateRepository;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<UserSearchEntity> entityService() {
        return userSearchConfigService;
    }

    @Override
    protected EntitySecureFindServiceImpl<Void> entityParentService() {
        return null; // top-level entity
    }

    @Override
    protected Class<UserSearchEntity> getEntityClass() {
        return UserSearchEntity.class;
    }

    @Override
    protected UserSearchConfigDuplicate createNewDuplicate() {
        return new UserSearchConfigDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.CONFIGURED_SEARCH_NAME_DUPLICATED;
    }

    @Override
    protected String generateKey(UserSearchConfigDuplicate duplicate) {
        return duplicate.getOriginalEntity().getName() + " (copy)";
    }

    @Override
    protected UserSearchEntity createNewEntity(UserSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        var original = duplicate.getOriginalEntity();
        return new UserSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(resolveKey(duplicate))
                .setForceSorting(original.getForceSorting())
                .setUserSorterFeaturerId(original.getUserSorterFeaturerId())
                .setUserSorterParams(original.getUserSorterParams() != null ? new HashMap<>(original.getUserSorterParams()) : null);
    }

    @Override
    @Transactional(rollbackFor = Throwable.class)
    public Collection<UserSearchEntity> duplicate(Collection<UserSearchConfigDuplicate> duplicates) throws ServiceException {
        var result = super.duplicate(duplicates);
        List<UserSearchPredicateEntity> predicates = new ArrayList<>();
        for (var duplicate : duplicates) {
            for (var original : userSearchConfigService.loadPredicates(duplicate.getOriginalEntity())) {
                predicates.add(new UserSearchPredicateEntity()
                        .setId(UuidUtils.generate())
                        .setUserSearchId(duplicate.getNewEntity().getId())
                        .setUserFinderFeaturerId(original.getUserFinderFeaturerId())
                        .setUserFinderParams(original.getUserFinderParams() != null ? new HashMap<>(original.getUserFinderParams()) : null));
            }
        }
        userSearchPredicateRepository.saveAll(predicates);
        return result;
    }

    @Override
    protected void loadFor(Collection<Void> parents) {
        // no parents — top-level entity
    }

    @Override
    protected Kit<UserSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // never called for a top-level entity
    }

    @Override
    protected void setNewParentEntity(UserSearchEntity newEntity, Void parentEntity) {
        // no parent — top-level entity
    }
}
