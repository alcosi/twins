package org.twins.core.featurer.twin.finder;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.UuidUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.TwinSearch;
import org.twins.core.holder.EntityRequestCacheHolder;
import org.twins.core.holder.TwinSearchRecursionGuard;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.twin.TwinSearchConfigService;

import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TwinFinderByLinkFromSubqueryTest {

    @Mock
    private TwinSearchConfigService twinSearchConfigService;
    @Mock
    private AuthService authService;
    @Mock
    private ApiUser apiUser;

    private TwinFinderByLinkFromSubquery finder;

    @BeforeEach
    void setUp() {
        EntityRequestCacheHolder.clear();
        TwinSearchRecursionGuard.clear();
        finder = new TwinFinderByLinkFromSubquery();
        finder.twinSearchConfigService = twinSearchConfigService;
    }

    @Test
    void subqueryTwinsAsLinkSrc_addsSrcAnyOf() throws ServiceException {
        UUID searchId = UUID.randomUUID();
        UUID link = UUID.randomUUID();
        UUID sourceA = UUID.randomUUID();
        UUID sourceB = UUID.randomUUID();
        when(twinSearchConfigService.findConfiguredIds(eq(searchId), any(), anyInt()))
                .thenReturn(Set.of(sourceA, sourceB));

        TwinSearch twinSearch = new TwinSearch();
        finder.concatSearch(properties(searchId, link, true), twinSearch, Map.of());

        assertEquals(Set.of(sourceA, sourceB), twinSearch.getSrcLinksAnyOfList().get(link));
        assertNull(twinSearch.getDstLinksAnyOfList());
        assertEquals(Boolean.TRUE, twinSearch.getDistinct());
    }

    @Test
    void subqueryTwinsAsLinkDst_addsDstAnyOf() throws ServiceException {
        UUID searchId = UUID.randomUUID();
        UUID link = UUID.randomUUID();
        UUID source = UUID.randomUUID();
        when(twinSearchConfigService.findConfiguredIds(eq(searchId), any(), anyInt()))
                .thenReturn(Set.of(source));

        TwinSearch twinSearch = new TwinSearch();
        finder.concatSearch(properties(searchId, link, false), twinSearch, Map.of());

        assertEquals(Set.of(source), twinSearch.getDstLinksAnyOfList().get(link));
        assertNull(twinSearch.getSrcLinksAnyOfList());
    }

    @Test
    void emptySubquery_matchesNothing() throws ServiceException {
        UUID searchId = UUID.randomUUID();
        UUID link = UUID.randomUUID();
        when(twinSearchConfigService.findConfiguredIds(eq(searchId), any(), anyInt()))
                .thenReturn(Set.of());

        TwinSearch twinSearch = new TwinSearch();
        finder.concatSearch(properties(searchId, link, true), twinSearch, Map.of());

        assertTrue(twinSearch.getTwinIdList().contains(UuidUtils.NULLIFY_MARKER));
        assertNull(twinSearch.getSrcLinksAnyOfList());
    }

    @Test
    void twoFinders_shareSubqueryIdsAndKeepTheirOwnLink() throws ServiceException {
        UUID searchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID domainId = UUID.randomUUID();
        UUID firstLink = UUID.randomUUID();
        UUID secondLink = UUID.randomUUID();
        UUID portionA = UUID.randomUUID();
        UUID portionB = UUID.randomUUID();
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getUserId()).thenReturn(userId);
        when(apiUser.getDomainId()).thenReturn(domainId);
        when(twinSearchConfigService.findConfiguredIds(eq(searchId), any(), anyInt()))
                .thenReturn(Set.of(portionA, portionB));
        finder.authService = authService;

        TwinFinderByLinkFromSubquery second = new TwinFinderByLinkFromSubquery();
        second.twinSearchConfigService = twinSearchConfigService;
        second.authService = authService;

        TwinSearch firstSearch = new TwinSearch();
        TwinSearch secondSearch = new TwinSearch();
        finder.concatSearch(properties(searchId, firstLink, true), firstSearch, Map.of());
        second.concatSearch(properties(searchId, secondLink, true), secondSearch, Map.of());

        assertEquals(Set.of(portionA, portionB), firstSearch.getSrcLinksAnyOfList().get(firstLink));
        assertEquals(Set.of(portionA, portionB), secondSearch.getSrcLinksAnyOfList().get(secondLink));
        verify(twinSearchConfigService, times(1)).findConfiguredIds(eq(searchId), any(), anyInt());
    }

    @Test
    void circularSubquery_failsFast() throws ServiceException {
        UUID searchId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID domainId = UUID.randomUUID();
        UUID link = UUID.randomUUID();
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getUserId()).thenReturn(userId);
        when(apiUser.getDomainId()).thenReturn(domainId);
        finder.authService = authService;
        // the subquery re-enters the same finder with the same search id while it is being resolved
        when(twinSearchConfigService.findConfiguredIds(eq(searchId), any(), anyInt()))
                .thenAnswer(invocation -> {
                    finder.concatSearch(properties(searchId, link, true), new TwinSearch(), Map.of());
                    return Set.of();
                });

        ServiceException e = assertThrows(ServiceException.class,
                () -> finder.concatSearch(properties(searchId, link, true), new TwinSearch(), Map.of()));

        // the shared saved-search recursion guard names the cycle
        assertTrue(e.getMessage().contains("circular saved search"), "message was: " + e.getMessage());
    }


    private static Properties properties(UUID searchId, UUID link, boolean sourceIsSrc) {
        Properties properties = new Properties();
        properties.setProperty("subQueryTwinSearchId", searchId.toString());
        properties.setProperty("linkId", link.toString());
        properties.setProperty("sourceIsSrc", Boolean.toString(sourceIsSrc));
        properties.setProperty("exclude", "false");
        properties.setProperty("anyOfList", "true");
        properties.setProperty("distinct", "true");
        properties.setProperty("subqueryTwinsLimit", "1000");
        return properties;
    }
}
