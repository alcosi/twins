package org.twins.core.service.user;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.dao.user.UserSearchPredicateRepository;
import org.twins.core.domain.searchconfig.UserSearchPredicateCreate;
import org.twins.core.domain.searchconfig.UserSearchPredicateUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.user.finder.UserFinder;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class UserSearchPredicateService extends EntitySecureFindServiceImpl<UserSearchPredicateEntity> {
    private final UserSearchPredicateRepository userSearchPredicateRepository;
    @Lazy
    private final UserSearchConfigService userSearchConfigService;

    @Override
    public CrudRepository<UserSearchPredicateEntity, UUID> entityRepository() {
        return userSearchPredicateRepository;
    }

    @Override
    public Function<UserSearchPredicateEntity, UUID> entityGetIdFunction() {
        return UserSearchPredicateEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(UserSearchPredicateEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // the row has no domain of its own: it is readable only when its user search config is (the load runs the parent read check)
        loadUserSearch(entity);
        if (entity.getUserSearch() == null) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logNormal() + " has no accessible user search config");
            return true;
        }
        return false;
    }

    @Override
    public boolean validateEntity(UserSearchPredicateEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getUserSearchId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty userSearchId");
        if (entity.getUserFinderFeaturerId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty userFinderFeaturerId");
        return true;
    }

    public void loadUserSearch(UserSearchPredicateEntity entity) throws ServiceException {
        loadUserSearch(Collections.singletonList(entity));
    }

    public void loadUserSearch(Collection<UserSearchPredicateEntity> entities) throws ServiceException {
        userSearchConfigService.load(entities,
                UserSearchPredicateEntity::getUserSearchId,
                UserSearchPredicateEntity::getUserSearch,
                UserSearchPredicateEntity::setUserSearch);
    }

    /** The row is editable only when its user search config is (system rows are read-only). */
    private void checkEditable(UserSearchPredicateEntity entity) throws ServiceException {
        if (entity.getUserSearch() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " has no accessible user search config");
        userSearchConfigService.checkEditable(entity.getUserSearch());
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<UserSearchPredicateEntity> createUserSearchPredicates(List<UserSearchPredicateCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        // one bulk read of the parents: also the domain read check for every referenced user search config
        Kit<UserSearchEntity, UUID> parentKit = userSearchConfigService.findEntitiesSafe(createList.stream()
                .map(create -> create.getUserSearchPredicate().getUserSearchId())
                .collect(Collectors.toSet()));
        List<UserSearchPredicateEntity> entities = new ArrayList<>(createList.size());
        for (UserSearchPredicateCreate create : createList) {
            UserSearchPredicateEntity entity = create.getUserSearchPredicate();
            entity.setUserSearch(parentKit.get(entity.getUserSearchId()));
            checkEditable(entity);
            HashMap<String, String> userFinderParams = entity.getUserFinderParams() != null ? entity.getUserFinderParams() : new HashMap<>();
            featurerService.checkValid(entity.getUserFinderFeaturerId(), userFinderParams, UserFinder.class);
            entity.setUserFinderParams(featurerService.prepareForStore(entity.getUserFinderFeaturerId(), userFinderParams));
            entity.setId(UuidUtils.generate());
            entities.add(entity);
        }
        List<UserSearchPredicateEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<UserSearchPredicateEntity> updateUserSearchPredicates(List<UserSearchPredicateUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<UserSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getUserSearchPredicate().getId())
                .collect(Collectors.toList()));
        loadUserSearch(dbEntitiesKit.getList());
        ChangesHelperMulti<UserSearchPredicateEntity> changes = new ChangesHelperMulti<>();
        for (UserSearchPredicateUpdate update : updateList) {
            UserSearchPredicateEntity src = update.getUserSearchPredicate();
            UserSearchPredicateEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFeaturerFieldStrict(dbEntity, src.getUserFinderFeaturerId(), src.getUserFinderParams(),
                    UserSearchPredicateEntity::getUserFinderFeaturerId, UserSearchPredicateEntity::setUserFinderFeaturerId,
                    UserSearchPredicateEntity::getUserFinderParams, UserSearchPredicateEntity::setUserFinderParams,
                    UserSearchPredicateEntity.Fields.userFinderFeaturerId, UserSearchPredicateEntity.Fields.userFinderParams,
                    UserFinder.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteUserSearchPredicates(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<UserSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        loadUserSearch(dbEntitiesKit.getList());
        for (UserSearchPredicateEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        deleteSafe(dbEntitiesKit.getIdSet());
    }
}
