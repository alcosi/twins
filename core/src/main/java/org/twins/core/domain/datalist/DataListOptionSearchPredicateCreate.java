package org.twins.core.domain.datalist;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.HashMap;
import java.util.UUID;

/**
 * Create command for one configured search predicate row (data_list_option_search_predicate).
 */
@Data
@Accessors(chain = true)
public class DataListOptionSearchPredicateCreate {
    private UUID searchId;
    private Integer finderFeaturerId;
    private HashMap<String, String> finderParams;
}
