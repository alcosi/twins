package org.twins.core.service.user;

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
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.UserSearchConfigDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;
import org.twins.core.service.auth.AuthService;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserSearchConfigDuplicateService extends EntityDuplicateService<UserSearchConfigDuplicate, UserSearchEntity, Void> {
    @Lazy
    private final UserSearchConfigService userSearchConfigService;
    @Lazy
    private final UserSearchPredicateDuplicateService userSearchPredicateDuplicateService;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<UserSearchEntity> entityService() {
        return userSearchConfigService;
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
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<UserSearchConfigDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (UserSearchConfigDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "user search config[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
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
    protected Kit<UserSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected void setNewParentEntity(UserSearchEntity newEntity, Void parentEntity) {
        // no parent
    }

    @Override
    protected List<ChildCascade<UserSearchConfigDuplicate, UserSearchEntity>> childCascades() {
        return List.of(
                new ChildCascade<>(UserSearchConfigDuplicate::isDuplicatePredicates, userSearchPredicateDuplicateService)
        );
    }

    @Override
    protected UserSearchEntity createNewEntity(UserSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        UserSearchEntity original = duplicate.getOriginalEntity();
        // the copy always lands in the current domain, also when the original is a system (domain-less) row
        return new UserSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(StringUtils.isNotBlank(duplicate.getNewName()) ? duplicate.getNewName() : original.getName())
                .setForceSorting(original.getForceSorting())
                .setUserSorterFeaturerId(original.getUserSorterFeaturerId())
                .setUserSorterParams(original.getUserSorterParams() != null ? new HashMap<>(original.getUserSorterParams()) : null);
    }
}
