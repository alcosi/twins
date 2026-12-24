package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.search.TwinSearchPredicateEntity;

@Data
@Accessors(chain = true)
public class TwinSearchPredicateSave {
    private TwinSearchPredicateEntity twinSearchPredicate;
}
