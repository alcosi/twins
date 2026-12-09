package org.twins.core.domain.twinclass;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.HashMap;

/**
 * Batch create item for a configured search (twin_class_field_search header).
 * The sorter featurer must resolve to a FieldSorter; params are featurer-specific
 * hstore values. Predicates are managed via the dedicated predicate API.
 */
@Data
@Accessors(chain = true)
public class TwinClassFieldSearchConfigCreate {
    private String name;
    private Boolean forceSorting;
    private Integer sorterFeaturerId;
    private HashMap<String, String> sorterParams;
}
