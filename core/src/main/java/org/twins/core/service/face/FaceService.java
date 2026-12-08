package org.twins.core.service.face;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.CollectionUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.face.FaceEntity;
import org.twins.core.dao.face.FacePointedEntity;
import org.twins.core.dao.face.FaceRepository;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.face.PointedFace;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinpointer.TwinPointerService;
import org.twins.core.service.twinpointer.TwinPointerValidatorRuleService;

import java.util.*;
import java.util.function.Function;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Lazy
@RequiredArgsConstructor
public class FaceService extends EntitySecureFindServiceImpl<FaceEntity> {
    private final FaceRepository faceRepository;
    @Lazy
    private final AuthService authService;
    private final TwinService twinService;
    private final TwinPointerService twinPointerService;
    private final TwinPointerValidatorRuleService twinPointerValidatorRuleService;
    @Getter
    private final RequestTwinPointers requestFacePointers;

    @Override
    public CrudRepository<FaceEntity, UUID> entityRepository() {
        return faceRepository;
    }

    @Override
    public Function<FaceEntity, UUID> entityGetIdFunction() {
        return FaceEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        if (!entity.getDomainId().equals(authService.getApiUser().getDomainId())) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logShort() + " is not allows in " + apiUser.getDomain().logShort());
            return true;
        }
        return false;
    }

    @Override
    public boolean validateEntity(FaceEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    public void loadTwin(PointedFace<? extends FacePointedEntity> src) throws ServiceException {
        loadTwin(Collections.singletonList(src));
    }

    public void loadTwin(Collection<? extends PointedFace<? extends FacePointedEntity>> srcCollection) throws ServiceException {
        Set<UUID> needLoad = new HashSet<>();
        for (var config : srcCollection) {
            if (config.getTargetTwin() == null || !config.getTargetTwinId().equals(config.getTargetTwin().getId())) {
                needLoad.add(config.getTargetTwinId());
            }
        }
        if (needLoad.isEmpty())
            return;
        Kit<TwinEntity, UUID> twinsKit = twinService.findEntitiesSafe(needLoad);
        for (var config : srcCollection) {
            if (config.getTargetTwin() == null || !config.getTargetTwinId().equals(config.getTargetTwin().getId())) {
                config.setTargetTwin(twinsKit.get(config.getTargetTwinId()));
            }
        }
    }

    public void loadFace(PointedFace<? extends FacePointedEntity> src) throws ServiceException {
        loadFace(Collections.singletonList(src));
    }

    public void loadFace(Collection<? extends PointedFace<? extends FacePointedEntity>> srcCollection) throws ServiceException {
        load(srcCollection.stream().map(PointedFace::getConfig).toList(),
                FacePointedEntity::getFaceId,
                FacePointedEntity::getFace,
                FacePointedEntity::setFace);
    }

    public void loadTargetTwinPointers(PointedFace<? extends FacePointedEntity> src) throws ServiceException {
        loadTargetTwinPointers(Collections.singletonList(src));
    }

    public void loadTargetTwinPointers(Collection<? extends PointedFace<? extends FacePointedEntity>> srcCollection) throws ServiceException {
        twinPointerService.load(srcCollection.stream().map(PointedFace::getConfig).toList(),
                FacePointedEntity::getTargetTwinPointerId,
                FacePointedEntity::getTargetTwinPointer,
                FacePointedEntity::setTargetTwinPointer);
    }

    public void loadTwinPointerValidatorRules(PointedFace<? extends FacePointedEntity> src) throws ServiceException {
        loadTwinPointerValidatorRules(Collections.singletonList(src));
    }

    /**
     * Bulk-loads the transient twinPointerValidatorRule of each pointed config (shipped as a related
     * object in MANAGED face mode).
     */
    public void loadTwinPointerValidatorRules(Collection<? extends PointedFace<? extends FacePointedEntity>> srcCollection) throws ServiceException {
        twinPointerValidatorRuleService.load(srcCollection.stream().map(PointedFace::getConfig).toList(),
                FacePointedEntity::getTwinPointerValidatorRuleId,
                FacePointedEntity::getTwinPointerValidatorRule,
                FacePointedEntity::setTwinPointerValidatorRule);
    }

    public void loadFaces(TwinEntity src) throws ServiceException {
        loadFaces(Collections.singletonList(src));
    }

    /**
     * Bulk-loads the resolved page/navbar faces into twin transients. The grouping id is not a plain FK
     * getter but the resolution chain (twin -> twin_class -> inherited [-> domain for navbar]). The domain
     * navbar fallback is hoisted out of the per-twin function: it is request-scoped (same for the whole
     * collection) and getApiUser() throws a checked exception a LoadedField function cannot propagate.
     */
    public void loadFaces(Collection<TwinEntity> twins) throws ServiceException {
        if (CollectionUtils.isEmpty(twins)) {
            return;
        }
        UUID domainNavbarFaceId = authService.getApiUser().getDomain().getNavbarFaceId();
        load(twins,
                new LoadedField<>(
                        this::resolvePageFaceId,
                        TwinEntity::getPageFace,
                        TwinEntity::setPageFace),
                new LoadedField<>(
                        twin -> resolveNavbarFaceIdOrDefault(twin, domainNavbarFaceId),
                        TwinEntity::getNavbarFace,
                        TwinEntity::setNavbarFace));
    }

    public UUID resolvePageFaceId(TwinEntity twin) {
        return twin.getPageFaceId() != null ? twin.getPageFaceId() : resolvePageFaceId(twin.getTwinClass());
    }

    public UUID resolveNavbarFaceId(TwinEntity twin) throws ServiceException {
        UUID resolved = resolveNavbarFaceIdNullable(twin);
        return resolved != null ? resolved : authService.getApiUser().getDomain().getNavbarFaceId();
    }

    public UUID resolvePageFaceId(TwinClassEntity twinClass) {
        return twinClass.getPageFaceId() != null ? twinClass.getPageFaceId() : twinClass.getInheritedPageFaceId();
    }

    /**
     * Navbar fallback chain: twin_class.navbar_face_id -> inherited (extends hierarchy) ->
     * domain.navbar_face_id (the navbar is a domain-level entity by definition).
     */
    public UUID resolveNavbarFaceId(TwinClassEntity twinClass) throws ServiceException {
        UUID resolved = resolveNavbarFaceIdNullable(twinClass);
        return resolved != null ? resolved : authService.getApiUser().getDomain().getNavbarFaceId();
    }

    private UUID resolveNavbarFaceIdOrDefault(TwinEntity twin, UUID defaultNavbarFaceId) {
        UUID resolved = resolveNavbarFaceIdNullable(twin);
        return resolved != null ? resolved : defaultNavbarFaceId;
    }

    private UUID resolveNavbarFaceIdNullable(TwinEntity twin) {
        return twin.getNavbarFaceId() != null ? twin.getNavbarFaceId() : resolveNavbarFaceIdNullable(twin.getTwinClass());
    }

    private UUID resolveNavbarFaceIdNullable(TwinClassEntity twinClass) {
        return twinClass.getNavbarFaceId() != null ? twinClass.getNavbarFaceId() : twinClass.getInheritedNavbarFaceId();
    }
}
