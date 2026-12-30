package org.twins.core.featurer.fieldtyper;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.common.util.StringUtils;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamInt;
import org.cambium.featurer.params.FeaturerParamUUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.twins.core.dao.space.SpaceRoleEntity;
import org.twins.core.dao.space.SpaceRoleUserEntity;
import org.twins.core.dao.specifications.twin.TwinSpecification;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.TwinChangesCollector;
import org.twins.core.domain.TwinField;
import org.twins.core.domain.search.TwinFieldValueSearchSpaceRoleUser;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptorUser;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageSpaceRoleUser;
import org.twins.core.featurer.fieldtyper.value.FieldValueUser;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.space.SpaceRoleService;
import org.twins.core.service.space.SpaceRoleUserService;
import org.twins.core.service.user.UserFilterService;
import org.twins.core.service.user.UserSearchConfigService;
import org.twins.core.service.user.UserService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

@Slf4j
@Component
@Lazy
@Featurer(id = FeaturerTwins.ID_1332,
        name = "Space role users",
        description = "")
public class FieldTyperSpaceRoleUsers extends FieldTyper<FieldDescriptorUser, FieldValueUser, TwinFieldStorageSpaceRoleUser, TwinFieldValueSearchSpaceRoleUser> implements LongList {
    @Autowired
    @Lazy
    UserFilterService userFilterService;
    @Autowired
    UserService userService;

    @FeaturerParam(name = "User filter UUID", description = "", order = 1)
    public static final FeaturerParamUUID userFilterUUID = new FeaturerParamUUID("userFilterUUID");
    @FeaturerParam(name = "Space role id", description = "Space role id (member and etc.)", order = 2)
    public static final FeaturerParamUUID spaceRoleId = new FeaturerParamUUID("spaceRoleId");
    @FeaturerParam(name = "Long list threshold", description = "If options count is bigger then given threshold longList type will be used", order = 3)
    public static final FeaturerParamInt longListThreshold = new FeaturerParamInt("longListThreshold");
    @Autowired
    private SpaceRoleUserService spaceRoleUserService;
    @Autowired
    @Lazy
    private SpaceRoleService spaceRoleService;
    @Autowired
    @Lazy
    private UserSearchConfigService userSearchConfigService;
    @Autowired
    private AuthService authService;

    @Override
    protected void serializeValue(Properties properties, TwinEntity twin, FieldValueUser value, TwinChangesCollector twinChangesCollector) throws ServiceException {
        twinClassFieldService.loadTwinClass(value.getTwinClassField());
        if (!value.getTwinClassField().getTwinClass().getPermissionSchemaSpace()) {
            return;
        }
        UUID userFilterId = userFilterUUID.extract(properties); //todo not implemented yet
        ApiUser apiUser = authService.getApiUser();
        UUID roleId = spaceRoleId.extract(properties);
        SpaceRoleEntity spaceRole = spaceRoleService.findEntitySafe(roleId);
        boolean userProvided = value.isUserProvided() && !value.isSystemInitialized();
        if (userProvided) {
            spaceRoleUserService.checkMemberManageAllowed(twin, spaceRole, false);
        }

        SpaceRoleUserService.SpaceRoleUserChanges spaceRoleUserChanges = spaceRoleUserService
                .calculateSpaceRoleUserChanges(twin.getId(), roleId, value.getItems().stream().map(UserEntity::getId).toList());

        if (CollectionUtils.isNotEmpty(spaceRoleUserChanges.getAddUsers())) {
            if (userProvided) {
                spaceRoleUserService.checkUsersAssignable(spaceRole, spaceRoleUserChanges.getAddUsers());
            }
            List<UUID> invalidUsers = userService.getUsersOutOfDomainAndBusinessAccount(spaceRoleUserChanges.getAddUsers(), apiUser.getBusinessAccountId(), apiUser.getDomainId());
            if (CollectionUtils.isNotEmpty(invalidUsers)) {
                throw new ServiceException(ErrorCodeTwins.USER_UNKNOWN, "Users[" + StringUtils.join(invalidUsers, ",") + "] can not be added because they are out of current BA or Domain");
            }
            List<SpaceRoleUserEntity> listToAdd = new ArrayList<>();
            for (UUID userId : spaceRoleUserChanges.getAddUsers()) {
                listToAdd.add(new SpaceRoleUserEntity()
                        .setSpaceRoleId(roleId)
                        .setUserId(userId)
                        .setTwinId(twin.getId())
                        .setCreatedByUserId(apiUser.getUserId())
                );
            }
            twinChangesCollector.addAll(listToAdd);
            if (twinChangesCollector.isHistoryCollectorEnabled())
                twinChangesCollector.getHistoryCollector(twin).add(historyService.spaceRoleUserAdd(twin, value.getTwinClassField(), roleId, listToAdd.stream().map(SpaceRoleUserEntity::getUserId).toList()));
        }
        if (CollectionUtils.isNotEmpty(spaceRoleUserChanges.getDeleteUsers())) {
            List<SpaceRoleUserEntity> userForDelete = spaceRoleUserService.findAllByTwinIdAndRoleIdAndUserIds(twin.getId(), roleId, spaceRoleUserChanges.getDeleteUsers());
            twinChangesCollector.deleteAll(userForDelete);
            if (twinChangesCollector.isHistoryCollectorEnabled())
                twinChangesCollector.getHistoryCollector(twin).add(historyService.spaceRoleUserDelete(value.getTwinClassField(), roleId, userForDelete.stream().map(SpaceRoleUserEntity::getUserId).toList()));
        }
    }

    @Override
    public FieldDescriptorUser getFieldDescriptor(TwinClassFieldEntity twinClassFieldEntity, Properties properties) throws ServiceException {
        UUID roleId = spaceRoleId.extract(properties);
        SpaceRoleEntity spaceRole = spaceRoleService.findEntitySafe(roleId);
        FieldDescriptorUser fieldDescriptorUser = new FieldDescriptorUser()
                .multiple(true);
        if (spaceRole.getUserSearchId() != null) {
            UUID userSearchId = spaceRole.getUserSearchId();
            long listSize = userSearchConfigService.countConfigured(userSearchId, Collections.emptyMap(), null);
            if (listSize > getLongListThreshold(properties)) {
                fieldDescriptorUser.userFilterId(userSearchId);
            } else {
                fieldDescriptorUser.validUsers(userSearchConfigService.findConfigured(
                        userSearchId, Collections.emptyMap(), null, SimplePagination.ALL).getList());
            }
            return fieldDescriptorUser;
        }
        UUID userFilterId = userFilterUUID.extract(properties);
        int listSize = userFilterService.countFilterResult(userFilterId);
        if (listSize > getLongListThreshold(properties))
            fieldDescriptorUser.userFilterId(userFilterId);
        else {
            fieldDescriptorUser.validUsers(userFilterService.findUsers(userFilterId));
        }
        return fieldDescriptorUser;
    }

    @Override
    protected FieldValueUser deserializeValue(Properties properties, TwinField twinField) throws ServiceException {
        TwinEntity twinEntity = twinField.getTwin();
        UUID roleId = spaceRoleId.extract(properties);
        List<SpaceRoleUserEntity> spaceRoleUserEntityList = twinEntity.getTwinFieldSpaceUserKit().getGrouped(roleId);
        FieldValueUser ret = new FieldValueUser(twinField.getTwinClassField());
        if (spaceRoleUserEntityList != null) {
            spaceRoleUserService.loadUser(spaceRoleUserEntityList);
            ret.setItems(spaceRoleUserEntityList.stream().map(SpaceRoleUserEntity::getUser).toList());
        }
        return ret;
    }

    @Override
    public int getLongListThreshold(Properties properties) {
        return longListThreshold.extract(properties);
    }

    @Override
    public Specification<TwinEntity> searchBy(TwinFieldValueSearchSpaceRoleUser search) {
        return TwinSpecification.checkSpaceRoleUser(search);
    }
}
