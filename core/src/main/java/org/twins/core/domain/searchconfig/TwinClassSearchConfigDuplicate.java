package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.domain.EntityDuplicate;

@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class TwinClassSearchConfigDuplicate extends EntityDuplicate<TwinClassSearchEntity, Void> {
    private String newName; // optional, the original name by default
    private boolean duplicatePredicates = true;
}
