package org.twins.core.service.storage;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.attachment.TwinAttachmentEntity;
import org.twins.core.dao.resource.StorageEntity;
import org.twins.core.dao.resource.StorageRepository;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.resource.StorageCreate;
import org.twins.core.domain.resource.StorageUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperAttachment;
import org.twins.core.featurer.storager.Storager;
import org.twins.core.service.attachment.AttachmentService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.*;
import java.util.function.Function;

@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class StorageService extends EntitySecureFindServiceImpl<StorageEntity> {
    protected final StorageRepository repository;
    protected final AuthService authService;

    @Lazy
    protected final FeaturerService featurerService;

    @Lazy
    protected final TwinClassFieldService twinClassFieldService;

    @Lazy
    private final AttachmentService attachmentService;

    @Override
    public CrudRepository<StorageEntity, UUID> entityRepository() {
        return repository;
    }

    @Override
    public Function<StorageEntity, UUID> entityGetIdFunction() {
        return StorageEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(StorageEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(StorageEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        // the storager featurer must resolve to a Storager featurer; getFeaturer throws otherwise
        featurerService.getFeaturer(entity.getStoragerFeaturerId(), Storager.class);
        return true;
    }

    /**
     * Batch creation of storages: each item picks a storager featurer and its params.
     * Every item is validated via {@link #validateAndPrepareFeaturer}: the featurer must be a
     * {@link Storager}, all required params must be present, and params are prepared for store
     * (secret params get encrypted) before any row is written.
     *
     * @param createList create items
     * @return the created storages (in request order)
     * @throws ServiceException if the request is empty, any featurer is not a storager or params are invalid
     */
    @Transactional(readOnly = false, rollbackFor = Throwable.class)
    public List<StorageEntity> createStorages(List<StorageCreate> createList) throws ServiceException {
        if (createList == null || createList.isEmpty())
            throw new ServiceException(ErrorCodeTwins.STORAGE_CREATE_REQUEST_EMPTY, "storage create request has no items");
        ApiUser apiUser = authService.getApiUser();
        List<StorageEntity> result = new ArrayList<>(createList.size());
        for (StorageCreate create : createList) {
            if (create.getStoragerFeaturerId() == null)
                throw new ServiceException(ErrorCodeCommon.FEATURER_IS_NULL, "storager featurer is not set");
            HashMap<String, String> storagerParams = create.getStoragerParams() != null
                    ? new HashMap<>(create.getStoragerParams())
                    : new HashMap<>();
            validateAndPrepareFeaturer(create.getStoragerFeaturerId(), storagerParams, Storager.class);
            StorageEntity storage = new StorageEntity()
                    .setDomainId(apiUser.getDomainId())
                    .setDescription(create.getDescription())
                    .setStoragerFeaturerId(create.getStoragerFeaturerId())
                    .setStoragerParams(storagerParams);
            validateEntity(storage, EntitySmartService.EntityValidateMode.beforeSave);
            result.add(storage);
        }
        repository.saveAll(result);
        return result;
    }

    /**
     * Batch update of editable storage attributes: description and storager params.
     * Null fields keep the current values; a null or empty params map keeps the current params.
     * A non-empty params map replaces all non-secret params; absent encrypted (secret) keys
     * retain their current stored values (updateEntityFeaturerField retention), and the merged
     * map is validated against the current featurer — 400 on missing required params.
     * The storager featurer is immutable — params are featurer-specific, so a featurer change
     * means a new storage. Params updates go through {@link #updateEntityFeaturerField} against
     * the entity's current featurer, so secret params are prepared for store before saving.
     *
     * @param updates update items, each carrying the storage id
     * @return the updated storages (in request order)
     * @throws ServiceException if any storage id is not found
     */
    @Transactional(readOnly = false, rollbackFor = Throwable.class)
    public List<StorageEntity> updateStorages(Collection<StorageUpdate> updates) throws ServiceException {
        if (updates == null || updates.isEmpty())
            return Collections.emptyList();
        Set<UUID> ids = new HashSet<>(updates.size());
        for (StorageUpdate update : updates)
            if (update.getId() == null || !ids.add(update.getId()))
                throw new ServiceException(ErrorCodeTwins.STORAGE_UPDATE_DUPLICATE_ID, "duplicate or empty storage id in update batch: " + update.getId());
        Kit<StorageEntity, UUID> entitiesKit = findEntitiesSafe(ids.stream().toList());
        ChangesHelperMulti<StorageEntity> changes = new ChangesHelperMulti<>();
        List<StorageEntity> allEntities = new ArrayList<>(updates.size());
        for (StorageUpdate update : updates) {
            StorageEntity entity = entitiesKit.get(update.getId());
            allEntities.add(entity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByValueIfNotNull(update.getDescription(), entity,
                    StorageEntity::getDescription, StorageEntity::setDescription, StorageEntity.Fields.description, changesHelper);
            HashMap<String, String> storagerParams = update.getStoragerParams();
            if (storagerParams != null && !storagerParams.isEmpty()) {
                // validate the same merged map that updateEntityFeaturerField will store: encrypted
                // params absent from the request are retained from the current entity; a map missing
                // required params fails here with 400 instead of killing the storage at runtime
                storagerParams = featurerService.retainAbsentEncryptedParams(entity.getStoragerFeaturerId(), entity.getStoragerParams(), storagerParams);
                featurerService.checkValid(entity.getStoragerFeaturerId(), storagerParams, Storager.class);
            }
            // null featurer id keeps the current one: immutable featurer, params-only update
            updateEntityFeaturerField(entity, null, storagerParams,
                    StorageEntity::getStoragerFeaturerId, StorageEntity::setStoragerFeaturerId,
                    StorageEntity::getStoragerParams, StorageEntity::setStoragerParams,
                    StorageEntity.Fields.storagerFeaturerId, StorageEntity.Fields.storagerParams,
                    Storager.class, changesHelper);
            changes.add(entity, changesHelper);
        }
        updateSafe(changes);
        return allEntities;
    }

    public void detectStorage(Collection<TwinAttachmentEntity> collection) throws ServiceException {
        attachmentService.loadTwinClassField(collection);
        var domainStorageId = authService.getApiUser().getDomain().getAttachmentsStorageId();
        for (TwinAttachmentEntity attachmentEntity : collection) {
            if (attachmentEntity.getStorageId() == null) {
                if (attachmentEntity.getTwinClassFieldId() == null) {
                    attachmentEntity.setStorageId(domainStorageId);
                } else {
                    TwinClassFieldEntity twinClassField = attachmentEntity.getTwinClassField();
                    FieldTyper fieldTyper = featurerService.getFeaturer(twinClassField.getFieldTyperFeaturerId(), FieldTyper.class);
                    if (!(fieldTyper instanceof FieldTyperAttachment<?> fieldTyperAttachment))
                        throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_INCORRECT_TYPE, twinClassField.logNormal() + " is not attachment");
                    attachmentEntity.setStorageId(fieldTyperAttachment.getStorageId(twinClassField.getFieldTyperParams()));
                }
            }
        }
        attachmentService.loadStorage(collection);
    }
}
