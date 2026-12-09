package org.twins.core.service.attachment;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.InformationVolumeUtils;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.attachment.*;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.EntityCUD;
import org.twins.core.domain.attachment.AttachmentQuotas;
import org.twins.core.enums.action.TwinAction;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperAttachment;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageAttachment;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.domain.DomainService;
import org.twins.core.service.twin.TwinActionService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.cambium.common.util.InformationVolumeUtils.convertToGb;
import static org.twins.core.enums.attachment.problem.AttachmentFileCreateUpdateProblem.*;
import static org.twins.core.enums.attachment.problem.AttachmentGlobalCreateDeleteProblem.MAX_COUNT_EXCEEDED;
import static org.twins.core.enums.attachment.problem.AttachmentGlobalCreateDeleteProblem.MIN_COUNT_NOT_REACHED;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class AttachmentRestrictionService extends EntitySecureFindServiceImpl<TwinAttachmentRestrictionEntity> {
    private final TwinAttachmentRestrictionRepository restrictionRepository;
    private final DomainService domainService;
    @Lazy
    private final TwinService twinService;
    private final TwinClassService twinClassService;
    private final TwinClassFieldService twinClassFieldService;
    private final AttachmentService attachmentService;
    private final FeaturerService featurerService;
    private final AuthService authService;
    private final TwinActionService twinActionService;

    @Override
    public CrudRepository<TwinAttachmentRestrictionEntity, UUID> entityRepository() {
        return restrictionRepository;
    }

    @Override
    public Function<TwinAttachmentRestrictionEntity, UUID> entityGetIdFunction() {
        return TwinAttachmentRestrictionEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinAttachmentRestrictionEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(TwinAttachmentRestrictionEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinAttachmentRestrictionEntity> createAttachmentRestrictions(List<TwinAttachmentRestrictionEntity> attachmentRestrictions) throws ServiceException {
        if (CollectionUtils.isEmpty(attachmentRestrictions)) {
            return Collections.emptyList();
        }
        ApiUser apiUser = authService.getApiUser();
        for (TwinAttachmentRestrictionEntity entity : attachmentRestrictions) {
            entity.setDomainId(apiUser.getDomainId());
        }
        return StreamSupport.stream(saveSafe(attachmentRestrictions).spliterator(), false).toList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinAttachmentRestrictionEntity> updateAttachmentRestrictions(List<TwinAttachmentRestrictionEntity> attachmentRestrictions) throws ServiceException {
        if (CollectionUtils.isEmpty(attachmentRestrictions)) {
            return Collections.emptyList();
        }
        Kit<TwinAttachmentRestrictionEntity, UUID> dbEntitiesKit = findEntitiesSafe(attachmentRestrictions.stream().map(TwinAttachmentRestrictionEntity::getId).toList());
        ChangesHelperMulti<TwinAttachmentRestrictionEntity> changes = new ChangesHelperMulti<>();
        List<TwinAttachmentRestrictionEntity> allEntities = new ArrayList<>(attachmentRestrictions.size());
        for (TwinAttachmentRestrictionEntity entity : attachmentRestrictions) {
            TwinAttachmentRestrictionEntity dbEntity = dbEntitiesKit.get(entity.getId());
            allEntities.add(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByValue(entity.getMinCount(), dbEntity, TwinAttachmentRestrictionEntity::getMinCount, TwinAttachmentRestrictionEntity::setMinCount, TwinAttachmentRestrictionEntity.Fields.minCount, changesHelper);
            updateEntityFieldByValue(entity.getMaxCount(), dbEntity, TwinAttachmentRestrictionEntity::getMaxCount, TwinAttachmentRestrictionEntity::setMaxCount, TwinAttachmentRestrictionEntity.Fields.maxCount, changesHelper);
            updateEntityFieldByValue(entity.getFileSizeMbLimit(), dbEntity, TwinAttachmentRestrictionEntity::getFileSizeMbLimit, TwinAttachmentRestrictionEntity::setFileSizeMbLimit, TwinAttachmentRestrictionEntity.Fields.fileSizeMbLimit, changesHelper);
            updateEntityFieldByValue(entity.getFileExtensionLimit(), dbEntity, TwinAttachmentRestrictionEntity::getFileExtensionLimit, TwinAttachmentRestrictionEntity::setFileExtensionLimit, TwinAttachmentRestrictionEntity.Fields.fileExtensionLimit, changesHelper);
            updateEntityFieldByValue(entity.getFileNameRegexp(), dbEntity, TwinAttachmentRestrictionEntity::getFileNameRegexp, TwinAttachmentRestrictionEntity::setFileNameRegexp, TwinAttachmentRestrictionEntity.Fields.fileNameRegexp, changesHelper);
            if (changesHelper.hasChanges()) {
                changes.add(dbEntity, changesHelper);
            }
        }
        updateSafe(changes);
        return allEntities;
    }

    /**
     * Validate attachment CUD for an existing twin. Besides restrictions, enforces
     * field editability for field-scoped attachments.
     */
    public AttachmentCUDValidateResult validateAttachments(UUID twinId, EntityCUD<TwinAttachmentEntity> cud) throws ServiceException {
        AttachmentCUDValidateResult result = new AttachmentCUDValidateResult();

        AttachmentQuotas tierQuotas = domainService.getTierQuotas();
        validateTierQuotas(twinId, tierQuotas, cud, result);

        TwinEntity twin = twinService.findEntitySafe(twinId);
        twinService.loadAttachmentsCount(twin);
        if (CollectionUtils.isNotEmpty(cud.getCreateList())) {
            twinActionService.checkAllowed(twin, TwinAction.ATTACHMENT_ADD);
        }

        EntityCUD<TwinAttachmentEntity> generalCud = new EntityCUD<>();
        EntityCUD<TwinAttachmentEntity> commentCud = new EntityCUD<>();
        Map<UUID, EntityCUD<TwinAttachmentEntity>> fieldCudMap = new HashMap<>();
        splitAttachmentsByType(cud, generalCud, commentCud, fieldCudMap);

        checkFieldsEditable(twin, fieldCudMap);

        TwinClassEntity twinClass = twin.getTwinClass();
        if (!generalCud.isEmpty()) {
            validateGeneralAttachments(twinClass, twin.getTwinAttachmentsCount().getDirect(), generalCud, result);
        }
        if (!commentCud.isEmpty()) {
            validateCommentAttachments(twinClass, twin.getTwinAttachmentsCount().getFromComments(), commentCud, result);
        }
        if (!fieldCudMap.isEmpty()) {
            validateFieldAttachmentsBatch(attachmentService.countByTwinAndFields(twin, fieldCudMap.keySet()), fieldCudMap, result);
        }
        return result;
    }

    /**
     * Validate attachment CUD for a twin that does not exist yet (create flow).
     * Field editability is not checked — there is no twin to evaluate field rules against.
     */
    public AttachmentCUDValidateResult validateAttachmentsForClass(UUID twinClassId, EntityCUD<TwinAttachmentEntity> cud) throws ServiceException {
        AttachmentCUDValidateResult result = new AttachmentCUDValidateResult();

        AttachmentQuotas tierQuotas = domainService.getTierQuotas();
        validateTierQuotas(null, tierQuotas, cud, result);

        TwinClassEntity twinClass = twinClassService.findEntitySafe(twinClassId);
        //todo check permission for class

        EntityCUD<TwinAttachmentEntity> generalCud = new EntityCUD<>();
        EntityCUD<TwinAttachmentEntity> commentCud = new EntityCUD<>();
        Map<UUID, EntityCUD<TwinAttachmentEntity>> fieldCudMap = new HashMap<>();
        splitAttachmentsByType(cud, generalCud, commentCud, fieldCudMap);

        if (!generalCud.isEmpty()) {
            validateGeneralAttachments(twinClass, 0, generalCud, result);
        }
        if (!commentCud.isEmpty()) {
            validateCommentAttachments(twinClass, 0, commentCud, result);
        }
        if (!fieldCudMap.isEmpty()) {
            validateFieldAttachmentsBatch(Collections.emptyMap(), fieldCudMap, result);
        }
        return result;
    }

    /**
     * Field-scoped attachment creates/updates must respect field editability
     * (editPermissionId + action validation rules). Delete-only operations are not gated.
     */
    private void checkFieldsEditable(TwinEntity twin, Map<UUID, EntityCUD<TwinAttachmentEntity>> fieldCudMap) throws ServiceException {
        if (fieldCudMap.isEmpty()) {
            return;
        }
        Kit<TwinClassFieldEntity, UUID> fieldsKit = twinClassFieldService.findEntitiesSafe(fieldCudMap.keySet());
        List<TwinClassFieldEntity> writableFields = new ArrayList<>();
        for (var entry : fieldCudMap.entrySet()) {
            EntityCUD<TwinAttachmentEntity> fieldCud = entry.getValue();
            if (CollectionUtils.isEmpty(fieldCud.getCreateList()) && CollectionUtils.isEmpty(fieldCud.getUpdateList())) {
                continue;
            }
            TwinClassFieldEntity field = fieldsKit.get(entry.getKey());
            if (field != null) {
                writableFields.add(field);
            }
        }
        if (writableFields.isEmpty()) {
            return;
        }
        // one bulk load fills twinFieldEditability (permission + action rules, batched per field);
        // the per-field check below then works from the in-memory map
        twinService.loadFieldEditability(twin);
        for (TwinClassFieldEntity field : writableFields) {
            twinService.checkFieldEditable(twin, field);
        }
    }

    public Map<UUID, TwinAttachmentRestrictionEntity> getRestrictionsFromFieldTyper(Set<UUID> fieldIds) throws ServiceException {
        Map<UUID, UUID> fieldToRestrictionMap = getRestrictionIdsFromFieldTyper(fieldIds);

        Kit<TwinAttachmentRestrictionEntity, UUID> restrictions = findEntitiesSafe(new HashSet<>(fieldToRestrictionMap.values()));
        Map<UUID, TwinAttachmentRestrictionEntity> ret = new HashMap<>();
        for (var fieldRestrictionEntry : fieldToRestrictionMap.entrySet()) {
            if (!restrictions.containsKey(fieldRestrictionEntry.getValue())) {
                throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION, "twinClassField[" + fieldRestrictionEntry.getKey() + "] has unknown restriction[" + fieldRestrictionEntry.getValue() + "]");
            }
            ret.put(fieldRestrictionEntry.getKey(), restrictions.get(fieldRestrictionEntry.getValue()));
        }

        return ret;
    }

    public void loadGeneralRestrictions(Collection<TwinClassEntity> twinClasses) throws ServiceException {
        KitGrouped<TwinClassEntity, UUID, UUID> needLoad = null;
        for (var twinClassEntity : twinClasses) {
            if (twinClassEntity.getGeneralAttachmentRestrictionId() != null && twinClassEntity.getGeneralAttachmentRestriction() == null) {
                if (needLoad == null) needLoad = new KitGrouped<>(TwinClassEntity::getId, TwinClassEntity::getGeneralAttachmentRestrictionId);
                needLoad.add(twinClassEntity);
            }
        }
        if (needLoad == null)
            return;
        Kit<TwinAttachmentRestrictionEntity, UUID> restrictions = findEntitiesSafe(needLoad.getGroupedKeySet());
        for (var twinClassEntity : needLoad) {
            twinClassEntity.setGeneralAttachmentRestriction(restrictions.get(twinClassEntity.getGeneralAttachmentRestrictionId()));
        }
    }

    private Map<UUID, UUID> getRestrictionIdsFromFieldTyper(Set<UUID> twinClassFieldIds) throws ServiceException {
        Map<UUID, UUID> result = new HashMap<>();
        Kit<TwinClassFieldEntity, UUID> twinClassFieldKit = twinClassFieldService.findEntitiesSafe(twinClassFieldIds);

        for (var fieldEntity : twinClassFieldKit.getCollection()) {
            FieldTyper<?, ?, ?, ?> fieldTyper = featurerService.getFeaturer(fieldEntity.getFieldTyperFeaturerId(), FieldTyper.class);

            if (fieldTyper.getStorageType() != TwinFieldStorageAttachment.class) {
                throw new ServiceException(ErrorCodeTwins.ATTACHMENTS_NOT_VALID, "Wrong fieldTyper for [" + fieldEntity.getId() + "]");
            }
            FieldTyperAttachment<?> fieldTyperAttachment = (FieldTyperAttachment) fieldTyper;
            UUID restrictionId = fieldTyperAttachment.getRestrictionId(fieldEntity.getFieldTyperParams());
            if (restrictionId != null) {
                result.put(fieldEntity.getId(), restrictionId);
            }
        }

        return result;
    }

    public UUID getRestrictionIdFromFieldTyper(TwinClassFieldEntity fieldEntity) throws ServiceException {
        FieldTyper<?, ?, ?, ?> fieldTyper = featurerService.getFeaturer(fieldEntity.getFieldTyperFeaturerId(), FieldTyper.class);

        if (fieldTyper.getStorageType() != TwinFieldStorageAttachment.class) {
            throw new ServiceException(ErrorCodeTwins.ATTACHMENTS_NOT_VALID, "Wrong fieldTyper for [" + fieldEntity.getId() + "]");
        }

        return ((FieldTyperAttachment) fieldTyper).getRestrictionId(fieldEntity.getFieldTyperParams());
    }

    private void validateTierQuotas(UUID twinId, AttachmentQuotas tierQuotas, EntityCUD<TwinAttachmentEntity> cud, AttachmentCUDValidateResult result) throws ServiceException {
        List<TwinAttachmentEntity> deletes = cud.getDeleteListSafe();
        List<TwinAttachmentEntity> updates = cud.getUpdateListSafe();
        List<TwinAttachmentEntity> creates = cud.getCreateList();

        long size = tierQuotas.getUsedSize();
        long count = tierQuotas.getUsedCount();

        for (TwinAttachmentEntity delete : deletes) {
            if (!delete.getTwinId().equals(twinId))
                throw new ServiceException(ErrorCodeTwins.ATTACHMENTS_NOT_VALID, "Deletable attachment [" + delete.getId() + "] is not added to twin[" + twinId + "]");
            size -= delete.getSize();
            count--;
            result.getAttachmentsForUD().add(delete);
        }
        if (CollectionUtils.isEmpty(updates) && CollectionUtils.isEmpty(creates))
            return;

        List<UUID> updateIds = updates.stream().map(TwinAttachmentEntity::getId).collect(Collectors.toList());
        Kit<TwinAttachmentEntity, UUID> existingEntities = attachmentService.findEntitiesSafe(updateIds);

        for (TwinAttachmentEntity update : updates) {
            TwinAttachmentEntity existingEntity = existingEntities.get(update.getId());
            if (null == existingEntity)
                throw new ServiceException(ErrorCodeTwins.ATTACHMENTS_NOT_VALID, "Updatable attachment [" + update.getId() + "] is not exists");
            if (!existingEntity.getTwinId().equals(twinId))
                throw new ServiceException(ErrorCodeTwins.ATTACHMENTS_NOT_VALID, "Deletable attachment [" + update.getId() + "] is not added to twin[" + twinId + "]");
            result.getAttachmentsForUD().add(existingEntity);
            size -= existingEntity.getSize() - update.getSize();
        }
        for (TwinAttachmentEntity create : creates) {
            size += create.getSize();
            count++;
        }
        if (tierQuotas.getQuotaSize() > 0 && size > tierQuotas.getQuotaSize())
            throw new ServiceException(ErrorCodeTwins.TIER_SIZE_QUOTA_REACHED)
                    .addContext("size", convertToGb(size))
                    .addContext("quotaSize", convertToGb(tierQuotas.getQuotaSize()));
        if (tierQuotas.getQuotaCount() > 0 && count > tierQuotas.getQuotaCount())
            throw new ServiceException(ErrorCodeTwins.TIER_COUNT_QUOTA_REACHED);
    }

    private void splitAttachmentsByType(EntityCUD<TwinAttachmentEntity> source, EntityCUD<TwinAttachmentEntity> generalCud, EntityCUD<TwinAttachmentEntity> commentCud, Map<UUID, EntityCUD<TwinAttachmentEntity>> fieldCudMap) {
        if (source.getCreateList() != null) {
            for (TwinAttachmentEntity attachment : source.getCreateList()) {
                if (attachment.getTwinCommentId() != null) {
                    commentCud.getCreateListSafe().add(attachment);
                } else if (attachment.getTwinClassFieldId() != null) {
                    EntityCUD<TwinAttachmentEntity> fieldCud = fieldCudMap.computeIfAbsent(
                            attachment.getTwinClassFieldId(),
                            k -> new EntityCUD<>()
                    );
                    fieldCud.getCreateListSafe().add(attachment);
                } else {
                    generalCud.getCreateListSafe().add(attachment);
                }
            }
        }

        if (source.getUpdateList() != null) {
            for (TwinAttachmentEntity attachment : source.getUpdateList()) {
                if (attachment.getTwinCommentId() != null) {
                    commentCud.getUpdateListSafe().add(attachment);
                } else if (attachment.getTwinClassFieldId() != null) {
                    EntityCUD<TwinAttachmentEntity> fieldCud = fieldCudMap.computeIfAbsent(
                            attachment.getTwinClassFieldId(),
                            k -> new EntityCUD<>()
                    );
                    fieldCud.getUpdateListSafe().add(attachment);
                } else {
                    generalCud.getUpdateListSafe().add(attachment);
                }
            }
        }

        if (source.getDeleteList() != null) {
            for (TwinAttachmentEntity attachment : source.getDeleteList()) {
                if (attachment.getTwinCommentId() != null) {
                    commentCud.getDeleteListSafe().add(attachment);
                } else if (attachment.getTwinClassFieldId() != null) {
                    EntityCUD<TwinAttachmentEntity> fieldCud = fieldCudMap.computeIfAbsent(
                            attachment.getTwinClassFieldId(),
                            k -> new EntityCUD<>()
                    );
                    fieldCud.getDeleteListSafe().add(attachment);
                } else {
                    generalCud.getDeleteListSafe().add(attachment);
                }
            }
        }
    }

    private void validateGeneralAttachments(TwinClassEntity twinClass, int currentCount, EntityCUD<TwinAttachmentEntity> cud, AttachmentCUDValidateResult result) throws ServiceException {
        if (twinClass.getGeneralAttachmentRestrictionId() == null)
            return;

        TwinAttachmentRestrictionEntity generalRestriction = findEntitySafe(twinClass.getGeneralAttachmentRestrictionId());
        validateAttachmentRestrictions(currentCount, generalRestriction, cud, result);
    }

    private void validateCommentAttachments(TwinClassEntity twinClass, int currentCount, EntityCUD<TwinAttachmentEntity> cud, AttachmentCUDValidateResult result) throws ServiceException {
        if (twinClass.getCommentAttachmentRestrictionId() == null)
            return;

        TwinAttachmentRestrictionEntity commentRestriction = findEntitySafe(twinClass.getCommentAttachmentRestrictionId());
        validateAttachmentRestrictions(currentCount, commentRestriction, cud, result);
    }

    private void validateFieldAttachmentsBatch(Map<UUID, Integer> currentCounts, Map<UUID, EntityCUD<TwinAttachmentEntity>> fieldCudMap, AttachmentCUDValidateResult result) throws ServiceException {
        Set<UUID> fieldIds = fieldCudMap.keySet();
        Kit<TwinClassFieldEntity, UUID> fieldsKit = twinClassFieldService.findEntitiesSafe(fieldIds);

        Map<UUID, UUID> fieldToRestrictionMap = new HashMap<>();
        Set<UUID> restrictionIds = new HashSet<>();

        for (TwinClassFieldEntity field : fieldsKit.getCollection()) {
            UUID restrictionId = getRestrictionIdFromFieldTyper(field);
            if (restrictionId == null) {
                continue;
            }
            fieldToRestrictionMap.put(field.getId(), restrictionId);
            restrictionIds.add(restrictionId);
        }

        if (restrictionIds.isEmpty())
            return;
        Kit<TwinAttachmentRestrictionEntity, UUID> restrictionsKit = findEntitiesSafe(restrictionIds);
        for (var entry : fieldCudMap.entrySet()) {
            UUID fieldId = entry.getKey();
            UUID restrictionId = fieldToRestrictionMap.get(fieldId);
            if (restrictionId == null) {
                continue;
            }
            TwinAttachmentRestrictionEntity restriction = restrictionsKit.get(restrictionId);
            if (restriction == null) {
                throw new ServiceException(ErrorCodeTwins.UUID_UNKNOWN, "incorrect restriction id[" + restrictionId + "]");
            }
            int currentCount = currentCounts.getOrDefault(fieldId, 0);
            validateAttachmentRestrictions(currentCount, restriction, entry.getValue(), result);
        }
    }

    private void validateAttachmentRestrictions(int currentCount, TwinAttachmentRestrictionEntity restriction, EntityCUD<TwinAttachmentEntity> cud, AttachmentCUDValidateResult result) {
        validateAttachmentsCount(currentCount, restriction, cud, result);
        validateAttachmentsSize(restriction, cud, result);
        validateAttachmentsNameRegexp(restriction, cud, result);
        validateAttachmentsExtensions(restriction, cud, result);
    }

    private void validateAttachmentsCount(int currentCount, TwinAttachmentRestrictionEntity restriction, EntityCUD<TwinAttachmentEntity> cud, AttachmentCUDValidateResult result) {
        int toCreate = Optional.ofNullable(cud.getCreateList()).map(List::size).orElse(0);
        int toDelete = Optional.ofNullable(cud.getDeleteList()).map(List::size).orElse(0);

        currentCount = currentCount + toCreate - toDelete;

        if (restriction.getMinCount() > 0 && restriction.getMinCount() > currentCount) {
            result.getCudProblems().getGlobalProblems().add(new AttachmentGlobalProblem().setProblem(MIN_COUNT_NOT_REACHED));
        }

        if (restriction.getMaxCount() > 0 && restriction.getMaxCount() < currentCount) {
            result.getCudProblems().getGlobalProblems().add(new AttachmentGlobalProblem().setProblem(MAX_COUNT_EXCEEDED));
        }
    }

    private void validateAttachmentsSize(TwinAttachmentRestrictionEntity restriction, EntityCUD<TwinAttachmentEntity> cud, AttachmentCUDValidateResult result) {
        if (restriction.getFileSizeMbLimit() == 0)
            return;

        if (cud.getCreateList() != null) {
            cud.getCreateList().forEach(attachment -> {
                if (attachment.getSize() > InformationVolumeUtils.convertToBytes(restriction.getFileSizeMbLimit())) {
                    result.getCudProblems().getCreateProblems().add(new AttachmentCreateProblem().setProblem(INVALID_SIZE));
                }
            });
        }

        if (cud.getUpdateList() != null) {
            cud.getUpdateList().forEach(attachment -> {
                if (attachment.getSize() > InformationVolumeUtils.convertToBytes(restriction.getFileSizeMbLimit())) {
                    result.getCudProblems().getUpdateProblems().add(new AttachmentUpdateProblem().setId(attachment.getId().toString()).setProblem(INVALID_SIZE));
                }
            });
        }
    }

    private void validateAttachmentsNameRegexp(TwinAttachmentRestrictionEntity restriction, EntityCUD<TwinAttachmentEntity> cud, AttachmentCUDValidateResult result) {
        if (restriction.getFileNameRegexp() == null)
            return;

        if (cud.getCreateList() != null) {
            cud.getCreateList().forEach(attachment -> {
                String fileName = attachment.getTitle();
                if (fileName != null && !fileName.matches(restriction.getFileNameRegexp())) {
                    result.getCudProblems().getCreateProblems().add(new AttachmentCreateProblem().setProblem(INVALID_NAME));
                }
            });
        }

        if (cud.getUpdateList() != null) {
            cud.getUpdateList().forEach(attachment -> {
                String fileName = attachment.getTitle();
                if (fileName != null && !fileName.matches(restriction.getFileNameRegexp())) {
                    result.getCudProblems().getUpdateProblems().add(new AttachmentUpdateProblem().setId(attachment.getId().toString()).setProblem(INVALID_NAME));
                }
            });
        }
    }

    private void validateAttachmentsExtensions(TwinAttachmentRestrictionEntity restriction, EntityCUD<TwinAttachmentEntity> cud, AttachmentCUDValidateResult result) {
        if (restriction.getFileExtensionLimit() == null)
            return;

        List<String> allowedExtensions = Arrays.asList(
                restriction.getFileExtensionLimit().toLowerCase().split(",")
        );

        if (cud.getCreateList() != null) {
            cud.getCreateList().forEach(attachment -> {
                String ext = getFileExtension(attachment.getTitle()).toLowerCase();
                if (!allowedExtensions.contains(ext)) {
                    result.getCudProblems().getCreateProblems().add(
                            new AttachmentCreateProblem().setProblem(INVALID_TYPE));
                }
            });
        }

        if (cud.getUpdateList() != null) {
            cud.getUpdateList().forEach(attachment -> {
                String ext = getFileExtension(attachment.getTitle()).toLowerCase();
                if (!allowedExtensions.contains(ext)) {
                    result.getCudProblems().getUpdateProblems().add(
                            new AttachmentUpdateProblem().setId(attachment.getId().toString()).setProblem(INVALID_TYPE));
                }
            });
        }
    }

    private String getFileExtension(String filename) {
        if (filename == null)
            return "";

        int lastDotIndex = filename.lastIndexOf('.');
        return lastDotIndex == -1 ? "" : filename.substring(lastDotIndex + 1);
    }
}
