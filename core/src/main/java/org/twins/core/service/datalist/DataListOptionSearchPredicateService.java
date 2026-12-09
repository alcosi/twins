package org.twins.core.service.datalist;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateRepository;
import org.twins.core.domain.datalist.DataListOptionSearchPredicateCreate;
import org.twins.core.domain.datalist.DataListOptionSearchPredicateDuplicate;
import org.twins.core.domain.datalist.DataListOptionSearchPredicateUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.datalist.finder.DataListOptionFinder;

import java.util.*;
import java.util.function.Function;

/**
 * Management-plane service for data list option configured search predicates: batch create/update/
 * duplicate plus the canonical batch kit load used by the parent config DTO mapping.
 * Write operations resolve the parent search and reject system (domain_id IS NULL) parents —
 * duplicate the search into your domain first.
 */
@Service
@RequiredArgsConstructor
public class DataListOptionSearchPredicateService extends EntitySecureFindServiceImpl<DataListOptionSearchPredicateEntity> {
    private final DataListOptionSearchPredicateRepository dataListOptionSearchPredicateRepository;
    private final DataListOptionSearchConfigService dataListOptionSearchConfigService;

    @Override
    public CrudRepository<DataListOptionSearchPredicateEntity, UUID> entityRepository() {
        return dataListOptionSearchPredicateRepository;
    }

    @Override
    public Function<DataListOptionSearchPredicateEntity, UUID> entityGetIdFunction() {
        return DataListOptionSearchPredicateEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(DataListOptionSearchPredicateEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        var parent = dataListOptionSearchConfigService.findEntity(entity.getDataListOptionSearchId(),
                EntitySmartService.FindMode.ifEmptyThrows, EntitySmartService.ReadPermissionCheckMode.none, EntitySmartService.EntityValidateMode.none);
        return dataListOptionSearchConfigService.isEntityReadDenied(parent, readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(DataListOptionSearchPredicateEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    /**
     * Batch predicate load for the management API DTO mapping (N+1 prevention): fills the parent
     * entities' transient {@code predicateKit} via a single query (canonical loadKit pattern).
     */
    public void loadPredicates(Collection<DataListOptionSearchEntity> searches) {
        loadKit(searches,
                DataListOptionSearchEntity::getId,
                DataListOptionSearchEntity::getPredicateKit,
                DataListOptionSearchEntity::setPredicateKit,
                dataListOptionSearchPredicateRepository::findByDataListOptionSearchIdIn,
                DataListOptionSearchPredicateEntity::getId,
                DataListOptionSearchPredicateEntity::getDataListOptionSearchId,
                DataListOptionSearchPredicateEntity::setDataListOptionSearch);
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<DataListOptionSearchPredicateEntity> createPredicates(List<DataListOptionSearchPredicateCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList)) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_CREATE_REQUEST_EMPTY, "predicate create request has no items");
        }
        Map<UUID, DataListOptionSearchEntity> parents = loadParents(createList.stream().map(DataListOptionSearchPredicateCreate::getSearchId).toList());
        List<DataListOptionSearchPredicateEntity> predicates = new ArrayList<>(createList.size());
        for (var create : createList) {
            HashMap<String, String> finderParams = create.getFinderParams() != null ? create.getFinderParams() : new HashMap<>();
            validateAndPrepareFeaturer(create.getFinderFeaturerId(), finderParams, DataListOptionFinder.class);
            var predicate = new DataListOptionSearchPredicateEntity()
                    .setId(UuidUtils.generate())
                    .setDataListOptionSearchId(parents.get(create.getSearchId()).getId())
                    .setOptionFinderFeaturerId(create.getFinderFeaturerId())
                    .setOptionFinderParams(finderParams);
            validateEntityAndThrow(predicate, EntitySmartService.EntityValidateMode.beforeSave);
            predicates.add(predicate);
        }
        dataListOptionSearchPredicateRepository.saveAll(predicates);
        return predicates;
    }

    /**
     * Batch update with null-keeps-current semantics per field. A null/0 featurer id with non-empty
     * params revalidates params against the current featurer (params-only update).
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<DataListOptionSearchPredicateEntity> updatePredicates(List<DataListOptionSearchPredicateUpdate> updates) throws ServiceException {
        if (CollectionUtils.isEmpty(updates)) {
            return Collections.emptyList();
        }
        Set<UUID> ids = new HashSet<>(updates.size());
        for (var update : updates) {
            if (update.getId() == null || !ids.add(update.getId())) {
                throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_DUPLICATE_ID, "duplicate or empty predicate id in update batch: " + update.getId());
            }
        }
        Kit<DataListOptionSearchPredicateEntity, UUID> predicatesKit = findEntitiesSafe(new ArrayList<>(ids));
        loadParents(predicatesKit.getList().stream().map(DataListOptionSearchPredicateEntity::getDataListOptionSearchId).toList());
        ChangesHelperMulti<DataListOptionSearchPredicateEntity> changes = new ChangesHelperMulti<>();
        List<DataListOptionSearchPredicateEntity> allEntities = new ArrayList<>(updates.size());
        for (var update : updates) {
            var entity = predicatesKit.get(update.getId());
            allEntities.add(entity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFeaturerField(entity, update.getFinderFeaturerId(), update.getFinderParams(),
                    DataListOptionSearchPredicateEntity::getOptionFinderFeaturerId, DataListOptionSearchPredicateEntity::setOptionFinderFeaturerId,
                    DataListOptionSearchPredicateEntity::getOptionFinderParams, DataListOptionSearchPredicateEntity::setOptionFinderParams,
                    DataListOptionSearchPredicateEntity.Fields.optionFinderFeaturerId, DataListOptionSearchPredicateEntity.Fields.optionFinderParams,
                    DataListOptionFinder.class, changesHelper);
            changes.add(entity, changesHelper);
        }
        updateSafe(changes);
        return allEntities;
    }

    /**
     * Copies predicates verbatim (new ids). A null targetSearchId copies within the original search.
     * Predicates are keyless, so this is a plain copy — not the EntityDuplicateService flow.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<DataListOptionSearchPredicateEntity> duplicatePredicates(List<DataListOptionSearchPredicateDuplicate> duplicates) throws ServiceException {
        if (CollectionUtils.isEmpty(duplicates)) {
            return Collections.emptyList();
        }
        Kit<DataListOptionSearchPredicateEntity, UUID> originalsKit = findEntitiesSafe(
                duplicates.stream().map(DataListOptionSearchPredicateDuplicate::getOriginalPredicateId).distinct().toList());
        Map<UUID, DataListOptionSearchEntity> targets = loadParents(duplicates.stream()
                .map(d -> d.getTargetSearchId() != null ? d.getTargetSearchId()
                        : originalsKit.get(d.getOriginalPredicateId()).getDataListOptionSearchId())
                .distinct().toList());
        List<DataListOptionSearchPredicateEntity> copies = new ArrayList<>(duplicates.size());
        for (var duplicate : duplicates) {
            var original = originalsKit.get(duplicate.getOriginalPredicateId());
            copies.add(new DataListOptionSearchPredicateEntity()
                    .setId(UuidUtils.generate())
                    .setDataListOptionSearchId(targets.get(duplicate.getTargetSearchId() != null ? duplicate.getTargetSearchId() : original.getDataListOptionSearchId()).getId())
                    .setOptionFinderFeaturerId(original.getOptionFinderFeaturerId())
                    .setOptionFinderParams(original.getOptionFinderParams() != null ? new HashMap<>(original.getOptionFinderParams()) : null));
        }
        dataListOptionSearchPredicateRepository.saveAll(copies);
        return copies;
    }

    /**
     * Resolves parent searches (domain-checked via the config service) and rejects system
     * (domain_id IS NULL) parents — they are read-only via API.
     */
    private Map<UUID, DataListOptionSearchEntity> loadParents(Collection<UUID> searchIds) throws ServiceException {
        Kit<DataListOptionSearchEntity, UUID> parentsKit = dataListOptionSearchConfigService.findEntitiesSafe(new ArrayList<>(new HashSet<>(searchIds)));
        Map<UUID, DataListOptionSearchEntity> parents = new HashMap<>();
        for (var parent : parentsKit.getList()) {
            dataListOptionSearchConfigService.checkSystemReadOnly(parent);
            parents.put(parent.getId(), parent);
        }
        return parents;
    }
}
