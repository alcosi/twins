package org.twins.core.service.space;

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
import org.twins.core.dao.space.SpaceEntity;
import org.twins.core.dao.space.SpaceRepository;
import org.twins.core.service.permission.PermissionSchemaService;

import java.util.Collection;
import java.util.Collections;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class SpaceService extends EntitySecureFindServiceImpl<SpaceEntity> {
    private final SpaceRepository repository;
    @Lazy
    private final PermissionSchemaService permissionSchemaService;

    @Override
    public CrudRepository<SpaceEntity, UUID> entityRepository() {
        return repository;
    }

    @Override
    public Function<SpaceEntity, UUID> entityGetIdFunction() {
        return SpaceEntity::getTwinId;
    }

    @Override
    public boolean isEntityReadDenied(SpaceEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // spaces are not exposed to REST yet and carry no own domainId — internal services access them directly
        return false;
    }

    @Override
    public boolean validateEntity(SpaceEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    public void loadPermissionSchema(SpaceEntity src) throws ServiceException {
        if (src == null || src.getPermissionSchema() != null)
            return;
        loadPermissionSchema(Collections.singletonList(src));
    }

    public void loadPermissionSchema(Collection<SpaceEntity> srcCollection) throws ServiceException {
        permissionSchemaService.load(srcCollection,
                SpaceEntity::getPermissionSchemaId,
                SpaceEntity::getPermissionSchema,
                SpaceEntity::setPermissionSchema);
    }
}
