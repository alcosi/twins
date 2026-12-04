package org.twins.core.service;

import org.cambium.common.math.IntegerRange;
import org.cambium.common.math.LongRange;
import org.cambium.common.util.DataTimeRange;
import org.cambium.common.util.Ternary;
import org.junit.jupiter.api.Test;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.domain.TwinFieldClause;
import org.twins.core.domain.TwinFieldFilter;
import org.twins.core.domain.search.*;
import org.twins.core.service.comment.CommentSearchConfigService;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.twins.core.service.twinclass.TwinClassSearchConfigService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigService;
import org.twins.core.service.user.UserSearchConfigService;

import java.sql.Timestamp;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ConfiguredSearchServiceNarrowingTest extends BaseUnitTest {

    // narrowSearch is protected in ConfiguredSearchService; this test declares the same package
    // to call it. The narrowing step never touches repositories/services, so nulls are fine.
    private final CommentSearchConfigService commentService = new CommentSearchConfigService(null, null, null, null);
    private final TwinClassSearchConfigService classService = new TwinClassSearchConfigService(null, null, null, null);
    private final TwinClassFieldSearchConfigService fieldService = new TwinClassFieldSearchConfigService(null, null, null, null);
    private final UserSearchConfigService userService = new UserSearchConfigService(null, null, null, null);
    private final TwinSearchConfigService twinService = new TwinSearchConfigService(null, null, null, null, null, null, null);

    @Test
    void narrowsSetFieldsByIntersection() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        TwinClassFieldSearch main = new TwinClassFieldSearch().setIdList(new HashSet<>(Set.of(a, b)));
        TwinClassFieldSearch narrow = new TwinClassFieldSearch().setIdList(new HashSet<>(Set.of(b, c)));

        fieldService.narrowSearch(main, narrow);

        assertEquals(Set.of(b), main.getIdList());
    }

    @Test
    void emptyMainTakesNarrowAndNullNarrowKeepsMain() {
        UUID a = UUID.randomUUID();

        TwinClassFieldSearch main = new TwinClassFieldSearch();
        fieldService.narrowSearch(main, new TwinClassFieldSearch().setIdList(new HashSet<>(Set.of(a))));
        assertEquals(Set.of(a), main.getIdList());

        TwinClassFieldSearch main2 = new TwinClassFieldSearch().setIdList(new HashSet<>(Set.of(a)));
        fieldService.narrowSearch(main2, new TwinClassFieldSearch());
        assertEquals(Set.of(a), main2.getIdList());
    }

    @Test
    void narrowsTernaryAndMapFields() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        TwinClassFieldSearch main = new TwinClassFieldSearch().setRequired(Ternary.ONLY);
        TwinClassFieldSearch narrow = new TwinClassFieldSearch()
                .setTwinClassIdMap(new HashMap<>(Map.of(a, true, b, true)));

        fieldService.narrowSearch(main, narrow);

        assertEquals(Ternary.ONLY, main.getRequired()); // narrow is null -> main kept
        assertEquals(Map.of(a, true, b, true), main.getTwinClassIdMap()); // empty main takes narrow
    }

    @Test
    void runsSpecificHook() {
        UserSearch main = new UserSearch();
        UserSearch narrow = new UserSearch().setChildTwinSearches(new BasicSearchList());

        userService.narrowSearch(main, narrow);

        assertSame(narrow.getChildTwinSearches(), main.getChildTwinSearches());
    }

    @Test
    void nullNarrowSearchIsIgnored() {
        UUID a = UUID.randomUUID();
        CommentSearch main = new CommentSearch().setIdList(new HashSet<>(Set.of(a)));

        commentService.narrowSearch(main, null);

        assertEquals(Set.of(a), main.getIdList());
    }

    @Test
    void ignoresUnsupportedFieldTypes() {
        // fields of types the scan does not cover are skipped silently
        class BadCommentSearch extends CommentSearch {
            @SearchFilter
            String text;
        }

        assertDoesNotThrow(() -> commentService.narrowSearch(new BadCommentSearch(), new BadCommentSearch()));
    }

    @Test
    void narrowsIntegerAndLongRangesByIntersection() {
        // twinCounterRange: annotated IntegerRange — intersected like any other filter field
        TwinClassSearch main = new TwinClassSearch().setTwinCounterRange(new IntegerRange().setFrom(1).setTo(5));
        TwinClassSearch narrow = new TwinClassSearch().setTwinCounterRange(new IntegerRange().setFrom(2).setTo(3));
        classService.narrowSearch(main, narrow);
        assertEquals(2, main.getTwinCounterRange().getFrom());
        assertEquals(3, main.getTwinCounterRange().getTo());

        // disjoint ranges keep main (the soft-conflict convention of narrowSet)
        TwinClassSearch disjoint = new TwinClassSearch().setTwinCounterRange(new IntegerRange().setFrom(1).setTo(2));
        classService.narrowSearch(disjoint, new TwinClassSearch().setTwinCounterRange(new IntegerRange().setFrom(5).setTo(6)));
        assertEquals(1, disjoint.getTwinCounterRange().getFrom());
        assertEquals(2, disjoint.getTwinCounterRange().getTo());

        // orderRange: LongRange — empty main bound takes narrow
        TwinClassFieldSearch fieldMain = new TwinClassFieldSearch().setOrderRange(new LongRange().setFrom(1L).setTo(10L));
        TwinClassFieldSearch fieldNarrow = new TwinClassFieldSearch().setOrderRange(new LongRange().setFrom(5L));
        fieldService.narrowSearch(fieldMain, fieldNarrow);
        assertEquals(5L, fieldMain.getOrderRange().getFrom());
        assertEquals(10L, fieldMain.getOrderRange().getTo());
    }

    @Test
    void commentDateRangesNarrow() {
        Timestamp t1 = Timestamp.valueOf("2024-01-01 00:00:00");
        CommentSearch main = new CommentSearch();
        CommentSearch narrow = new CommentSearch();
        narrow.setCreatedAt(new DataTimeRange().setFrom(t1));

        commentService.narrowSearch(main, narrow);

        assertSame(narrow.getCreatedAt(), main.getCreatedAt()); // empty main takes narrow
    }

    @Test
    void twinNarrowsNonIdSetsViaScan() {
        // the twin executor pipeline narrows through the same @SearchFilter scan: string sets
        // (description/name/external-id like lists) intersect exactly like id sets
        BasicSearch main = new BasicSearch();
        main.setTwinDescriptionLikeList(new HashSet<>(Set.of("%a%", "%b%")));
        BasicSearch narrow = new BasicSearch();
        narrow.setTwinDescriptionLikeList(new HashSet<>(Set.of("%b%", "%c%")));

        twinService.narrowSearch(main, narrow);

        assertEquals(Set.of("%b%"), main.getTwinDescriptionLikeList());
    }

    @Test
    void twinFieldsFilterNarrowAppendsClauses() {
        TwinFieldClause narrowClause = new TwinFieldClause();
        BasicSearch narrow = new BasicSearch();
        narrow.setFieldsFilter(new TwinFieldFilter().addClause(narrowClause));

        // empty main takes the narrow filter
        BasicSearch emptyMain = new BasicSearch();
        twinService.narrowSearch(emptyMain, narrow);
        assertEquals(List.of(narrowClause), emptyMain.getFieldsFilter().getClauses());

        // non-empty main: narrow clauses are appended (CNF AND — pure restriction)
        BasicSearch main = new BasicSearch();
        main.setFieldsFilter(new TwinFieldFilter().addClause(new TwinFieldClause()));
        twinService.narrowSearch(main, narrow);
        assertEquals(2, main.getFieldsFilter().getClauses().size());
        assertTrue(main.getFieldsFilter().getClauses().contains(narrowClause));
    }

    @Test
    void twinCreatedAtNarrowIntersectsRanges() {
        Timestamp t1 = Timestamp.valueOf("2024-01-01 00:00:00");
        Timestamp t2 = Timestamp.valueOf("2024-02-01 00:00:00");
        Timestamp t3 = Timestamp.valueOf("2024-03-01 00:00:00");

        // empty main takes narrow
        BasicSearch emptyMain = new BasicSearch();
        twinService.narrowSearch(emptyMain, narrowWithCreatedAt(new DataTimeRange().setFrom(t1).setTo(t2)));
        assertEquals(t1, emptyMain.getCreatedAt().getFrom());
        assertEquals(t2, emptyMain.getCreatedAt().getTo());

        // overlapping ranges intersect: latest from / earliest to win
        BasicSearch main = new BasicSearch();
        main.setCreatedAt(new DataTimeRange().setFrom(t1).setTo(t3));
        twinService.narrowSearch(main, narrowWithCreatedAt(new DataTimeRange().setFrom(t2)));
        assertEquals(t2, main.getCreatedAt().getFrom());
        assertEquals(t3, main.getCreatedAt().getTo());

        // disjoint ranges keep main (the soft-conflict convention of narrowSet)
        BasicSearch disjoint = new BasicSearch();
        disjoint.setCreatedAt(new DataTimeRange().setFrom(t1).setTo(t1));
        twinService.narrowSearch(disjoint, narrowWithCreatedAt(new DataTimeRange().setFrom(t3).setTo(t3)));
        assertEquals(t1, disjoint.getCreatedAt().getFrom());
        assertEquals(t1, disjoint.getCreatedAt().getTo());
    }

    private static BasicSearch narrowWithCreatedAt(DataTimeRange range) {
        BasicSearch narrow = new BasicSearch();
        narrow.setCreatedAt(range);
        return narrow;
    }

    @Test
    void twinLinkMapsNarrowKeyWise() {
        UUID l1 = UUID.randomUUID(), l2 = UUID.randomUUID();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        Map<UUID, Set<UUID>> narrowMap = new HashMap<>(Map.of(
                l1, new HashSet<>(Set.of(b, c)),  // colliding key -> value intersection
                l2, new HashSet<>(Set.of(c))));   // narrow-only key -> added
        BasicSearch narrow = new BasicSearch();
        narrow.setDstLinksAnyOfList(narrowMap);

        // main-only keys survive (a narrow must never extend the configured search)
        UUID l0 = UUID.randomUUID();
        BasicSearch main = new BasicSearch();
        main.setDstLinksAnyOfList(new HashMap<>(Map.of(
                l0, new HashSet<>(Set.of(a)),
                l1, new HashSet<>(Set.of(a, b)))));
        twinService.narrowSearch(main, narrow);
        assertEquals(Set.of(a), main.getDstLinksAnyOfList().get(l0));
        assertEquals(Set.of(b), main.getDstLinksAnyOfList().get(l1));
        assertEquals(Set.of(c), main.getDstLinksAnyOfList().get(l2));

        // null main map takes narrow (no NPE)
        BasicSearch emptyMain = new BasicSearch();
        twinService.narrowSearch(emptyMain, narrow);
        assertSame(narrowMap, emptyMain.getDstLinksAnyOfList());

        // empty narrow keeps main; AllOf/NoAllOf maps are narrowed too
        BasicSearch untouched = new BasicSearch();
        untouched.setDstLinksAllOfList(new HashMap<>(Map.of(l1, new HashSet<>(Set.of(a)))));
        twinService.narrowSearch(untouched, new BasicSearch());
        assertEquals(Set.of(a), untouched.getDstLinksAllOfList().get(l1));
    }
}
