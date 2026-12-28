package org.twins.core.unit.service.twin;

import org.cambium.featurer.FeaturerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinRepository;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.apiuser.DBUMembershipCheck;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.domain.DBUService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twin.TwinSearchService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.core.service.usergroup.UserGroupService;

import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * The {@code DOMAIN_TWINS_VIEW_ALL} bypass of the twin filter specification must be gated by the admin
 * area exactly like the per-entity read check ({@code TwinService.isEntityReadDenied}) — both go through
 * {@link PermissionService#currentUserCanViewAllTwinsInDomain()}. Regression test: the search used to ask
 * the permission ungated, so a holder of the right without the {@code AdminArea} header got a domain-wide
 * result, and the DTO mapping of that result died on the gated read check ("twin[...] is not allowed for
 * businessAccount[...]"). The branch is told apart by its only observable side effects on the mocks: the
 * owner-filter branch runs the DBU system-class check (and stamps the search), the bypass branch does not.
 */
class TwinSearchServiceAdminAreaGateTest {

    private static final UUID DOMAIN_ID = UUID.randomUUID();
    private static final UUID TWIN_CLASS_ID = UUID.randomUUID();

    private PermissionService permissionService;
    private DBUService dbuService;
    private TwinSearchService searchService;

    @BeforeEach
    void setUp() throws Exception {
        ApiUser apiUser = mock(ApiUser.class);
        when(apiUser.getUser()).thenReturn(new UserEntity().setId(UUID.randomUUID()));
        AuthService authService = mock(AuthService.class);
        when(authService.getApiUser()).thenReturn(apiUser);
        permissionService = mock(PermissionService.class);
        dbuService = mock(DBUService.class);
        searchService = new TwinSearchService(
                mock(TwinRepository.class),
                mock(UserGroupService.class),
                mock(TwinClassFieldService.class),
                permissionService,
                dbuService,
                mock(FeaturerService.class),
                authService,
                mock(org.twins.core.service.twin.TwinLinkEmptyGroupService.class));
    }

    @Test
    void viewAllHolder_outsideAdminArea_getsTheOwnerFilteredBranch() throws Exception {
        when(permissionService.currentUserCanViewAllTwinsInDomain()).thenReturn(false);
        when(dbuService.detectSystemTwinsDBUMembershipCheck(TWIN_CLASS_ID)).thenReturn(DBUMembershipCheck.BLOCKED);
        BasicSearch search = search();

        Specification<TwinEntity> specification = searchService.createFilterSpecification(search, DOMAIN_ID, Locale.ENGLISH);

        assertNotNull(specification);
        assertEquals(DBUMembershipCheck.BLOCKED, search.getDbuMembershipCheck());
        verify(dbuService).detectSystemTwinsDBUMembershipCheck(TWIN_CLASS_ID);
    }

    @Test
    void viewAllHolder_insideAdminArea_getsTheDomainWideBypass() throws Exception {
        when(permissionService.currentUserCanViewAllTwinsInDomain()).thenReturn(true);
        BasicSearch search = search();

        Specification<TwinEntity> specification = searchService.createFilterSpecification(search, DOMAIN_ID, Locale.ENGLISH);

        assertNotNull(specification);
        assertNull(search.getDbuMembershipCheck());
        verifyNoInteractions(dbuService);
    }

    @Test
    void permissionIsAskedOnlyThroughTheAdminAreaGate() throws Exception {
        when(permissionService.currentUserCanViewAllTwinsInDomain()).thenReturn(true, false);

        searchService.createFilterSpecification(search(), DOMAIN_ID, Locale.ENGLISH);
        searchService.createFilterSpecification(search(), DOMAIN_ID, Locale.ENGLISH);

        verify(permissionService, times(2)).currentUserCanViewAllTwinsInDomain();
        verify(permissionService, never()).currentUserHasPermission(Permissions.DOMAIN_TWINS_VIEW_ALL);
    }

    @Test
    void checkViewPermissionOff_bypassesRegardlessOfTheGate() throws Exception {
        when(permissionService.currentUserCanViewAllTwinsInDomain()).thenReturn(false);
        BasicSearch search = search().setCheckViewPermission(false); // featurer-driven searches

        searchService.createFilterSpecification(search, DOMAIN_ID, Locale.ENGLISH);

        assertNull(search.getDbuMembershipCheck());
        verifyNoInteractions(dbuService);
    }

    private static BasicSearch search() {
        BasicSearch search = new BasicSearch();
        search.addTwinClassId(TWIN_CLASS_ID, false);
        return search;
    }
}
