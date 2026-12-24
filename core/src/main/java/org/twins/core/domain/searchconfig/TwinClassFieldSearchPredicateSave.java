package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;

@Data
@Accessors(chain = true)
public class TwinClassFieldSearchPredicateSave {
    private TwinClassFieldSearchPredicateEntity twinClassFieldSearchPredicate;
}
