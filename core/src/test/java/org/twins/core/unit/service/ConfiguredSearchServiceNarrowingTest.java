package org.twins.core.service;

import org.cambium.common.date.DataTimeRange;
import org.cambium.common.date.DateRange;
import org.cambium.common.math.IntegerRange;
import org.cambium.common.math.LongRange;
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
import org.twins.core.service.worklog.WorklogSearchConfigService;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ConfiguredSearchServiceNarrowingTest extends BaseUnitTest {

    // narrowSearch is protected in ConfiguredSearchService; this test declares the same package
    // to call it. The narrowing step never touches repositories/services, so nulls are fine.
    private final CommentSearchConfigService commentService = new CommentSearchConfigService(null, null, null, null);
    private final TwinClassSearchConfigService classService = new TwinClassSearchConfigService(null, null, null, null);
    private final TwinClassFieldSearchConfigService fieldService = new TwinClassFieldSearchConfigService(null, null, null, null);
    private final UserSearchConfigService userService = new UserSearchConfigService(null, null, null, null);
    private final TwinSearchConfigService twinService = new TwinSearchConfigService(null, null, null, null, null, null, null, null, null, null);
    private final WorklogSearchConfigService worklogService = new WorklogSearchConfigService(null, null, null, null);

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
    void worklogDateRangesNarrow() {
        // loggedAt: DataDateRange (date-only) — intersected like DataTimeRange; disjoint keeps main
        LocalDate d1 = LocalDate.of(2024, 1, 1), d2 = LocalDate.of(2024, 1, 10), d3 = LocalDate.of(2024, 1, 20);
        WorklogSearch main = new WorklogSearch().setLoggedAt(new DateRange().setFrom(d1).setTo(d3));
        worklogService.narrowSearch(main, new WorklogSearch().setLoggedAt(new DateRange().setFrom(d2)));
        assertEquals(d2, main.getLoggedAt().getFrom());
        assertEquals(d3, main.getLoggedAt().getTo());

        WorklogSearch disjoint = new WorklogSearch().setLoggedAt(new DateRange().setFrom(d1).setTo(d2));
        worklogService.narrowSearch(disjoint, new WorklogSearch().setLoggedAt(new DateRange().setFrom(d3)));
        assertEquals(d1, disjoint.getLoggedAt().getFrom());
        assertEquals(d2, disjoint.getLoggedAt().getTo());

        // every @SearchFilter field of WorklogSearch must be supported by the scan (no WARN skips)
        WorklogSearch fullMain = new WorklogSearch();
        WorklogSearch fullNarrow = new WorklogSearch()
                .setMinutesSpent(new IntegerRange().setFrom(10).setTo(60))
                .setChangedAt(new DataTimeRange().setFrom(Timestamp.valueOf("2024-01-01 00:00:00")))
                .setDescriptionNotLikeList(new HashSet<>(Set.of("draft")));
        worklogService.narrowSearch(fullMain, fullNarrow);
        assertEquals(10, fullMain.getMinutesSpent().getFrom());
        assertNotNull(fullMain.getChangedAt().getFrom());
        assertEquals(Set.of("draft"), fullMain.getDescriptionNotLikeList());
    }

    @Test
    void commentDateRangesNarrow() {
        Timestamp t1 = Timestamp.valueOf("2024-01-01 00:00:00");
        CommentSearch main = new CommentSearch();
        CommentSearch narrow = new CommentSearch();
        narrow.setCreatedAt(new DataTimeRange().setFrom(t1));

        commentService.narrowSearch(main, narrow);

        // empty main takes a copy of narrow — never the caller's object by reference
        assertNotSame(narrow.getCreatedAt(), main.getCreatedAt());
        assertEquals(t1, main.getCreatedAt().getFrom());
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
    void anyOfLinkMapDropsNarrowOnlyKeys() {
        UUID l0 = UUID.randomUUID(), l1 = UUID.randomUUID(), l2 = UUID.randomUUID();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        Map<UUID, Set<UUID>> narrowMap = new HashMap<>(Map.of(
                l1, new HashSet<>(Set.of(b, c)),  // colliding key -> value intersection
                l2, new HashSet<>(Set.of(c))));   // narrow-only key -> dropped (a new OR alternative would extend)
        BasicSearch narrow = new BasicSearch();
        narrow.setDstLinksAnyOfList(narrowMap);

        // main-only keys survive (a narrow must never extend the configured search)
        BasicSearch main = new BasicSearch();
        main.setDstLinksAnyOfList(new HashMap<>(Map.of(
                l0, new HashSet<>(Set.of(a)),
                l1, new HashSet<>(Set.of(a, b)))));
        twinService.narrowSearch(main, narrow);
        assertEquals(Set.of(a), main.getDstLinksAnyOfList().get(l0));
        assertEquals(Set.of(b), main.getDstLinksAnyOfList().get(l1));
        assertNull(main.getDstLinksAnyOfList().get(l2));

        // null main map takes a copy of narrow (no NPE, no aliasing)
        BasicSearch emptyMain = new BasicSearch();
        twinService.narrowSearch(emptyMain, narrow);
        assertEquals(narrowMap, emptyMain.getDstLinksAnyOfList());
        assertNotSame(narrowMap, emptyMain.getDstLinksAnyOfList());

        // empty narrow keeps main
        BasicSearch untouched = new BasicSearch();
        untouched.setDstLinksAnyOfList(new HashMap<>(Map.of(l1, new HashSet<>(Set.of(a)))));
        twinService.narrowSearch(untouched, new BasicSearch());
        assertEquals(Set.of(a), untouched.getDstLinksAnyOfList().get(l1));
    }

    @Test
    void allOfLinkMapAddsNarrowOnlyKeys() {
        UUID l0 = UUID.randomUUID(), l1 = UUID.randomUUID(), l2 = UUID.randomUUID();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        BasicSearch narrow = new BasicSearch();
        narrow.setDstLinksAllOfList(new HashMap<>(Map.of(
                l1, new HashSet<>(Set.of(b, c)),  // colliding key -> value intersection
                l2, new HashSet<>(Set.of(c)))));  // narrow-only key -> added (one more AND-ed predicate restricts)

        BasicSearch main = new BasicSearch();
        main.setDstLinksAllOfList(new HashMap<>(Map.of(
                l0, new HashSet<>(Set.of(a)),
                l1, new HashSet<>(Set.of(a, b)))));
        twinService.narrowSearch(main, narrow);
        assertEquals(Set.of(a), main.getDstLinksAllOfList().get(l0));
        assertEquals(Set.of(b), main.getDstLinksAllOfList().get(l1));
        assertEquals(Set.of(c), main.getDstLinksAllOfList().get(l2));
    }

    @Test
    void noAnyOfLinkMapUnionsValues() {
        UUID l1 = UUID.randomUUID(), l2 = UUID.randomUUID();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        BasicSearch narrow = new BasicSearch();
        narrow.setDstLinksNoAnyOfList(new HashMap<>(Map.of(
                l1, new HashSet<>(Set.of(b)),    // colliding key -> value union (dropping exclusions would extend)
                l2, new HashSet<>(Set.of(c))))); // narrow-only key -> dropped (a new OR alternative would weaken exclusion)

        BasicSearch main = new BasicSearch();
        main.setDstLinksNoAnyOfList(new HashMap<>(Map.of(l1, new HashSet<>(Set.of(a)))));
        twinService.narrowSearch(main, narrow);
        assertEquals(Set.of(a, b), main.getDstLinksNoAnyOfList().get(l1));
        assertNull(main.getDstLinksNoAnyOfList().get(l2));

        // an empty value set is a wildcard ("no such link at all") — the strongest exclusion, it wins the merge
        BasicSearch wildcardMain = new BasicSearch();
        wildcardMain.setDstLinksNoAnyOfList(new HashMap<>(Map.of(l1, new HashSet<>())));
        BasicSearch narrowValues = new BasicSearch();
        narrowValues.setDstLinksNoAnyOfList(new HashMap<>(Map.of(l1, new HashSet<>(Set.of(a)))));
        twinService.narrowSearch(wildcardMain, narrowValues);
        assertEquals(Set.of(), wildcardMain.getDstLinksNoAnyOfList().get(l1));

        BasicSearch valuesMain = new BasicSearch();
        valuesMain.setDstLinksNoAnyOfList(new HashMap<>(Map.of(l1, new HashSet<>(Set.of(a)))));
        BasicSearch wildcardNarrow = new BasicSearch();
        wildcardNarrow.setDstLinksNoAnyOfList(new HashMap<>(Map.of(l1, new HashSet<>())));
        twinService.narrowSearch(valuesMain, wildcardNarrow);
        assertEquals(Set.of(), valuesMain.getDstLinksNoAnyOfList().get(l1));
    }

    @Test
    void noAllOfLinkMapAddsKeysAndUnionsValues() {
        UUID l1 = UUID.randomUUID(), l2 = UUID.randomUUID();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        BasicSearch narrow = new BasicSearch();
        narrow.setDstLinksNoAllOfList(new HashMap<>(Map.of(
                l1, new HashSet<>(Set.of(b)),    // colliding key -> value union
                l2, new HashSet<>(Set.of(c))))); // narrow-only key -> added (one more AND-ed exclusion restricts)

        BasicSearch main = new BasicSearch();
        main.setDstLinksNoAllOfList(new HashMap<>(Map.of(l1, new HashSet<>(Set.of(a)))));
        twinService.narrowSearch(main, narrow);
        assertEquals(Set.of(a, b), main.getDstLinksNoAllOfList().get(l1));
        assertEquals(Set.of(c), main.getDstLinksNoAllOfList().get(l2));
    }

    @Test
    void excludeSetsNarrowByUnion() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();

        // union: intersecting exclusions would silently drop some of them and widen the result
        BasicSearch main = new BasicSearch();
        main.setStatusIdExcludeList(new HashSet<>(Set.of(a, b)));
        BasicSearch narrow = new BasicSearch();
        narrow.setStatusIdExcludeList(new HashSet<>(Set.of(c)));
        twinService.narrowSearch(main, narrow);
        assertEquals(Set.of(a, b, c), main.getStatusIdExcludeList());

        // overlapping exclusions are kept, not dropped
        BasicSearch overlap = new BasicSearch();
        overlap.setStatusIdExcludeList(new HashSet<>(Set.of(a, b)));
        BasicSearch narrowOverlap = new BasicSearch();
        narrowOverlap.setStatusIdExcludeList(new HashSet<>(Set.of(a)));
        twinService.narrowSearch(overlap, narrowOverlap);
        assertEquals(Set.of(a, b), overlap.getStatusIdExcludeList());
    }

    @Test
    void excludeBooleanMapsNarrowByUnion() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();

        // keys are unioned — a dropped main-only key would silently drop its exclusion
        TwinClassFieldSearch main = new TwinClassFieldSearch()
                .setTwinClassIdExcludeMap(new HashMap<>(Map.of(a, true)));
        TwinClassFieldSearch narrow = new TwinClassFieldSearch()
                .setTwinClassIdExcludeMap(new HashMap<>(Map.of(b, false)));
        fieldService.narrowSearch(main, narrow);
        assertEquals(Map.of(a, true, b, false), main.getTwinClassIdExcludeMap());

        // on a colliding key the wider exclusion scope wins (true = exclude with extends hierarchy)
        TwinClassFieldSearch colliding = new TwinClassFieldSearch()
                .setTwinClassIdExcludeMap(new HashMap<>(Map.of(a, false)));
        TwinClassFieldSearch narrowTrue = new TwinClassFieldSearch()
                .setTwinClassIdExcludeMap(new HashMap<>(Map.of(a, true)));
        fieldService.narrowSearch(colliding, narrowTrue);
        assertEquals(Map.of(a, true), colliding.getTwinClassIdExcludeMap());
    }

    @Test
    void adoptedNarrowValuesAreCopied() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();

        // an adopted set is copied: mutating the result must not pollute the caller's narrow object
        // (a narrow search instance is reused downstream — main + heads + concat children)
        Set<UUID> narrowSet = new HashSet<>(Set.of(a));
        BasicSearch narrow = new BasicSearch();
        narrow.setStatusIdExcludeList(narrowSet);
        BasicSearch main = new BasicSearch();
        twinService.narrowSearch(main, narrow);
        assertNotSame(narrowSet, main.getStatusIdExcludeList());
        main.getStatusIdExcludeList().add(b);
        assertEquals(Set.of(a), narrow.getStatusIdExcludeList());

        // an adopted map is deep-copied down to the value sets
        UUID l1 = UUID.randomUUID();
        Map<UUID, Set<UUID>> narrowMap = new HashMap<>(Map.of(l1, new HashSet<>(Set.of(a))));
        BasicSearch narrowLinks = new BasicSearch();
        narrowLinks.setDstLinksAnyOfList(narrowMap);
        BasicSearch emptyMain = new BasicSearch();
        twinService.narrowSearch(emptyMain, narrowLinks);
        assertNotSame(narrowMap, emptyMain.getDstLinksAnyOfList());
        assertNotSame(narrowMap.get(l1), emptyMain.getDstLinksAnyOfList().get(l1));
        emptyMain.getDstLinksAnyOfList().get(l1).add(b);
        assertEquals(Set.of(a), narrowLinks.getDstLinksAnyOfList().get(l1));
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void unsupportedMapValueTypeFailsScan() {
        // a @SearchFilter map whose value type is neither Set nor Boolean fails fast at scan time —
        // the legacy silent fallback to Boolean semantics resurfaced as a ClassCastException mid-request
        class BadMapSearch extends BasicSearch {
            @SearchFilter
            Map<UUID, List<UUID>> unsupported;
        }
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> twinService.narrowSearch(new BadMapSearch(), new BadMapSearch()));
        assertTrue(e.getMessage().contains("unsupported"));

        // a raw map has no resolvable value type at all
        class RawMapSearch extends BasicSearch {
            @SearchFilter
            Map raw;
        }
        assertThrows(IllegalStateException.class,
                () -> twinService.narrowSearch(new RawMapSearch(), new RawMapSearch()));
    }

    @Test
    void linkMapWithoutArityNameFailsScan() {
        // the AnyOf/AllOf arity of a link map is derived from the field name — a name that matches
        // neither convention fails fast instead of silently picking a narrowing mode
        class WeirdLinkSearch extends BasicSearch {
            @SearchFilter
            Map<UUID, Set<UUID>> linksWhatever;
        }
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> twinService.narrowSearch(new WeirdLinkSearch(), new WeirdLinkSearch()));
        assertTrue(e.getMessage().contains("linksWhatever"));
    }
}
