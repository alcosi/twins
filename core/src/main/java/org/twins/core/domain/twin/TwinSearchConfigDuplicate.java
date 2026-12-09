package org.twins.core.domain.twin;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.domain.EntityDuplicate;

/**
 * Duplicate descriptor for a twin configured search: copies the header (newKey becomes the new
 * name) and all its predicates and sort rows. Top-level entity — no parent.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class TwinSearchConfigDuplicate extends EntityDuplicate<TwinSearchEntity, Void> {
}
