package org.twins.core.domain.twinclass;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.HashMap;
import java.util.UUID;

/**
 * Batch update item for a configured search. Null fields keep the current entity values.
 * Predicates are managed via the dedicated predicate API.
 */
@Data
@Accessors(chain = true)
public class TwinClassFieldSearchConfigUpdate {
    private UUID id;
    private String name;
    private Boolean forceSorting;
    private Integer sorterFeaturerId;
    private HashMap<String, String> sorterParams;
}
