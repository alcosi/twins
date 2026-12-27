package org.twins.core.service.twinclassfield;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateRepository;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateCreate;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.classfield.finder.FieldFinder;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinClassFieldSearchPredicateService extends EntitySecureFindServiceImpl<TwinClassFieldSearchPredicateEntity> {
    private final TwinClassFieldSearchPredicateRepository twinClassFieldSearchPredicateRepository;
    @Lazy
    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;

    @Override
    public CrudRepository<TwinClassFieldSearchPredicateEntity, UUID> entityRepository() {
        return twinClassFieldSearchPredicateRepository;
    }

    @Override
    public Function<TwinClassFieldSearchPredicateEntity, UUID> entityGetIdFunction() {
        return TwinClassFieldSearchPredicateEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinClassFieldSearchPredicateEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // the row has no domain of its own: it is readable only when its twin class field search config is (the load runs the parent read check)
        loadTwinClassFieldSearch(entity);
        if (entity.getTwinClassFieldSearch() == null) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.logNormal() + " has no accessible twin class field search config");
            return true;
        }
        return false;
    }

    @Override
    public boolean validateEntity(TwinClassFieldSearchPredicateEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getTwinClassFieldSearchId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty twinClassFieldSearchId");
        if (entity.getFieldFinderFeaturerId() == null)
            return logErrorAndReturnFalse(entity.logNormal() + " empty fieldFinderFeaturerId");
        return true;
    }

    public void loadTwinClassFieldSearch(TwinClassFieldSearchPredicateEntity entity) throws ServiceException {
        loadTwinClassFieldSearch(Collections.singletonList(entity));
    }

    public void loadTwinClassFieldSearch(Collection<TwinClassFieldSearchPredicateEntity> entities) throws ServiceException {
        twinClassFieldSearchConfigService.load(entities,
                TwinClassFieldSearchPredicateEntity::getTwinClassFieldSearchId,
                TwinClassFieldSearchPredicateEntity::getTwinClassFieldSearch,
                TwinClassFieldSearchPredicateEntity::setTwinClassFieldSearch);
    }

    /** The row is editable only when its twin class field search config is (system rows are read-only). */
    private void checkEditable(TwinClassFieldSearchPredicateEntity entity) throws ServiceException {
        if (entity.getTwinClassFieldSearch() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " has no accessible twin class field search config");
        twinClassFieldSearchConfigService.checkEditable(entity.getTwinClassFieldSearch());
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassFieldSearchPredicateEntity> createTwinClassFieldSearchPredicates(List<TwinClassFieldSearchPredicateCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        // one bulk read of the parents: also the domain read check for every referenced twin class field search config
        Kit<TwinClassFieldSearchEntity, UUID> parentKit = twinClassFieldSearchConfigService.findEntitiesSafe(createList.stream()
                .map(create -> create.getTwinClassFieldSearchPredicate().getTwinClassFieldSearchId())
                .collect(Collectors.toSet()));
        List<TwinClassFieldSearchPredicateEntity> entities = new ArrayList<>(createList.size());
        for (TwinClassFieldSearchPredicateCreate create : createList) {
            TwinClassFieldSearchPredicateEntity entity = create.getTwinClassFieldSearchPredicate();
            entity.setTwinClassFieldSearch(parentKit.get(entity.getTwinClassFieldSearchId()));
            checkEditable(entity);
            HashMap<String, String> fieldFinderParams = entity.getFieldFinderParams() != null ? entity.getFieldFinderParams() : new HashMap<>();
            featurerService.checkValid(entity.getFieldFinderFeaturerId(), fieldFinderParams, FieldFinder.class);
            entity.setFieldFinderParams(featurerService.prepareForStore(entity.getFieldFinderFeaturerId(), fieldFinderParams));
            entity.setId(UuidUtils.generate());
            entities.add(entity);
        }
        List<TwinClassFieldSearchPredicateEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassFieldSearchPredicateEntity> updateTwinClassFieldSearchPredicates(List<TwinClassFieldSearchPredicateUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<TwinClassFieldSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getTwinClassFieldSearchPredicate().getId())
                .collect(Collectors.toList()));
        loadTwinClassFieldSearch(dbEntitiesKit.getList());
        ChangesHelperMulti<TwinClassFieldSearchPredicateEntity> changes = new ChangesHelperMulti<>();
        for (TwinClassFieldSearchPredicateUpdate update : updateList) {
            TwinClassFieldSearchPredicateEntity src = update.getTwinClassFieldSearchPredicate();
            TwinClassFieldSearchPredicateEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFeaturerFieldStrict(dbEntity, src.getFieldFinderFeaturerId(), src.getFieldFinderParams(),
                    TwinClassFieldSearchPredicateEntity::getFieldFinderFeaturerId, TwinClassFieldSearchPredicateEntity::setFieldFinderFeaturerId,
                    TwinClassFieldSearchPredicateEntity::getFieldFinderParams, TwinClassFieldSearchPredicateEntity::setFieldFinderParams,
                    TwinClassFieldSearchPredicateEntity.Fields.fieldFinderFeaturerId, TwinClassFieldSearchPredicateEntity.Fields.fieldFinderParams,
                    FieldFinder.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteTwinClassFieldSearchPredicates(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<TwinClassFieldSearchPredicateEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        loadTwinClassFieldSearch(dbEntitiesKit.getList());
        for (TwinClassFieldSearchPredicateEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        deleteSafe(dbEntitiesKit.getIdSet());
    }
}
