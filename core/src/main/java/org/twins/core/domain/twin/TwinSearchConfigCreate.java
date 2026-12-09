package org.twins.core.domain.twin;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.enums.SortDirection;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/**
 * Batch create item for a twin configured search (twin_search header + predicates + sort rows).
 * The executor featurer must resolve to a TwinSearchExecutor (defaults to the by-predicates
 * executor when omitted), each predicate's finder featurer to a TwinFinder; params are
 * featurer-specific hstore values. Sorts land as twin_search_sort rows, their list index
 * becomes the {@code order} column.
 */
@Data
@Accessors(chain = true)
public class TwinSearchConfigCreate {
    private String name;
    private String description;
    private UUID permissionId;
    private UUID twinSearchAliasId;
    private Boolean forceSorting;
    private UUID headTwinSearchId;
    private Integer executorFeaturerId;
    private HashMap<String, String> executorParams;
    private List<PredicateItem> predicates;
    private List<SortItem> sorts;

    @Data
    @Accessors(chain = true)
    public static class PredicateItem {
        private Integer finderFeaturerId;
        private HashMap<String, String> finderParams;
        private String description;
    }

    @Data
    @Accessors(chain = true)
    public static class SortItem {
        private UUID twinClassFieldId;
        private SortDirection direction;
    }
}
