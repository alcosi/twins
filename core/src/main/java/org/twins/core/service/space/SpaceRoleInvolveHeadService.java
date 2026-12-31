package org.twins.core.service.space;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.space.SpaceRoleEntity;
import org.twins.core.dao.space.SpaceRoleInvolveHeadEntity;
import org.twins.core.dao.space.SpaceRoleInvolveHeadRepository;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedEntity;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedRepository;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.domain.space.SpaceRoleInvolveHeadCreate;
import org.twins.core.domain.space.SpaceRoleInvolveHeadUpdate;
import org.twins.core.enums.i18n.I18nType;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.TwinsEntitySecureFindService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.user.UserService;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.StreamSupport;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class SpaceRoleInvolveHeadService extends TwinsEntitySecureFindService<SpaceRoleInvolveHeadEntity> {
    @Getter
    private final SpaceRoleInvolveHeadRepository repository;
    private final I18nService i18nService;
    private final AuthService authService;
    @Lazy
    private final SpaceRoleService spaceRoleService;
    @Lazy
    private final TwinClassService twinClassService;
    @Lazy
    private final UserService userService;
    @Lazy
    private final SpaceRoleInvolveLinkedRepository spaceRoleInvolveLinkedRepository;

    @Override
    public CrudRepository<SpaceRoleInvolveHeadEntity, UUID> entityRepository() {
        return repository;
    }

    @Override
    public Function<SpaceRoleInvolveHeadEntity, UUID> entityGetIdFunction() {
        return SpaceRoleInvolveHeadEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(SpaceRoleInvolveHeadEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        loadPropagationBySpaceRole(entity);
        spaceRoleService.loadTwinClass(entity.getPropagationBySpaceRole());
        return checkDomainAccessDenied(entity.getPropagationBySpaceRole().getTwinClass().getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    protected void beforeReadChecks(Kit<SpaceRoleInvolveHeadEntity, UUID> entities, EntitySmartService.ReadPermissionCheckMode permissionCheckMode) throws ServiceException {
        loadPropagationBySpaceRole(entities.getCollection());
        List<SpaceRoleEntity> roles = entities.getCollection().stream()
                .map(SpaceRoleInvolveHeadEntity::getPropagationBySpaceRole)
                .filter(Objects::nonNull)
                .toList();
        spaceRoleService.loadTwinClass(roles);
    }

    @Override
    public boolean validateEntity(SpaceRoleInvolveHeadEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getPropagationBySpaceRoleId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty propagationBySpaceRoleId");
        if (entity.getSpaceRoleId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty spaceRoleId");
        if (entity.getCreatedByUserId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty createdByUserId");

        switch (entityValidateMode) {
            case beforeSave:
                if (entity.getPropagationBySpaceRole() == null || !entity.getPropagationBySpaceRole().getId().equals(entity.getPropagationBySpaceRoleId()))
                    entity.setPropagationBySpaceRole(spaceRoleService.findEntitySafe(entity.getPropagationBySpaceRoleId()));
                if (entity.getSpaceRole() == null || !entity.getSpaceRole().getId().equals(entity.getSpaceRoleId()))
                    entity.setSpaceRole(spaceRoleService.findEntitySafe(entity.getSpaceRoleId()));
                validateRule(entity);
        }
        return true;
    }

    public void loadPropagationBySpaceRole(SpaceRoleInvolveHeadEntity src) throws ServiceException {
        loadPropagationBySpaceRole(Collections.singletonList(src));
    }

    public void loadPropagationBySpaceRole(Collection<SpaceRoleInvolveHeadEntity> srcCollection) throws ServiceException {
        spaceRoleService.load(srcCollection,
                SpaceRoleInvolveHeadEntity::getPropagationBySpaceRoleId,
                SpaceRoleInvolveHeadEntity::getPropagationBySpaceRole,
                SpaceRoleInvolveHeadEntity::setPropagationBySpaceRole);
    }

    public void loadSpaceRole(SpaceRoleInvolveHeadEntity src) throws ServiceException {
        loadSpaceRole(Collections.singletonList(src));
    }

    public void loadSpaceRole(Collection<SpaceRoleInvolveHeadEntity> srcCollection) throws ServiceException {
        spaceRoleService.load(srcCollection,
                SpaceRoleInvolveHeadEntity::getSpaceRoleId,
                SpaceRoleInvolveHeadEntity::getSpaceRole,
                SpaceRoleInvolveHeadEntity::setSpaceRole);
    }

    public void loadCreatedByUser(SpaceRoleInvolveHeadEntity src) throws ServiceException {
        loadCreatedByUser(Collections.singletonList(src));
    }

    public void loadCreatedByUser(Collection<SpaceRoleInvolveHeadEntity> srcCollection) throws ServiceException {
        userService.load(srcCollection,
                SpaceRoleInvolveHeadEntity::getCreatedByUserId,
                SpaceRoleInvolveHeadEntity::getCreatedByUser,
                SpaceRoleInvolveHeadEntity::setCreatedByUser);
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<SpaceRoleInvolveHeadEntity> createSpaceRoleInvolveHead(List<SpaceRoleInvolveHeadCreate> creates) throws ServiceException {
        if (creates == null || creates.isEmpty()) {
            return Collections.emptyList();
        }

        UUID currentUserId = authService.getApiUser().getUserId();
        Timestamp currentTime = Timestamp.from(Instant.now());
        List<SpaceRoleInvolveHeadEntity> toSave = new ArrayList<>(creates.size());

        for (SpaceRoleInvolveHeadCreate create : creates) {
            SpaceRoleInvolveHeadEntity payload = create.getSpaceRoleInvolveHead();
            SpaceRoleInvolveHeadEntity entity = new SpaceRoleInvolveHeadEntity()
                    .setPropagationBySpaceRoleId(payload.getPropagationBySpaceRoleId())
                    .setSpaceRoleId(payload.getSpaceRoleId())
                    .setNameI18NId(i18nService.createI18nAndTranslations(I18nType.SPACE_ROLE_INVOLVE_HEAD_NAME, create.getNameI18n()).getId())
                    .setDescriptionI18NId(i18nService.createI18nAndTranslations(I18nType.SPACE_ROLE_INVOLVE_HEAD_DESCRIPTION, create.getDescriptionI18n()).getId())
                    .setCreatedByUserId(currentUserId)
                    .setCreatedAt(currentTime);
            toSave.add(entity);
        }

        return StreamSupport.stream(saveSafe(toSave).spliterator(), false).toList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<SpaceRoleInvolveHeadEntity> updateSpaceRoleInvolveHead(List<SpaceRoleInvolveHeadUpdate> updates) throws ServiceException {
        if (updates == null || updates.isEmpty()) {
            return Collections.emptyList();
        }

        ChangesHelperMulti<SpaceRoleInvolveHeadEntity> changes = new ChangesHelperMulti<>();
        List<SpaceRoleInvolveHeadEntity> allEntities = new ArrayList<>(updates.size());
        Kit<SpaceRoleInvolveHeadEntity, UUID> entitiesKit = findEntitiesSafe(updates.stream().map(SpaceRoleInvolveHeadUpdate::getId).toList());

        for (SpaceRoleInvolveHeadUpdate update : updates) {
            SpaceRoleInvolveHeadEntity entity = entitiesKit.get(update.getId());
            allEntities.add(entity);
            SpaceRoleInvolveHeadEntity payload = update.getSpaceRoleInvolveHead();

            ChangesHelper changesHelper = new ChangesHelper();
            i18nService.updateI18nFieldForEntity(update.getNameI18n(), I18nType.SPACE_ROLE_INVOLVE_HEAD_NAME, entity,
                    SpaceRoleInvolveHeadEntity::getNameI18NId, SpaceRoleInvolveHeadEntity::setNameI18NId,
                    SpaceRoleInvolveHeadEntity.Fields.nameI18NId, changesHelper);
            i18nService.updateI18nFieldForEntity(update.getDescriptionI18n(), I18nType.SPACE_ROLE_INVOLVE_HEAD_DESCRIPTION, entity,
                    SpaceRoleInvolveHeadEntity::getDescriptionI18NId, SpaceRoleInvolveHeadEntity::setDescriptionI18NId,
                    SpaceRoleInvolveHeadEntity.Fields.descriptionI18NId, changesHelper);
            if (payload != null) {
                updateEntityFieldByValue(payload.getPropagationBySpaceRoleId(), entity,
                        SpaceRoleInvolveHeadEntity::getPropagationBySpaceRoleId, SpaceRoleInvolveHeadEntity::setPropagationBySpaceRoleId,
                        SpaceRoleInvolveHeadEntity.Fields.propagationBySpaceRoleId, changesHelper);
                updateEntityFieldByValue(payload.getSpaceRoleId(), entity,
                        SpaceRoleInvolveHeadEntity::getSpaceRoleId, SpaceRoleInvolveHeadEntity::setSpaceRoleId,
                        SpaceRoleInvolveHeadEntity.Fields.spaceRoleId, changesHelper);
            }
            changes.add(entity, changesHelper);
        }

        updateSafe(changes);
        return allEntities;
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteById(UUID id) throws ServiceException {
        deleteSafe(id);
    }

    private void validateRule(SpaceRoleInvolveHeadEntity entity) throws ServiceException {
        SpaceRoleEntity sourceRole = entity.getPropagationBySpaceRole();
        SpaceRoleEntity targetRole = entity.getSpaceRole();

        spaceRoleService.loadTwinClass(sourceRole);
        spaceRoleService.loadTwinClass(targetRole);
        TwinClassEntity sourceClass = sourceRole.getTwinClass();
        TwinClassEntity targetClass = targetRole.getTwinClass();

        if (!Objects.equals(sourceClass.getDomainId(), targetClass.getDomainId())) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_HEAD_INVALID,
                    "roles must belong to the same domain");
        }
        if (sourceRole.getBusinessAccountId() != null && targetRole.getBusinessAccountId() != null
                && !sourceRole.getBusinessAccountId().equals(targetRole.getBusinessAccountId())) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_HEAD_INVALID,
                    "roles belong to different business accounts");
        }
        if (!sourceClass.isSpace() || !targetClass.isSpace()) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_HEAD_INVALID,
                    "both space roles must belong to space classes");
        }
        if (targetClass.getHeadTwinClassId() == null) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_HEAD_INVALID,
                    "target space role class must have a head class");
        }

        TwinClassEntity headClass = twinClassService.findEntitySafe(targetClass.getHeadTwinClassId());
        if (!headClass.isSpace()) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_HEAD_INVALID,
                    "target space role head class must be a space");
        }
        if (!classIsOrExtends(headClass.getId(), sourceClass.getId())) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_HEAD_INVALID,
                    "source space role class must match the target head class");
        }
        if (hasCycle(entity.getId(), entity.getPropagationBySpaceRoleId(), entity.getSpaceRoleId())) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_HEAD_CYCLE, "involvement cycle detected");
        }
        boolean duplicate = entity.getId() == null
                ? repository.existsByPropagationBySpaceRoleIdAndSpaceRoleId(
                entity.getPropagationBySpaceRoleId(), entity.getSpaceRoleId())
                : repository.existsByPropagationBySpaceRoleIdAndSpaceRoleIdAndIdNot(
                entity.getPropagationBySpaceRoleId(), entity.getSpaceRoleId(), entity.getId());
        if (duplicate) {
            throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "identical involvement rule already exists");
        }
    }

    private boolean classIsOrExtends(UUID classId, UUID baseClassId) throws ServiceException {
        UUID current = classId;
        int guard = 0;
        while (current != null && guard++ < 64) {
            if (current.equals(baseClassId)) {
                return true;
            }
            TwinClassEntity twinClass = twinClassService.findEntitySafe(current);
            current = twinClass.getExtendsTwinClassId();
        }
        return false;
    }

    private boolean hasCycle(UUID ruleId, UUID sourceRoleId, UUID targetRoleId) {
        if (sourceRoleId.equals(targetRoleId)) {
            return true;
        }
        Deque<UUID> queue = new ArrayDeque<>();
        Set<UUID> visited = new HashSet<>();
        queue.add(targetRoleId);
        while (!queue.isEmpty()) {
            UUID current = queue.removeFirst();
            if (!visited.add(current)) {
                continue;
            }
            for (SpaceRoleInvolveHeadEntity rule : repository.findAllByPropagationBySpaceRoleId(current)) {
                if (ruleId != null && ruleId.equals(rule.getId())) {
                    continue;
                }
                if (sourceRoleId.equals(rule.getSpaceRoleId())) {
                    return true;
                }
                queue.add(rule.getSpaceRoleId());
            }
            for (SpaceRoleInvolveLinkedEntity rule : spaceRoleInvolveLinkedRepository.findAllByPropagationBySpaceRoleId(current)) {
                if (sourceRoleId.equals(rule.getSpaceRoleId())) {
                    return true;
                }
                queue.add(rule.getSpaceRoleId());
            }
        }
        return false;
    }
}
