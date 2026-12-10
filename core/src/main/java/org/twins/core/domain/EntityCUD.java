package org.twins.core.domain;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.PublicCloneable;

import java.util.ArrayList;
import java.util.List;

/**
 * CUD - create, update, delete
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
public class EntityCUD<T extends PublicCloneable<T>> extends EntityCD<T> {
    private List<T> updateList;

    /**
     * Db-state entities for {@link #updateList} (which usually holds client-provided deltas).
     * Filled incrementally by EntitySecureFindServiceImpl.loadDBEntity — a CUD-level cache, so
     * multiple consumers (quota validation, classification bridges) do not re-query the db.
     */
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<T> dbEntityList;

    public boolean isEmpty() {
        return super.isEmpty() && CollectionUtils.isEmpty(updateList);
    }

    public List<T> getUpdateListSafe() {
        if (this.updateList == null) {
            this.updateList = new ArrayList<>();
        }
        return this.updateList;
    }

    public List<T> getDbEntityListSafe() {
        if (this.dbEntityList == null) {
            this.dbEntityList = new ArrayList<>();
        }
        return this.dbEntityList;
    }

    @Override
    public EntityCUD<T> clone() {
        EntityCUD<T> clone = new EntityCUD<>();
        clone.createList = cloneCreateList();
        clone.deleteList = cloneDeleteList();
        if (CollectionUtils.isNotEmpty(updateList)) {
            clone.updateList = new ArrayList<>();
            for (T entity : this.updateList) {
                clone.updateList.add(entity.clone());
            }
        }
        if (CollectionUtils.isNotEmpty(dbEntityList)) {
            // shallow: db state is read-only context, no reason to deep-clone managed entities
            clone.dbEntityList = new ArrayList<>(this.dbEntityList);
        }
        return clone;
    }
}
