package org.twins.core.service.twin;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.pagination.PaginationResult;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.common.util.*;
import org.cambium.service.EntitySmartService;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.search.*;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinRepository;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.domain.search.TwinGroupField;
import org.twins.core.domain.search.TwinSearch;
import org.twins.core.domain.search.TwinSort;
import org.twins.core.domain.twin.TwinSearchConfigCreate;
import org.twins.core.domain.twin.TwinSearchConfigUpdate;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.search.SearchFinder;
import org.twins.core.featurer.search.SearchSorter;
import org.twins.core.featurer.twin.executor.TwinSearchExecutor;
import org.twins.core.featurer.twin.finder.TwinFinder;
import org.twins.core.featurer.twin.sorter.TwinSorter;
import org.twins.core.service.ConfiguredSearchService;
import org.twins.core.service.search.TwinSearchPredicateService;
import org.twins.core.service.search.TwinSearchSortService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.sql.Timestamp;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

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
    private final TwinSearchSortRepository twinSearchSortRepository;
    private final TwinRepository twinRepository;
    private final TwinSearchService twinSearchService;
    private final TwinSearchSortService twinSearchSortService;
    private final TwinSearchPredicateService twinSearchPredicateService;
    private final TwinClassFieldService twinClassFieldService;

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
     * is forced or the client did not request a sort (neither request-body sorts nor the pagination
     * query sort); client sorts are TwinSort key→direction maps applied via the base
     * {@link #addClientSorting}. Replaces the base sorter-featurer resolution, which does not exist
     * for twin searches. Sort precedence: client sorts > configured sorts (unless force_sorting) >
     * pagination query sort > entity default.
     */
    @Override
    protected Specification<TwinEntity> addConfiguredSorting(BasicSearch mainSearch, Map<TwinSort, SortDirection> clientSorts, SimplePagination pagination, Specification<TwinEntity> spec) throws ServiceException {
        TwinSearchEntity searchEntity = mainSearch.getConfiguredSearch();
        boolean hasClientSorts = MapUtils.isNotEmpty(clientSorts);
        boolean hasPaginationSort = pagination != null && pagination.getSort() != null;
        if (searchEntity != null && (Boolean.TRUE.equals(searchEntity.getForceSorting()) || (!hasClientSorts && !hasPaginationSort))) {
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
                        if (pagination != null)
                            pagination.setSort(null);
                    }
                }
                if (sortApplied)
                    return spec;
            }
        }
        if (hasClientSorts) {
            return addClientSorting(clientSorts, pagination, spec); // clears the pagination query sort inside
        }
        // No configured sort applied and the client did not request one: entity default sort keeps
        // offset pagination deterministic.
        if (!hasPaginationSort) {
            Specification<TwinEntity> defaultSort = createDefaultSortSpecification(authService.getApiUser().getLocale());
            if (defaultSort != null)
                spec = spec.and(defaultSort);
        }
        return spec;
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

    //***********************************************************************//
    //           Management API (CRUD over twin_search headers)              //
    //***********************************************************************//

    /**
     * Batch create of twin configured searches with their predicates and sort rows. New searches
     * always land in the caller's domain — global (domain_id IS NULL) rows are managed via
     * migrations only. A null executor featurer keeps the entity default (by-predicates executor).
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<TwinSearchEntity> createSearchConfigs(List<TwinSearchConfigCreate> createList) throws ServiceException {
        if (CollectionUtils.isEmpty(createList)) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_CREATE_REQUEST_EMPTY, "configured search create request has no items");
        }
        ApiUser apiUser = authService.getApiUser();
        validateSortFieldIds(createList.stream().flatMap(c -> c.getSorts() != null ? c.getSorts().stream() : Stream.empty()).toList());
        List<TwinSearchEntity> searches = new ArrayList<>(createList.size());
        List<TwinSearchPredicateEntity> predicates = new ArrayList<>();
        List<TwinSearchSortEntity> sorts = new ArrayList<>();
        for (var create : createList) {
            HashMap<String, String> executorParams = create.getExecutorParams() != null ? create.getExecutorParams() : new HashMap<>();
            var search = new TwinSearchEntity()
                    .setId(UuidUtils.generate())
                    .setDomainId(apiUser.getDomainId())
                    .setName(create.getName())
                    .setDescription(create.getDescription())
                    .setPermissionId(create.getPermissionId())
                    .setTwinSearchAliasId(create.getTwinSearchAliasId())
                    .setForceSorting(Boolean.TRUE.equals(create.getForceSorting()))
                    .setHeadTwinSearchId(create.getHeadTwinSearchId())
                    .setCreatedAt(new Timestamp(System.currentTimeMillis()))
                    .setTwinSearchExecutorParams(executorParams);
            if (create.getExecutorFeaturerId() != null) {
                search.setTwinSearchExecutorFeaturerId(create.getExecutorFeaturerId()); // else the entity default (ID_5701) stays
            }
            validateAndPrepareFeaturer(search.getTwinSearchExecutorFeaturerId(), executorParams, TwinSearchExecutor.class);
            validateEntityAndThrow(search, EntitySmartService.EntityValidateMode.beforeSave);
            searches.add(search);
            predicates.addAll(buildPredicates(search.getId(), create.getPredicates()));
            sorts.addAll(buildSorts(search.getId(), create.getSorts()));
        }
        twinSearchRepository.saveAll(searches);
        twinSearchPredicateRepository.saveAll(predicates);
        twinSearchSortRepository.saveAll(sorts);
        return searches;
    }

    /**
     * Batch update with null-keeps-current semantics per field. A non-null {@code predicates} or
     * {@code sorts} list fully replaces the search's rows (an empty list clears them); null leaves
     * them untouched.
     */
    @Transactional(rollbackFor = Throwable.class)
    public List<TwinSearchEntity> updateSearchConfigs(List<TwinSearchConfigUpdate> updates) throws ServiceException {
        if (CollectionUtils.isEmpty(updates)) {
            return Collections.emptyList();
        }
        Set<UUID> ids = new HashSet<>(updates.size());
        for (var update : updates) {
            if (update.getId() == null || !ids.add(update.getId())) {
                throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_DUPLICATE_ID, "duplicate or empty search id in update batch: " + update.getId());
            }
        }
        validateSortFieldIds(updates.stream().flatMap(u -> u.getSorts() != null ? u.getSorts().stream() : Stream.empty()).toList());
        Kit<TwinSearchEntity, UUID> searchesKit = findEntitiesSafe(new ArrayList<>(ids));
        ChangesHelperMulti<TwinSearchEntity> changes = new ChangesHelperMulti<>();
        List<TwinSearchEntity> allEntities = new ArrayList<>(updates.size());
        for (var update : updates) {
            var entity = searchesKit.get(update.getId());
            checkSystemReadOnly(entity);
            allEntities.add(entity);
            ChangesHelper changesHelper = new ChangesHelper();
            updateEntityFieldByValueIfNotNull(update.getName(), entity,
                    TwinSearchEntity::getName, TwinSearchEntity::setName, TwinSearchEntity.Fields.name, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getDescription(), entity,
                    TwinSearchEntity::getDescription, TwinSearchEntity::setDescription, TwinSearchEntity.Fields.description, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getPermissionId(), entity,
                    TwinSearchEntity::getPermissionId, TwinSearchEntity::setPermissionId, TwinSearchEntity.Fields.permissionId, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getTwinSearchAliasId(), entity,
                    TwinSearchEntity::getTwinSearchAliasId, TwinSearchEntity::setTwinSearchAliasId, TwinSearchEntity.Fields.twinSearchAliasId, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getForceSorting(), entity,
                    TwinSearchEntity::getForceSorting, TwinSearchEntity::setForceSorting, TwinSearchEntity.Fields.forceSorting, changesHelper);
            updateEntityFieldByValueIfNotNull(update.getHeadTwinSearchId(), entity,
                    TwinSearchEntity::getHeadTwinSearchId, TwinSearchEntity::setHeadTwinSearchId, TwinSearchEntity.Fields.headTwinSearchId, changesHelper);
            updateEntityFeaturerField(entity, update.getExecutorFeaturerId(), update.getExecutorParams(),
                    TwinSearchEntity::getTwinSearchExecutorFeaturerId, TwinSearchEntity::setTwinSearchExecutorFeaturerId,
                    TwinSearchEntity::getTwinSearchExecutorParams, TwinSearchEntity::setTwinSearchExecutorParams,
                    TwinSearchEntity.Fields.twinSearchExecutorFeaturerId, TwinSearchEntity.Fields.twinSearchExecutorParams,
                    TwinSearchExecutor.class, changesHelper);
            changes.add(entity, changesHelper);
            if (update.getPredicates() != null) {
                twinSearchPredicateRepository.deleteAll(loadPredicates(entity));
                twinSearchPredicateRepository.saveAll(buildPredicates(entity.getId(), update.getPredicates()));
            }
            if (update.getSorts() != null) {
                twinSearchSortService.loadSorts(entity);
                if (KitUtils.isNotEmpty(entity.getSortKit())) {
                    twinSearchSortRepository.deleteAll(entity.getSortKit().getList());
                }
                twinSearchSortRepository.saveAll(buildSorts(entity.getId(), update.getSorts()));
            }
        }
        updateSafe(changes);
        return allEntities;
    }

    /**
     * Global rows (domain_id IS NULL) ship with the platform and are read-only via API — the caller
     * is expected to duplicate one into their own domain and edit the copy.
     */
    protected void checkSystemReadOnly(TwinSearchEntity entity) throws ServiceException {
        if (entity.getDomainId() == null) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURED_SEARCH_SYSTEM_READ_ONLY,
                    entity.logNormal() + " is a system configured search — duplicate it into your domain first");
        }
    }

    private List<TwinSearchPredicateEntity> buildPredicates(UUID searchId, List<TwinSearchConfigCreate.PredicateItem> items) throws ServiceException {
        List<TwinSearchPredicateEntity> result = new ArrayList<>();
        if (CollectionUtils.isEmpty(items)) {
            return result;
        }
        for (var item : items) {
            HashMap<String, String> finderParams = item.getFinderParams() != null ? item.getFinderParams() : new HashMap<>();
            validateAndPrepareFeaturer(item.getFinderFeaturerId(), finderParams, TwinFinder.class);
            result.add(new TwinSearchPredicateEntity()
                    .setId(UuidUtils.generate())
                    .setTwinSearchId(searchId)
                    .setDescription(item.getDescription())
                    .setTwinFinderFeaturerId(item.getFinderFeaturerId())
                    .setTwinFinderParams(finderParams));
        }
        return result;
    }

    private List<TwinSearchSortEntity> buildSorts(UUID searchId, List<TwinSearchConfigCreate.SortItem> items) {
        List<TwinSearchSortEntity> result = new ArrayList<>();
        if (CollectionUtils.isEmpty(items)) {
            return result;
        }
        int order = 0;
        for (var item : items) {
            result.add(new TwinSearchSortEntity()
                    .setId(UuidUtils.generate())
                    .setTwinSearchId(searchId)
                    .setOrder(order++)
                    .setTwinClassFieldId(item.getTwinClassFieldId())
                    .setDirection(item.getDirection() == SortDirection.DESC
                            ? org.hibernate.query.SortDirection.DESCENDING : org.hibernate.query.SortDirection.ASCENDING));
        }
        return result;
    }

    /**
     * Batch existence check of the twin class fields referenced by sort rows (one query per batch).
     */
    private void validateSortFieldIds(List<TwinSearchConfigCreate.SortItem> allSorts) throws ServiceException {
        Set<UUID> fieldIds = new HashSet<>();
        for (var sort : allSorts) {
            if (sort.getTwinClassFieldId() != null) {
                fieldIds.add(sort.getTwinClassFieldId());
            }
        }
        if (!fieldIds.isEmpty()) {
            twinClassFieldService.findEntitiesSafe(new ArrayList<>(fieldIds));
        }
    }
}
