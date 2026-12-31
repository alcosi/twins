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
import org.twins.core.dao.link.LinkEntity;
import org.twins.core.dao.space.SpaceRoleEntity;
import org.twins.core.dao.space.SpaceRoleInvolveHeadEntity;
import org.twins.core.dao.space.SpaceRoleInvolveHeadRepository;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedEntity;
import org.twins.core.dao.space.SpaceRoleInvolveLinkedRepository;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.domain.space.SpaceRoleInvolveLinkedCreate;
import org.twins.core.domain.space.SpaceRoleInvolveLinkedUpdate;
import org.twins.core.enums.i18n.I18nType;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.TwinsEntitySecureFindService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.link.LinkService;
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
public class SpaceRoleInvolveLinkedService extends TwinsEntitySecureFindService<SpaceRoleInvolveLinkedEntity> {
    @Getter
    private final SpaceRoleInvolveLinkedRepository repository;
    private final I18nService i18nService;
    private final AuthService authService;
    @Lazy
    private final SpaceRoleService spaceRoleService;
    @Lazy
    private final LinkService linkService;
    @Lazy
    private final TwinClassService twinClassService;
    @Lazy
    private final UserService userService;
    @Lazy
    private final SpaceRoleInvolveHeadRepository spaceRoleInvolveHeadRepository;

    @Override
    public CrudRepository<SpaceRoleInvolveLinkedEntity, UUID> entityRepository() {
        return repository;
    }

    @Override
    public Function<SpaceRoleInvolveLinkedEntity, UUID> entityGetIdFunction() {
        return SpaceRoleInvolveLinkedEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(SpaceRoleInvolveLinkedEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        loadPropagationBySpaceRole(entity);
        spaceRoleService.loadTwinClass(entity.getPropagationBySpaceRole());
        return checkDomainAccessDenied(entity.getPropagationBySpaceRole().getTwinClass().getDomainId(), entity.logNormal(), readPermissionCheckMode);
    }

    @Override
    protected void beforeReadChecks(Kit<SpaceRoleInvolveLinkedEntity, UUID> entities, EntitySmartService.ReadPermissionCheckMode permissionCheckMode) throws ServiceException {
        loadPropagationBySpaceRole(entities.getCollection());
        List<SpaceRoleEntity> roles = entities.getCollection().stream()
                .map(SpaceRoleInvolveLinkedEntity::getPropagationBySpaceRole)
                .filter(Objects::nonNull)
                .toList();
        spaceRoleService.loadTwinClass(roles);
    }

    @Override
    public boolean validateEntity(SpaceRoleInvolveLinkedEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getPropagationBySpaceRoleId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty propagationBySpaceRoleId");
        if (entity.getLinkId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty linkId");
        if (entity.getForwardElseBackward() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty forwardElseBackward");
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
                if (entity.getLink() == null || !entity.getLink().getId().equals(entity.getLinkId()))
                    entity.setLink(linkService.findEntitySafe(entity.getLinkId()));
                validateRule(entity);
        }
        return true;
    }

    public void loadPropagationBySpaceRole(SpaceRoleInvolveLinkedEntity src) throws ServiceException {
        loadPropagationBySpaceRole(Collections.singletonList(src));
    }

    public void loadPropagationBySpaceRole(Collection<SpaceRoleInvolveLinkedEntity> srcCollection) throws ServiceException {
        spaceRoleService.load(srcCollection,
                SpaceRoleInvolveLinkedEntity::getPropagationBySpaceRoleId,
                SpaceRoleInvolveLinkedEntity::getPropagationBySpaceRole,
                SpaceRoleInvolveLinkedEntity::setPropagationBySpaceRole);
    }

    public void loadSpaceRole(SpaceRoleInvolveLinkedEntity src) throws ServiceException {
        loadSpaceRole(Collections.singletonList(src));
    }

    public void loadSpaceRole(Collection<SpaceRoleInvolveLinkedEntity> srcCollection) throws ServiceException {
        spaceRoleService.load(srcCollection,
                SpaceRoleInvolveLinkedEntity::getSpaceRoleId,
                SpaceRoleInvolveLinkedEntity::getSpaceRole,
                SpaceRoleInvolveLinkedEntity::setSpaceRole);
    }

    public void loadLink(SpaceRoleInvolveLinkedEntity src) throws ServiceException {
        loadLink(Collections.singletonList(src));
    }

    public void loadLink(Collection<SpaceRoleInvolveLinkedEntity> srcCollection) throws ServiceException {
        linkService.load(srcCollection,
                SpaceRoleInvolveLinkedEntity::getLinkId,
                SpaceRoleInvolveLinkedEntity::getLink,
                SpaceRoleInvolveLinkedEntity::setLink);
    }

    public void loadCreatedByUser(SpaceRoleInvolveLinkedEntity src) throws ServiceException {
        loadCreatedByUser(Collections.singletonList(src));
    }

    public void loadCreatedByUser(Collection<SpaceRoleInvolveLinkedEntity> srcCollection) throws ServiceException {
        userService.load(srcCollection,
                SpaceRoleInvolveLinkedEntity::getCreatedByUserId,
                SpaceRoleInvolveLinkedEntity::getCreatedByUser,
                SpaceRoleInvolveLinkedEntity::setCreatedByUser);
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<SpaceRoleInvolveLinkedEntity> createSpaceRoleInvolveLinked(List<SpaceRoleInvolveLinkedCreate> creates) throws ServiceException {
        if (creates == null || creates.isEmpty()) {
            return Collections.emptyList();
        }

        UUID currentUserId = authService.getApiUser().getUserId();
        Timestamp currentTime = Timestamp.from(Instant.now());
        List<SpaceRoleInvolveLinkedEntity> toSave = new ArrayList<>(creates.size());

        for (SpaceRoleInvolveLinkedCreate create : creates) {
            SpaceRoleInvolveLinkedEntity payload = create.getSpaceRoleInvolveLinked();
            SpaceRoleInvolveLinkedEntity entity = new SpaceRoleInvolveLinkedEntity()
                    .setPropagationBySpaceRoleId(payload.getPropagationBySpaceRoleId())
                    .setLinkId(payload.getLinkId())
                    .setForwardElseBackward(payload.getForwardElseBackward())
                    .setSpaceRoleId(payload.getSpaceRoleId())
                    .setNameI18NId(i18nService.createI18nAndTranslations(I18nType.SPACE_ROLE_INVOLVE_LINKED_NAME, create.getNameI18n()).getId())
                    .setDescriptionI18NId(i18nService.createI18nAndTranslations(I18nType.SPACE_ROLE_INVOLVE_LINKED_DESCRIPTION, create.getDescriptionI18n()).getId())
                    .setCreatedByUserId(currentUserId)
                    .setCreatedAt(currentTime);
            toSave.add(entity);
        }

        return StreamSupport.stream(saveSafe(toSave).spliterator(), false).toList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<SpaceRoleInvolveLinkedEntity> updateSpaceRoleInvolveLinked(List<SpaceRoleInvolveLinkedUpdate> updates) throws ServiceException {
        if (updates == null || updates.isEmpty()) {
            return Collections.emptyList();
        }

        ChangesHelperMulti<SpaceRoleInvolveLinkedEntity> changes = new ChangesHelperMulti<>();
        List<SpaceRoleInvolveLinkedEntity> allEntities = new ArrayList<>(updates.size());
        Kit<SpaceRoleInvolveLinkedEntity, UUID> entitiesKit = findEntitiesSafe(updates.stream().map(SpaceRoleInvolveLinkedUpdate::getId).toList());

        for (SpaceRoleInvolveLinkedUpdate update : updates) {
            SpaceRoleInvolveLinkedEntity entity = entitiesKit.get(update.getId());
            allEntities.add(entity);
            SpaceRoleInvolveLinkedEntity payload = update.getSpaceRoleInvolveLinked();

            ChangesHelper changesHelper = new ChangesHelper();
            i18nService.updateI18nFieldForEntity(update.getNameI18n(), I18nType.SPACE_ROLE_INVOLVE_LINKED_NAME, entity,
                    SpaceRoleInvolveLinkedEntity::getNameI18NId, SpaceRoleInvolveLinkedEntity::setNameI18NId,
                    SpaceRoleInvolveLinkedEntity.Fields.nameI18NId, changesHelper);
            i18nService.updateI18nFieldForEntity(update.getDescriptionI18n(), I18nType.SPACE_ROLE_INVOLVE_LINKED_DESCRIPTION, entity,
                    SpaceRoleInvolveLinkedEntity::getDescriptionI18NId, SpaceRoleInvolveLinkedEntity::setDescriptionI18NId,
                    SpaceRoleInvolveLinkedEntity.Fields.descriptionI18NId, changesHelper);
            if (payload != null) {
                updateEntityFieldByValue(payload.getPropagationBySpaceRoleId(), entity,
                        SpaceRoleInvolveLinkedEntity::getPropagationBySpaceRoleId, SpaceRoleInvolveLinkedEntity::setPropagationBySpaceRoleId,
                        SpaceRoleInvolveLinkedEntity.Fields.propagationBySpaceRoleId, changesHelper);
                updateEntityFieldByValue(payload.getLinkId(), entity,
                        SpaceRoleInvolveLinkedEntity::getLinkId, SpaceRoleInvolveLinkedEntity::setLinkId,
                        SpaceRoleInvolveLinkedEntity.Fields.linkId, changesHelper);
                updateEntityFieldByValue(payload.getForwardElseBackward(), entity,
                        SpaceRoleInvolveLinkedEntity::getForwardElseBackward, SpaceRoleInvolveLinkedEntity::setForwardElseBackward,
                        SpaceRoleInvolveLinkedEntity.Fields.forwardElseBackward, changesHelper);
                updateEntityFieldByValue(payload.getSpaceRoleId(), entity,
                        SpaceRoleInvolveLinkedEntity::getSpaceRoleId, SpaceRoleInvolveLinkedEntity::setSpaceRoleId,
                        SpaceRoleInvolveLinkedEntity.Fields.spaceRoleId, changesHelper);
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

    private void validateRule(SpaceRoleInvolveLinkedEntity entity) throws ServiceException {
        SpaceRoleEntity sourceRole = entity.getPropagationBySpaceRole();
        SpaceRoleEntity targetRole = entity.getSpaceRole();
        LinkEntity link = entity.getLink();

        spaceRoleService.loadTwinClass(sourceRole);
        spaceRoleService.loadTwinClass(targetRole);
        TwinClassEntity sourceClass = sourceRole.getTwinClass();
        TwinClassEntity targetClass = targetRole.getTwinClass();

        if (!Objects.equals(sourceClass.getDomainId(), targetClass.getDomainId())
                || !Objects.equals(sourceClass.getDomainId(), link.getDomainId())) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_LINKED_INVALID,
                    "roles and link must belong to the same domain");
        }
        if (sourceRole.getBusinessAccountId() != null && targetRole.getBusinessAccountId() != null
                && !sourceRole.getBusinessAccountId().equals(targetRole.getBusinessAccountId())) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_LINKED_INVALID,
                    "roles belong to different business accounts");
        }
        if (!sourceClass.isSpace() || !targetClass.isSpace()) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_LINKED_INVALID,
                    "both space roles must belong to space classes");
        }

        boolean forward = Boolean.TRUE.equals(entity.getForwardElseBackward());
        UUID linkSourceClassId = forward ? link.getSrcTwinClassId() : link.getDstTwinClassId();
        UUID linkTargetClassId = forward ? link.getDstTwinClassId() : link.getSrcTwinClassId();
        boolean linkSourceInheritable = Boolean.TRUE.equals(forward ? link.getSrcTwinClassInheritable() : link.getDstTwinClassInheritable());
        boolean linkTargetInheritable = Boolean.TRUE.equals(forward ? link.getDstTwinClassInheritable() : link.getSrcTwinClassInheritable());

        if (!classMatchesLinkEnd(sourceClass.getId(), linkSourceClassId, linkSourceInheritable)
                || !classMatchesLinkEnd(targetClass.getId(), linkTargetClassId, linkTargetInheritable)) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_LINKED_INVALID,
                    "space role classes must match the corresponding link ends");
        }
        if (hasCycle(entity.getId(), entity.getPropagationBySpaceRoleId(), entity.getSpaceRoleId())) {
            throw new ServiceException(ErrorCodeTwins.SPACE_ROLE_INVOLVE_LINKED_CYCLE, "involvement cycle detected");
        }
        boolean duplicate = entity.getId() == null
                ? repository.existsByPropagationBySpaceRoleIdAndLinkIdAndForwardElseBackwardAndSpaceRoleId(
                entity.getPropagationBySpaceRoleId(), entity.getLinkId(), entity.getForwardElseBackward(), entity.getSpaceRoleId())
                : repository.existsByPropagationBySpaceRoleIdAndLinkIdAndForwardElseBackwardAndSpaceRoleIdAndIdNot(
                entity.getPropagationBySpaceRoleId(), entity.getLinkId(), entity.getForwardElseBackward(), entity.getSpaceRoleId(), entity.getId());
        if (duplicate) {
            throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "identical involvement rule already exists");
        }
    }

    private boolean classMatchesLinkEnd(UUID roleClassId, UUID linkEndClassId, boolean inheritable) throws ServiceException {
        if (roleClassId.equals(linkEndClassId)) {
            return true;
        }
        if (!inheritable) {
            return false;
        }
        return classIsOrExtends(roleClassId, linkEndClassId);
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
            for (SpaceRoleInvolveLinkedEntity rule : repository.findAllByPropagationBySpaceRoleId(current)) {
                if (ruleId != null && ruleId.equals(rule.getId())) {
                    continue;
                }
                if (sourceRoleId.equals(rule.getSpaceRoleId())) {
                    return true;
                }
                queue.add(rule.getSpaceRoleId());
            }
            for (SpaceRoleInvolveHeadEntity rule : spaceRoleInvolveHeadRepository.findAllByPropagationBySpaceRoleId(current)) {
                if (sourceRoleId.equals(rule.getSpaceRoleId())) {
                    return true;
                }
                queue.add(rule.getSpaceRoleId());
            }
        }
        return false;
    }
}
