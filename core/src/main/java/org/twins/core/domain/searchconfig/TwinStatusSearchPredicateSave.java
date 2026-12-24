package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;

@Data
@Accessors(chain = true)
public class TwinStatusSearchPredicateSave {
    private TwinStatusSearchPredicateEntity twinStatusSearchPredicate;
}
