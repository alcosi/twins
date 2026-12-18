package org.twins.core.unit.service;

import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGroupedObj;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.cambium.service.EntitySmartService.EntityValidateMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.twins.core.dao.permission.PermissionEntity;
import org.twins.core.dao.permission.PermissionGroupEntity;
import org.twins.core.dao.permission.PermissionRepository;
import org.twins.core.dao.space.SpaceRoleEntity;
import org.twins.core.dao.space.SpaceRoleRepository;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.service.permission.PermissionGroupService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.space.SpaceRoleService;
import org.twins.core.service.twinclass.TwinClassService;

import java.lang.reflect.Constructor;
import java.util.*;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.eq;

/**
 * Consumers of the batch pre-validation hook (TWINS-836 review): {@link PermissionService} and
 * {@link SpaceRoleService} resolve a @Transient leg that used to be fetched EAGER by its @ManyToOne. Their
 * per-entity {@code isEntityReadDenied} / {@code validateEntity(afterRead)} would issue one query per entity
 * (N+1); the {@code beforeValidateEntities} overrides must resolve it with ONE bulk {@code load} per batch.
 * <p>
 * The services are built by hand with mocked collaborators (no Spring context); the real {@link EntitySmartService}
 * and the real base-class read path are used, so the tests exercise the actual {@code findEntities} flow.
 */
class BeforeValidateBatchLoadTest {

    private static final int N = 7;

    @Nested
    class PermissionServiceBatchLoad {

        private final PermissionRepository permissionRepository = mock(PermissionRepository.class);
        private final PermissionGroupService permissionGroupService = mock(PermissionGroupService.class);
        private final EntitySmartService entitySmartService = new EntitySmartService();
        private final Map<UUID, PermissionGroupEntity> groups = new HashMap<>();
        private final List<PermissionEntity> permissions = new ArrayList<>();
        private PermissionService service;

        @BeforeEach
        void setUp() throws Exception {
            service = newWithMocks(PermissionService.class, deps(
                    EntitySmartService.class, entitySmartService,
                    PermissionRepository.class, permissionRepository,
                    PermissionGroupService.class, permissionGroupService));
            // the service declares its own entitySmartService field; the base-class read path uses the base one
            ((EntitySecureFindServiceImpl<PermissionEntity>) service).entitySmartService = entitySmartService;

            for (int i = 0; i < 3; i++) {
                PermissionGroupEntity group = new PermissionGroupEntity().setId(UUID.randomUUID()).setDomainId(UUID.randomUUID());
                groups.put(group.getId(), group);
            }
            List<PermissionGroupEntity> groupList = new ArrayList<>(groups.values());
            for (int i = 0; i < N; i++) {
                PermissionGroupEntity group = groupList.get(i % groupList.size());
                permissions.add(new PermissionEntity().setId(UUID.randomUUID()).setKey("perm" + i).setPermissionGroupId(group.getId()));
            }
            when(permissionRepository.findAllById(anyCollection())).thenAnswer(invocation -> {
                Collection<UUID> ids = invocation.getArgument(0);
                return permissions.stream().filter(p -> ids.contains(p.getId())).toList();
            });
            doAnswer(invocation -> {
                Collection<PermissionEntity> src = invocation.getArgument(0);
                BiConsumer<PermissionEntity, PermissionGroupEntity> setter = invocation.getArgument(3);
                for (PermissionEntity permission : src)
                    setter.accept(permission, groups.get(permission.getPermissionGroupId()));
                return null;
            }).when(permissionGroupService).load(anyCollection(), any(), any(), any());
            when(permissionGroupService.validateEntity(any(), any())).thenReturn(true);
        }

        @Test
        void findPermissionsForUser_loadsGroupsInOneBulkQuery() throws Exception {
            UserEntity user = new UserEntity().setId(UUID.randomUUID())
                    .setPermissions(new HashSet<>(permissions.stream().map(PermissionEntity::getId).toList()));

            KitGroupedObj<PermissionEntity, UUID, UUID, PermissionGroupEntity> ret = service.findPermissionsForUser(user);

            assertEquals(N, ret.size());
            assertTrue(permissions.stream().allMatch(p -> p.getPermissionGroup() != null), "every permission must get its group");
            // without the batch hook: validateEntity(afterRead) loads the group per entity → N calls of size 1
            verify(permissionGroupService, times(1)).load(anyCollection(), any(), any(), any());
            verify(permissionGroupService, times(1)).load(argThat((Collection<PermissionEntity> c) -> c.size() == N), any(), any(), any());
        }

        @Test
        @SuppressWarnings("unchecked")
        void hook_getsWholeBatchOnce_withAfterReadMode() throws Exception {
            service.findPermissionsForUser(new UserEntity().setId(UUID.randomUUID())
                    .setPermissions(new HashSet<>(permissions.stream().map(PermissionEntity::getId).toList())));

            ArgumentCaptor<Collection<PermissionEntity>> captor = ArgumentCaptor.forClass(Collection.class);
            verify(permissionGroupService).load(captor.capture(), any(), any(), any());
            assertEquals(N, captor.getValue().size());
            verify(permissionGroupService, times(N)).validateEntity(any(), eq(EntityValidateMode.afterRead));
        }

        @Test
        void hook_beforeSave_doesNotPreloadGroups() throws Exception {
            // the save path resolves the group per entity in validateEntity (ownership check stays there)
            service.beforeValidateEntities(permissions, EntityValidateMode.beforeSave);

            verifyNoInteractions(permissionGroupService);
        }
    }

    @Nested
    class SpaceRoleServiceBatchLoad {

        private final SpaceRoleRepository spaceRoleRepository = mock(SpaceRoleRepository.class);
        private final TwinClassService twinClassService = mock(TwinClassService.class);
        private final EntitySmartService entitySmartService = new EntitySmartService();
        private final Map<UUID, TwinClassEntity> twinClasses = new HashMap<>();
        private final List<SpaceRoleEntity> spaceRoles = new ArrayList<>();
        private SpaceRoleService service;

        @BeforeEach
        void setUp() throws Exception {
            service = newWithMocks(SpaceRoleService.class, deps(
                    EntitySmartService.class, entitySmartService,
                    SpaceRoleRepository.class, spaceRoleRepository,
                    TwinClassService.class, twinClassService));
            ((EntitySecureFindServiceImpl<SpaceRoleEntity>) service).entitySmartService = entitySmartService;

            for (int i = 0; i < 3; i++) {
                TwinClassEntity twinClass = new TwinClassEntity().setId(UUID.randomUUID()); // system (domain-less) class
                twinClasses.put(twinClass.getId(), twinClass);
            }
            List<TwinClassEntity> classList = new ArrayList<>(twinClasses.values());
            for (int i = 0; i < N; i++)
                spaceRoles.add(new SpaceRoleEntity().setId(UUID.randomUUID()).setKey("role" + i).setTwinClassId(classList.get(i % classList.size()).getId()));
            when(spaceRoleRepository.findAllById(anyCollection())).thenAnswer(invocation -> {
                Collection<UUID> ids = invocation.getArgument(0);
                return spaceRoles.stream().filter(r -> ids.contains(r.getId())).toList();
            });
            doAnswer(invocation -> {
                Collection<SpaceRoleEntity> src = invocation.getArgument(0);
                BiConsumer<SpaceRoleEntity, TwinClassEntity> setter = invocation.getArgument(3);
                for (SpaceRoleEntity spaceRole : src)
                    setter.accept(spaceRole, twinClasses.get(spaceRole.getTwinClassId()));
                return null;
            }).when(twinClassService).load(anyCollection(), any(), any(), any());
        }

        @Test
        void findEntitiesSafe_resolvesTwinClassWithOneBulkQuery() throws Exception {
            Kit<SpaceRoleEntity, UUID> kit = service.findEntitiesSafe(spaceRoles.stream().map(SpaceRoleEntity::getId).toList());

            assertEquals(N, kit.size());
            // isEntityReadDenied needs the twin class of EVERY entity (domain check) — without the batch hook
            // it would be loaded per entity: N calls of size 1
            verify(twinClassService, times(1)).load(argThat((Collection<SpaceRoleEntity> c) -> c.size() == N), any(), any(), any());
            assertTrue(spaceRoles.stream().allMatch(r -> r.getTwinClass() != null), "every space role must get its twin class");
        }

        @Test
        void hook_runsInEveryMode_readCheckNeedsTheClassRegardlessOfMode() throws Exception {
            service.beforeValidateEntities(spaceRoles, EntityValidateMode.beforeSave);

            verify(twinClassService, times(1)).load(argThat((Collection<SpaceRoleEntity> c) -> c.size() == N), any(), any(), any());
        }
    }

    // ===== helpers =====

    private static Map<Class<?>, Object> deps(Object... typeInstancePairs) {
        Map<Class<?>, Object> ret = new HashMap<>();
        for (int i = 0; i < typeInstancePairs.length; i += 2)
            ret.put((Class<?>) typeInstancePairs[i], typeInstancePairs[i + 1]);
        return ret;
    }

    /**
     * Instantiates the service through its (Lombok-generated) constructor: dependencies listed in
     * {@code realDependencies} are used as-is, every other constructor parameter gets a Mockito mock.
     */
    @SuppressWarnings("unchecked")
    private static <S> S newWithMocks(Class<S> serviceType, Map<Class<?>, Object> realDependencies) throws Exception {
        Constructor<?> constructor = serviceType.getDeclaredConstructors()[0];
        Class<?>[] parameterTypes = constructor.getParameterTypes();
        Object[] args = new Object[parameterTypes.length];
        for (int i = 0; i < parameterTypes.length; i++)
            args[i] = realDependencies.getOrDefault(parameterTypes[i], mock(parameterTypes[i]));
        return (S) constructor.newInstance(args);
    }
}
