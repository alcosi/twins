package org.twins.core.service.attachment;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.attachment.AttachmentDeleteTaskEntity;
import org.twins.core.dao.attachment.AttachmentDeleteTaskRepository;
import org.twins.core.service.storage.StorageService;

import java.util.Collection;
import java.util.Collections;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class AttachmentDeleteTaskService extends EntitySecureFindServiceImpl<AttachmentDeleteTaskEntity> {
    private final AttachmentDeleteTaskRepository repository;
    private final StorageService storageService;

    @Override
    public CrudRepository<AttachmentDeleteTaskEntity, UUID> entityRepository() {
        return repository;
    }

    @Override
    public Function<AttachmentDeleteTaskEntity, UUID> entityGetIdFunction() {
        return AttachmentDeleteTaskEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(AttachmentDeleteTaskEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return checkDomainAccessDenied(entity.getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(AttachmentDeleteTaskEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    public void loadStorage(AttachmentDeleteTaskEntity entity) throws ServiceException {
        if (entity == null || entity.getStorage() != null)
            return;
        loadStorage(Collections.singletonList(entity));
    }

    public void loadStorage(Collection<AttachmentDeleteTaskEntity> srcCollection) throws ServiceException {
        storageService.load(srcCollection,
                AttachmentDeleteTaskEntity::getStorageId,
                AttachmentDeleteTaskEntity::getStorage,
                AttachmentDeleteTaskEntity::setStorage);
    }
}
