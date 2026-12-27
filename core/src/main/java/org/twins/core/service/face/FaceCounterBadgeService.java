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
    private final FaceSearchContextService faceSearchContextService;

    public <E extends FaceCounterBadgeOwner> void loadCounters(E src) {
        loadCounters(Collections.singletonList(src));
    }

    /**
     * Fills the transient counter badge of every variant with counterTwinSearchId set, and the counter search
     * params of EVERY variant (empty without a configured context) — the map rides the rendering DTO next to
     * counterTwinSearchId, so the FE may recount a single badge through the same configured search. Each
     * distinct search + search context pair is counted once through the configured pipeline (the header is
     * resolved inside); variants without a configured search keep counter null. A variant with a
     * counterTwinSearchContextId gets its search counted with the params the context collected for the
     * current request twin (collected once for the whole collection; a failing collection degrades to no
     * params, logged - like a failing search). A failing search degrades to a null counter (logged)
     * instead of failing the whole request. Variants with counterAggregate are resolved separately by
     * {@link #aggregateCounter(Object)}, after children counters are filled.
     */
    public <E extends FaceCounterBadgeOwner> void loadCounters(Collection<E> srcList) {
        Map<String, Long> counts = new HashMap<>(); // searchId + '#' + contextId -> count
        Map<UUID, Map<String, String>> contextParams = collectContextParams(srcList);
        for (E item : srcList) {
            UUID contextId = item.getCounterTwinSearchContextId();
            item.setCounterTwinSearchParams(contextId == null ? Map.of() : contextParams.getOrDefault(contextId, Map.of()));
            if (item.getCounter() != null)
                continue;
            UUID searchId = item.getCounterTwinSearchId();
            if (searchId == null)
                continue;
            String countKey = searchId + "#" + contextId;
            if (!counts.containsKey(countKey))
                counts.put(countKey, countSafely(searchId, contextId == null ? null : contextParams.get(contextId)));
            item.setCounter(counts.get(countKey));
        }
    }

    /**
     * The params of the counter search contexts of the collection, collected for the current request twin -
     * one collection call for the whole list. Degrades to an empty map on any failure (logged): a badge must
     * not break the request, the searches then count with no params.
     */
    private <E extends FaceCounterBadgeOwner> Map<UUID, Map<String, String>> collectContextParams(Collection<E> srcList) {
        Set<UUID> contextIds = new HashSet<>();
        for (E item : srcList) {
            if (item.getCounterTwinSearchId() != null && item.getCounterTwinSearchContextId() != null)
                contextIds.add(item.getCounterTwinSearchContextId());
        }
        if (contextIds.isEmpty())
            return Map.of();
        try {
            return faceSearchContextService.collect(contextIds);
        } catch (Exception e) {
            log.warn("Counter badge context collection failed, counting without params", e);
            return Map.of();
        }
    }

    private Long countSafely(UUID searchId, Map<String, String> params) {
        try {
            return twinSearchConfigService.countConfigured(searchId, params, null);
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
