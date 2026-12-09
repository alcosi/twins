package org.twins.core.service.user;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.user.*;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.UserSearch;
import org.twins.core.domain.user.UserSearchConfigCreate;
import org.twins.core.domain.user.UserSearchConfigUpdate;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.UserGroupField;
import org.twins.core.enums.sort.UserSortField;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.featurer.user.finder.UserFinder;
import org.twins.core.featurer.user.sorter.UserSorter;
import org.twins.core.service.ConfiguredSearchService;

import java.util.*;
import java.util.function.Function;

@RequiredArgsConstructor
@Service
public class UserSearchConfigService extends ConfiguredSearchService<UserSearchEntity, UserSearchPredicateEntity, UserSearch, UserEntity, UserSortField, UserGroupField> {
    private final UserSearchRepository userSearchRepository;
    private final UserSearchPredicateRepository userSearchPredicateRepository;
    private final UserRepository userRepository;
    private final UserSearchService userSearchService;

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
        return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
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

    @Override
    protected UserSearchService entitySearchService() {
        return userSearchService;
    }

    /**
     * Batch create of configured searches. New searches always land in the caller's domain —
     * global (domain_id IS NULL) rows are managed via migrations only. Predicates are managed
     * via the dedicated predicate API.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<UserSearchEntity> createSearchConfigs(List<UserSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList)) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_CREATE_REQUEST_EMPTY, "configured search create request has no items");
        }
        ApiUser apiUser = authService.getApiUser();
        List<UserSearchEntity> searches = new ArrayList<>(createList.size());
        for (var create : createList) {
            HashMap<String, String> sorterParams = create.getSorterParams() != null ? create.getSorterParams() : new HashMap<>();
            validateAndPrepareFeaturer(create.getSorterFeaturerId(), sorterParams, UserSorter.class);
            var search = new UserSearchEntity()
                    .setId(UuidUtils.generate())
                    .setDomainId(apiUser.getDomainId())
                    .setName(create.getName())
                    .setForceSorting(Boolean.TRUE.equals(create.getForceSorting()))
                    .setUserSorterFeaturerId(create.getSorterFeaturerId())
                    .setUserSorterParams(sorterParams);
            validateEntityAndThrow(search, EntitySmartService.EntityValidateMode.beforeSave);
            searches.add(search);
        }
        userSearchRepository.saveAll(searches);
        return searches;
    }

    /**
     * Batch update with null-keeps-current semantics per field. Predicates are managed via the
     * dedicated predicate API.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<UserSearchEntity> updateSearchConfigs(List<UserSearchConfigUpdate> updates) throws ServiceException {
        if (CollectionUtils.isEmpty(updates)) {
            return Collections.emptyList();
        }
        Set<UUID> ids = new HashSet<>(updates.size());
        for (var update : updates) {
            if (update.getId() == null || !ids.add(update.getId())) {
                throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_DUPLICATE_ID, "duplicate or empty search id in update batch: " + update.getId());
            }
        }
        Kit<UserSearchEntity, UUID> searchesKit = findEntitiesSafe(new ArrayList<>(ids));
        ChangesHelperMulti<UserSearchEntity> changes = new ChangesHelperMulti<>();
        List<UserSearchEntity> allEntities = new ArrayList<>(updates.size());
        for (var update : updates) {
            var entity = searchesKit.get(update.getId());
            checkSystemReadOnly(entity);
            allEntities.add(entity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByValueIfNotNull(update.getName(), entity,
                    UserSearchEntity::getName, UserSearchEntity::setName, UserSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getForceSorting(), entity,
                    UserSearchEntity::getForceSorting, UserSearchEntity::setForceSorting, UserSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFeaturerField(entity, update.getSorterFeaturerId(), update.getSorterParams(),
                    UserSearchEntity::getUserSorterFeaturerId, UserSearchEntity::setUserSorterFeaturerId,
                    UserSearchEntity::getUserSorterParams, UserSearchEntity::setUserSorterParams,
                    UserSearchEntity.Fields.userSorterFeaturerId, UserSearchEntity.Fields.userSorterParams,
                    UserSorter.class, changesHelper);
            changes.add(entity, changesHelper);
        }
        updateSafe(changes);
        return allEntities;
    }

    /**
     * Global rows (domain_id IS NULL) ship with the platform and are read-only via API — the caller
     * is expected to duplicate one into their own domain and edit the copy.
     */
    protected void checkSystemReadOnly(UserSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_SYSTEM_READ_ONLY,
                    entity.logNormal() + " is a system configured search — duplicate it into your domain first");
        }
    }
}
