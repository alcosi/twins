package org.twins.core.unit.service.space;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.space.SpaceRoleEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.search.UserSearch;
import org.twins.core.enums.action.TwinAction;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.space.SpaceRoleUserService;
import org.twins.core.service.twin.TwinActionService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.core.service.user.UserSearchConfigService;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SpaceRoleUserServiceMemberManageTest extends BaseUnitTest {

    @Mock private TwinActionService twinActionService;
    @Mock private PermissionService permissionService;
    @Mock private TwinClassFieldService twinClassFieldService;
    @Mock private TwinService twinService;
    @Mock private UserSearchConfigService userSearchConfigService;

    @InjectMocks
    private SpaceRoleUserService spaceRoleUserService;

    private TwinEntity twin;
    private TwinClassEntity twinClass;
    private SpaceRoleEntity role;

    @BeforeEach
    void setUp() {
        twinClass = new TwinClassEntity().setId(UUID.randomUUID());
        twin = new TwinEntity().setId(UUID.randomUUID()).setTwinClass(twinClass).setTwinClassId(twinClass.getId());
        role = new SpaceRoleEntity().setId(UUID.randomUUID());
    }

    @Test
    void checkMemberManageAllowed_withoutRolePermission_onlyChecksTwinAction() throws ServiceException {
        spaceRoleUserService.checkMemberManageAllowed(twin, role, false);

        verify(twinActionService).checkAllowed(twin, TwinAction.SPACE_ROLE_MEMBER_MANAGE);
        verify(permissionService, never()).hasPermission(any(TwinEntity.class), any());
    }

    @Test
    void checkMemberManageAllowed_missingRolePermission_isDenied() throws ServiceException {
        UUID permissionId = UUID.randomUUID();
        role.setEditPermissionId(permissionId);
        when(permissionService.hasPermission(twin, permissionId)).thenReturn(false);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> spaceRoleUserService.checkMemberManageAllowed(twin, role, false));
        assertEquals(ErrorCodeTwins.SPACE_ROLE_MEMBER_MANAGE_DENIED.getCode(), ex.getErrorCode());
    }

    @Test
    void checkMemberManageAllowed_extraFieldRestriction_requiresMatchingFieldEditable() throws ServiceException {
        UUID fieldId = UUID.randomUUID();
        TwinClassFieldEntity field = new TwinClassFieldEntity()
                .setId(fieldId)
                .setFieldTyperFeaturerId(FeaturerTwins.ID_1332)
                .setFieldTyperParams(new HashMap<>(java.util.Map.of("spaceRoleId", role.getId().toString())));
        twinClass.setTwinClassFieldKit(new Kit<>(List.of(field), TwinClassFieldEntity::getId));
        doThrow(new ServiceException(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE, "field locked"))
                .when(twinService).checkFieldEditable(twin, field);

        assertThrows(ServiceException.class, () -> spaceRoleUserService.checkMemberManageAllowed(twin, role, true));
        verify(twinClassFieldService).loadTwinClassFields(twinClass);
    }

    @Test
    void checkUsersAssignable_allUsersMatchSearch() throws ServiceException {
        UUID searchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        role.setUserSearchId(searchId);
        when(userSearchConfigService.countConfigured(eq(searchId), eq(Collections.emptyMap()), any(UserSearch.class)))
                .thenReturn(1L);

        assertDoesNotThrow(() -> spaceRoleUserService.checkUsersAssignable(role, Set.of(userId)));
    }

    @Test
    void checkUsersAssignable_userOutsideSearch_isRejected() throws ServiceException {
        UUID searchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        role.setUserSearchId(searchId);
        when(userSearchConfigService.countConfigured(eq(searchId), eq(Collections.emptyMap()), any(UserSearch.class)))
                .thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> spaceRoleUserService.checkUsersAssignable(role, Set.of(userId)));
        assertEquals(ErrorCodeTwins.SPACE_ROLE_USER_NOT_ASSIGNABLE.getCode(), ex.getErrorCode());
    }
}
