package org.twins.core.service.face;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.context.ContextService;

import java.util.*;

/**
 * The single mechanism behind every {@code *SearchParams} companion of a face config: the params a face config
 * row (a widget, an option, a form field, a counter) sends with its configured search are collected from a
 * configured search context — the {@code context} row its {@code *_search_context_id} column points at
 * ({@code face_wt001.search_context_id} is the reference). A standalone service on purpose - the same
 * cross-entity idiom as {@link FaceCounterBadgeService}: any consumer (regardless of its service hierarchy)
 * calls it with its context ids, no inheritance wiring.
 * <p>
 * A widget without a configured context keeps the params its own service assembles (the pointed twin
 * restriction of WT008 / WT012, the empty maps of the rest) - {@link #merge} overlays the collected values on
 * that base, a configured context wins on key conflicts.
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceSearchContextService {
    private final ContextService contextService;
    private final FaceService faceService;

    /**
     * Collects the params of the given search contexts for the current request twin - one
     * {@code collectContextsForTwin} call for the whole collection (collector configs shared by several
     * contexts run once). Contexts without collectors are absent from the result.
     *
     * @throws ServiceException POINTER_ON_NULL when a context is requested but the request has no current twin
     *                          (a configured search context requires a twin to collect against)
     */
    public Map<UUID, Map<String, String>> collect(Collection<UUID> contextIds) throws ServiceException {
        if (contextIds == null || contextIds.isEmpty())
            return Map.of();
        TwinEntity currentTwin = faceService.getRequestFacePointers().getCurrentTwin();
        if (currentTwin == null)
            throw new ServiceException(ErrorCodeTwins.POINTER_ON_NULL, "configured search context requires a current twin");
        return contextService.collectContextsForTwin(Set.copyOf(contextIds), currentTwin);
    }

    /**
     * The params of one configured search: the base map the calling service assembles (its default params -
     * e.g. the pointed twin restriction), overlaid with what the configured context collected. The context
     * wins on key conflicts - configuring a context takes control of the params; a null context returns the
     * base as is, so a config row without a context keeps its default behavior.
     */
    public Map<String, String> merge(UUID searchContextId, Map<String, String> base) throws ServiceException {
        if (searchContextId == null)
            return base;
        Map<String, String> collected = collect(Set.of(searchContextId)).getOrDefault(searchContextId, Map.of());
        Map<String, String> merged = new HashMap<>(base);
        merged.putAll(collected);
        return merged;
    }
}
