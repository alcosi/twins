package org.twins.core.domain.datalist;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.UUID;

/**
 * Duplicate command for one configured search predicate row. The copy gets a new id and lands
 * under {@code targetSearchId} — when null, under the original predicate's search.
 */
@Data
@Accessors(chain = true)
public class DataListOptionSearchPredicateDuplicate {
    private UUID originalPredicateId;
    private UUID targetSearchId;
}
