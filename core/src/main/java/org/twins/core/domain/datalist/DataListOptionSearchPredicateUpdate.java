package org.twins.core.domain.datalist;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.HashMap;
import java.util.UUID;

/**
 * Update command for one configured search predicate row. Null fields keep the current values;
 * a null/zero featurer id with non-empty params updates params on the current featurer.
 */
@Data
@Accessors(chain = true)
public class DataListOptionSearchPredicateUpdate {
    private UUID id;
    private Integer finderFeaturerId;
    private HashMap<String, String> finderParams;
}
