package org.twins.core.service.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.user.*;
import org.twins.core.domain.search.BasicSearchList;
import org.twins.core.domain.search.UserSearch;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.UserGroupField;
import org.twins.core.enums.sort.UserSortField;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.featurer.user.finder.UserFinder;
import org.twins.core.featurer.user.sorter.UserSorter;
import org.twins.core.service.ConfiguredSearchService;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.BooleanUtils;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.UuidUtils;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.domain.searchconfig.UserSearchConfigCreate;
import org.twins.core.domain.searchconfig.UserSearchConfigUpdate;
import org.twins.core.exception.ErrorCodeTwins;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserSearchConfigService extends ConfiguredSearchService<UserSearchEntity, UserSearchPredicateEntity, UserSearch, UserEntity, UserSortField, UserGroupField> {
    private final UserSearchRepository userSearchRepository;
    private final UserSearchPredicateRepository userSearchPredicateRepository;
    private final UserSearchService userSearchService;
    private final UserRepository userRepository;

    @Override
    public CrudRepository<UserSearchEntity, UUID> entityRepository() {
        return userSearchRepository;
    }

    @Override
    public Function<UserSearchEntity, UUID> entityGetIdFunction() {
        return UserSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(UserSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logShort(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(UserSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.UserSearch.UNLIMITED;
    }

    @Override
    protected UserSearchService entitySearchService() {
        return userSearchService;
    }

    @Override
    protected List<UserSearchPredicateEntity> loadPredicates(UserSearchEntity searchEntity) {
        return userSearchPredicateRepository.findByUserSearchId(searchEntity.getId());
    }

    @Override
    protected Class<? extends SearchFinder<UserSearch>> finderClass() {
        return UserFinder.class;
    }

    @Override
    protected Class<? extends SearchSorter<UserEntity>> sorterClass() {
        return UserSorter.class;
    }

    @Override
    protected JpaSpecificationExecutor<UserEntity> searchExecutor() {
        return userRepository;
    }

    /** childTwinSearches narrowing cannot be expressed by the generic @SearchFilter scan. */
    @Override
    protected void narrowSearchSpecific(UserSearch mainSearch, UserSearch narrowSearch) {
        if (narrowSearch.getChildTwinSearches() == null) {
            return;
        }
        if (mainSearch.getChildTwinSearches() == null) {
            mainSearch.setChildTwinSearches(narrowSearch.getChildTwinSearches());
        } else {
            BasicSearchList mainChild = mainSearch.getChildTwinSearches();
            BasicSearchList narrowChild = narrowSearch.getChildTwinSearches();

            if (mainChild.getSearches() != null && narrowChild.getSearches() != null) {
                mainChild.getSearches().retainAll(narrowChild.getSearches());
            }

            mainChild.setMatchAll(mainChild.isMatchAll() || narrowChild.isMatchAll());
        }
    }

    /** System rows (domain_id IS NULL, incl. UNLIMITED) are readable from every domain but never editable. */
    public void checkEditable(UserSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " is a system configured search and can not be changed");
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<UserSearchEntity> createUserSearchConfigs(List<UserSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        UUID domainId = authService.getApiUser().getDomainId();
        List<UserSearchEntity> entities = new ArrayList<>(createList.size());
        for (UserSearchConfigCreate create : createList) {
            UserSearchEntity entity = create.getUserSearchConfig();
            HashMap<String, String> userSorterParams = entity.getUserSorterParams() != null ? entity.getUserSorterParams() : new HashMap<>();
            featurerService.checkValid(entity.getUserSorterFeaturerId(), userSorterParams, UserSorter.class);
            entity.setUserSorterParams(featurerService.prepareForStore(entity.getUserSorterFeaturerId(), userSorterParams));
            entity.setForceSorting(BooleanUtils.isTrue(entity.getForceSorting()));
            entity.setId(UuidUtils.generate());
            entity.setDomainId(domainId);
            entities.add(entity);
        }
        List<UserSearchEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<UserSearchEntity> updateUserSearchConfigs(List<UserSearchConfigUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<UserSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getUserSearchConfig().getId())
                .collect(Collectors.toList()));
        ChangesHelperMulti<UserSearchEntity> changes = new ChangesHelperMulti<>();
        for (UserSearchConfigUpdate update : updateList) {
            UserSearchEntity src = update.getUserSearchConfig();
            UserSearchEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByEntity(src, dbEntity, UserSearchEntity::getName, UserSearchEntity::setName, UserSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, UserSearchEntity::getForceSorting, UserSearchEntity::setForceSorting, UserSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerFieldStrict(dbEntity, src.getUserSorterFeaturerId(), src.getUserSorterParams(),
                    UserSearchEntity::getUserSorterFeaturerId, UserSearchEntity::setUserSorterFeaturerId,
                    UserSearchEntity::getUserSorterParams, UserSearchEntity::setUserSorterParams,
                    UserSearchEntity.Fields.userSorterFeaturerId, UserSearchEntity.Fields.userSorterParams,
                    UserSorter.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteUserSearchConfigs(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<UserSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        for (UserSearchEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        // children first: the FK to the header is not ON DELETE CASCADE in every table
        userSearchPredicateRepository.deleteByUserSearchIdIn(dbEntitiesKit.getIdSet());
        deleteSafeOrInUse(dbEntitiesKit.getIdSet(), "user search config is still referenced by other settings and can not be deleted");
    }

    public void loadPredicateKit(UserSearchEntity entity) {
        loadPredicateKit(Collections.singletonList(entity));
    }

    public void loadPredicateKit(Collection<UserSearchEntity> entities) {
        loadKit(entities,
                UserSearchEntity::getId,
                UserSearchEntity::getPredicateKit,
                UserSearchEntity::setPredicateKit,
                userSearchPredicateRepository::findByUserSearchIdIn,
                UserSearchPredicateEntity::getId,
                UserSearchPredicateEntity::getUserSearchId,
                UserSearchPredicateEntity::setUserSearch);
    }
}
