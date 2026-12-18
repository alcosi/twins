package org.twins.core.domain.search;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

import java.util.UUID;

/**
 * Sort field reference for twin searches: the twinClassFieldId plus the optionally preloaded
 * field metadata (batch-filled before sort resolution — see
 * {@code TwinClassFieldService#loadTwinClassFieldsForTwinSorts}). The direction is not here:
 * sorts travel as {@code Map<TwinSort, SortDirection>} whose iteration order is the ORDER BY
 * precedence. Equality is by field id only, so a map key stays stable when the metadata gets
 * attached to an already inserted key.
 */
@Data
@Accessors(chain = true)
public class TwinSort {
    UUID twinClassFieldId;
    @EqualsAndHashCode.Exclude
    TwinClassFieldEntity twinClassField;
}
