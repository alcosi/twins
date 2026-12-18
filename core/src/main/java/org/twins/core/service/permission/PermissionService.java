package org.twins.core.service.permission;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGroupedObj;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.KeyUtils;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.TypedParameterTwins;
import org.twins.core.dao.i18n.I18nEntity;
import org.twins.core.dao.i18n.I18nTranslationEntity;
import org.twins.core.dao.permission.*;
import org.twins.core.dao.space.SpaceRoleUserEntity;
import org.twins.core.dao.space.SpaceRoleUserGroupEntity;
import org.twins.core.dao.space.SpaceRoleUserGroupRepository;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.dao.user.UserGroupEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.permission.PermissionCheckForTwinOverviewResult;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.i18n.I18nType;
import org.twins.core.enums.twin.TwinRole;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.TwinsEntitySecureFindService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.space.SpaceRoleUserService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.user.UserService;
import org.twins.core.service.usergroup.UserGroupFootprintService;
import org.twins.core.service.usergroup.UserGroupService;

import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class PermissionService extends TwinsEntitySecureFindService<PermissionEntity> {

    private final PermissionRepository permissionRepository;
    private final PermissionSchemaRepository permissionSchemaRepository;
    private final PermissionGrantUserRepository permissionGrantUserRepository;
    private final PermissionGrantUserGroupRepository permissionGrantUserGroupRepository;
    private final PermissionGrantTwinRoleRepository permissionGrantTwinRoleRepository;
    private final PermissionGrantSpaceRoleRepository permissionGrantSpaceRoleRepository;
    @Lazy
    private final PermissionGrantUserGroupService permissionGrantUserGroupService;
    private final SpaceRoleUserService spaceRoleUserService;
    private final SpaceRoleUserGroupRepository spaceRoleUserGroupRepository;
    private final I18nService i18nService;

    @Lazy
    private final TwinService twinService;
    @Lazy
    private final AuthService authService;
    private final UserGroupService userGroupService;
    private final UserGroupFootprintService userGroupFootprintService;
    @Lazy
    private final UserService userService;
    @Lazy
    private final EntitySmartService entitySmartService;
    private final PermissionGroupService permissionGroupService;
    private final PermissionCheckRequestCache permissionCheckRequestCache;
    private final ApiUser apiUser;

    @Override
    public CrudRepository<PermissionEntity, UUID> entityRepository() {
        return permissionRepository;
    }

    @Override
    public boolean isEntityReadDenied(PermissionEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public Function<PermissionEntity, UUID> entityGetIdFunction() {
        return PermissionEntity::getId;
    }

    @Override
    public BiFunction<UUID, String, Optional<PermissionEntity>> findByDomainIdAndKeyFunction() throws ServiceException {
        //todo that is not uniq safe! domain_id should be also added to permission entity
        return permissionRepository::findByPermissionGroupSpecOnly_DomainIdAndKey;
    }

    @Override
    public boolean validateEntity(PermissionEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getKey() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty key");
        if (entity.getPermissionGroupId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty permissionGroupId");
        switch (entityValidateMode) {
            case beforeSave:
                if (entity.getPermissionGroup() == null || !entity.getPermissionGroup().getId().equals(entity.getPermissionGroupId()))
                    entity.setPermissionGroup(permissionGroupService.findEntitySafe(entity.getPermissionGroupId()));
                if (entity.getPermissionGroup().getDomainId() == null)
                    return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " is system group. No permission can be added to such group");
                return permissionGroupService.validateEntity(entity.getPermissionGroup(), EntitySmartService.EntityValidateMode.afterRead); // this will check if domain correct
            case afterRead:
                // permissionGroup used to be fetched EAGER by the @ManyToOne; now it is a @Transient
                // runtime field — load it lazily before validation (no-op when already loaded)
                if (entity.getPermissionGroup() == null && entity.getPermissionGroupId() != null)
                    loadPermissionGroup(entity);
                return permissionGroupService.validateEntity(entity.getPermissionGroup(), EntitySmartService.EntityValidateMode.afterRead);
        }
        return true;
    }

    @Override
    protected void beforeReadChecks(Kit<PermissionEntity, UUID> entities, EntitySmartService.ReadPermissionCheckMode permissionCheckMode) throws ServiceException {
        // the base class skips this hook for the none mode (unsafe path): a secure load is safe here
        // permissionGroup used to be fetched EAGER by the @ManyToOne (one JOIN for the whole list). Pre-load it
        // here in ONE bulk query for the whole batch, so validateEntity(afterRead) below does not fall back to
        // a lazy load per entity (N+1: e.g. findPermissionsForUser = 1 + P queries, twin class list = 1 + L).
        loadPermissionGroup(entities.getCollection()); // base load(): no-op for already loaded groups
    }

    public UUID checkPermissionSchemaAllowed(UUID domainId, UUID businessAccountId, UUID permissionSchemaId) throws ServiceException {
        Optional<PermissionSchemaEntity> permissionSchemaEntity = permissionSchemaRepository.findById(permissionSchemaId);
        if (permissionSchemaEntity.isEmpty())
            throw new ServiceException(ErrorCodeTwins.UUID_UNKNOWN, "unknown permissionSchemaId[" + permissionSchemaId + "]");
        return checkPermissionSchemaAllowed(domainId, businessAccountId, permissionSchemaEntity.get());
    }

    public UUID checkPermissionSchemaAllowed(UUID domainId, UUID businessAccountId, PermissionSchemaEntity permissionSchemaEntity) throws ServiceException {
        if (permissionSchemaEntity == null)
            throw new ServiceException(ErrorCodeTwins.UUID_UNKNOWN, "unknown permissionSchemaId");
        if (!permissionSchemaEntity.getDomainId().equals(domainId))
            throw new ServiceException(ErrorCodeTwins.PERMISSION_SCHEMA_NOT_ALLOWED, permissionSchemaEntity.easyLog(EasyLoggable.Level.NORMAL) + " is not allowed in " + permissionSchemaEntity.getDomain() + "");
        if (permissionSchemaEntity.getBusinessAccountId() != null && !permissionSchemaEntity.getBusinessAccountId().equals(businessAccountId))
            throw new ServiceException(ErrorCodeTwins.PERMISSION_SCHEMA_NOT_ALLOWED, permissionSchemaEntity.easyLog(EasyLoggable.Level.NORMAL) + " is not allowed in " + permissionSchemaEntity.getBusinessAccount() + "]");
        return permissionSchemaEntity.getId();
    }

    public boolean hasPermission(TwinEntity twinEntity, UUID permissionId) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        userGroupService.loadGroupsForCurrentUser();
        return hasPermission(
                new PermissionDetectKey(
                        twinEntity.getTwinClassId(),
                        twinEntity.getPermissionSchemaId(),
                        twinEntity.getPermissionSchemaSpaceId(),
                        TwinService.isAssignee(twinEntity, apiUser),
                        TwinService.isCreator(twinEntity, apiUser)),
                permissionId);
    }

    public boolean hasPermission(PermissionDetectKey permissionDetectKey, UUID permissionId) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        if (currentUserHasPermission(permissionId))
            return true;
        userGroupService.loadGroupsForCurrentUser();
        PermissionCheckRequestCache.Key cacheKey = new PermissionCheckRequestCache.Key(
                apiUser.getUserId(),
                apiUser.getUser().getUserGroupsFootprint(),
                permissionDetectKey,
                permissionId);
        Boolean cached = permissionCheckRequestCache.get(cacheKey);
        if (cached != null)
            return cached;
        boolean result = permissionRepository.hasPermission(
                permissionDetectKey.getPermissionSchemaId(),
                permissionId,
                TypedParameterTwins.uuidNullable(permissionDetectKey.getPermissionSchemaSpaceId()),
                apiUser.getUserId(),
                apiUser.getUser().getUserGroupsFootprint(),
                permissionDetectKey.getTwinClassId(),
                permissionDetectKey.isAssignee,
                permissionDetectKey.isCreator);
        permissionCheckRequestCache.put(cacheKey, result);
        return result;
    }

    // permission_check_mater_batch takes the assignee/creator flags as scalar params,
    // so keys sharing the same role combination are merged into one SQL call
    record Roles(boolean isAssignee, boolean isCreator) {}

    public Map<PermissionDetectKey, Boolean> hasPermissionBatch(Map<PermissionDetectKey, UUID> permissionDetectKeys) throws ServiceException {
        if (permissionDetectKeys.isEmpty())
            return new HashMap<>();
        ApiUser apiUser = authService.getApiUser();
        userGroupService.loadGroupsForCurrentUser();
        UUID userGroupsFootprint = apiUser.getUser().getUserGroupsFootprint();
        Map<PermissionDetectKey, Boolean> result = new HashMap<>();
        Map<PermissionDetectKey, UUID> sqlNeeded = new LinkedHashMap<>();
        for (var permissionDetectKey : permissionDetectKeys.entrySet()) {
            if (currentUserHasPermission(permissionDetectKey.getValue())) {
                result.put(permissionDetectKey.getKey(), true);
                continue;
            }
            Boolean cached = permissionCheckRequestCache.get(new PermissionCheckRequestCache.Key(
                    apiUser.getUserId(), userGroupsFootprint, permissionDetectKey.getKey(), permissionDetectKey.getValue()));
            if (cached != null)
                result.put(permissionDetectKey.getKey(), cached);
            else
                sqlNeeded.put(permissionDetectKey.getKey(), permissionDetectKey.getValue());
        }
        if (sqlNeeded.isEmpty())
            return result;

        Map<Roles, List<PermissionDetectKey>> sqlNeededByRoles = new LinkedHashMap<>();
        for (PermissionDetectKey key : sqlNeeded.keySet()) {
            sqlNeededByRoles
                    .computeIfAbsent(new Roles(key.isAssignee, key.isCreator), k -> new ArrayList<>())
                    .add(key);
        }
        for (var rolesEntry : sqlNeededByRoles.entrySet()) {
            Roles roles = rolesEntry.getKey();
            List<PermissionDetectKey> keys = rolesEntry.getValue();
            List<PermissionRepository.PermissionMaterBatchResult> batchResults = permissionRepository.hasPermissionBatch(
                    toUuidArray(keys, PermissionDetectKey::getPermissionSchemaId),
                    toUuidArray(keys, sqlNeeded::get),
                    toUuidArray(keys, PermissionDetectKey::getPermissionSchemaSpaceId),
                    toUuidArray(keys, PermissionDetectKey::getTwinClassId),
                    roles.isCreator(),
                    roles.isAssignee(),
                    apiUser.getUserId(),
                    userGroupsFootprint);
            for (PermissionRepository.PermissionMaterBatchResult batchResult : batchResults) {
                PermissionDetectKey permissionDetectKey = new PermissionDetectKey(
                        batchResult.getTwinClassId(),
                        batchResult.getPermissionSchemaId(),
                        batchResult.getPermissionSpaceId(),
                        roles.isAssignee(),
                        roles.isCreator());
                boolean allowed = batchResult.isAllowed();
                result.put(permissionDetectKey, allowed);
                permissionCheckRequestCache.put(new PermissionCheckRequestCache.Key(
                        apiUser.getUserId(), userGroupsFootprint, permissionDetectKey, sqlNeeded.get(permissionDetectKey)), allowed);
            }
        }
        return result;
    }

    private static String toUuidArray(Collection<PermissionDetectKey> keys, Function<PermissionDetectKey, UUID> extractor) {
        return keys.stream()
                .map(extractor)
                .map(uuid -> uuid == null ? "NULL" : uuid.toString())
                .collect(Collectors.joining(",", "{", "}"));
    }

    public Map<PermissionDetectKey, List<TwinEntity>> convertToDetectKeys(Collection<TwinEntity> twinEntities) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        Map<PermissionDetectKey, List<TwinEntity>> detectKeys = new HashMap<>();
        PermissionDetectKey detectKey;
        for (TwinEntity twinEntity : twinEntities) {
            detectKey = new PermissionDetectKey(
                    twinEntity.getTwinClassId(),
                    twinEntity.getPermissionSchemaId(),
                    twinEntity.getPermissionSchemaSpaceId(),
                    TwinService.isAssignee(twinEntity, apiUser),
                    TwinService.isCreator(twinEntity, apiUser));
            detectKeys.computeIfAbsent(detectKey, k -> new ArrayList<>());
            detectKeys.get(detectKey).add(twinEntity);
        }
        return detectKeys;
    }

    /**
     * Twin permission schema is materialized on the twin row by DB triggers (TWINS-734:
     * permission_schema_detect(permission_schema_space_id, owner_business_account_id, twin_class_id) —
     * space -> business account -> domain). The materialized value is what the permission_check_mater
     * routine consumes (see hasPermission), so this method reads it directly instead of re-resolving
     * the chain from the current user context (which could disagree with the twin's own schema).
     */
    public PermissionSchemaEntity getCurrentPermissionSchema(TwinEntity twin) throws ServiceException {
        twinService.loadPermissionSchema(twin); // no-op when already loaded
        if (twin.getPermissionSchema() == null)
            throw new ServiceException(ErrorCodeTwins.PERMISSION_SCHEMA_NOT_SPECIFIED);
        return twin.getPermissionSchema();
    }

    @Transactional(rollbackFor = Throwable.class)
    public PermissionEntity createPermission(PermissionEntity createEntity, I18nEntity nameI18n, I18nEntity descriptionI18n) throws ServiceException {
        createEntity
                .setKey(KeyUtils.upperCaseNullSafe(createEntity.getKey(), ErrorCodeTwins.PERMISSION_KEY_INCORRECT))
                .setNameI18NId(i18nService.createI18nAndTranslations(I18nType.PERMISSION_NAME, nameI18n).getId())
                .setDescriptionI18NId(i18nService.createI18nAndTranslations(I18nType.PERMISSION_DESCRIPTION, descriptionI18n).getId());
        validateEntityAndThrow(createEntity, EntitySmartService.EntityValidateMode.beforeSave);
        return permissionRepository.save(createEntity);
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<PermissionEntity> createPermissions(List<PermissionEntity> createEntities, List<I18nEntity> namesI18n, List<I18nEntity> descriptionsI18n) throws ServiceException {
        List<PermissionEntity> created = new ArrayList<>(createEntities.size());
        for (int i = 0; i < createEntities.size(); i++)
            created.add(createPermission(createEntities.get(i), namesI18n.get(i), descriptionsI18n.get(i)));
        return created;
    }

    public Map<DefaultClassPermissionsPrefix, PermissionEntity> createDefaultPermissionsForNewInDomainClass(TwinClassEntity twinClassEntity) throws ServiceException {
        List<PermissionEntity> permissionsForSave = new ArrayList<>();
        PermissionGroupEntity permissionGroup = permissionGroupService.createDefaultPermissionGroupForNewInDomainClass(twinClassEntity);
        Map<DefaultClassPermissionsPrefix, PermissionEntity> newPermissions = new HashMap<>();
        for (DefaultClassPermissionsPrefix permissionPrefix : DefaultClassPermissionsPrefix.values()) {
            I18nEntity nameI18n = new I18nEntity().addTranslation(
                    new I18nTranslationEntity()
                            .setLocale(Locale.ENGLISH)
                            .setTranslation(twinClassEntity.getKey().toLowerCase().replace("_", " ") + " " + permissionPrefix.name().toLowerCase() + " permission")
            );

            I18nEntity descriptionI18n = new I18nEntity().addTranslation(
                    new I18nTranslationEntity()
                            .setLocale(Locale.ENGLISH)
                            .setTranslation(twinClassEntity.getKey().toLowerCase().replace("_", " ") + " " + permissionPrefix.name().toLowerCase() + " permission")
            );

            PermissionEntity permissionEntity = new PermissionEntity()
                    .setKey(twinClassEntity.getKey() + "_" + permissionPrefix)
                    .setPermissionGroupId(permissionGroup.getId())
                    .setPermissionGroup(permissionGroup)
                    .setNameI18NId(i18nService.createI18nAndTranslations(I18nType.PERMISSION_NAME, nameI18n).getId())
                    .setDescriptionI18NId(i18nService.createI18nAndTranslations(I18nType.PERMISSION_DESCRIPTION, descriptionI18n).getId());
            validateEntityAndThrow(permissionEntity, EntitySmartService.EntityValidateMode.beforeSave);
            permissionsForSave.add(permissionEntity);
            newPermissions.put(permissionPrefix, permissionEntity);
        }
        entitySmartService.saveAllAndLog(permissionsForSave, permissionRepository);
        return newPermissions;
    }

    @Transactional(rollbackFor = Throwable.class)
    public PermissionEntity updatePermission(PermissionEntity updateEntity, I18nEntity nameI18n, I18nEntity descriptionI18n) throws ServiceException {
        PermissionEntity dbEntity = findEntitySafe(updateEntity.getId());
        ChangesHelper changesHelper = new ChangesHelper();
        updatePermissionKey(updateEntity, dbEntity, changesHelper);
        updatePermissionGroupId(updateEntity, dbEntity, changesHelper);
        i18nService.updateI18nFieldForEntity(nameI18n, I18nType.PERMISSION_NAME, dbEntity, PermissionEntity::getNameI18NId, PermissionEntity::setNameI18NId, PermissionEntity.Fields.nameI18NId, changesHelper);
        i18nService.updateI18nFieldForEntity(descriptionI18n, I18nType.PERMISSION_DESCRIPTION, dbEntity, PermissionEntity::getDescriptionI18NId, PermissionEntity::setDescriptionI18NId, PermissionEntity.Fields.descriptionI18NId, changesHelper);
        return updateSafe(dbEntity, changesHelper);
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<PermissionEntity> updatePermissions(List<PermissionEntity> updateEntities, List<I18nEntity> namesI18n, List<I18nEntity> descriptionsI18n) throws ServiceException {
        List<PermissionEntity> updated = new ArrayList<>(updateEntities.size());
        for (int i = 0; i < updateEntities.size(); i++)
            updated.add(updatePermission(updateEntities.get(i), namesI18n.get(i), descriptionsI18n.get(i)));
        return updated;
    }

    private void updatePermissionGroupId(PermissionEntity updateEntity, PermissionEntity dbEntity, ChangesHelper changesHelper) throws ServiceException {
        if (!changesHelper.isChanged(PermissionEntity.Fields.permissionGroupId, dbEntity.getPermissionGroupId(), updateEntity.getPermissionGroupId()))
            return;
        dbEntity.setPermissionGroupId(updateEntity.getPermissionGroupId());
    }

    private void updatePermissionKey(PermissionEntity updateEntity, PermissionEntity dbEntity, ChangesHelper changesHelper) throws ServiceException {
        String newKey = KeyUtils.upperCaseNullFriendly(updateEntity.getKey(), ErrorCodeTwins.PERMISSION_KEY_INCORRECT);
        if (!changesHelper.isChanged(PermissionEntity.Fields.key, dbEntity.getKey(), newKey))
            return;
        dbEntity.setKey(newKey);
    }

    /**
    * Method for checking twin ref user permissions. Only for analyse.
    * Do not use it for checking permissions.
    * You must use permissioncheck postgress routine instead (hasPermission method in this service)
    * */
    public PermissionCheckForTwinOverviewResult checkTwinAndUserForPermissions(UUID userId, UUID twinId, UUID permissionId) throws ServiceException {
        PermissionCheckForTwinOverviewResult result = new PermissionCheckForTwinOverviewResult();
        //detect permission
        TwinEntity twin = twinService.findEntitySafe(twinId);
        if (null == permissionId) {
            permissionId = twin.getViewPermissionId();
            if (null == permissionId) permissionId = twin.getTwinClass().getViewPermissionId();
            if (null == permissionId) throw new ServiceException(ErrorCodeTwins.TWIN_NOT_PROTECTED);
        }
        //permission
        PermissionEntity permission = findEntitySafe(permissionId);
        result.setPermission(permission);


        //detect permission schema


        PermissionSchemaEntity permissionSchema = getCurrentPermissionSchema(twin);
        result.setPermissionSchema(permissionSchema);


        //user permissions
        final boolean grantedForUser = permissionGrantUserRepository.existsByPermissionSchemaIdAndPermissionIdAndUserId(permissionSchema.getId(), permissionId, userId);
        result.setGrantedByUser(grantedForUser);

        //group permissions
        Kit<UserGroupEntity, UUID> groupsForUserKit = userGroupService.findGroupsForUser(userId);
        List<UserGroupEntity> grantedForGroups = new ArrayList<>();
        final List<PermissionGrantUserGroupEntity> grantedPermissions = permissionGrantUserGroupRepository.findByPermissionSchemaIdAndPermissionIdAndUserGroupIdIn(permissionSchema.getId(), permissionId, groupsForUserKit.getIdSet());
        permissionGrantUserGroupService.loadUserGroup(grantedPermissions);
        for (PermissionGrantUserGroupEntity grantedPermission : grantedPermissions)
            grantedForGroups.add(grantedPermission.getUserGroup());
        result.setGrantedByUserGroups(new Kit<>(grantedForGroups, UserGroupEntity::getId));

        //twin roles
        result.setGrantedByTwinRoles(new HashSet<>());
        List<PermissionGrantTwinRoleEntity> permissionsSchemaTwinRoleEntities = permissionGrantTwinRoleRepository.findByPermissionSchemaIdAndPermissionIdAndTwinClassId(permissionSchema.getId(), permissionId, twin.getTwinClassId());
        TwinEntity spaceTwin = null;
        if (null != twin.getPermissionSchemaSpaceId()) {
            spaceTwin = twin.getId().equals(twin.getPermissionSchemaSpaceId()) ? twin : twinService.findEntitySafe(twin.getPermissionSchemaSpaceId());
        }
        if (!permissionsSchemaTwinRoleEntities.isEmpty()) {
            for (PermissionGrantTwinRoleEntity permissionGrantTwinRoleEntity : permissionsSchemaTwinRoleEntities) {
                if (userId.equals(twin.getAssignerUserId()) && permissionGrantTwinRoleEntity.getGrantedToAssignee())
                    result.getGrantedByTwinRoles().add(TwinRole.assignee);
                if (twin.getCreatedByUserId().equals(userId) && permissionGrantTwinRoleEntity.getGrantedToCreator())
                    result.getGrantedByTwinRoles().add(TwinRole.creator);
                if (null != spaceTwin) {
                    if (null != spaceTwin.getAssignerUserId() && spaceTwin.getAssignerUserId().equals(userId) && permissionGrantTwinRoleEntity.getGrantedToSpaceAssignee())
                        result.getGrantedByTwinRoles().add(TwinRole.space_assignee);
                    if (null != spaceTwin.getCreatedByUserId() && spaceTwin.getCreatedByUserId().equals(userId) && permissionGrantTwinRoleEntity.getGrantedToSpaceCreator())
                        result.getGrantedByTwinRoles().add(TwinRole.space_creator);
                }
            }
        }
        //space role user and groups
        List<SpaceRoleUserEntity> grantedSpaceRoleUsers = new ArrayList<>();
        List<SpaceRoleUserGroupEntity> grantedSpaceRoleUserGroups = new ArrayList<>();
        if (spaceTwin != null) {
            final List<SpaceRoleUserEntity> spaceRoleUsers = spaceRoleUserService.findSpaceRoleUsersByTwinIdAndUserId(spaceTwin.getId(), userId);
            final List<SpaceRoleUserGroupEntity> spaceRoleUserGroups = spaceRoleUserGroupRepository.findAllByTwinIdAndUserGroupIdIn(spaceTwin.getId(), groupsForUserKit.getIdSet());
            final List<PermissionGrantSpaceRoleEntity> grantedForSpaceRoles = permissionGrantSpaceRoleRepository.findByPermissionId(permissionId);
            for (PermissionGrantSpaceRoleEntity grantedForSpaceRole : grantedForSpaceRoles) {
                for (SpaceRoleUserEntity spaceRoleUserEntity : spaceRoleUsers) if (spaceRoleUserEntity.getSpaceRoleId().equals(grantedForSpaceRole.getSpaceRoleId())) grantedSpaceRoleUsers.add(spaceRoleUserEntity);
                for (SpaceRoleUserGroupEntity spaceRoleUserGroup : spaceRoleUserGroups) if (spaceRoleUserGroup.getSpaceRoleId().equals(grantedForSpaceRole.getSpaceRoleId())) grantedSpaceRoleUserGroups.add(spaceRoleUserGroup);
            }
        }
        result.setGrantedBySpaceRoleUsers(new Kit<>(grantedSpaceRoleUsers, SpaceRoleUserEntity::getId));
        result.setGrantedBySpaceRoleUserGroups(new Kit<>(grantedSpaceRoleUserGroups, SpaceRoleUserGroupEntity::getId));
        return result;
    }

    @RequiredArgsConstructor
    @Getter
    @EqualsAndHashCode
    public static class PermissionDetectKey {
        final UUID twinClassId;
        final UUID permissionSchemaId;
        final UUID permissionSchemaSpaceId;
        final boolean isAssignee;
        final boolean isCreator;
    }

    public void checkTwinClassPermission(ApiUser apiUser, UUID twinClassId) {

    }

    public void checkTwinClassFieldPermission(TwinClassFieldEntity twinClassFieldEntity) {

    }

    public void loadPermissionGroup(PermissionEntity permission) throws ServiceException {
        loadPermissionGroup(Collections.singletonList(permission));
    }

    public void loadPermissionGroup(Collection<PermissionEntity> permissions) throws ServiceException {
        permissionGroupService.load(
                permissions,
                PermissionEntity::getPermissionGroupId,
                PermissionEntity::getPermissionGroup,
                PermissionEntity::setPermissionGroup
                );
    }

    public KitGroupedObj<PermissionEntity, UUID, UUID, PermissionGroupEntity> findPermissionsForCurrentUser() throws ServiceException {
        return findPermissionsForUser(apiUser.getUser());
    }

    public KitGroupedObj<PermissionEntity, UUID, UUID, PermissionGroupEntity> findPermissionsForUser(UUID userId) throws ServiceException {
        return findPermissionsForUser(userService.findEntitySafe(userId));
    }

    public KitGroupedObj<PermissionEntity, UUID, UUID, PermissionGroupEntity> findPermissionsForUser(UserEntity user) throws ServiceException {
        loadUserPermissions(user);
        var ret = new KitGroupedObj<>(PermissionEntity::getId, PermissionEntity::getPermissionGroupId, PermissionEntity::getPermissionGroup);
        if (CollectionUtils.isEmpty(user.getPermissions()))
            return ret;
        Kit<PermissionEntity, UUID> list = findEntitiesSafe(user.getPermissions());
        ret.addAll(list.getList());
        return ret;
    }

    private UUID detectPermissionSchemaId(ApiUser apiUser) throws ServiceException {
        UUID permissionSchemaId;
        if (apiUser.isBusinessAccountSpecified() && apiUser.getBusinessAccount() != null) {
            var domainBusinessAccountEntity = apiUser.getDomainBusinessAccount();
            permissionSchemaId = domainBusinessAccountEntity.getPermissionSchemaId();
        } else {
            permissionSchemaId = apiUser.getDomain().getPermissionSchemaId();
        }
        return permissionSchemaId;
    }

    public void checkUserIsCurrentOrHasPermission(UUID userId, boolean anyOf, Permissions... permissions) throws ServiceException {
        if (userId.equals(authService.getApiUser().getUserId())) {
            return;
        }
        Set<UUID> permissionIds = Arrays.stream(permissions)
                .map(Permissions::getId)
                .collect(Collectors.toSet());
        if (!currentUserHasPermission(anyOf, permissionIds)) {
            throw new ServiceException(ErrorCodeTwins.NO_REQUIRED_PERMISSION, "User does not have required permissions");
        }
    }

    public boolean currentUserHasPermission(UUID permissionId) throws ServiceException {
       return currentUserHasPermission(false, Set.of(permissionId));
    }

    public boolean currentUserHasPermission(Permissions permission) throws ServiceException {
        return currentUserHasPermission(false, Set.of(permission.getId()));
    }

    /**
     * Hardcoded permissions of system identities (schedulers acting on behalf of the platform) —
     * domain-independent, identical in every domain, no DB grants or user-group membership needed.
     * Checked before the regular user-permission resolution, so a system ApiUser never touches the
     * user_group/permission tables at all.
     */
    static final Map<UUID, Set<UUID>> SYSTEM_USER_PERMISSIONS = Map.of(
            SystemIds.User.NOTIFICATION_SCHEDULER, Set.of(Permissions.DOMAIN_TWINS_VIEW_ALL.getId())
    );

    public static boolean systemUserHasPermission(UUID userId, Permissions permission) {
        Set<UUID> systemPermissions = SYSTEM_USER_PERMISSIONS.get(userId);
        if (systemPermissions == null) {
            return false;
        }
        return systemPermissions.contains(permission.getId());
    }

    public static boolean systemUserHasPermission(UUID userId, boolean anyOf, Set<UUID> permissions) {
        Set<UUID> systemPermissions = SYSTEM_USER_PERMISSIONS.get(userId);
        if (systemPermissions == null) {
            return false;
        }
        return anyOf
                ? permissions.stream().anyMatch(systemPermissions::contains)
                : systemPermissions.containsAll(permissions);
    }

    public boolean currentUserHasPermission(boolean anyOf, Permissions... permissions) throws ServiceException {
        Set<UUID> permissionIds = Arrays.stream(permissions)
                .map(Permissions::getId)
                .collect(Collectors.toSet());
       return currentUserHasPermission(anyOf, permissionIds);
    }

    public boolean currentUserHasPermission(boolean anyOf, Set<UUID> permissions) throws ServiceException {
        if (CollectionUtils.isEmpty(permissions))
            return false;

        ApiUser apiUser = authService.getApiUser();
        if (!apiUser.isUserSpecified())
            return false;

        if (systemUserHasPermission(apiUser.getUserId(), anyOf, permissions))
            return true;

        loadUserPermissions(apiUser.getUser());
        return anyOf
            ? apiUser.getUser().getPermissions().stream().anyMatch(permissions::contains)
            : apiUser.getUser().getPermissions().containsAll(permissions);
    }

    /**
     * The single choke point for the {@link Permissions#DOMAIN_TWINS_VIEW_ALL} bypass (domain-wide
     * twin visibility across all business accounts), forked by thread type. The bypass applies when:
     * <ul>
     *   <li>the thread serves no HTTP request (schedulers, async) and the caller is a system
     *       identity with the hardcoded grant — no admin-area header can ever exist there; or</li>
     *   <li>the request was issued from the FE admin zone ({@code AdminArea} header, resolved via
     *       {@link ApiUser#isAdminArea()}) and the user holds the permission.</li>
     * </ul>
     * Everyone else falls back to normal permission checks (owner BA/user scope); in background
     * threads even permission holders get no bypass.
     * <p><b>Not a security boundary:</b> the {@code AdminArea} header is client-controlled — any
     * holder of the permission can set it. It only narrows where the permission takes effect;
     * the permission check remains the actual access control.
     */
    public boolean currentUserCanViewAllTwinsInDomain() throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        if (!apiUser.isUserSpecified())
            return false;
        if (apiUser.isRemoteRequest()) {
            return apiUser.isAdminArea() && currentUserHasPermission(Permissions.DOMAIN_TWINS_VIEW_ALL);
        } else {
            return systemUserHasPermission(apiUser.getUserId(), Permissions.DOMAIN_TWINS_VIEW_ALL);
        }
    }

    public void loadCurrentUserPermissions() throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        if (!apiUser.isUserSpecified())
            return;
        loadUserPermissions(apiUser.getUser());
    }

    public void loadUserPermissions(UserEntity user) throws ServiceException {
        if (user.getPermissions() != null)
            return;
        ApiUser apiUser = authService.getApiUser();
        // we check it here and not in loadCurrentUserPermissions method for more safety
        if (user.getId().equals(apiUser.getUserId()) && apiUser.getActAsUserStep() == ApiUser.ActAsUserStep.PERMISSION_CHECK_NEEDED) {
            loadUserPermissions(apiUser.getMachineUser()); // self-call, be careful
            if (!apiUser.getMachineUser().getPermissions().contains(Permissions.ACT_AS_USER.getId())) {
                throw new ServiceException(ErrorCodeTwins.NO_REQUIRED_PERMISSION, "Current user has not ACT_AS_USER permission");
            }
            apiUser.setActAsUserStep(ApiUser.ActAsUserStep.USER_GROUP_INVOLVE_NEEDED);
        }
        UUID permissionSchemaId = detectPermissionSchemaId(apiUser);
        user.setDetectedPermissionSchemaId(permissionSchemaId);
        userGroupService.loadGroups(user);
        if (user.getUserGroupsFootprint() == null) {
            Set<UUID> userGroupIds = user.getUserGroups().getIdSetSafe();
            if (CollectionUtils.isEmpty(userGroupIds)) {
                user.setUserGroupsFootprint(UuidUtils.NULLIFY_MARKER);
            } else {
                user.setUserGroupsFootprint(userGroupFootprintService.getOrCreateFootprint(userGroupIds));
            }
        }
        List<UUID> permissionList = permissionGrantUserRepository.findAllPermissionsForUser(permissionSchemaId, user.getId(), user.getUserGroupsFootprint());
        user.setPermissions(new HashSet<>(permissionList));
    }


    public void forceDeleteSchemas(UUID businessAccountId) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        UUID domainId = apiUser.getDomainId();

        List<UUID> schemasToDelete = permissionSchemaRepository.findAllByBusinessAccountIdAndDomainId(businessAccountId, domainId);
        entitySmartService.deleteAllAndLog(schemasToDelete, permissionSchemaRepository);
    }

    public enum DefaultClassPermissionsPrefix {
        VIEW, EDIT, CREATE, DELETE
    }

    public boolean canViewTwinsOwnedByBusinessAccounts(Set<UUID> businessAccountIds) throws ServiceException {
        if (businessAccountIds == null || currentUserCanViewAllTwinsInDomain())
            return true;
        else if (businessAccountIds.size() == 1 && businessAccountIds.contains(authService.getApiUser().getBusinessAccountId()))
            return true;
        else
            return false; //todo perhaps we can check user BAs registration
    }

}

