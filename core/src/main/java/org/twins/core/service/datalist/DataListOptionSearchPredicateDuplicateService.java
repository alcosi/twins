package org.twins.core.service.datalist;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataListOptionSearchPredicateDuplicateService extends EntityDuplicateService<DataListOptionSearchPredicateDuplicate, DataListOptionSearchPredicateEntity, DataListOptionSearchEntity> {
    @Lazy
    private final DataListOptionSearchPredicateService dataListOptionSearchPredicateService;
    @Lazy
    private final DataListOptionSearchConfigService dataListOptionSearchConfigService;

    @Override
    protected EntitySecureFindServiceImpl<DataListOptionSearchPredicateEntity> entityService() {
        return dataListOptionSearchPredicateService;
    }

    @Override
    protected Class<DataListOptionSearchPredicateEntity> getEntityClass() {
        return DataListOptionSearchPredicateEntity.class;
    }

    @Override
    protected DataListOptionSearchPredicateDuplicate createNewDuplicate() {
        return new DataListOptionSearchPredicateDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<DataListOptionSearchPredicateDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (DataListOptionSearchPredicateDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "data list option search predicate[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
        }
    }

    @Override
    protected EntitySecureFindServiceImpl<DataListOptionSearchEntity> entityParentService() {
        return dataListOptionSearchConfigService;
    }

    @Override
    protected Set<Class<?>> commitAfter() {
        return Set.of(DataListOptionSearchEntity.class);
    }

    @Override
    protected void loadFor(Collection<DataListOptionSearchEntity> parents) {
        dataListOptionSearchConfigService.loadPredicateKit(parents);
    }

    @Override
    protected Kit<DataListOptionSearchPredicateEntity, UUID> extractorChildren(DataListOptionSearchEntity parent) {
        return parent.getPredicateKit();
    }

    @Override
    protected UUID extractParentId(DataListOptionSearchEntity parent) {
        return parent.getId();
    }

    /** No explicit target: duplicate in place, under the data list option search config of the original. */
    @Override
    protected UUID extractOriginalParentId(DataListOptionSearchPredicateEntity original) {
        return original.getDataListOptionSearchId();
    }

    @Override
    protected void setNewParentEntity(DataListOptionSearchPredicateEntity newEntity, DataListOptionSearchEntity parentEntity) {
        newEntity
                .setDataListOptionSearchId(parentEntity.getId())
                .setDataListOptionSearch(parentEntity);
    }

    @Override
    protected DataListOptionSearchPredicateEntity createNewEntity(DataListOptionSearchPredicateDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        DataListOptionSearchPredicateEntity original = duplicate.getOriginalEntity();
        // the target data list option search config must be editable: a copy can not be added to a system (read-only) one
        dataListOptionSearchConfigService.checkEditable(duplicate.getNewParentEntity());
        return new DataListOptionSearchPredicateEntity()
                .setId(UuidUtils.generate())
                .setDataListOptionSearchId(original.getDataListOptionSearchId()) // overwritten by setNewParentEntity
                .setOptionFinderFeaturerId(original.getOptionFinderFeaturerId())
                .setOptionFinderParams(original.getOptionFinderParams() != null ? new HashMap<>(original.getOptionFinderParams()) : null);
    }
}
