package org.twins.core.domain.twin;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/**
 * Batch update item for a twin configured search. Null fields keep the current entity values;
 * a null predicates/sorts list keeps the current rows, a non-null list replaces them all.
 */
@Data
@Accessors(chain = true)
public class TwinSearchConfigUpdate {
    private UUID id;
    private String name;
    private String description;
    private UUID permissionId;
    private UUID twinSearchAliasId;
    private Boolean forceSorting;
    private UUID headTwinSearchId;
    private Integer executorFeaturerId;
    private HashMap<String, String> executorParams;
    private List<TwinSearchConfigCreate.PredicateItem> predicates;
    private List<TwinSearchConfigCreate.SortItem> sorts;
}
