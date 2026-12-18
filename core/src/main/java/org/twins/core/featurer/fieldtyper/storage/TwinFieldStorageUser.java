package org.twins.core.featurer.fieldtyper.storage;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.KitGrouped;
import org.cambium.featurer.FeaturerService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.dao.specifications.GroupExpressionProvider;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinFieldUserEntity;
import org.twins.core.dao.twin.TwinFieldUserRepository;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperUser;

import java.util.*;

@Component
@RequiredArgsConstructor
public class TwinFieldStorageUser extends TwinFieldStorageMater<TwinFieldUserEntity> {
    private final TwinFieldUserRepository twinFieldUserRepository;
    @Lazy
    private final FeaturerService featurerService;

    @Override
    protected TwinFieldUserRepository repository() {
        return twinFieldUserRepository;
    }

    @Override
    protected void assignKit(TwinEntity twin, Collection<TwinFieldUserEntity> entities) {
        twin.setTwinFieldUserKit(new KitGrouped<>(entities, TwinFieldUserEntity::getId, TwinFieldUserEntity::getTwinClassFieldId));
    }

    @Override
    public boolean isLoaded(TwinEntity twinEntity) {
        return twinEntity.getTwinFieldUserKit() != null;
    }

    @Override
    public void initEmpty(TwinEntity twinEntity) {
        twinEntity.setTwinFieldUserKit(new KitGrouped<>(TwinFieldUserEntity::getId, TwinFieldUserEntity::getTwinClassFieldId)); //not empty kit, because it's immutable, and we need kit update on field serialization
    }

    @Override
    public Collection<UUID> findUsedFields(UUID twinClassId, Set<UUID> twinClassFieldIdSet) {
        return Collections.emptyList();
    }

    @Override
    public void replaceTwinClassFieldForTwinsOfClass(UUID twinClassId, UUID fromTwinClassFieldId, UUID toTwinClassFieldId) {
        //nothing to replace
    }

    @Override
    public GroupExpressionProvider<TwinEntity> countGroup(TwinClassFieldEntity field) throws ServiceException {
        return countGroupByColumn(field.getId(), TwinEntity.Fields.fieldsUserSpecOnly, TwinFieldUserEntity.Fields.userId, isMultiple(field));
    }

    @Override
    public Class<?> getReferencedEntityType() {
        return UserEntity.class;
    }

    /**
     * A multiple user field stores one row per selected user, so the same twin matches the join
     * more than once. Count that twin once inside each user group.
     */
    private boolean isMultiple(TwinClassFieldEntity field) throws ServiceException {
        FieldTyper fieldTyper = featurerService.getFeaturer(field.getFieldTyperFeaturerId(), FieldTyper.class);
        if (!(fieldTyper instanceof FieldTyperUser)) {
            return false;
        }
        Properties properties = featurerService.extractProperties(fieldTyper, field.getFieldTyperParams());
        return FieldTyperUser.multiple.extract(properties);
    }
}
