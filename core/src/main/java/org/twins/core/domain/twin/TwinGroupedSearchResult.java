package org.twins.core.domain.twin;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

/**
 * The outcome of the grouped twin search — the same tree at three phases:
 * {@link #groups} — the root groups as assembled (grouping order);
 * {@link #allGroups} — every group of every level as a flat list, filled by the assembly (used for
 * batch key-entity loading and i18n id collection without a second tree walk);
 * {@link #sortedGroups} — the root groups after the level sorts were applied: the response view.
 * The sort is in place, so this is the same tree as {@link #groups}, named by phase.
 */
@Data
@Accessors(chain = true)
public class TwinGroupedSearchResult {
    private List<TwinGroup> groups = new ArrayList<>();
    private List<TwinGroup> allGroups = new ArrayList<>();
    private List<TwinGroup> sortedGroups;
}
