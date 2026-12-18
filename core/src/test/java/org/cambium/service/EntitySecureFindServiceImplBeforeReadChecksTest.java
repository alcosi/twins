package org.cambium.service;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.service.EntitySmartService.EntityValidateMode;
import org.cambium.service.EntitySmartService.ListFindMode;
import org.cambium.service.EntitySmartService.ReadPermissionCheckMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.repository.CrudRepository;

import java.lang.reflect.Field;
import java.util.*;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Contract of the bulk read hook {@link EntitySecureFindServiceImpl#beforeReadChecks} (TWINS-969):
 * {@link EntitySecureFindServiceImpl#findEntities} calls it ONCE for the whole loaded batch — right after the
 * batch fetch and BEFORE the per-entity read-permission / validation loop — so everything
 * {@code isEntityReadDenied} / {@code validateEntity(afterRead)} needs from another entity (e.g. a parent that
 * used to be fetched EAGER by its @ManyToOne) is resolved with ONE bulk query instead of one query per entity
 * (N+1). Consumers: {@code AttachmentService}, {@code PermissionService}, {@code SpaceRoleService}.
 * <p>
 * The hook is NOT called for the {@code none} read-check mode — the guard lives in the base class, once, so an
 * override never repeats it: no per-entity check follows in that mode, and {@code findEntitiesUnsafe} (the
 * {@code loadUnsafe} path of schedulers / background jobs that run without an ApiUser) passes exactly that mode —
 * an override's secure bulk load must not run there.
 */
class EntitySecureFindServiceImplBeforeReadChecksTest {

    private final Map<UUID, TestEntity> db = new HashMap<>();
    private CrudRepository<TestEntity, UUID> repository;
    private RecordingService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        repository = mock(CrudRepository.class);
        when(repository.findAllById(anyCollection())).thenAnswer(invocation -> {
            List<TestEntity> ret = new ArrayList<>();
            for (UUID id : (Collection<UUID>) invocation.getArgument(0)) {
                TestEntity entity = db.get(id);
                if (entity != null)
                    ret.add(entity);
            }
            return ret;
        });
        service = new RecordingService();
        service.entitySmartService = new EntitySmartService();
        service.repository = repository;
    }

    @Nested
    class Uncached {

        @Test
        void hookRunsOnceForTheWholeBatch_beforePerEntityChecks() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity b = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity c = inDb(new TestEntity(UUID.randomUUID()));

            Kit<TestEntity, UUID> kit = service.findEntities(List.of(a.getId(), b.getId(), c.getId()),
                    ListFindMode.ifMissedThrows, ReadPermissionCheckMode.ifDeniedThrows, EntityValidateMode.afterRead);

            assertEquals(List.of("hook:3:ifDeniedThrows"), service.events.subList(0, 1));
            List<String> expected = new ArrayList<>(List.of(
                    "readCheck:" + a.getId(), "readCheck:" + b.getId(), "readCheck:" + c.getId(),
                    "validate:" + a.getId() + ":afterRead", "validate:" + b.getId() + ":afterRead", "validate:" + c.getId() + ":afterRead"));
            expected.sort(Comparator.naturalOrder());
            List<String> perEntity = new ArrayList<>(service.events.subList(1, service.events.size()));
            perEntity.sort(Comparator.naturalOrder());
            assertEquals(expected, perEntity);
            assertEquals(3, kit.size());
        }

        @Test
        void hookSeesTheWholeLoadedBatch_beforeDeniedAreRemoved() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity b = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity c = inDb(new TestEntity(UUID.randomUUID()));
            service.denied.add(b.getId());

            Kit<TestEntity, UUID> kit = service.findEntities(List.of(a.getId(), b.getId(), c.getId()),
                    ListFindMode.ifMissedThrows, ReadPermissionCheckMode.ifDeniedLog, EntityValidateMode.afterRead);

            // the hook gets every loaded entity, including the ones the loop below is about to drop
            assertEquals("hook:3:ifDeniedLog", service.events.get(0));
            assertEquals(3, service.events.stream().filter(e -> e.startsWith("readCheck:")).count());
            assertEquals(2, kit.size());
        }

        @Test
        void readPermissionCheckNone_noHook_noPerEntityChecks() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity b = inDb(new TestEntity(UUID.randomUUID()));

            Kit<TestEntity, UUID> kit = service.findEntities(List.of(a.getId(), b.getId()),
                    ListFindMode.ifMissedThrows, ReadPermissionCheckMode.none, EntityValidateMode.afterRead);

            // the base class guards the hook once: nothing to preload for a mode that skips the whole per-entity
            // loop (read checks AND validation) — an override's secure bulk load never sees this mode
            assertEquals(2, kit.size());
            assertTrue(service.events.isEmpty(), service.events.toString());
        }

        @Test
        void validateModeNone_hookRuns_readChecksKept() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity b = inDb(new TestEntity(UUID.randomUUID()));

            service.findEntities(List.of(a.getId(), b.getId()),
                    ListFindMode.ifMissedThrows, ReadPermissionCheckMode.ifDeniedThrows, EntityValidateMode.none);

            assertEquals("hook:2:ifDeniedThrows", service.events.get(0));
            assertEquals(3, service.events.size());
            assertTrue(service.events.containsAll(List.of("readCheck:" + a.getId(), "readCheck:" + b.getId())), service.events.toString());
        }

        @Test
        void missedIdsIgnored_hookGetsOnlyLoadedEntities() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity c = inDb(new TestEntity(UUID.randomUUID()));

            Kit<TestEntity, UUID> kit = service.findEntities(List.of(a.getId(), UUID.randomUUID(), c.getId()),
                    ListFindMode.ifMissedIgnore, ReadPermissionCheckMode.ifDeniedThrows, EntityValidateMode.afterRead);

            assertEquals("hook:2:ifDeniedThrows", service.events.get(0));
            assertEquals(2, kit.size());
        }

        @Test
        void nothingLoaded_hookRunsForAnEmptyBatch() throws Exception {
            Kit<TestEntity, UUID> kit = service.findEntities(List.of(UUID.randomUUID()),
                    ListFindMode.ifMissedIgnore, ReadPermissionCheckMode.ifDeniedThrows, EntityValidateMode.afterRead);

            // an override must tolerate an empty kit (the base load() does: nothing to resolve)
            assertEquals(List.of("hook:0:ifDeniedThrows"), service.events);
            assertTrue(kit.isEmpty());
        }

        @Test
        void missedIdThrows_noHook() {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));

            // a throw-mode batch is all-or-nothing: the hook never sees a partial one
            assertThrows(ServiceException.class, () -> service.findEntities(List.of(a.getId(), UUID.randomUUID()),
                    ListFindMode.ifMissedThrows, ReadPermissionCheckMode.ifDeniedThrows, EntityValidateMode.afterRead));

            assertTrue(service.events.isEmpty());
        }

        @Test
        void singleEntityFind_noBatchHook() throws Exception {
            // the single-id path (findEntity → checkResult) has no batch to preload for
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            when(repository.findById(a.getId())).thenReturn(Optional.of(a));

            service.findEntitySafe(a.getId());

            assertTrue(service.events.stream().noneMatch(e -> e.startsWith("hook:")), service.events.toString());
            // the per-entity checks stay
            assertEquals(List.of("readCheck:" + a.getId(), "validate:" + a.getId() + ":afterRead"), service.events);
        }

        @Test
        void findEntitiesSafe_uncached_hookGetsIfDeniedThrows() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity b = inDb(new TestEntity(UUID.randomUUID()));

            service.findEntitiesSafe(List.of(a.getId(), b.getId()));

            // the safe path never passes none: an override may rely on it for its secure bulk load
            assertEquals("hook:2:ifDeniedThrows", service.events.get(0));
            assertTrue(service.events.contains("validate:" + a.getId() + ":afterRead"));
            assertTrue(service.events.contains("validate:" + b.getId() + ":afterRead"));
        }

        @Test
        void loadUnsafe_noHook_noPerEntityChecks() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity b = inDb(new TestEntity(UUID.randomUUID()));
            Ref refA = new Ref(a.getId());
            Ref refB = new Ref(b.getId());

            service.loadUnsafe(List.of(refA, refB), ref -> ref.parentId, ref -> ref.parent, (ref, parent) -> ref.parent = parent);

            // scheduler / background path: no ApiUser there — the hook is skipped, so no override can issue a
            // secure load (which would fail outside of a request scope)
            assertTrue(service.events.isEmpty(), service.events.toString());
            assertSame(a, refA.parent);
            assertSame(b, refB.parent);
        }
    }

    @Nested
    class Cached {

        private final Map<Object, Object> cacheStore = new HashMap<>();

        @BeforeEach
        @SuppressWarnings("unchecked")
        void setUp() throws Exception {
            Cache cache = mock(Cache.class);
            when(cache.get(any(), eq(TestEntity.class))).thenAnswer(invocation -> (TestEntity) cacheStore.get(invocation.getArgument(0)));
            doAnswer(invocation -> {
                cacheStore.put(invocation.getArgument(0), invocation.getArgument(1));
                return null;
            }).when(cache).put(any(), any());
            CacheManager cacheManager = mock(CacheManager.class);
            when(cacheManager.getCache("TestEntity")).thenReturn(cache);
            Field field = EntitySecureFindServiceImpl.class.getDeclaredField("cacheManager");
            field.setAccessible(true);
            field.set(service, cacheManager);
            service.cacheSupportType = EntitySecureFindServiceImpl.CacheSupportType.GLOBAL;
        }

        @Test
        void hookRunsOnlyForCacheMisses() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity b = inDb(new TestEntity(UUID.randomUUID()));
            cacheStore.put(a.getId(), a); // already cached: served without a lookup and without re-validation

            Kit<TestEntity, UUID> kit = service.findEntitiesSafe(List.of(a.getId(), b.getId()));

            assertEquals(2, kit.size());
            verify(repository, times(1)).findAllById(argThat(ids -> ids.iterator().next().equals(b.getId())));
            assertEquals(List.of("hook:1:ifDeniedThrows", "readCheck:" + b.getId(), "validate:" + b.getId() + ":afterRead"), service.events);
            assertSame(b, cacheStore.get(b.getId()));
        }

        @Test
        void allCached_noDbNoHook() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            cacheStore.put(a.getId(), a);

            Kit<TestEntity, UUID> kit = service.findEntitiesSafe(List.of(a.getId()));

            assertEquals(1, kit.size());
            verify(repository, never()).findAllById(anyCollection());
            assertTrue(service.events.isEmpty());
        }
    }

    private TestEntity inDb(TestEntity entity) {
        db.put(entity.getId(), entity);
        return entity;
    }

    static class TestEntity {
        private final UUID id;

        TestEntity(UUID id) {
            this.id = id;
        }

        public UUID getId() {
            return id;
        }
    }

    /** A row holding a raw FK to a {@link TestEntity} plus the resolved reference (the SpecOnly shape). */
    static class Ref {
        final UUID parentId;
        TestEntity parent;

        Ref(UUID parentId) {
            this.parentId = parentId;
        }
    }

    static class RecordingService extends EntitySecureFindServiceImpl<TestEntity> {
        final List<String> events = new ArrayList<>();
        final Set<UUID> denied = new HashSet<>();
        CrudRepository<TestEntity, UUID> repository;
        CacheSupportType cacheSupportType = CacheSupportType.NONE;

        @Override
        public CrudRepository<TestEntity, UUID> entityRepository() {
            return repository;
        }

        @Override
        public Function<TestEntity, UUID> entityGetIdFunction() {
            return TestEntity::getId;
        }

        @Override
        public CacheSupportType getCacheSupportType() {
            return cacheSupportType;
        }

        @Override
        public boolean isEntityReadDenied(TestEntity entity, ReadPermissionCheckMode readPermissionCheckMode) {
            events.add("readCheck:" + entity.getId());
            return denied.contains(entity.getId());
        }

        @Override
        public boolean validateEntity(TestEntity entity, EntityValidateMode entityValidateMode) {
            events.add("validate:" + entity.getId() + ":" + entityValidateMode);
            return true;
        }

        @Override
        protected void beforeReadChecks(Kit<TestEntity, UUID> entities, ReadPermissionCheckMode permissionCheckMode) {
            events.add("hook:" + entities.size() + ":" + permissionCheckMode);
        }
    }
}
