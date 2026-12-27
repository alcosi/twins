package org.twins.core.service.search;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.dao.search.TwinSearchSortRepository;
import org.twins.core.domain.searchconfig.TwinSearchSortCreate;
import org.twins.core.domain.searchconfig.TwinSearchSortUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinSearchSortService extends EntitySecureFindServiceImpl<TwinSearchSortEntity> {

    private final TwinSearchSortRepository twinSearchSortRepository;
    @Lazy
    private final TwinSearchConfigService twinSearchConfigService;
    @Lazy
    private final TwinClassFieldService twinClassFieldService;

    public void loadTwinClassField(TwinSearchSortEntity entity) throws ServiceException {
        loadTwinClassField(Collections.singletonList(entity));
    }

    public void loadTwinClassField(Collection<TwinSearchSortEntity> entities) throws ServiceException {
        twinClassFieldService.load(entities,
                TwinSearchSortEntity::getTwinClassFieldId,
                TwinSearchSortEntity::getTwinClassField,
                TwinSearchSortEntity::setTwinClassField);
    }

    @Override
    public CrudRepository<TwinSearchSortEntity, UUID> entityRepository() {
        return twinSearchSortRepository;
    }

    @Override
    public Function<TwinSearchSortEntity, UUID> entityGetIdFunction() {
        return TwinSearchSortEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinSearchSortEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // the row has no domain of its own: it is readable only when its twin search config is (the load runs the parent read check)
        loadSearch(entity);
        if (entity.getSearch() == null) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logNormal() + " has no accessible twin search config");
            return true;
        }
        return false;
    }

    @Override
    public boolean validateEntity(TwinSearchSortEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    public void loadSorts(TwinSearchEntity src) {
        loadSorts(Collections.singletonList(src));
    }

    /**
     * Fills sortKit per search in one query. The repository orders by {@code order} ASC (nulls last),
     * and loadKit preserves that encounter order inside each per-search kit (Kit is LinkedHashMap-backed).
     */
    public void loadSorts(Collection<TwinSearchEntity> srcList) {
        loadKit(srcList,
                TwinSearchEntity::getId,
                TwinSearchEntity::getSortKit,
                TwinSearchEntity::setSortKit,
                twinSearchSortRepository::findByTwinSearchIdInOrderByOrderAsc,
                TwinSearchSortEntity::getId,
                TwinSearchSortEntity::getTwinSearchId,
                TwinSearchSortEntity::setSearch);
    }

    public void loadSearch(TwinSearchSortEntity entity) throws ServiceException {
        loadSearch(Collections.singletonList(entity));
    }

    public void loadSearch(Collection<TwinSearchSortEntity> entities) throws ServiceException {
        twinSearchConfigService.load(entities,
                TwinSearchSortEntity::getTwinSearchId,
                TwinSearchSortEntity::getSearch,
                TwinSearchSortEntity::setSearch);
    }

    /** The row is editable only when its twin search config is (system rows are read-only). */
    private void checkEditable(TwinSearchSortEntity entity) throws ServiceException {
        if (entity.getSearch() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " has no accessible twin search config");
        twinSearchConfigService.checkEditable(entity.getSearch());
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinSearchSortEntity> createTwinSearchSorts(List<TwinSearchSortCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        // one bulk read of the parents: also the domain read check for every referenced twin search config
        Kit<TwinSearchEntity, UUID> parentKit = twinSearchConfigService.findEntitiesSafe(createList.stream()
                .map(create -> create.getTwinSearchSort().getTwinSearchId())
                .collect(Collectors.toSet()));
        // the sorted-by fields must exist and be readable from the current domain
        twinClassFieldService.findEntitiesSafe(createList.stream()
                .map(create -> create.getTwinSearchSort().getTwinClassFieldId())
                .collect(Collectors.toSet()));
        List<TwinSearchSortEntity> entities = new ArrayList<>(createList.size());
        for (TwinSearchSortCreate create : createList) {
            TwinSearchSortEntity entity = create.getTwinSearchSort();
            entity.setSearch(parentKit.get(entity.getTwinSearchId()));
            checkEditable(entity);
            if (entity.getDirection() == null)
                entity.setDirection(org.hibernate.query.SortDirection.ASCENDING);
            entity.setId(UuidUtils.generate());
            entities.add(entity);
        }
        List<TwinSearchSortEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinSearchSortEntity> updateTwinSearchSorts(List<TwinSearchSortUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<TwinSearchSortEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getTwinSearchSort().getId())
                .collect(Collectors.toList()));
        loadSearch(dbEntitiesKit.getList());
        ChangesHelperMulti<TwinSearchSortEntity> changes = new ChangesHelperMulti<>();
        for (TwinSearchSortUpdate update : updateList) {
            TwinSearchSortEntity src = update.getTwinSearchSort();
            TwinSearchSortEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            if (src.getTwinClassFieldId() != null)
                twinClassFieldService.findEntitySafe(src.getTwinClassFieldId());
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByEntity(src, dbEntity, TwinSearchSortEntity::getOrder, TwinSearchSortEntity::setOrder, TwinSearchSortEntity.Fields.order, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, TwinSearchSortEntity::getTwinClassFieldId, TwinSearchSortEntity::setTwinClassFieldId, TwinSearchSortEntity.Fields.twinClassFieldId, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, TwinSearchSortEntity::getDirection, TwinSearchSortEntity::setDirection, TwinSearchSortEntity.Fields.direction, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteTwinSearchSorts(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<TwinSearchSortEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        loadSearch(dbEntitiesKit.getList());
        for (TwinSearchSortEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        deleteSafe(dbEntitiesKit.getIdSet());
    }
}
