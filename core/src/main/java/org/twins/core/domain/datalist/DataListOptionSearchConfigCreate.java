package org.twins.core.domain.datalist;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.HashMap;

/**
 * Batch create item for a configured search (data_list_option_search header).
 * The sorter featurer must resolve to a DataListOptionSorter; params are featurer-specific
 * hstore values. Predicates are managed via the dedicated predicate API.
 */
@Data
@Accessors(chain = true)
public class DataListOptionSearchConfigCreate {
    private String name;
    private Boolean forceSorting;
    private Integer sorterFeaturerId;
    private HashMap<String, String> sorterParams;
}
