package org.twins.core.service.domain;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.file.FileData;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.StringUtils;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.domain.*;
import org.twins.core.dao.resource.ResourceEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.apiuser.DomainResolverGivenId;
import org.twins.core.domain.attachment.AttachmentQuotas;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.domain.DomainStatus;
import org.twins.core.enums.twinclass.OwnerType;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.businessaccount.initiator.BusinessAccountInitiator;
import org.twins.core.featurer.domain.initiator.DomainInitiator;
import org.twins.core.featurer.usergroup.manager.UserGroupManager;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.auth.IdentityProviderService;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.permission.PermissionSchemaService;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.storage.StorageService;
import org.twins.core.service.tier.TierService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclass.TwinClassSchemaService;
import org.twins.core.service.usergroup.UserGroupService;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Lazy
@RequiredArgsConstructor
public class DomainService extends EntitySecureFindServiceImpl<DomainEntity> {
    private final FeaturerService featurerService;
    private final DomainRepository domainRepository;
    private final DomainTypeRepository domainTypeRepository;
    private final DomainUserRepository domainUserRepository;
    private final DomainBusinessAccountRepository domainBusinessAccountRepository;
    private final ResourceService resourceService;
    private final StorageService storageService;
    @Lazy
    private final AuthService authService;
    private final DomainLocaleRepository domainLocaleRepository;
    @Lazy
    private final DomainUserService domainUserService;
    @Lazy
    private final UserGroupService userGroupService;
    private final DomainLocaleService domainLocaleService;
    private final DomainBusinessAccountService domainBusinessAccountService;
    @Lazy
    private final FaceService faceService;
    @Lazy
    private final PermissionSchemaService permissionSchemaService;
    @Lazy
    private final TwinClassSchemaService twinClassSchemaService;
    @Lazy
    private final TwinService twinService;
    @Lazy
    private final TierService tierService;
    @Lazy
    private final IdentityProviderService identityProviderService;


    @Override
    public CrudRepository<DomainEntity, UUID> entityRepository() {
        return domainRepository;
    }

    @Override
    public Function<DomainEntity, UUID> entityGetIdFunction() {
        return DomainEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(DomainEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (authService.getApiUser().isDomainSpecified() && authService.getApiUser().getDomainId().equals(entity.getId()))
            return false;
        else if (!domainUserRepository.existsByDomainIdAndUserId(entity.getId(), authService.getApiUser().getUserId())) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logNormal() + " read is not allowed for current user[" + authService.getApiUser().getUserId() + "]");
            return true;
        }
        return false;
    }

    @Override
    public boolean validateEntity(DomainEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public Optional<DomainEntity> findByKey(String key) throws ServiceException {
        return Optional.ofNullable(domainRepository.findByKey(key));
    }

    public Locale getDefaultDomainLocale(UUID domainId) {
        return domainRepository.findById(domainId, DomainLocaleProjection.class).defaultI18nLocaleId();
    }

    @Transactional(readOnly = false, rollbackFor = Throwable.class)
    public DomainEntity createDomain(DomainEntity domainEntity, FileData lightIcon, FileData darkIcon) throws ServiceException {
        if (StringUtils.isBlank(domainEntity.getKey()))
            throw new ServiceException(ErrorCodeTwins.DOMAIN_KEY_INCORRECT, "New domain key can not be blank");
        domainEntity.setKey(domainEntity.getKey().trim().replaceAll("\\s", "_").toLowerCase()); //todo replace all unsupported chars
        if (domainRepository.existsByKey(domainEntity.getKey()))
            throw new ServiceException(ErrorCodeTwins.DOMAIN_KEY_UNAVAILABLE);
        loadDomainType(domainEntity);
        domainEntity.setDomainStatusId(DomainStatus.ACTIVE);
        DomainInitiator domainInitiator = featurerService.getFeaturer(domainEntity.getDomainTypeEntity().getDomainInitiatorFeaturerId(), DomainInitiator.class);
        domainEntity = domainInitiator.init(domainEntity);
        ApiUser apiUser = authService.getApiUser()
                .setDomainResolver(new DomainResolverGivenId(domainEntity.getId())); // welcome to new domain!
        domainLocaleService.addDomainLocale(domainEntity.getId(), apiUser.getLocale());
        domainUserService.addUser(apiUser.getUser(), false);
        userGroupService.enterGroup(SystemIds.UserGroup.DOMAIN_ADMIN);
        return processIcons(domainEntity, lightIcon, darkIcon);
    }

    @Transactional(rollbackFor = Throwable.class)
    public DomainEntity updateDomain(DomainEntity updateEntity, FileData lightIcon, FileData darkIcon) throws ServiceException {
        DomainEntity dbEntity = findEntitySafe(authService.getApiUser().getDomainId());
        ChangesHelper changesHelper = new ChangesHelper();
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getName, DomainEntity::setName,
                DomainEntity.Fields.name, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getDescription, DomainEntity::setDescription,
                DomainEntity.Fields.description, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getBusinessAccountInitiatorFeaturerId, DomainEntity::setBusinessAccountInitiatorFeaturerId,
                DomainEntity.Fields.businessAccountInitiatorFeaturerId, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getPermissionSchemaId, DomainEntity::setPermissionSchemaId,
                DomainEntity.Fields.permissionSchemaId, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getTwinClassSchemaId, DomainEntity::setTwinClassSchemaId,
                DomainEntity.Fields.twinClassSchemaId, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getBusinessAccountTemplateTwinId, DomainEntity::setBusinessAccountTemplateTwinId,
                DomainEntity.Fields.businessAccountTemplateTwinId, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getDomainUserTemplateTwinId, DomainEntity::setDomainUserTemplateTwinId,
                DomainEntity.Fields.domainUserTemplateTwinId, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getIconDarkResourceId, DomainEntity::setIconDarkResourceId,
                DomainEntity.Fields.iconDarkResourceId, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getIconLightResourceId, DomainEntity::setIconLightResourceId,
                DomainEntity.Fields.iconLightResourceId, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getDefaultTierId, DomainEntity::setDefaultTierId,
                DomainEntity.Fields.defaultTierId, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getDefaultI18nLocaleId, DomainEntity::setDefaultI18nLocaleId,
                DomainEntity.Fields.defaultI18nLocaleId, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getResourcesStorageId, DomainEntity::setResourcesStorageId,
                DomainEntity.Fields.resourcesStorageId, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getAttachmentsStorageId, DomainEntity::setAttachmentsStorageId,
                DomainEntity.Fields.attachmentsStorageId, changesHelper);
        updateEntityFieldByEntity(updateEntity, dbEntity, DomainEntity::getNavbarFaceId, DomainEntity::setNavbarFaceId,
                DomainEntity.Fields.navbarFaceId, changesHelper);
        updateBusinessAccountInitiatorFeaturerId(dbEntity, updateEntity.getBusinessAccountInitiatorFeaturerId(), updateEntity.getBusinessAccountInitiatorParams(), changesHelper);
        updateUserGroupManagerFeaturerId(dbEntity, updateEntity.getUserGroupManagerFeaturerId(), updateEntity.getUserGroupManagerParams(), changesHelper);
        updateDomainIcons(dbEntity, lightIcon, darkIcon, changesHelper);

        updateSafe(dbEntity, changesHelper);
        return dbEntity;
    }

    public void updateDomainIcons(DomainEntity dbDomainEntity, FileData iconLight, FileData iconDark, ChangesHelper changesHelper) throws ServiceException {
        if (iconLight != null) {
            ResourceEntity newValue = saveIconResourceIfExist(iconLight);
            if (changesHelper.isChanged(DomainEntity.Fields.iconLightResourceId, dbDomainEntity.getIconLightResourceId(), newValue.getId())) {
                dbDomainEntity
                        .setIconLightResourceId(newValue.getId())
                        .setIconLightResource(newValue);
            }
        }
        if (iconDark != null) {
            ResourceEntity newValue = saveIconResourceIfExist(iconDark);
            if (changesHelper.isChanged(DomainEntity.Fields.iconDarkResourceId, dbDomainEntity.getIconDarkResourceId(), newValue.getId())) {
                dbDomainEntity
                        .setIconDarkResourceId(newValue.getId())
                        .setIconDarkResource(newValue);
            }
        }
    }

    public void updateBusinessAccountInitiatorFeaturerId(DomainEntity dbDomainEntity, Integer newFeaturerId, HashMap<String, String> newFeaturerParams, ChangesHelper changesHelper) throws ServiceException {
        updateEntityFeaturerField(dbDomainEntity, newFeaturerId, newFeaturerParams,
                DomainEntity::getBusinessAccountInitiatorFeaturerId, DomainEntity::setBusinessAccountInitiatorFeaturerId,
                DomainEntity::getBusinessAccountInitiatorParams, DomainEntity::setBusinessAccountInitiatorParams,
                DomainEntity.Fields.businessAccountInitiatorFeaturerId, DomainEntity.Fields.businessAccountInitiatorParams,
                BusinessAccountInitiator.class, changesHelper);
    }

    public void updateUserGroupManagerFeaturerId(DomainEntity dbDomainEntity, Integer newFeaturerId, HashMap<String, String> newFeaturerParams, ChangesHelper changesHelper) throws ServiceException {
        updateEntityFeaturerField(dbDomainEntity, newFeaturerId, newFeaturerParams,
                DomainEntity::getUserGroupManagerFeaturerId, DomainEntity::setUserGroupManagerFeaturerId,
                DomainEntity::getUserGroupManagerParams, DomainEntity::setUserGroupManagerParams,
                DomainEntity.Fields.userGroupManagerFeaturerId, DomainEntity.Fields.userGroupManagerParams,
                UserGroupManager.class, changesHelper);
    }

    protected DomainEntity processIcons(DomainEntity domainEntity, FileData lightIcon, FileData darkIcon) throws ServiceException {
        var lightIconEntity = saveIconResourceIfExist(lightIcon);
        var darkIconEntity = saveIconResourceIfExist(darkIcon);
        if (lightIconEntity != null) {
            domainEntity.setIconLightResourceId(lightIconEntity.getId());
            domainEntity.setIconLightResource(lightIconEntity);
        }
        if (darkIconEntity != null) {
            domainEntity.setIconDarkResourceId(darkIconEntity.getId());
            domainEntity.setIconDarkResource(darkIconEntity);
        }
        if (darkIconEntity != null || lightIconEntity != null) {
            domainRepository.save(domainEntity);
        }
        return domainEntity;
    }

    private ResourceEntity saveIconResourceIfExist(FileData icon) throws ServiceException {
        if (icon != null) {
            return resourceService.addResource(icon.originalFileName(), icon.content());
        } else {
            return null;
        }
    }

    @Transactional
    public void updateLocaleByDomainUser(String localeName) throws ServiceException {
        Locale locale = Locale.forLanguageTag(localeName);
        checkLocaleActiveInDomain(locale);
        ApiUser apiUser = authService.getApiUser();
        domainUserRepository.updateLocale(apiUser.getDomainId(), apiUser.getUserId(), locale);
    }

    public List<DomainLocaleEntity> getLocaleList() throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        List<DomainLocaleEntity> domainLocales = domainLocaleRepository.findByDomainIdAndActiveTrueAndI18nLocaleSpecOnlyActiveTrue(apiUser.getDomainId());
        domainLocaleService.loadI18nLocale(domainLocales); // replaces former EAGER join, no-op per entity when already loaded
        return domainLocales.stream()
                .map(el -> {
                    if (StringUtils.isEmpty(el.getIcon()))
                        el.setIcon(el.getI18nLocale().getIcon());
                    return el;
                })
                .collect(Collectors.toList());
    }

    public void checkLocaleActiveInDomain(Locale locale) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        DomainLocaleEntity ret = domainLocaleRepository
                .findByDomainIdAndLocale(apiUser.getDomainId(), locale);
        if (ret == null) {
            throw new ServiceException(ErrorCodeTwins.DOMAIN_LOCALE_UNKNOWN);
        } else if (!ret.isActive()) {
            throw new ServiceException(ErrorCodeTwins.DOMAIN_LOCALE_INACTIVE, "locale is inactive in domain");
        }
        domainLocaleService.loadI18nLocale(ret); // self-contained single-load, no-op when already loaded
        if (!ret.getI18nLocale().isActive())
            throw new ServiceException(ErrorCodeTwins.DOMAIN_LOCALE_INACTIVE, "locale is inactive in system");
    }

    public DomainTypeEntity loadDomainType(DomainEntity domainEntity) throws ServiceException {
        if (domainEntity.getDomainTypeEntity() != null)
            return domainEntity.getDomainTypeEntity();
        domainEntity.setDomainTypeEntity(
                domainTypeRepository.findById(domainEntity.getDomainType().getId()).orElseThrow(() -> new ServiceException(ErrorCodeTwins.DOMAIN_TYPE_UNSUPPORTED)));
        return domainEntity.getDomainTypeEntity();
    }

    public OwnerType checkDomainSupportedTwinClassOwnerType(DomainEntity domainEntity, OwnerType ownerType) throws ServiceException {
        DomainTypeEntity domainTypeEntity = loadDomainType(domainEntity);
        DomainInitiator domainInitiator = featurerService.getFeaturer(domainTypeEntity.getDomainInitiatorFeaturerId(), DomainInitiator.class);
        if (ownerType != null) {
            if (!domainInitiator.isSupportedTwinClassOwnerType(ownerType)) {
                log.warn(domainEntity.logNormal() + " Unsupported ownerType[" + ownerType + "]. Using default");
                return domainInitiator.getDefaultTwinClassOwnerType();
            } else
                return ownerType;
        } else
            return domainInitiator.getDefaultTwinClassOwnerType();
    }


    public AttachmentQuotas getTierQuotas() throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        return switch (apiUser.getDomain().getDomainType()) {
            case b2b -> domainBusinessAccountService.getTierQuotas();
            case basic -> getDomainQuotas();
            default -> throw new ServiceException(ErrorCodeTwins.DOMAIN_TYPE_UNSUPPORTED);
        };
    }

    public AttachmentQuotas getDomainQuotas() throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        DomainEntity domain = apiUser.getDomain();
        AttachmentQuotas attachmentQuotas = new AttachmentQuotas();
        attachmentQuotas
                .setUsedCount(domain.getAttachmentsStorageUsedCount())
                .setUsedSize(domain.getAttachmentsStorageUsedSize())
                //TODO quotas for domain level
                .setQuotaCount(0L)
                .setQuotaSize(0L);

        return attachmentQuotas;
    }

    public void loadNavbarFace(DomainEntity src) throws ServiceException {
        if (src == null || src.getNavbarFace() != null)
            return;
        loadNavbarFace(Collections.singletonList(src));
    }

    public void loadNavbarFace(Collection<DomainEntity> srcCollection) throws ServiceException {
        faceService.load(srcCollection,
                DomainEntity::getNavbarFaceId,
                DomainEntity::getNavbarFace,
                DomainEntity::setNavbarFace);
    }

    public void loadPermissionSchema(DomainEntity src) throws ServiceException {
        if (src == null || src.getPermissionSchema() != null)
            return;
        loadPermissionSchema(Collections.singletonList(src));
    }

    public void loadPermissionSchema(Collection<DomainEntity> srcCollection) throws ServiceException {
        permissionSchemaService.load(srcCollection,
                DomainEntity::getPermissionSchemaId,
                DomainEntity::getPermissionSchema,
                DomainEntity::setPermissionSchema);
    }

    public void loadTwinClassSchema(DomainEntity src) throws ServiceException {
        if (src == null || src.getTwinClassSchema() != null)
            return;
        loadTwinClassSchema(Collections.singletonList(src));
    }

    public void loadTwinClassSchema(Collection<DomainEntity> srcCollection) throws ServiceException {
        twinClassSchemaService.load(srcCollection,
                DomainEntity::getTwinClassSchemaId,
                DomainEntity::getTwinClassSchema,
                DomainEntity::setTwinClassSchema);
    }

    public void loadBusinessAccountTemplateTwin(DomainEntity src) throws ServiceException {
        if (src == null || src.getBusinessAccountTemplateTwin() != null)
            return;
        loadBusinessAccountTemplateTwin(Collections.singletonList(src));
    }

    public void loadBusinessAccountTemplateTwin(Collection<DomainEntity> srcCollection) throws ServiceException {
        twinService.load(srcCollection,
                DomainEntity::getBusinessAccountTemplateTwinId,
                DomainEntity::getBusinessAccountTemplateTwin,
                DomainEntity::setBusinessAccountTemplateTwin);
    }

    public void loadDefaultTier(DomainEntity src) throws ServiceException {
        if (src == null || src.getDefaultTier() != null)
            return;
        loadDefaultTier(Collections.singletonList(src));
    }

    public void loadDefaultTier(Collection<DomainEntity> srcCollection) throws ServiceException {
        tierService.load(srcCollection,
                DomainEntity::getDefaultTierId,
                DomainEntity::getDefaultTier,
                DomainEntity::setDefaultTier);
    }

    public void loadDomainUserTemplateTwin(DomainEntity src) throws ServiceException {
        if (src == null || src.getDomainUserTemplateTwin() != null)
            return;
        loadDomainUserTemplateTwin(Collections.singletonList(src));
    }

    public void loadDomainUserTemplateTwin(Collection<DomainEntity> srcCollection) throws ServiceException {
        twinService.load(srcCollection,
                DomainEntity::getDomainUserTemplateTwinId,
                DomainEntity::getDomainUserTemplateTwin,
                DomainEntity::setDomainUserTemplateTwin);
    }

    public void loadIdentityProvider(DomainEntity src) throws ServiceException {
        if (src == null || src.getIdentityProvider() != null)
            return;
        loadIdentityProvider(Collections.singletonList(src));
    }

    public void loadIdentityProvider(Collection<DomainEntity> srcCollection) throws ServiceException {
        identityProviderService.load(srcCollection,
                DomainEntity::getIdentityProviderId,
                DomainEntity::getIdentityProvider,
                DomainEntity::setIdentityProvider);
    }

    public void loadIconResources(DomainEntity domain) throws ServiceException {
        loadIconResources(Collections.singletonList(domain));
    }

    /**
     * Loads the icon resources WITHOUT the read-permission (domain) check. The only consumer is the public
     * domain API (anonymous, cross-domain by design: the domain picker and the by-key bootstrap are called
     * before any {@code DomainId} header exists), so {@code ResourceService.isEntityReadDenied} would deny
     * every icon and fail the whole public search / view. Isolation holds elsewhere: the ids come from the
     * domain rows already returned by the public search, and the only value exposed is the public download
     * URI, gated by the {@code resource.public} flag in {@link ResourceService#findPublicResource(UUID)}.
     * Same pattern as {@link #loadStorages(Collection)} and {@code ResourceService#loadStorage(Collection)}.
     */
    public void loadIconResources(Collection<DomainEntity> domains) throws ServiceException {
        resourceService.loadUnsafe(domains,
                new LoadedField<>(DomainEntity::getIconDarkResourceId, DomainEntity::getIconDarkResource, DomainEntity::setIconDarkResource),
                new LoadedField<>(DomainEntity::getIconLightResourceId, DomainEntity::getIconLightResource, DomainEntity::setIconLightResource));
    }

    public void loadStorages(Collection<DomainEntity> domains) throws ServiceException {
        storageService.load(domains,
                new LoadedField<>(DomainEntity::getResourcesStorageId, DomainEntity::getResourcesStorage, DomainEntity::setResourcesStorage),
                new LoadedField<>(DomainEntity::getAttachmentsStorageId, DomainEntity::getAttachmentsStorage, DomainEntity::setAttachmentsStorage));
    }

}
