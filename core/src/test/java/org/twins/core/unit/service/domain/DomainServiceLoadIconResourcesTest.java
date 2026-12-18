package org.twins.core.unit.service.domain;

import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.twins.core.dao.domain.*;
import org.twins.core.dao.resource.ResourceEntity;
import org.twins.core.dao.resource.ResourceRepository;
import org.twins.core.domain.ApiUser;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.auth.IdentityProviderService;
import org.twins.core.service.domain.DomainBusinessAccountService;
import org.twins.core.service.domain.DomainLocaleService;
import org.twins.core.service.domain.DomainService;
import org.twins.core.service.domain.DomainUserService;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.permission.PermissionSchemaService;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.storage.StorageService;
import org.twins.core.service.tier.TierService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclass.TwinClassSchemaService;
import org.twins.core.service.user.UserService;
import org.twins.core.service.usergroup.UserGroupService;

import java.lang.reflect.Field;
import java.util.*;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/**
 * {@link DomainService#loadIconResources(Collection)} has a single consumer — the public domain API
 * ({@code DomainViewPublicRestDTOMapper}: domain search, view by id, view by key). That API is called before
 * any {@code DomainId} header exists and lists domains of all tenants, so the load must not run the resource
 * domain check. Regression test: the real {@link ResourceService} behind it used to load through
 * {@code findEntitiesSafe}, which threw "resource[...] is not allowed in current domain" for the first listed
 * domain with an icon and failed the whole public response (an {@link ApiUser} without a domain resolves
 * {@code getDomainId()} to {@code null}). The target service is real on purpose: a mocked one cannot see the
 * read check.
 */
class DomainServiceLoadIconResourcesTest {

    private final Map<UUID, ResourceEntity> resources = new HashMap<>();
    private AuthService authService;
    private ApiUser apiUser;
    private ResourceRepository resourceRepository;
    private DomainService domainService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws Exception {
        resourceRepository = mock(ResourceRepository.class);
        when(resourceRepository.findAllById(anyCollection())).thenAnswer(invocation -> {
            List<ResourceEntity> ret = new ArrayList<>();
            for (UUID id : (Collection<UUID>) invocation.getArgument(0)) {
                ResourceEntity entity = resources.get(id);
                if (entity != null)
                    ret.add(entity);
            }
            return ret;
        });
        apiUser = mock(ApiUser.class); // anonymous public request: no DomainId header → no domain
        authService = mock(AuthService.class);
        when(authService.getApiUser()).thenReturn(apiUser);
        ResourceService resourceService = new ResourceService(mock(FeaturerService.class), resourceRepository,
                mock(StorageService.class), authService, mock(UserService.class));
        resourceService.entitySmartService = new EntitySmartService();
        // the domain check lives in the base class and reads the BASE authService field, which ResourceService
        // shadows with its own constructor-injected one
        Field baseAuthService = EntitySecureFindServiceImpl.class.getDeclaredField("authService");
        baseAuthService.setAccessible(true);
        baseAuthService.set(resourceService, authService);
        domainService = new DomainService(
                mock(FeaturerService.class),
                mock(DomainRepository.class),
                mock(DomainTypeRepository.class),
                mock(DomainUserRepository.class),
                mock(DomainBusinessAccountRepository.class),
                resourceService,
                mock(StorageService.class),
                mock(AuthService.class),
                mock(DomainLocaleRepository.class),
                mock(DomainUserService.class),
                mock(UserGroupService.class),
                mock(DomainLocaleService.class),
                mock(DomainBusinessAccountService.class),
                mock(FaceService.class),
                mock(PermissionSchemaService.class),
                mock(TwinClassSchemaService.class),
                mock(TwinService.class),
                mock(TierService.class),
                mock(IdentityProviderService.class));
    }

    @Test
    void noDomainHeader_iconsOfEveryListedDomainAreLoaded_withOneRead() throws Exception {
        ResourceEntity alphaDark = resource(UUID.randomUUID());
        ResourceEntity alphaLight = resource(UUID.randomUUID()); // a different domain: the search is cross-domain
        ResourceEntity betaLight = resource(UUID.randomUUID());
        DomainEntity alpha = domain(alphaDark, alphaLight);
        DomainEntity beta = domain(null, betaLight);
        DomainEntity gamma = domain(null, null);

        domainService.loadIconResources(List.of(alpha, beta, gamma));

        assertSame(alphaDark, alpha.getIconDarkResource());
        assertSame(alphaLight, alpha.getIconLightResource());
        assertNull(beta.getIconDarkResource());
        assertSame(betaLight, beta.getIconLightResource());
        assertNull(gamma.getIconDarkResource());
        assertNull(gamma.getIconLightResource());
        verify(resourceRepository, times(1)).findAllById(argThat(ids -> {
            Set<UUID> requested = new HashSet<>();
            ids.forEach(requested::add);
            return requested.equals(Set.of(alphaDark.getId(), alphaLight.getId(), betaLight.getId()));
        }));
        // the read check is not even consulted
        verifyNoInteractions(authService);
    }

    @Test
    void callerInsideAnotherDomain_crossDomainIconsAreLoaded() throws Exception {
        ResourceEntity dark = resource(UUID.randomUUID());
        DomainEntity foreign = domain(dark, null);
        when(apiUser.getDomainId()).thenReturn(UUID.randomUUID());

        domainService.loadIconResources(List.of(foreign));

        assertSame(dark, foreign.getIconDarkResource());
        verifyNoInteractions(authService);
    }

    @Test
    void singleDomainOverload_delegatesToTheBatchLoad() throws Exception {
        ResourceEntity dark = resource(UUID.randomUUID());
        ResourceEntity light = resource(UUID.randomUUID());
        DomainEntity alpha = domain(dark, light);

        domainService.loadIconResources(alpha);

        assertSame(dark, alpha.getIconDarkResource());
        assertSame(light, alpha.getIconLightResource());
    }

    @Test
    void noIcons_noRead() throws Exception {
        DomainEntity gamma = domain(null, null);

        domainService.loadIconResources(List.of(gamma));
        domainService.loadIconResources(List.of());

        verify(resourceRepository, never()).findAllById(anyCollection());
    }

    private ResourceEntity resource(UUID domainId) {
        ResourceEntity resource = new ResourceEntity().setId(UUID.randomUUID()).setDomainId(domainId);
        resources.put(resource.getId(), resource);
        return resource;
    }

    private static DomainEntity domain(ResourceEntity dark, ResourceEntity light) {
        return new DomainEntity()
                .setId(UUID.randomUUID())
                .setIconDarkResourceId(dark == null ? null : dark.getId())
                .setIconLightResourceId(light == null ? null : light.getId());
    }
}
