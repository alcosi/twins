package org.twins.core.service.face;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.twins.core.dao.face.FaceCounterBadgeOwner;
import org.twins.core.service.twin.TwinSearchConfigService;

import java.util.*;

/**
 * Counter badges for {@link FaceCounterBadgeOwner} config rows (navbar menu items, page tabs,
 * ...): counting from the saved twin search and aggregation from direct children. A standalone
 * service on purpose - the same cross-entity idiom as {@code resourceService.load(...)} /
 * {@code twinService.load(...)}: any consumer (regardless of its service hierarchy) calls it
 * with its badge owner entities, no inheritance wiring.
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceCounterBadgeService {
    private final TwinSearchConfigService twinSearchConfigService;

    public <E extends FaceCounterBadgeOwner> void loadCounters(E src) {
        loadCounters(Collections.singletonList(src));
    }

    /**
     * Fills the transient counter badge of every variant with counterTwinSearchId set. Each distinct
     * search is counted once through the configured pipeline (the header is resolved inside);
     * variants without a configured search keep counter null. A failing search degrades to a null
     * counter (logged) instead of failing the whole request. Variants with counterAggregate
     * are resolved separately by {@link #aggregateCounter(Object)}, after children counters are filled.
     */
    public <E extends FaceCounterBadgeOwner> void loadCounters(Collection<E> srcList) {
        Map<UUID, Long> counts = new HashMap<>();
        for (E item : srcList) {
            if (item.getCounter() != null)
                continue;
            UUID searchId = item.getCounterTwinSearchId();
            if (searchId == null)
                continue;
            if (!counts.containsKey(searchId))
                counts.put(searchId, countSafely(searchId));
            item.setCounter(counts.get(searchId));
        }
    }

    private Long countSafely(UUID searchId) {
        try {
            return twinSearchConfigService.countConfigured(searchId, null, null);
        } catch (Exception e) {
            log.warn("Counter badge failed for twin search {}", searchId, e);
            return null;
        }
    }

    /**
     * Computes the counter badge as the sum of direct children counters, for variants with
     * counterAggregate enabled and no own counterTwinSearchId (an own search always wins).
     * Must be called after children counters are already filled (i.e. after the children
     * collection was processed by the mapper), so no extra DB queries are needed here.
     * The badge stays null when no child produced a counter.
     */
    public <E extends FaceCounterBadgeOwner> void aggregateCounter(E src) {
        if (src.getCounter() != null
                || src.getCounterTwinSearchId() != null
                || !Boolean.TRUE.equals(src.getCounterAggregate())
                || src.getChildren() == null)
            return;
        long sum = 0;
        boolean any = false;
        for (FaceCounterBadgeOwner child : src.getChildren()) {
            if (child.getCounter() != null) {
                sum += child.getCounter();
                any = true;
            }
        }
        if (any)
            src.setCounter(sum);
    }
}
