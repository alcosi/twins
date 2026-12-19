package org.twins.face.service.page;

import org.cambium.common.kit.Kit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.twins.face.dao.page.pg002.FacePG002TabEntity;
import org.twins.face.dao.page.pg002.FacePG002TabRepository;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/**
 * Isolated unit tests for the counter badge logic of {@link FacePG002TabService} (TWINS-976):
 * the per-collection search dedup of {@code loadCounters}, its null-degradation on a failing
 * search, and the {@code aggregateCounter} contract (own search wins, sum of direct children,
 * disabled by flag, no-op without children). Repository/resource dependencies are unused by
 * the methods under test and left as plain mocks.
 */
@ExtendWith(MockitoExtension.class)
class FacePG002TabServiceTest {

    private static final UUID SEARCH_ID = UUID.fromString("00000000-0000-0000-0014-000000000001");

    @Mock private FacePG002TabRepository repository;
    @Mock private ResourceService resourceService;
    @Mock private TwinSearchConfigService twinSearchConfigService;

    private FacePG002TabService service;

    @BeforeEach
    void setUp() {
        service = new FacePG002TabService(repository, resourceService, twinSearchConfigService);
    }

    private FacePG002TabEntity tab(UUID searchId, Boolean aggregate) {
        return new FacePG002TabEntity()
                .setId(UUID.randomUUID()) // Kit requires non-null keys
                .setCounterTwinSearchId(searchId)
                .setCounterAggregate(aggregate);
    }

    // === loadCounters ===

    @Test
    void loadCounters_dedupesSameSearchAcrossTabs() throws Exception {
        FacePG002TabEntity tabA = tab(SEARCH_ID, true);
        FacePG002TabEntity tabB = tab(SEARCH_ID, true);
        when(twinSearchConfigService.countConfigured(eq(SEARCH_ID), isNull(), isNull())).thenReturn(5L);

        service.loadCounters(List.of(tabA, tabB));

        assertEquals(5L, tabA.getCounter());
        assertEquals(5L, tabB.getCounter());
        verify(twinSearchConfigService, times(1)).countConfigured(eq(SEARCH_ID), isNull(), isNull());
    }

    @Test
    void loadCounters_skipsTabsWithoutSearch() {
        FacePG002TabEntity tab = tab(null, true);

        service.loadCounters(List.of(tab));

        assertNull(tab.getCounter());
        verifyNoInteractions(twinSearchConfigService);
    }

    @Test
    void loadCounters_failingSearchDegradesToNullCounter() throws Exception {
        FacePG002TabEntity tab = tab(SEARCH_ID, true);
        when(twinSearchConfigService.countConfigured(eq(SEARCH_ID), isNull(), isNull()))
                .thenThrow(new RuntimeException("boom"));

        service.loadCounters(List.of(tab));

        assertNull(tab.getCounter());
    }

    @Test
    void loadCounters_doesNotRecomputeFilledCounter() throws Exception {
        FacePG002TabEntity tab = tab(SEARCH_ID, true).setCounter(42L);

        service.loadCounters(List.of(tab));

        assertEquals(42L, tab.getCounter());
        verifyNoInteractions(twinSearchConfigService);
    }

    // === aggregateCounter ===

    @Test
    void aggregateCounter_sumsDirectChildrenCounters() {
        FacePG002TabEntity parent = tab(null, true).setChildren(new Kit<>(List.of(
                tab(null, true).setCounter(2L),
                tab(SEARCH_ID, true).setCounter(3L),
                tab(null, true) // no counter produced - excluded from the sum
        ), FacePG002TabEntity::getId));

        service.aggregateCounter(parent);

        assertEquals(5L, parent.getCounter());
    }

    @Test
    void aggregateCounter_ownSearchAlwaysWins() {
        FacePG002TabEntity parent = tab(SEARCH_ID, true).setChildren(new Kit<>(List.of(
                tab(null, true).setCounter(2L)
        ), FacePG002TabEntity::getId));

        service.aggregateCounter(parent);

        assertNull(parent.getCounter());
    }

    @Test
    void aggregateCounter_alreadyFilledCounterUntouched() {
        FacePG002TabEntity parent = tab(null, true).setCounter(7L).setChildren(new Kit<>(List.of(
                tab(null, true).setCounter(2L)
        ), FacePG002TabEntity::getId));

        service.aggregateCounter(parent);

        assertEquals(7L, parent.getCounter());
    }

    @Test
    void aggregateCounter_disabledByFlag() {
        FacePG002TabEntity parent = tab(null, false).setChildren(new Kit<>(List.of(
                tab(null, true).setCounter(2L)
        ), FacePG002TabEntity::getId));

        service.aggregateCounter(parent);

        assertNull(parent.getCounter());
    }

    @Test
    void aggregateCounter_staysNullWhenNoChildProducedCounter() {
        FacePG002TabEntity parent = tab(null, true).setChildren(new Kit<>(List.of(
                tab(null, true),
                tab(null, true)
        ), FacePG002TabEntity::getId));

        service.aggregateCounter(parent);

        assertNull(parent.getCounter());
    }

    @Test
    void aggregateCounter_noChildrenKitNoop() {
        FacePG002TabEntity parent = tab(null, true);

        service.aggregateCounter(parent);

        assertNull(parent.getCounter());
    }
}
