package org.cambium.service;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.service.EntitySecureFindServiceImpl.LoadedField;
import org.cambium.service.EntitySmartService.EntityValidateMode;
import org.cambium.service.EntitySmartService.ReadPermissionCheckMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.CrudRepository;

import java.util.*;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/**
 * Contract of the multi-field base loaders — {@code load(src, LoadedField...)} and its unsafe twin
 * {@code loadUnsafe(src, LoadedField...)} (the pair behind e.g. {@code DomainService.loadIconResources}).
 * Both resolve every field of every source with ONE bulk read and reuse the references already set; the
 * unsafe twin skips the read-permission check and the validation ({@code none} mode: no hook either), the
 * secure one keeps them. A dangling FK throws in both.
 */
class EntitySecureFindServiceImplLoadFieldsTest {

    private static final LoadedField<Ref, TestEntity> OWNER =
            new LoadedField<>(ref -> ref.ownerId, ref -> ref.owner, (ref, owner) -> ref.owner = owner);
    private static final LoadedField<Ref, TestEntity> PARENT =
            new LoadedField<>(ref -> ref.parentId, ref -> ref.parent, (ref, parent) -> ref.parent = parent);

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
    class Unsafe {

        @Test
        void everyFieldOfEverySourceResolved_withOneRead_noChecks() throws Exception {
            TestEntity owner = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity parent = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity other = inDb(new TestEntity(UUID.randomUUID()));
            Ref both = new Ref(owner.getId(), parent.getId());
            Ref ownerOnly = new Ref(other.getId(), null);
            Ref parentOnly = new Ref(null, owner.getId()); // same target as `both` — one read for all

            service.loadUnsafe(List.of(both, ownerOnly, parentOnly), OWNER, PARENT);

            assertSame(owner, both.owner);
            assertSame(parent, both.parent);
            assertSame(other, ownerOnly.owner);
            assertNull(ownerOnly.parent);
            assertNull(parentOnly.owner);
            assertSame(owner, parentOnly.parent);
            verify(repository, times(1)).findAllById(argThat(ids -> {
                Set<UUID> requested = new HashSet<>();
                ids.forEach(requested::add);
                return requested.equals(Set.of(owner.getId(), parent.getId(), other.getId()));
            }));
            assertTrue(service.events.isEmpty(), service.events.toString());
        }

        @Test
        void sharedTarget_sameInstanceInEverySource() throws Exception {
            TestEntity owner = inDb(new TestEntity(UUID.randomUUID()));
            Ref first = new Ref(owner.getId(), null);
            Ref second = new Ref(owner.getId(), null);

            service.loadUnsafe(List.of(first, second), OWNER);

            assertSame(owner, first.owner);
            assertSame(first.owner, second.owner);
        }

        @Test
        void alreadyLoadedField_isLeftUntouched_otherSourcesStillResolved() throws Exception {
            TestEntity fromDb = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity parent = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity preset = new TestEntity(fromDb.getId()); // another instance of the same row (earlier load)
            Ref loaded = new Ref(fromDb.getId(), parent.getId());
            Ref pending = new Ref(fromDb.getId(), null);
            loaded.owner = preset;

            service.loadUnsafe(List.of(loaded, pending), OWNER, PARENT);

            // a set field is never overwritten; a null field with the same id is still resolved from the read
            assertSame(preset, loaded.owner);
            assertSame(parent, loaded.parent);
            assertSame(fromDb, pending.owner);
            verify(repository, times(1)).findAllById(argThat(ids -> {
                Set<UUID> requested = new HashSet<>();
                ids.forEach(requested::add);
                return requested.equals(Set.of(fromDb.getId(), parent.getId()));
            }));
        }

        @Test
        void nothingToLoad_noRead() throws Exception {
            Ref empty = new Ref(null, null);
            Ref preset = new Ref(UUID.randomUUID(), null);
            preset.owner = new TestEntity(preset.ownerId);

            service.loadUnsafe(List.of(empty, preset), OWNER, PARENT);
            service.loadUnsafe(List.of(), OWNER, PARENT);
            service.loadUnsafe(null, OWNER, PARENT);

            assertNull(empty.owner);
            assertNull(empty.parent);
            assertNotNull(preset.owner);
            verify(repository, never()).findAllById(anyCollection());
        }

        @Test
        void danglingFk_stillThrows() {
            TestEntity owner = inDb(new TestEntity(UUID.randomUUID()));
            Ref ref = new Ref(owner.getId(), UUID.randomUUID());

            // ifMissedThrows is kept on the unsafe path: a broken reference is not silently swallowed
            assertThrows(ServiceException.class, () -> service.loadUnsafe(List.of(ref), OWNER, PARENT));
        }

        @Test
        void deniedEntity_isNotChecked() throws Exception {
            TestEntity owner = inDb(new TestEntity(UUID.randomUUID()));
            service.denied.add(owner.getId());
            Ref ref = new Ref(owner.getId(), null);

            service.loadUnsafe(List.of(ref), OWNER);

            assertSame(owner, ref.owner);
            assertTrue(service.events.isEmpty(), service.events.toString());
        }
    }

    @Nested
    class Secure {

        @Test
        void everyFieldResolved_withOneRead_hookReadCheckAndValidationKept() throws Exception {
            TestEntity owner = inDb(new TestEntity(UUID.randomUUID()));
            TestEntity parent = inDb(new TestEntity(UUID.randomUUID()));
            Ref ref = new Ref(owner.getId(), parent.getId());

            service.load(List.of(ref), OWNER, PARENT);

            assertSame(owner, ref.owner);
            assertSame(parent, ref.parent);
            verify(repository, times(1)).findAllById(anyCollection());
            // same batch contract as the four-argument load: the hook sees both targets once, then per-entity checks
            assertEquals(List.of("hook:2:" + ReadPermissionCheckMode.ifDeniedThrows), service.events.subList(0, 1));
            List<String> perEntity = new ArrayList<>(service.events.subList(1, service.events.size()));
            perEntity.sort(Comparator.naturalOrder());
            List<String> expected = new ArrayList<>(List.of(
                    "readCheck:" + owner.getId(), "readCheck:" + parent.getId(),
                    "validate:" + owner.getId() + ":" + EntityValidateMode.afterRead,
                    "validate:" + parent.getId() + ":" + EntityValidateMode.afterRead));
            expected.sort(Comparator.naturalOrder());
            assertEquals(expected, perEntity);
        }

        @Test
        void deniedEntity_throws() {
            TestEntity owner = inDb(new TestEntity(UUID.randomUUID()));
            service.denied.add(owner.getId());
            Ref ref = new Ref(owner.getId(), null);

            assertThrows(ServiceException.class, () -> service.load(List.of(ref), OWNER));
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

    /** A row holding two raw FKs to {@link TestEntity} plus the resolved references (the SpecOnly shape). */
    static class Ref {
        final UUID ownerId;
        final UUID parentId;
        TestEntity owner;
        TestEntity parent;

        Ref(UUID ownerId, UUID parentId) {
            this.ownerId = ownerId;
            this.parentId = parentId;
        }
    }

    static class RecordingService extends EntitySecureFindServiceImpl<TestEntity> {
        final List<String> events = new ArrayList<>();
        final Set<UUID> denied = new HashSet<>();
        CrudRepository<TestEntity, UUID> repository;

        @Override
        public CrudRepository<TestEntity, UUID> entityRepository() {
            return repository;
        }

        @Override
        public Function<TestEntity, UUID> entityGetIdFunction() {
            return TestEntity::getId;
        }

        @Override
        public boolean isEntityReadDenied(TestEntity entity, ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
            events.add("readCheck:" + entity.getId());
            if (denied.contains(entity.getId())) {
                // as the real checkDomainAccessDenied does: throws in the ifDeniedThrows mode
                EntitySmartService.entityReadDenied(readPermissionCheckMode, "entity[" + entity.getId() + "] is denied");
                return true;
            }
            return false;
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
