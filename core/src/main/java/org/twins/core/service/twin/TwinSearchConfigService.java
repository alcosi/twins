package org.twins.core.service.twin;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.BooleanUtils;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.pagination.PaginationResult;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.common.util.*;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.search.*;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinRepository;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.domain.search.TwinGroupField;
import org.twins.core.domain.search.TwinSearch;
import org.twins.core.domain.search.TwinSort;
import org.twins.core.domain.searchconfig.TwinSearchConfigCreate;
import org.twins.core.domain.searchconfig.TwinSearchConfigUpdate;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.featurer.twin.executor.TwinSearchExecutor;
import org.twins.core.featurer.twin.finder.TwinFinder;
import org.twins.core.featurer.twin.sorter.TwinSorter;
import org.twins.core.service.ConfiguredSearchService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.search.TwinSearchAliasService;
import org.twins.core.service.search.TwinSearchPredicateService;
import org.twins.core.service.search.TwinSearchSortService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.lang3.BooleanUtils;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.ChangesHelper;
import org.cambium.common.util.ChangesHelperMulti;
import org.cambium.common.util.UuidUtils;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.domain.searchconfig.TwinSearchConfigCreate;
import org.twins.core.domain.searchconfig.TwinSearchConfigUpdate;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.service.permission.PermissionService;

/**
 * Configured-search service for saved twin searches (see docs/configured_search_architecture.md).
 * Two execution pipelines live here:
 * <ul>
 * <li>the inherited {@code findConfigured}/{@code countConfigured} (the standard
 * {@link ConfiguredSearchService} flow — predicates through TwinFinder featurers, sort kit via
 * {@link #addConfiguredSorting}); note it does not yet support head_twin_search_id (head search
 * and concat executors are ignored) — except {@code findConfiguredIds}, which is overridden
 * below to stay head-search-aware;</li>
 * <li>the twin-specific executor pipeline ({@link #findTwins(UUID, Map, BasicSearch, Map, SimplePagination)}):
 * the header selects a {@link TwinSearchExecutor} featurer that owns query building
 * ({@link #toBasicSearch}/{@link #resolveSorts}) and execution — supports head_twin_search_id and
 * pluggable executors (e.g. concat).</li>
 * </ul>
 * Alias resolution and multi-search dispatch live in
 * {@link org.twins.core.service.search.TwinSearchAliasService}.
 */
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@RequiredArgsConstructor
public class TwinSearchConfigService extends ConfiguredSearchService<TwinSearchEntity, TwinSearchPredicateEntity, BasicSearch, TwinEntity, TwinSort, TwinGroupField> {
    private final TwinSearchRepository twinSearchRepository;
    private final TwinSearchPredicateRepository twinSearchPredicateRepository;
    private final TwinRepository twinRepository;
    private final TwinSearchService twinSearchService;
    private final TwinSearchSortService twinSearchSortService;
    private final TwinSearchPredicateService twinSearchPredicateService;
    private final TwinClassFieldService twinClassFieldService;
    @Lazy
    private final TwinSearchAliasService twinSearchAliasService;
    private final TwinSearchSortRepository twinSearchSortRepository;
    @Lazy
    private final PermissionService permissionService;

    @Override
    public CrudRepository<TwinSearchEntity, UUID> entityRepository() {
        return twinSearchRepository;
    }

    @Override
    public Function<TwinSearchEntity, UUID> entityGetIdFunction() {
        return TwinSearchEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinSearchEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // NULL domain_id = global (system) search, readable cross-domain; see V1.4.xxx.02 migration
        return checkDomainAccessDenied(entity.getDomainId(), entity.logShort(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(TwinSearchEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    protected UUID unlimitedSearchId() {
        return SystemIds.TwinSearch.UNLIMITED;
    }

    @Override
    protected List<TwinSearchPredicateEntity> loadPredicates(TwinSearchEntity searchEntity) {
        return twinSearchPredicateRepository.findByTwinSearchId(searchEntity.getId());
    }

    /**
     * TwinFinder featurers are declared on {@link TwinSearch}; {@link BasicSearch} inherits it, so
     * every finder safely consumes the narrower search object (consumer-side downcast).
     */
    @Override
    @SuppressWarnings("unchecked")
    protected Class<? extends SearchFinder<BasicSearch>> finderClass() {
        return (Class<? extends SearchFinder<BasicSearch>>) (Class<?>) TwinFinder.class;
    }

    /**
     * Twin saved searches store sorting as twin_search_sort rows (one TwinSorter featurer per sorted
     * twin class field) — no single SearchSorter exists; the overridden {@link #addConfiguredSorting}
     * applies them, so this hook is never consulted by the flow.
     */
    @Override
    protected Class<? extends SearchSorter<TwinEntity>> sorterClass() {
        return null;
    }

    @Override
    protected JpaSpecificationExecutor<TwinEntity> searchExecutor() {
        return twinRepository;
    }

    @Override
    protected TwinSearchService entitySearchService() {
        return twinSearchService;
    }

    /**
     * Applies the configured twin_search_sort rows (each via its own TwinSorter featurer) when sorting
     * is forced or the client did not request a sort; client sorts are TwinSort key→direction maps
     * applied via the base {@link #addClientSorting}. Replaces the base sorter-featurer resolution,
     * which does not exist for twin searches. Sort precedence: client sorts > configured sorts
     * (unless force_sorting) > entity default.
     */
    @Override
    protected Specification<TwinEntity> addConfiguredSorting(BasicSearch mainSearch, Map<TwinSort, SortDirection> clientSorts, SimplePagination pagination, Specification<TwinEntity> spec) throws ServiceException {
        TwinSearchEntity searchEntity = mainSearch.getConfiguredSearch();
        boolean hasClientSorts = MapUtils.isNotEmpty(clientSorts);
        if (searchEntity != null && (Boolean.TRUE.equals(searchEntity.getForceSorting()) || !hasClientSorts)) {
            twinSearchSortService.loadSorts(searchEntity);
            if (KitUtils.isNotEmpty(searchEntity.getSortKit())) {
                // hibernate directions stay as-is here: the TwinSorter featurer API takes them
                Map<TwinSort, org.hibernate.query.SortDirection> sorts = new LinkedHashMap<>();
                for (TwinSearchSortEntity sortEntity : searchEntity.getSortKit().getList())
                    sorts.put(new TwinSort().setTwinClassFieldId(sortEntity.getTwinClassFieldId()), sortEntity.getDirection());
                twinSearchService.loadTwinClassField(sorts.keySet());
                boolean sortApplied = false;
                for (Map.Entry<TwinSort, org.hibernate.query.SortDirection> twinSort : sorts.entrySet()) {
                    TwinClassFieldEntity twinClassField = twinSort.getKey().getTwinClassField();
                    TwinSorter sorter = featurerService.getFeaturer(twinClassField.getTwinSorterFeaturerId(), TwinSorter.class);
                    var sortFunction = sorter.createSort(twinClassField.getTwinSorterParams(), twinClassField, twinSort.getValue());
                    if (sortFunction != null) {
                        spec = sortFunction.apply(spec);
                        sortApplied = true;
                    }
                }
                if (sortApplied)
                    return spec;
            }
        }
        if (hasClientSorts) {
            return addClientSorting(clientSorts, pagination, spec);
        }
        // No configured sort applied and the client did not request one: entity default sort keeps
        // offset pagination deterministic.
        Specification<TwinEntity> defaultSort = createDefaultSortSpecification(authService.getApiUser().getLocale());
        if (defaultSort != null)
            spec = spec.and(defaultSort);
        return spec;
    }

    //***********************************************************************//
    //                        Transient relation loads                      //
    //***********************************************************************//

    public void loadPermission(TwinSearchEntity entity) throws ServiceException {
        loadPermission(Collections.singleton(entity));
    }

    public void loadPermission(Collection<TwinSearchEntity> entityCollection) throws ServiceException {
        permissionService.load(
                entityCollection,
                TwinSearchEntity::getPermissionId,
                TwinSearchEntity::getPermission,
                TwinSearchEntity::setPermission);
    }

    public void loadTwinSearchAlias(TwinSearchEntity entity) throws ServiceException {
        loadTwinSearchAlias(Collections.singleton(entity));
    }

    public void loadTwinSearchAlias(Collection<TwinSearchEntity> entityCollection) throws ServiceException {
        twinSearchAliasService.load(
                entityCollection,
                TwinSearchEntity::getTwinSearchAliasId,
                TwinSearchEntity::getTwinSearchAlias,
                TwinSearchEntity::setTwinSearchAlias);
    }

    public void loadHeadTwinSearch(TwinSearchEntity entity) throws ServiceException {
        loadHeadTwinSearch(Collections.singleton(entity));
    }

    public void loadHeadTwinSearch(Collection<TwinSearchEntity> entityCollection) throws ServiceException {
        load(
                entityCollection,
                TwinSearchEntity::getHeadTwinSearchId,
                TwinSearchEntity::getHeadTwinSearch,
                TwinSearchEntity::setHeadTwinSearch);
    }

    //***********************************************************************//
    //           Saved-search execution pipeline (TwinSearchExecutor)        //
    //***********************************************************************//

    /**
     * Executes the saved search by id through its configured {@link TwinSearchExecutor} featurer
     * (the executor pipeline — supports head_twin_search_id and pluggable executors).
     * {@link SystemIds.TwinSearch#UNLIMITED} short-circuits to the free search: no configured
     * pipeline, client sorts go straight to the free execution.
     */
    public PaginationResult<TwinEntity> findTwins(UUID searchId, Map<String, String> namedParamsMap, BasicSearch searchNarrow, Map<TwinSort, SortDirection> sorts, SimplePagination pagination) throws ServiceException {
        if (SystemIds.TwinSearch.UNLIMITED.equals(searchId)) {
            // base search handles a null narrow (fresh search) and an empty sort map (entity default)
            return twinSearchService.search(searchNarrow, pagination, sorts);
        }
        return findTwins(findEntitySafe(searchId), namedParamsMap, searchNarrow, sorts, pagination);
    }

    public PaginationResult<TwinEntity> findTwins(TwinSearchEntity twinSearchEntity, Map<String, String> namedParamsMap, BasicSearch searchNarrow, Map<TwinSort, SortDirection> sorts, SimplePagination pagination) throws ServiceException {
        PaginationUtils.validPagination(pagination);
        return twinSearchExecutor(twinSearchEntity).execute(twinSearchEntity, namedParamsMap, searchNarrow, sorts, pagination);
    }

    /**
     * Counts one saved search through its own executor (recursion-guarded). Unlike the inherited
     * {@code countConfigured(UUID, ...)} this supports head_twin_search_id and concat executors.
     */
    public long countConfigured(TwinSearchEntity twinSearchEntity, Map<String, String> namedParamsMap, BasicSearch searchNarrow) throws ServiceException {
        return twinSearchExecutor(twinSearchEntity).count(twinSearchEntity, namedParamsMap, searchNarrow);
    }

    /**
     * Twin override of the base id lookup: expands the header through {@link #toBasicSearch}
     * (head_twin_search_id-aware), not the base predicate-only {@code buildConfiguredSearch} —
     * a saved search with a head search must keep its head restriction when used as a subquery
     * source (TwinFinderSubquery heirs).
     */
    @Override
    public Set<UUID> findConfiguredIds(UUID searchId, Map<String, String> namedParamsMap, int limit) throws ServiceException {
        return twinSearchService.searchIds(toBasicSearch(findEntitySafe(searchId), namedParamsMap, null), limit);
    }

    /**
     * Expands the saved search into a {@link BasicSearch}: predicates only. Sorting is resolved
     * separately by {@link #resolveSorts} — the search object is sort-free (the same object drives
     * count queries, where ORDER BY is meaningless).
     */
    public BasicSearch toBasicSearch(TwinSearchEntity twinSearchEntity, Map<String, String> namedParamsMap, BasicSearch narrowSearch) throws ServiceException {
        BasicSearch basicSearch = new BasicSearch();
        twinSearchPredicateService.loadPredicates(twinSearchEntity);
        addPredicates(twinSearchEntity.getSearchPredicateKit().getList(), namedParamsMap, basicSearch, narrowSearch);
        if (twinSearchEntity.getHeadTwinSearchId() != null) {
            List<TwinSearchPredicateEntity> headSearchPredicates = twinSearchPredicateRepository.findByTwinSearchId(twinSearchEntity.getHeadTwinSearchId());
            if (CollectionUtils.isNotEmpty(headSearchPredicates) && basicSearch.getHeadSearch() == null)
                basicSearch.setHeadSearch(new TwinSearch());
            addPredicates(headSearchPredicates, namedParamsMap, basicSearch.getHeadSearch(), narrowSearch);
        }
        basicSearch.setConfiguredSearch(twinSearchEntity);
        return basicSearch;
    }

    /**
     * Effective sort map for one saved search execution: client-requested sorts beat the configured
     * sort kit ({@code twin_search_sort} rows). Null means "no explicit order" — the entity default
     * sort and the id tie-breaker decide. The keys' field metadata is batch-filled downstream by
     * {@code preloadSortFields} (the executor pipeline), so bare id-only keys are enough here.
     */
    public Map<TwinSort, SortDirection> resolveSorts(TwinSearchEntity twinSearchEntity, Map<TwinSort, SortDirection> clientSorts) throws ServiceException {
        if (MapUtils.isNotEmpty(clientSorts))
            return clientSorts;
        twinSearchSortService.loadSorts(twinSearchEntity);
        if (KitUtils.isEmpty(twinSearchEntity.getSortKit()))
            return null;
        Map<TwinSort, SortDirection> sorts = new LinkedHashMap<>();
        for (TwinSearchSortEntity sortEntity : twinSearchEntity.getSortKit().getList())
            sorts.put(new TwinSort().setTwinClassFieldId(sortEntity.getTwinClassFieldId()), toTwinsDirection(sortEntity.getDirection()));
        return sorts;
    }

    private static SortDirection toTwinsDirection(org.hibernate.query.SortDirection direction) {
        return direction == org.hibernate.query.SortDirection.DESCENDING ? SortDirection.DESC : SortDirection.ASC;
    }

    /**
     * Saved searches ordered as the requested id list; a missing id fails (a concat executor
     * references only existing children).
     */
    public List<TwinSearchEntity> getSearchById(List<UUID> searchIds) throws ServiceException {
        Map<UUID, TwinSearchEntity> byId = new HashMap<>();
        for (TwinSearchEntity search : twinSearchRepository.findAllById(searchIds))
            byId.put(search.getId(), search);
        List<TwinSearchEntity> ordered = new ArrayList<>(searchIds.size());
        for (UUID searchId : searchIds) {
            TwinSearchEntity search = byId.get(searchId);
            if (search == null)
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "child search not found: " + searchId);
            ordered.add(search);
        }
        return ordered;
    }

    /**
     * Resolves the executor configured for the saved search. The recursion guard
     * ({@link org.twins.core.holder.TwinSearchRecursionGuard}) lives entirely inside
     * {@link TwinSearchExecutor} — callers never pass it.
     */
    private TwinSearchExecutor twinSearchExecutor(TwinSearchEntity search) throws ServiceException {
        return featurerService.getFeaturer(search.getTwinSearchExecutorFeaturerId(), TwinSearchExecutor.class);
    }

    protected void addPredicates(List<TwinSearchPredicateEntity> searchPredicates, Map<String, String> namedParamsMap, TwinSearch mainSearch, TwinSearch narrowSearch) throws ServiceException {
        TwinFinder twinFinder = null;
        for (TwinSearchPredicateEntity mainSearchPredicate : searchPredicates) {
            twinFinder = featurerService.getFeaturer(mainSearchPredicate.getTwinFinderFeaturerId(), TwinFinder.class);
            twinFinder.concatSearch(mainSearchPredicate.getTwinFinderParams(), mainSearch, namedParamsMap);
        }
        narrowTwinSearch(mainSearch, narrowSearch);
    }

    /**
     * Executor-pipeline narrowing (predicate expansion): the same generic {@code @SearchFilter}
     * scan the base pipeline runs via the inherited {@code narrowSearch} — every annotated field
     * is covered (id/string sets, link maps, fieldsFilter, createdAt). Kept separate only because
     * it also serves head searches, whose type is {@link TwinSearch}, not {@link BasicSearch}.
     */
    // todo narrow distinct, hierarchyChildrenSearch, spaceRoleUsersList
    private void narrowTwinSearch(TwinSearch mainSearch, TwinSearch narrowSearch) {
        if (narrowSearch == null)
            return;
        narrowSearchFields(mainSearch, narrowSearch);
    }

    /** System rows (domain_id IS NULL, incl. UNLIMITED) are readable from every domain but never editable. */
    public void checkEditable(TwinSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED, entity.logNormal() + " is a system configured search and can not be changed");
    }

    /** Referenced head search and alias must be readable from the current domain. */
    private void checkReferences(TwinSearchEntity entity) throws ServiceException {
        if (entity.getHeadTwinSearchId() != null && !UuidUtils.isNullifyMarker(entity.getHeadTwinSearchId()))
            findEntitySafe(entity.getHeadTwinSearchId());
        if (entity.getTwinSearchAliasId() != null && !UuidUtils.isNullifyMarker(entity.getTwinSearchAliasId()))
            twinSearchAliasService.findEntitySafe(entity.getTwinSearchAliasId());
        if (entity.getPermissionId() != null && !UuidUtils.isNullifyMarker(entity.getPermissionId()))
            permissionService.findEntitySafe(entity.getPermissionId());
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinSearchEntity> createTwinSearchConfigs(List<TwinSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList))
            return Collections.emptyList();
        UUID domainId = authService.getApiUser().getDomainId();
        Timestamp now = Timestamp.from(Instant.now());
        List<TwinSearchEntity> entities = new ArrayList<>(createList.size());
        for (TwinSearchConfigCreate create : createList) {
            TwinSearchEntity entity = create.getTwinSearchConfig();
            if (entity.getTwinSearchExecutorFeaturerId() == null)
                entity.setTwinSearchExecutorFeaturerId(FeaturerTwins.ID_5701);
            HashMap<String, String> twinSearchExecutorParams = entity.getTwinSearchExecutorParams() != null ? entity.getTwinSearchExecutorParams() : new HashMap<>();
            featurerService.checkValid(entity.getTwinSearchExecutorFeaturerId(), twinSearchExecutorParams, TwinSearchExecutor.class);
            entity.setTwinSearchExecutorParams(featurerService.prepareForStore(entity.getTwinSearchExecutorFeaturerId(), twinSearchExecutorParams));
            entity.setForceSorting(BooleanUtils.isTrue(entity.getForceSorting()));
            checkReferences(entity);
            entity.setId(UuidUtils.generate());
            entity.setDomainId(domainId);
            entity.setCreatedAt(now);
            entities.add(entity);
        }
        List<TwinSearchEntity> result = new ArrayList<>(entities.size());
        saveSafe(entities).forEach(result::add);
        return result;
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinSearchEntity> updateTwinSearchConfigs(List<TwinSearchConfigUpdate> updateList) throws ServiceException {
        if (CollectionUtils.isEmpty(updateList))
            return Collections.emptyList();
        // bulk load: one SELECT for the whole batch, then in-memory lookup from the kit (avoids N+1)
        Kit<TwinSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(updateList.stream()
                .map(update -> update.getTwinSearchConfig().getId())
                .collect(Collectors.toList()));
        ChangesHelperMulti<TwinSearchEntity> changes = new ChangesHelperMulti<>();
        for (TwinSearchConfigUpdate update : updateList) {
            TwinSearchEntity src = update.getTwinSearchConfig();
            TwinSearchEntity dbEntity = dbEntitiesKit.get(src.getId());
            checkEditable(dbEntity);
            checkReferences(src);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByEntity(src, dbEntity, TwinSearchEntity::getName, TwinSearchEntity::setName, TwinSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, TwinSearchEntity::getDescription, TwinSearchEntity::setDescription, TwinSearchEntity.Fields.description, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, TwinSearchEntity::getPermissionId, TwinSearchEntity::setPermissionId, TwinSearchEntity.Fields.permissionId, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, TwinSearchEntity::getTwinSearchAliasId, TwinSearchEntity::setTwinSearchAliasId, TwinSearchEntity.Fields.twinSearchAliasId, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, TwinSearchEntity::getForceSorting, TwinSearchEntity::setForceSorting, TwinSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFieldByEntity(src, dbEntity, TwinSearchEntity::getHeadTwinSearchId, TwinSearchEntity::setHeadTwinSearchId, TwinSearchEntity.Fields.headTwinSearchId, changesHelper);
            updateEntityFeaturerFieldStrict(dbEntity, src.getTwinSearchExecutorFeaturerId(), src.getTwinSearchExecutorParams(),
                    TwinSearchEntity::getTwinSearchExecutorFeaturerId, TwinSearchEntity::setTwinSearchExecutorFeaturerId,
                    TwinSearchEntity::getTwinSearchExecutorParams, TwinSearchEntity::setTwinSearchExecutorParams,
                    TwinSearchEntity.Fields.twinSearchExecutorFeaturerId, TwinSearchEntity.Fields.twinSearchExecutorParams,
                    TwinSearchExecutor.class, changesHelper);
            if (changesHelper.hasChanges())
                changes.add(dbEntity, changesHelper);
        }
        if (!changes.entrySet().isEmpty())
            updateSafe(changes);
        return dbEntitiesKit.getList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void deleteTwinSearchConfigs(Collection<UUID> ids) throws ServiceException {
        if (CollectionUtils.isEmpty(ids))
            return;
        Kit<TwinSearchEntity, UUID> dbEntitiesKit = findEntitiesSafe(ids);
        for (TwinSearchEntity entity : dbEntitiesKit.getList())
            checkEditable(entity);
        // children first: the FK to the header is not ON DELETE CASCADE in every table
        twinSearchPredicateRepository.deleteByTwinSearchIdIn(dbEntitiesKit.getIdSet());
        twinSearchSortRepository.deleteByTwinSearchIdIn(dbEntitiesKit.getIdSet());
        deleteSafeOrInUse(dbEntitiesKit.getIdSet(), "twin search config is still referenced by other settings and can not be deleted");
    }
}
