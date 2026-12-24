package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;

@Data
@Accessors(chain = true)
public class DataListOptionSearchPredicateSave {
    private DataListOptionSearchPredicateEntity dataListOptionSearchPredicate;
}
