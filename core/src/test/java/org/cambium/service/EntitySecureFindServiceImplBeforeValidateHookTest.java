package org.cambium.service;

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
 * Contract of the batch pre-validation hook {@link EntitySecureFindService#beforeValidateEntities} on the read
 * path (TWINS-836 review): {@link EntitySecureFindServiceImpl#findEntities} calls it ONCE for the whole loaded
 * batch, before the per-entity read-check / validation loop, so a dependent entity (e.g. a @Transient leg that
 * used to be fetched EAGER) can be resolved with a single bulk load instead of one query per entity (N+1).
 * <p>
 * The hook must stay invisible for every caller that skips the per-entity checks: no hook when the read check
 * mode is {@code none}, when the validation mode is {@code none}, or when nothing was loaded.
 */
class EntitySecureFindServiceImplBeforeValidateHookTest {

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

            assertEquals(List.of("hook:3:afterRead"), service.events.subList(0, 1));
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
        void readPermissionCheckNone_skipsHookAndValidation() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity b = inDb(new TestEntity(UUID.randomUUID()));

            service.findEntities(List.of(a.getId(), b.getId()),
                    ListFindMode.ifMissedThrows, ReadPermissionCheckMode.none, EntityValidateMode.afterRead);

            // the per-entity loop skips everything in this mode — the hook must not become the only query left
            assertTrue(service.events.isEmpty());
        }

        @Test
        void validateModeNone_skipsHook_keepsReadChecks() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity b = inDb(new TestEntity(UUID.randomUUID()));

            service.findEntities(List.of(a.getId(), b.getId()),
                    ListFindMode.ifMissedThrows, ReadPermissionCheckMode.ifDeniedThrows, EntityValidateMode.none);

            assertEquals(2, service.events.size());
            assertTrue(service.events.stream().allMatch(e -> e.startsWith("readCheck:")), service.events.toString());
        }

        @Test
        void missedIdsIgnored_hookGetsOnlyLoadedEntities() throws Exception {
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity c = inDb(new TestEntity(UUID.randomUUID()));

            Kit<TestEntity, UUID> kit = service.findEntities(List.of(a.getId(), UUID.randomUUID(), c.getId()),
                    ListFindMode.ifMissedIgnore, ReadPermissionCheckMode.ifDeniedThrows, EntityValidateMode.afterRead);

            assertEquals("hook:2:afterRead", service.events.get(0));
            assertEquals(2, kit.size());
        }

        @Test
        void nothingLoaded_noHook() throws Exception {
            Kit<TestEntity, UUID> kit = service.findEntities(List.of(UUID.randomUUID()),
                    ListFindMode.ifMissedIgnore, ReadPermissionCheckMode.ifDeniedThrows, EntityValidateMode.afterRead);

            assertTrue(service.events.isEmpty());
            assertTrue(kit.isEmpty());
        }

        @Test
        void singleEntityFind_noBatchHook() throws Exception {
            // the single-id path (findEntity → checkResult) has no batch to preload for
            TestEntity a = inDb(new TestEntity(UUID.randomUUID()));
            when(repository.findById(a.getId())).thenReturn(Optional.of(a));

            service.findEntitySafe(a.getId());

            assertTrue(service.events.stream().noneMatch(e -> e.startsWith("hook:")), service.events.toString());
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
            assertEquals(List.of("hook:1:afterRead", "readCheck:" + b.getId(), "validate:" + b.getId() + ":afterRead"), service.events);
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

    static class RecordingService extends EntitySecureFindServiceImpl<TestEntity> {
        final List<String> events = new ArrayList<>();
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
            return false;
        }

        @Override
        public boolean validateEntity(TestEntity entity, EntityValidateMode entityValidateMode) {
            events.add("validate:" + entity.getId() + ":" + entityValidateMode);
            return true;
        }

        @Override
        public void beforeValidateEntities(Collection<TestEntity> entities, EntityValidateMode entityValidateMode) {
            events.add("hook:" + entities.size() + ":" + entityValidateMode);
        }
    }
}
