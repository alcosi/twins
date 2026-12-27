package org.twins.face.service.page;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.twins.core.service.face.FaceCounterBadgeService;
import org.twins.core.service.face.FaceSearchContextService;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceTwinPointerValidatorRuleService;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.twins.face.dao.page.pg002.*;
import org.twins.face.domain.page.pg002.FacePG002TabConfig;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Isolated unit tests for the PG002 tab tree resolved for the request
 * ({@link FacePG002TabService#getTabConfigs}): the rows hidden by their variant rule leave the tree together
 * with their subtree, the levels are sorted by order, every tab carries its widgets valid for the twin, and
 * the counter of a row is counted from its own search or aggregated from its direct children — bottom-up
 * through every level. The repositories answer by the requested parent ids, as the real queries do.
 */
@ExtendWith(MockitoExtension.class)
class FacePG002TabServiceTest {

    private static final UUID PAGE_ID = UUID.fromString("00000000-0000-0000-0020-000000000000");
    private static final UUID SEARCH_A = UUID.fromString("00000000-0000-0000-0020-000000000001");
    private static final UUID SEARCH_B = UUID.fromString("00000000-0000-0000-0020-000000000002");
    private static final UUID RULE_HIDDEN = UUID.fromString("00000000-0000-0000-0020-000000000003");

    @Mock private FacePG002TabRepository facePG002TabRepository;
    @Mock private FacePG002TabWidgetRepository facePG002TabWidgetRepository;
    @Mock private ResourceService resourceService;
    @Mock private FaceService faceService;
    @Mock private TwinSearchConfigService twinSearchConfigService;
    @Mock private FaceSearchContextService faceSearchContextService;
    @Mock private FaceTwinPointerValidatorRuleService faceTwinPointerValidatorRuleService;

    private FacePG002TabService service;
    private FacePG002Entity page;

    // root level: the repository order is arbitrary, the service sorts by order
    private FacePG002TabEntity rootA;        // aggregates its children, order 2
    private FacePG002TabEntity rootB;        // own search, order 1
    private FacePG002TabEntity rootHidden;   // hidden by its rule, order 0
    // children of rootA
    private FacePG002TabEntity a1;           // aggregates its children, order 1
    private FacePG002TabEntity a2;           // own search, order 2
    private FacePG002TabEntity aHidden;      // hidden by its rule
    // child of a1
    private FacePG002TabEntity a11;          // own search
    // widgets of rootA
    private FacePG002TabWidgetEntity widgetOfRootA;
    private FacePG002TabWidgetEntity hiddenWidgetOfRootA;

    @BeforeEach
    void setUp() {
        FacePG002TabWidgetService tabWidgetService = new FacePG002TabWidgetService(facePG002TabWidgetRepository, faceService);
        // the variant rule service is field-injected in FaceVariantsService
        ReflectionTestUtils.setField(tabWidgetService, "faceTwinPointerValidatorRuleService", faceTwinPointerValidatorRuleService);
        service = new FacePG002TabService(facePG002TabRepository, resourceService, twinSearchConfigService,
                new FaceCounterBadgeService(twinSearchConfigService, faceSearchContextService), tabWidgetService);
        ReflectionTestUtils.setField(service, "faceTwinPointerValidatorRuleService", faceTwinPointerValidatorRuleService);
        page = new FacePG002Entity().setId(PAGE_ID);

        rootA = tab("0a", 2).setCounterAggregate(true);
        rootB = tab("0b", 1).setCounterAggregate(true).setCounterTwinSearchId(SEARCH_B);
        rootHidden = tab("0c", 0).setTwinPointerValidatorRuleId(RULE_HIDDEN);
        a1 = child(rootA, "01", 1).setCounterAggregate(true);
        a2 = child(rootA, "02", 2).setCounterAggregate(true).setCounterTwinSearchId(SEARCH_A);
        aHidden = child(rootA, "03", 3).setCounterTwinSearchId(SEARCH_B).setTwinPointerValidatorRuleId(RULE_HIDDEN);
        a11 = child(a1, "04", 1).setCounterAggregate(true).setCounterTwinSearchId(SEARCH_A);
        widgetOfRootA = widget(rootA, "11");
        hiddenWidgetOfRootA = widget(rootA, "12").setTwinPointerValidatorRuleId(RULE_HIDDEN);
    }

    private static FacePG002TabEntity tab(String idSuffix, Integer order) {
        return new FacePG002TabEntity()
                .setId(UUID.fromString("00000000-0000-0000-0020-0000000000" + idSuffix))
                .setFacePG002Id(PAGE_ID)
                .setOrder(order);
    }

    private static FacePG002TabEntity child(FacePG002TabEntity parent, String idSuffix, Integer order) {
        return tab(idSuffix, order).setParentFaceTabId(parent.getId());
    }

    private static FacePG002TabWidgetEntity widget(FacePG002TabEntity tab, String idSuffix) {
        return new FacePG002TabWidgetEntity()
                .setId(UUID.fromString("00000000-0000-0000-0020-0000000000" + idSuffix))
                .setFacePG002TabId(tab.getId());
    }

    /** Matcher of the parent id set the children query is called with. */
    private static Set<UUID> tabIds(FacePG002TabEntity... tabs) {
        return ArgumentMatchers.argThat((Set<UUID> ids) -> {
            if (ids == null || ids.size() != tabs.length)
                return false;
            for (FacePG002TabEntity tab : tabs)
                if (!ids.contains(tab.getId()))
                    return false;
            return true;
        });
    }

    private static List<UUID> configIds(List<FacePG002TabConfig> tabConfigs) {
        return tabConfigs.stream().map(FacePG002TabConfig::getConfigEntityId).toList();
    }

    /** The widget query answers with the widgets of the requested tabs, as the real query does. */
    private void widgetsAnswerByTheirTab() {
        when(facePG002TabWidgetRepository.findByFacePG002TabIdInAndActiveTrue(anySet()))
                .thenAnswer(inv -> {
                    Set<UUID> tabIds = inv.getArgument(0);
                    return tabIds.contains(rootA.getId()) ? List.of(widgetOfRootA, hiddenWidgetOfRootA) : List.of();
                });
    }

    @Test
    void getTabConfigs_resolvesTheTreeSortedAndCounted() throws Exception {
        when(facePG002TabRepository.findByFacePG002IdInAndParentFaceTabIdIsNullAndActiveTrueOrderByOrderAsc(anySet()))
                .thenReturn(List.of(rootA, rootHidden, rootB));
        when(facePG002TabRepository.findByParentFaceTabIdInAndActiveTrueOrderByOrderAsc(tabIds(rootA, rootB)))
                .thenReturn(List.of(a2, aHidden, a1));
        when(facePG002TabRepository.findByParentFaceTabIdInAndActiveTrueOrderByOrderAsc(tabIds(a1, a2)))
                .thenReturn(List.of(a11));
        when(facePG002TabRepository.findByParentFaceTabIdInAndActiveTrueOrderByOrderAsc(tabIds(a11)))
                .thenReturn(List.of());
        widgetsAnswerByTheirTab();
        when(twinSearchConfigService.countConfigured(eq(SEARCH_A), isNull(), isNull())).thenReturn(3L);
        when(twinSearchConfigService.countConfigured(eq(SEARCH_B), isNull(), isNull())).thenReturn(7L);
        when(faceTwinPointerValidatorRuleService.isValid(RULE_HIDDEN)).thenReturn(false);

        List<FacePG002TabConfig> tabConfigs = service.getTabConfigs(page);

        // roots: sorted by order, the hidden row is absent
        assertEquals(List.of(rootB.getId(), rootA.getId()), configIds(tabConfigs));
        FacePG002TabConfig rootBConfig = tabConfigs.get(0);
        FacePG002TabConfig rootAConfig = tabConfigs.get(1);

        // a leaf: its own count, no children, no widgets
        assertEquals(7L, rootBConfig.getCounter());
        assertTrue(rootBConfig.getChildren().isEmpty());
        assertTrue(rootBConfig.getWidgets().isEmpty());

        // a1 aggregates its own child (3); rootA aggregates its direct children (3 + 3) — the hidden child adds nothing
        assertEquals(List.of(a1.getId(), a2.getId()), configIds(rootAConfig.getChildren()));
        FacePG002TabConfig a1Config = rootAConfig.getChildren().get(0);
        FacePG002TabConfig a2Config = rootAConfig.getChildren().get(1);
        assertSame(a1, a1Config.getConfigEntity());
        assertSame(a2, a2Config.getConfigEntity());
        assertEquals(3L, a2Config.getCounter());
        assertEquals(3L, a1Config.getCounter());
        assertEquals(List.of(a11.getId()), configIds(a1Config.getChildren()));
        assertEquals(3L, a1Config.getChildren().getFirst().getCounter());
        assertEquals(6L, rootAConfig.getCounter());

        // the widgets of the tab: only the rows valid for the twin
        assertEquals(1, rootAConfig.getWidgets().size());
        assertSame(widgetOfRootA, rootAConfig.getWidgets().getFirst());

        // one count per distinct search per level; the search of the hidden child is never counted
        verify(twinSearchConfigService, times(2)).countConfigured(eq(SEARCH_A), isNull(), isNull());
        verify(twinSearchConfigService, times(1)).countConfigured(eq(SEARCH_B), isNull(), isNull());
        // one children query and one widget query per level: the hidden root is asked for neither
        verify(facePG002TabRepository).findByFacePG002IdInAndParentFaceTabIdIsNullAndActiveTrueOrderByOrderAsc(anySet());
        verify(facePG002TabRepository).findByParentFaceTabIdInAndActiveTrueOrderByOrderAsc(tabIds(rootA, rootB));
        verify(facePG002TabRepository).findByParentFaceTabIdInAndActiveTrueOrderByOrderAsc(tabIds(a1, a2));
        verify(facePG002TabRepository).findByParentFaceTabIdInAndActiveTrueOrderByOrderAsc(tabIds(a11));
        verifyNoMoreInteractions(facePG002TabRepository);
        verify(facePG002TabWidgetRepository, times(3)).findByFacePG002TabIdInAndActiveTrue(anySet());
    }

    @Test
    void getTabConfigs_pageWithoutTabs() throws Exception {
        when(facePG002TabRepository.findByFacePG002IdInAndParentFaceTabIdIsNullAndActiveTrueOrderByOrderAsc(anySet()))
                .thenReturn(List.of());

        assertTrue(service.getTabConfigs(page).isEmpty());
        verifyNoInteractions(twinSearchConfigService, faceTwinPointerValidatorRuleService, facePG002TabWidgetRepository);
    }
}
