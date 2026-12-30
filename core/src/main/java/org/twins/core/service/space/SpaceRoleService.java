package org.twins.core.service.space;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.permission.PermissionRepository;
import org.twins.core.dao.space.SpaceRoleEntity;
import org.twins.core.dao.space.SpaceRoleRepository;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.space.SpaceRoleCreate;
import org.twins.core.domain.space.SpaceRoleUpdate;
import org.twins.core.enums.i18n.I18nType;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.TwinsEntitySecureFindService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.businessaccount.BusinessAccountService;
import org.twins.core.service.domain.DomainBusinessAccountService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.user.UserSearchConfigService;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.StreamSupport;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class SpaceRoleService extends TwinsEntitySecureFindService<SpaceRoleEntity> {
    @Getter
    private final SpaceRoleRepository repository;

    @Lazy
    final EntitySmartService entitySmartService;

    @Lazy
    final AuthService authService;

    final SpaceRoleRepository spaceRoleRepository;
    private final I18nService i18nService;
    private final TwinClassService twinClassService;
    private final DomainBusinessAccountService domainBusinessAccountService;
    @Lazy
    private final BusinessAccountService businessAccountService;
    private final PermissionRepository permissionRepository;
    @Lazy
    private final PermissionService permissionService;
    @Lazy
    private final UserSearchConfigService userSearchConfigService;

    public void forceDeleteRoles(UUID businessAccountId) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        UUID domainId = apiUser.getDomainId();

        List<UUID> rolesToDelete = spaceRoleRepository.findAllByBusinessAccountIdAndDomainId(businessAccountId, domainId);
        entitySmartService.deleteAllAndLog(rolesToDelete, spaceRoleRepository);
    }

    public void loadTwinClass(SpaceRoleEntity src) throws ServiceException {
        loadTwinClass(Collections.singletonList(src));
    }

    public void loadTwinClass(Collection<SpaceRoleEntity> srcCollection) throws ServiceException {
        twinClassService.load(srcCollection,
                SpaceRoleEntity::getTwinClassId,
                SpaceRoleEntity::getTwinClass,
                SpaceRoleEntity::setTwinClass);
    }

    public void loadBusinessAccount(SpaceRoleEntity src) throws ServiceException {
        loadBusinessAccount(Collections.singletonList(src));
    }

    public void loadBusinessAccount(Collection<SpaceRoleEntity> srcCollection) throws ServiceException {
        businessAccountService.load(srcCollection,
                SpaceRoleEntity::getBusinessAccountId,
                SpaceRoleEntity::getBusinessAccount,
                SpaceRoleEntity::setBusinessAccount);
    }

    public void loadEditPermission(SpaceRoleEntity src) throws ServiceException {
        loadEditPermission(Collections.singletonList(src));
    }

    public void loadEditPermission(Collection<SpaceRoleEntity> srcCollection) throws ServiceException {
        permissionService.load(srcCollection,
                SpaceRoleEntity::getEditPermissionId,
                SpaceRoleEntity::getEditPermission,
                SpaceRoleEntity::setEditPermission);
    }

    @Override
    public CrudRepository<SpaceRoleEntity, UUID> entityRepository() {
        return repository;
    }
    @Override
    public Function<SpaceRoleEntity, UUID> entityGetIdFunction() {
        return SpaceRoleEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(SpaceRoleEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // twinClass used to be fetched EAGER by the @ManyToOne; now it is a @Transient runtime field
        loadTwinClass(entity); // no-op when already loaded
        return checkDomainAccessDenied(entity.getTwinClass().getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    protected void beforeReadChecks(Kit<SpaceRoleEntity, UUID> entities, EntitySmartService.ReadPermissionCheckMode permissionCheckMode) throws ServiceException {
        // the base class skips this hook for the none mode (unsafe path): a secure load is safe here
        // twinClass used to be fetched EAGER by the @ManyToOne. isEntityReadDenied needs it for EVERY entity, so
        // resolve it here in ONE bulk query for the whole batch — the per-entity load above then short-circuits.
        loadTwinClass(entities.getCollection()); // base load(): no-op for already loaded classes
    }

    @Override
    public boolean validateEntity(SpaceRoleEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getTwinClassId() == null) {
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty twinClassId");
        }

        switch (entityValidateMode) {
            case beforeSave:
                // Check twinClassId
                if (entity.getTwinClass() == null || !entity.getTwinClass().getId().equals(entity.getTwinClassId())) {
                    entity.setTwinClass(twinClassService.findEntitySafe(entity.getTwinClassId()));
                }

                // Check businessAccountId - ensure it belongs to current domain
                if (entity.getBusinessAccountId() != null) {
                    ApiUser apiUser = authService.getApiUser();
                    UUID domainId = apiUser.getDomainId();

                    // Verify business account is registered in current domain
                    domainBusinessAccountService.getDomainBusinessAccountEntitySafe(domainId, entity.getBusinessAccountId());
                }
                validateEditPermissionAndUserSearch(entity);
        }
        return true;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<SpaceRoleEntity> createSpaceRole(List<SpaceRoleCreate> spaceRoles) throws ServiceException {
        if (spaceRoles == null || spaceRoles.isEmpty()) {
            return Collections.emptyList();
        }

        // Check if any space role has businessAccountId set - this feature is not implemented yet
        for (SpaceRoleCreate spaceRole : spaceRoles) {
            if (spaceRole.getSpaceRole().getBusinessAccountId() != null) {
                throw new ServiceException(ErrorCodeCommon.NOT_IMPLEMENTED,
                    "Creating custom space role with businessAccountId is not implemented yet");
            }
        }

        List<SpaceRoleEntity> spaceRolesToSave = new ArrayList<>();

        for (SpaceRoleCreate spaceRole : spaceRoles) {
            SpaceRoleEntity spaceRoleEntity = new SpaceRoleEntity()
                    .setNameI18NId(i18nService.createI18nAndTranslations(I18nType.SPACE_ROLE_NAME, spaceRole.getNameI18n()).getId())
                    .setDescriptionI18NId(i18nService.createI18nAndTranslations(I18nType.SPACE_ROLE_DESCRIPTION, spaceRole.getDescriptionI18n()).getId())
                    .setKey(spaceRole.getSpaceRole().getKey())
                    .setTwinClassId(spaceRole.getSpaceRole().getTwinClassId())
                    .setBusinessAccountId(spaceRole.getSpaceRole().getBusinessAccountId())
                    .setEditPermissionId(UuidUtils.nullifyIfNecessary(spaceRole.getSpaceRole().getEditPermissionId()))
                    .setUserSearchId(UuidUtils.nullifyIfNecessary(spaceRole.getSpaceRole().getUserSearchId()));
            spaceRolesToSave.add(spaceRoleEntity);
        }

        return StreamSupport.stream(saveSafe(spaceRolesToSave).spliterator(), false).toList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<SpaceRoleEntity> updateSpaceRole(List<SpaceRoleUpdate> spaceRoles) throws ServiceException {
        if (spaceRoles == null || spaceRoles.isEmpty()) {
            return Collections.emptyList();
        }

        ChangesHelperMulti<SpaceRoleEntity> changes = new ChangesHelperMulti<>();
        List<SpaceRoleEntity> allEntities = new ArrayList<>(spaceRoles.size());

        Kit<SpaceRoleEntity, UUID> entitiesKit = findEntitiesSafe(spaceRoles.stream().map(SpaceRoleUpdate::getId).toList());

        for (SpaceRoleUpdate spaceRole : spaceRoles) {
            SpaceRoleEntity entity = entitiesKit.get(spaceRole.getId());
            allEntities.add(entity);

            ChangesHelper changesHelper = new ChangesHelper();
            i18nService.updateI18nFieldForEntity(spaceRole.getNameI18n(), I18nType.SPACE_ROLE_NAME, entity,
                    SpaceRoleEntity::getNameI18NId, SpaceRoleEntity::setNameI18NId,
                    SpaceRoleEntity.Fields.nameI18NId, changesHelper);
            i18nService.updateI18nFieldForEntity(spaceRole.getDescriptionI18n(), I18nType.SPACE_ROLE_DESCRIPTION, entity,
                    SpaceRoleEntity::getDescriptionI18NId, SpaceRoleEntity::setDescriptionI18NId,
                    SpaceRoleEntity.Fields.descriptionI18NId, changesHelper);
            updateEntityFieldByValue(spaceRole.getSpaceRole().getKey(), entity, SpaceRoleEntity::getKey, SpaceRoleEntity::setKey, SpaceRoleEntity.Fields.key, changesHelper);
            updateEntityFieldByValue(spaceRole.getSpaceRole().getTwinClassId(), entity, SpaceRoleEntity::getTwinClassId, SpaceRoleEntity::setTwinClassId, SpaceRoleEntity.Fields.twinClassId, changesHelper);
            updateEntityFieldByValue(spaceRole.getSpaceRole().getBusinessAccountId(), entity, SpaceRoleEntity::getBusinessAccountId, SpaceRoleEntity::setBusinessAccountId, SpaceRoleEntity.Fields.businessAccountId, changesHelper);
            updateNullableUuidField(spaceRole.getSpaceRole().getEditPermissionId(), entity, SpaceRoleEntity::getEditPermissionId, SpaceRoleEntity::setEditPermissionId, SpaceRoleEntity.Fields.editPermissionId, changesHelper);
            updateNullableUuidField(spaceRole.getSpaceRole().getUserSearchId(), entity, SpaceRoleEntity::getUserSearchId, SpaceRoleEntity::setUserSearchId, SpaceRoleEntity.Fields.userSearchId, changesHelper);

            changes.add(entity, changesHelper);
        }

        updateSafe(changes);

        return allEntities;
    }

    private void validateEditPermissionAndUserSearch(SpaceRoleEntity entity) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        if (entity.getEditPermissionId() != null &&
                !permissionRepository.existsByIdAndPermissionGroupSpecOnly_DomainIdOrDomainIdIsNull(entity.getEditPermissionId(), apiUser.getDomainId())) {
            throw new ServiceException(ErrorCodeTwins.PERMISSION_ID_UNKNOWN, "unknown edit permission id");
        }
        if (entity.getUserSearchId() != null) {
            userSearchConfigService.findEntitySafe(entity.getUserSearchId());
        }
    }

    private void updateNullableUuidField(UUID updateValue, SpaceRoleEntity entity,
                                         Function<SpaceRoleEntity, UUID> getter,
                                         BiConsumer<SpaceRoleEntity, UUID> setter,
                                         String field, ChangesHelper changesHelper) {
        if (!changesHelper.isChanged(field, getter.apply(entity), updateValue)) {
            return;
        }
        setter.accept(entity, UuidUtils.nullifyIfNecessary(updateValue));
    }
}
