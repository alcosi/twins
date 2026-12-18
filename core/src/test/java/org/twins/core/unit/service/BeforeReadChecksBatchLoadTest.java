package org.twins.core.unit.service;

import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGroupedObj;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.cambium.service.EntitySmartService.EntityValidateMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Consumers of the bulk read hook {@link EntitySecureFindServiceImpl#beforeReadChecks} (TWINS-836 review):
 * {@link PermissionService} and {@link SpaceRoleService} resolve a @Transient leg that used to be fetched EAGER
 * by its @ManyToOne. Their per-entity {@code validateEntity(afterRead)} / {@code isEntityReadDenied} would
 * issue one query per entity (N+1); the {@code beforeReadChecks} overrides must resolve the whole batch with
 * ONE bulk {@code load} — and must never run on the unsafe path: the base class does not call the hook in the
 * {@code none} mode (schedulers run without an ApiUser: a secure load there fails).
 * <p>
 * The services are built by hand with mocked collaborators (no Spring context); the real {@link EntitySmartService}
 * and the real base-class read path are used, so the tests exercise the actual {@code findEntities} flow.
 */
class BeforeReadChecksBatchLoadTest {

    private static final int N = 7;

    /**
     * One call of the target service's base {@code load}: how many rows it got and how many of them were still
     * unresolved. Only a call with unresolved rows reaches a query in production — the real base {@code load}
     * returns before any SQL when the reference is already set.
     */
    record LoadCall(int rows, int unresolved) {
        boolean queries() {
            return unresolved > 0;
        }
    }

    @Nested
    class PermissionServiceBatchLoad {

        private final PermissionRepository permissionRepository = mock(PermissionRepository.class);
        private final PermissionGroupService permissionGroupService = mock(PermissionGroupService.class);
        private final EntitySmartService entitySmartService = new EntitySmartService();
        private final Map<UUID, PermissionGroupEntity> groups = new HashMap<>();
        private final List<PermissionEntity> permissions = new ArrayList<>();
        private final List<LoadCall> groupLoads = new ArrayList<>();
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
                groupLoads.add(new LoadCall(src.size(), (int) src.stream().filter(p -> p.getPermissionGroup() == null).count()));
                for (PermissionEntity permission : src)
                    setter.accept(permission, groups.get(permission.getPermissionGroupId()));
                return null;
            }).when(permissionGroupService).load(anyCollection(), any(), any(), any());
            when(permissionGroupService.validateEntity(any(), any())).thenReturn(true);
        }

        @Test
        void findPermissionsForUser_resolvesGroupsWithOneBulkQuery() throws Exception {
            KitGroupedObj<PermissionEntity, UUID, UUID, PermissionGroupEntity> ret = service.findPermissionsForUser(userWithAllPermissions());

            assertEquals(N, ret.size());
            assertTrue(permissions.stream().allMatch(p -> p.getPermissionGroup() != null), "every permission must get its group");
            // one load for the whole batch = 1 + 1 queries. Without the hook validateEntity(afterRead) falls back
            // to the lazy load per entity: N calls of one unresolved row = 1 + N queries
            assertEquals(List.of(new LoadCall(N, N)), groupLoads);
        }

        @Test
        void batchIsResolvedBeforeThePerEntityValidation() throws Exception {
            service.findPermissionsForUser(userWithAllPermissions());

            // every per-entity validation finds the group already loaded and checks the resolved instance
            verify(permissionGroupService, times(N)).validateEntity(argThat(groups::containsValue), eq(EntityValidateMode.afterRead));
        }

        @Test
        void singleEntityRead_hasNoBatchHook_resolvesTheGroupLazily() throws Exception {
            PermissionEntity permission = permissions.get(0);
            when(permissionRepository.findById(permission.getId())).thenReturn(Optional.of(permission));

            assertSame(permission, service.findEntitySafe(permission.getId()));

            // the lazy per-entity load stays as the fallback for the non-batch paths
            assertEquals(List.of(new LoadCall(1, 1)), groupLoads);
        }

        @Test
        void loadUnsafe_noGroupLoad() throws Exception {
            List<Ref<PermissionEntity>> refs = permissions.stream().map(p -> new Ref<PermissionEntity>(p.getId())).toList();

            service.loadUnsafe(refs, ref -> ref.id, ref -> ref.entity, (ref, entity) -> ref.entity = entity);

            // findEntitiesUnsafe runs in the none mode: the hook is not called, no secure group load there
            verifyNoInteractions(permissionGroupService);
            assertTrue(refs.stream().allMatch(ref -> ref.entity != null && ref.entity.getPermissionGroup() == null));
        }

        private UserEntity userWithAllPermissions() {
            return new UserEntity().setId(UUID.randomUUID())
                    .setPermissions(new HashSet<>(permissions.stream().map(PermissionEntity::getId).toList()));
        }
    }

    @Nested
    class SpaceRoleServiceBatchLoad {

        private final SpaceRoleRepository spaceRoleRepository = mock(SpaceRoleRepository.class);
        private final TwinClassService twinClassService = mock(TwinClassService.class);
        private final EntitySmartService entitySmartService = new EntitySmartService();
        private final Map<UUID, TwinClassEntity> twinClasses = new HashMap<>();
        private final List<SpaceRoleEntity> spaceRoles = new ArrayList<>();
        private final List<LoadCall> classLoads = new ArrayList<>();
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
                classLoads.add(new LoadCall(src.size(), (int) src.stream().filter(r -> r.getTwinClass() == null).count()));
                for (SpaceRoleEntity spaceRole : src)
                    setter.accept(spaceRole, twinClasses.get(spaceRole.getTwinClassId()));
                return null;
            }).when(twinClassService).load(anyCollection(), any(), any(), any());
        }

        @Test
        void findEntitiesSafe_resolvesTwinClassWithOneBulkQuery() throws Exception {
            Kit<SpaceRoleEntity, UUID> kit = service.findEntitiesSafe(spaceRoles.stream().map(SpaceRoleEntity::getId).toList());

            assertEquals(N, kit.size());
            assertTrue(spaceRoles.stream().allMatch(r -> r.getTwinClass() != null), "every space role must get its twin class");
            // isEntityReadDenied asks for the class of EVERY entity. Exactly one load may carry unresolved rows
            // (= one SQL); the per-entity re-checks find the class already loaded — no query for those.
            // Without the hook every re-check carries one unresolved row: N queries
            assertEquals(List.of(new LoadCall(N, N)), classLoads.stream().filter(LoadCall::queries).toList());
            assertEquals(N + 1, classLoads.size()); // the batch + one already-resolved re-check per entity
        }

        @Test
        void loadUnsafe_noTwinClassLoad() throws Exception {
            List<Ref<SpaceRoleEntity>> refs = spaceRoles.stream().map(r -> new Ref<SpaceRoleEntity>(r.getId())).toList();

            service.loadUnsafe(refs, ref -> ref.id, ref -> ref.entity, (ref, entity) -> ref.entity = entity);

            // findEntitiesUnsafe runs in the none mode: the hook is not called, no secure class load there
            verifyNoInteractions(twinClassService);
            assertTrue(refs.stream().allMatch(ref -> ref.entity != null && ref.entity.getTwinClass() == null));
        }
    }

    // ===== helpers =====

    /** A row holding a raw FK to an entity plus the resolved reference (the SpecOnly shape). */
    private static class Ref<E> {
        final UUID id;
        E entity;

        Ref(UUID id) {
            this.id = id;
        }
    }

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
