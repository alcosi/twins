package org.twins.core.featurer.fieldtyper.storage;

import jakarta.persistence.criteria.*;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.twins.core.dao.specifications.GroupExpressionProvider;
import org.twins.core.dao.specifications.twin.TwinSpecification;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public abstract class TwinFieldStorage {
    public abstract void load(Kit<TwinEntity, UUID> twinsKit) throws ServiceException;

    public abstract boolean hasStrictValues(UUID twinClassFieldId);

    public abstract boolean isLoaded(TwinEntity twinEntity);

    public abstract void initEmpty(TwinEntity twinEntity);

    public abstract Collection<UUID> findUsedFields(UUID twinClassId, Set<UUID> twinClassFieldIdSet);

    public abstract void replaceTwinClassFieldForTwinsOfClass(UUID twinClassId, UUID fromTwinClassFieldId, UUID toTwinClassFieldId);

    public abstract void deleteTwinFieldsForTwins(Map<UUID, Set<UUID>> deleteMap);

    @Override
    public boolean equals(Object obj) {
        return super.equals(obj) || canBeMerged(obj);
    }

    /**
     * This method helps to merge storages from different twin class fields for load data.
     * For example, we have class with 10 fields. They all are simple, so we can load them all at once by on storage
     * @param o
     * @return
     */
    abstract boolean canBeMerged(Object o);

    protected boolean isSameClass(Object o) {
        return o != null && o.getClass() == this.getClass();
    }

    /**
     * GROUP BY expression for the twin count API.
     * {@code null} means this storage is not a count dimension.
     * A new storage does not compile until it decides: return a column group, or {@code null}.
     * A storage that keeps several rows of one field on one twin (a multiple datalist) decides
     * itself whether to count each twin once per group.
     */
    public abstract GroupExpressionProvider<TwinEntity> countGroup(TwinClassFieldEntity field) throws ServiceException;

    /**
     * Entity class this storage's count-group values REFER to, for reference storages only:
     * the data list option / user / linked twin class. Used to wrap group values into EntityRef
     * for the relatedObjects resolution. {@code null} (the default) means the group value is
     * a scalar, not an entity reference — scalar storages must NOT return their row entity class
     * here: the consumer treats any non-null result as the referenced entity class.
     */
    public Class<?> getReferencedEntityType() {
        return null;
    }

    protected final GroupExpressionProvider<TwinEntity> countGroupByColumn(UUID fieldId, String collection, String attribute) {
        return countGroupByColumn(fieldId, collection, attribute, false);
    }

    protected final GroupExpressionProvider<TwinEntity> countGroupByColumn(UUID fieldId, String collection, String attribute, boolean distinct) {
        return new GroupExpressionProvider<>() {
            @Override
            public Expression<?> apply(Root<TwinEntity> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
                return TwinSpecification.getOrCreateFieldJoin(root, cb, fieldId, collection, JoinType.LEFT).get(attribute);
            }

            @Override
            public boolean isDistinctGroup() {
                return distinct;
            }
        };
    }

    /**
     * GROUP BY expression over a kit-backed collection (tags, markers): those rows carry no
     * twinClassFieldId discriminator, so the collection joins without the per-field ON filter.
     */
    protected final GroupExpressionProvider<TwinEntity> countGroupByCollection(String collection, String attribute, boolean distinct) {
        return new GroupExpressionProvider<>() {
            @Override
            public Expression<?> apply(Root<TwinEntity> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
                return TwinSpecification.getOrCreateCollectionJoin(root, collection, JoinType.LEFT).get(attribute);
            }

            @Override
            public boolean isDistinctGroup() {
                return distinct;
            }
        };
    }
}
