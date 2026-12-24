package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;

@Data
@Accessors(chain = true)
public class TwinClassSearchPredicateSave {
    private TwinClassSearchPredicateEntity twinClassSearchPredicate;
}
