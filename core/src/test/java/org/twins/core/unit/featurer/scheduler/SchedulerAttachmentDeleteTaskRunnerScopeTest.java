package org.twins.core.featurer.scheduler;

import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySmartService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.ScopeNotActiveException;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.web.context.request.RequestScope;
import org.twins.core.dao.attachment.AttachmentDeleteTaskEntity;
import org.twins.core.dao.attachment.AttachmentDeleteTaskRepository;
import org.twins.core.dao.resource.StorageEntity;
import org.twins.core.dao.resource.StorageRepository;
import org.twins.core.domain.ApiUser;
import org.twins.core.service.attachment.AttachmentDeleteTaskService;
import org.twins.core.service.attachment.AttachmentService;
import org.twins.core.service.auth.ApiUserResolverService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.storage.StorageService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Regression test for the scheduler claim hook (TWINS-836 review): {@code afterCollect} runs on a scheduler
 * thread — no request scope, no thread-local ApiUser — so the SECURE batch storage load fails there for a
 * storage bound to a domain. {@code AuthService.getApiUser()} hands out the request-scoped {@link ApiUser}
 * proxy, any call on it throws {@link ScopeNotActiveException}; that is not a {@code ServiceException}, so
 * the hook's catch clause cannot intercept it and the whole claim is rolled back (tasks stay NEED_START
 * forever). The runner must therefore use the unsafe batch load.
 * <p>
 * Uses a real Spring context with a registered {@code request} scope, the real {@link AuthService},
 * {@link ApiUser}, {@link EntitySmartService} and {@link StorageService}; only repositories / remote
 * collaborators are mocked. A mocked {@code StorageService} (as in
 * {@code SchedulerAttachmentDeleteTaskRunnerTest}) cannot see this class of bug.
 * <p>
 * The failing case is data-dependent: the read check short-circuits for a storage without a domain, so only a
 * domain-bound storage (one created through the storage API) exercises the request-scoped proxy here.
 */
class SchedulerAttachmentDeleteTaskRunnerScopeTest {

    private AnnotationConfigApplicationContext context;
    private StorageRepository storageRepository;

    @BeforeEach
    void setUp() {
        context = new AnnotationConfigApplicationContext();
        // what a servlet web context registers for @RequestScope beans — enough to get the real scoped proxy
        context.getBeanFactory().registerScope("request", new RequestScope());
        storageRepository = mock(StorageRepository.class);
        context.getBeanFactory().registerSingleton("storageRepository", storageRepository);
        context.getBeanFactory().registerSingleton("featurerService", mock(FeaturerService.class));
        context.getBeanFactory().registerSingleton("cacheManager", mock(CacheManager.class));
        context.getBeanFactory().registerSingleton("twinClassFieldService", mock(TwinClassFieldService.class));
        context.getBeanFactory().registerSingleton("attachmentService", mock(AttachmentService.class));
        context.getBeanFactory().registerSingleton("apiUserResolverService", mock(ApiUserResolverService.class));
        context.register(ApiUser.class, AuthService.class, EntitySmartService.class, StorageService.class);
        context.refresh();
    }

    @AfterEach
    void tearDown() {
        context.close();
    }

    @Test
    void afterCollect_onSchedulerThread_fillsStoragesWithoutRequestScope() {
        StorageEntity domainStorage = storage(UUID.randomUUID(), UUID.randomUUID());
        StorageEntity systemStorage = storage(UUID.randomUUID(), null);
        when(storageRepository.findAllById(anyCollection())).thenReturn(List.of(domainStorage, systemStorage));
        AttachmentDeleteTaskEntity domainTask = task(domainStorage.getId());
        AttachmentDeleteTaskEntity systemTask = task(systemStorage.getId());

        // plain test thread = scheduler thread: no request attributes, no thread-local ApiUser
        newRunner().afterCollect(List.of(domainTask, systemTask));

        assertSame(domainStorage, domainTask.getStorage());
        assertSame(systemStorage, systemTask.getStorage());
    }

    @Test
    void secureBatchLoad_onSchedulerThread_throwsScopeNotActive_forDomainBoundStorage() {
        StorageEntity domainStorage = storage(UUID.randomUUID(), UUID.randomUUID());
        when(storageRepository.findAllById(anyCollection())).thenReturn(List.of(domainStorage));

        // proves the context reproduces production behaviour (so the test above is a meaningful guard):
        // the exception is NOT a ServiceException — a "catch (ServiceException)" fallback would not see it
        assertThrows(ScopeNotActiveException.class,
                () -> newService().loadStorage(List.of(task(domainStorage.getId()))));
    }

    @Test
    void secureBatchLoad_onSchedulerThread_passes_forSystemStorage() {
        StorageEntity systemStorage = storage(UUID.randomUUID(), null);
        when(storageRepository.findAllById(anyCollection())).thenReturn(List.of(systemStorage));

        // the read check short-circuits for a storage without a domain — that is why the bug does not show
        // on an environment where every storage is a system one, and why the tests above need a domain
        assertDoesNotThrow(() -> newService().loadStorage(List.of(task(systemStorage.getId()))));
    }

    private AttachmentDeleteTaskService newService() {
        return new AttachmentDeleteTaskService(mock(AttachmentDeleteTaskRepository.class), context.getBean(StorageService.class));
    }

    private SchedulerAttachmentDeleteTaskRunner newRunner() {
        return new SchedulerAttachmentDeleteTaskRunner(Runnable::run, mock(AttachmentDeleteTaskRepository.class), newService());
    }

    private static AttachmentDeleteTaskEntity task(UUID storageId) {
        AttachmentDeleteTaskEntity task = new AttachmentDeleteTaskEntity();
        task.setId(UUID.randomUUID());
        task.setStorageId(storageId);
        return task;
    }

    private static StorageEntity storage(UUID id, UUID domainId) {
        StorageEntity storage = new StorageEntity();
        storage.setId(id);
        storage.setDomainId(domainId);
        storage.setStoragerFeaturerId(5001);
        return storage;
    }
}
