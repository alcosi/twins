package org.twins.core.domain.twin;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.search.BasicSearch;

import java.util.List;
import java.util.Set;

@Data
@Accessors(chain = true)
public class TwinGroupedSearch {
    private BasicSearch search;
    private List<TwinGroupLevel> levels;
    private List<TwinMemberSort> memberSorts;
    private Set<TwinClassFieldEntity> allLevelFields;
}
