package org.twins.core.featurer.fieldtyper.storage;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.springframework.stereotype.Component;
import org.twins.core.dao.specifications.GroupExpressionProvider;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

import java.util.*;

@Component
@RequiredArgsConstructor
public class TwinFieldStorageTwin extends TwinFieldStorage {
    @Override
    public void load(Kit<TwinEntity, UUID> twinsKit) throws ServiceException {
        //nothing to load, cause all data is already in TwinEntity
    }

    @Override
    public boolean hasStrictValues(UUID twinClassFieldId) {
        return false;
    }

    @Override
    public boolean isLoaded(TwinEntity twinEntity) {
        return true;
    }

    @Override
    public void initEmpty(TwinEntity twinEntity) {
        //nothing to init
    }

    @Override
    public Collection<UUID> findUsedFields(UUID twinClassId, Set<UUID> twinClassFieldIdSet) {
        return Collections.EMPTY_LIST;
    }

    @Override
    boolean canBeMerged(Object o) {
        return isSameClass(o);
    }

    @Override
    public void replaceTwinClassFieldForTwinsOfClass(UUID twinClassId, UUID fromTwinClassFieldId, UUID toTwinClassFieldId) {
        //nothing to replace
    }

    @Override
    public void deleteTwinFieldsForTwins(Map<UUID, Set<UUID>> deleteMap) {
        //nothing to delete
    }

    /**
     * Column-backed base fields group by their own root column (the {@code twinColumn} metadata);
     * kit-backed base fields (tags, markers) group via their dedicated storages, and everything
     * else stays a non-dimension (null). The groupable metadata mirrors the service-level contract.
     */
    @Override
    public GroupExpressionProvider<TwinEntity> countGroup(TwinClassFieldEntity field) {
        TwinEntity.BasicField basicField = TwinEntity.BasicField.convertOrNull(field.getId());
        if (basicField == null || !basicField.isTwinColumn() || !basicField.isGroupable())
            return null;
        return new GroupExpressionProvider<>() {
            @Override
            public Expression<?> apply(Root<TwinEntity> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
                return root.get(basicField.getName());
            }

            @Override
            public boolean isDistinctGroup() {
                return false;
            }
        };
    }

}
