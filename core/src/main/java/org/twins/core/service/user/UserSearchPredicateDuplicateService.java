package org.twins.core.service.user;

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
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.UserSearchPredicateDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserSearchPredicateDuplicateService extends EntityDuplicateService<UserSearchPredicateDuplicate, UserSearchPredicateEntity, UserSearchEntity> {
    @Lazy
    private final UserSearchPredicateService userSearchPredicateService;
    @Lazy
    private final UserSearchConfigService userSearchConfigService;

    @Override
    protected EntitySecureFindServiceImpl<UserSearchPredicateEntity> entityService() {
        return userSearchPredicateService;
    }

    @Override
    protected Class<UserSearchPredicateEntity> getEntityClass() {
        return UserSearchPredicateEntity.class;
    }

    @Override
    protected UserSearchPredicateDuplicate createNewDuplicate() {
        return new UserSearchPredicateDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<UserSearchPredicateDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (UserSearchPredicateDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "user search predicate[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
        }
    }

    @Override
    protected EntitySecureFindServiceImpl<UserSearchEntity> entityParentService() {
        return userSearchConfigService;
    }

    @Override
    protected Set<Class<?>> commitAfter() {
        return Set.of(UserSearchEntity.class);
    }

    @Override
    protected void loadFor(Collection<UserSearchEntity> parents) {
        userSearchConfigService.loadPredicateKit(parents);
    }

    @Override
    protected Kit<UserSearchPredicateEntity, UUID> extractorChildren(UserSearchEntity parent) {
        return parent.getPredicateKit();
    }

    @Override
    protected UUID extractParentId(UserSearchEntity parent) {
        return parent.getId();
    }

    /** No explicit target: duplicate in place, under the user search config of the original. */
    @Override
    protected UUID extractOriginalParentId(UserSearchPredicateEntity original) {
        return original.getUserSearchId();
    }

    @Override
    protected void setNewParentEntity(UserSearchPredicateEntity newEntity, UserSearchEntity parentEntity) {
        newEntity
                .setUserSearchId(parentEntity.getId())
                .setUserSearch(parentEntity);
    }

    @Override
    protected UserSearchPredicateEntity createNewEntity(UserSearchPredicateDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        UserSearchPredicateEntity original = duplicate.getOriginalEntity();
        // the target user search config must be editable: a copy can not be added to a system (read-only) one
        userSearchConfigService.checkEditable(duplicate.getNewParentEntity());
        return new UserSearchPredicateEntity()
                .setId(UuidUtils.generate())
                .setUserSearchId(original.getUserSearchId()) // overwritten by setNewParentEntity
                .setUserFinderFeaturerId(original.getUserFinderFeaturerId())
                .setUserFinderParams(original.getUserFinderParams() != null ? new HashMap<>(original.getUserFinderParams()) : null);
    }
}
