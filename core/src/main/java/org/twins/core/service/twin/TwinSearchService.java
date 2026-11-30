package org.twins.core.service.twin;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.PaginationResult;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.PaginationUtils;
import org.cambium.featurer.FeaturerService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Service;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.i18n.specifications.I18nSpecification;
import org.twins.core.dao.specifications.GroupExpressionProvider;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinRepository;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.apiuser.DBUMembershipCheck;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.domain.search.TwinSort;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.twin.sorter.TwinSorter;
import org.twins.core.service.EntitySearchService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.domain.DBUService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.core.service.usergroup.UserGroupService;

import java.util.*;
import java.util.stream.Collectors;

import static org.twins.core.dao.specifications.CommonSpecification.checkClassWithDomain;
import static org.twins.core.dao.specifications.CommonSpecification.toSortSpecification;
import static org.twins.core.dao.specifications.twin.TwinSpecification.*;

/**
 * Twin free-search service (merged ex TwinSearchService + TwinSearchServiceV2): the standard
 * {@link EntitySearchService} heir — sort and group fields are twinClassFieldIds, including the
 * system base-field pseudo ids; see docs/configured_search_architecture.md, "Accepted differences".
 *
 * <p>Standard part (free search/count): {@link #createFilterSpecification},
 * {@link #createSortSpecification} (basic fields, i18n joins and dynamic-field TwinSorter),
 * group counting via {@code twin_class_field} storages. Plain {@code count}/{@code exists}/
 * {@code countBatch} come from the base class.</p>
 *
 * <p>Twin-specific free executions: the explicit-{@link TwinSort} paged search
 * ({@link #findTwins(BasicSearch, List, SimplePagination)}, {@link #findTwinsUnaligned}) — thin
 * wrappers over the base search pipeline (client sorts via the sort map, the base id tie-breaker,
 * the entity default CREATED_AT DESC) that additionally run the DBU system-class check upfront —
 * and the temporal multi-search merge ({@link #findTwins(List, SimplePagination)}). Search objects
 * stay sort-free: sorting is always an explicit execution parameter (the same object drives count
 * queries, where ORDER BY is meaningless).</p>
 *
 * <p>Saved-search execution ({@code twin_search}/{@code twin_search_predicate} expansion and the
 * TwinSearchExecutor pipeline) lives in {@link TwinSearchConfigService}; alias resolution and
 * dispatch lives in {@link org.twins.core.service.search.TwinSearchAliasService}.</p>
 */
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@RequiredArgsConstructor
public class TwinSearchService extends EntitySearchService<BasicSearch, TwinEntity, UUID, UUID> {
    private final TwinRepository twinRepository;
    private final UserGroupService userGroupService;
    private final TwinClassFieldService twinClassFieldService;
    private final PermissionService permissionService;
    private final DBUService dbuService;
    @Lazy
    private final FeaturerService featurerService;
    // Shadows the inherited @Autowired field: both predecessor services constructor-injected
    // AuthService lazily (featurers and search executors constructor-depend on this service),
    // and this exact injection shape is preserved on purpose.
    @Lazy
    private final AuthService authService;

    @Override
    public JpaSpecificationExecutor<TwinEntity> jpaSpecificationExecutor() {
        return twinRepository;
    }

    @Override
    public BasicSearch newSearch() {
        return new BasicSearch();
    }

    @Override
    protected Class<TwinEntity> entityClass() {
        return TwinEntity.class;
    }

    @Override
    protected TwinEntity newEntity() {
        return new TwinEntity();
    }

    @Override
    public Specification<TwinEntity> createFilterSpecification(BasicSearch search, UUID domainId, Locale locale) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        userGroupService.loadGroupsForCurrentUser();
        UUID businessAccountId = apiUser.getBusinessAccountId();
        UUID userId = apiUser.getUser().getId();
        //todo create filter by basicSearch.getExtendsTwinClassIdList()
        Specification<TwinEntity> specification = createTwinEntityBasicSearchSpecification(search, userId);

        if (permissionService.currentUserHasPermission(Permissions.DOMAIN_TWINS_VIEW_ALL) || !search.isCheckViewPermission()) {
            specification = specification
                    .and(checkClassWithDomain(search.getTwinClassIdList(), apiUser));
        } else {
            detectSystemClassSearchCheck(search);
            specification = specification
                    .and(checkPermissions(domainId, businessAccountId, userId, apiUser.getUser().getUserGroupsFootprint()))
                    .and(checkClass(search.getTwinClassIdList(), apiUser, search.getDbuMembershipCheck()));
        }

        //HEAD TWIN CHECK
        if (null != search.getHeadSearch() && !search.getHeadSearch().isEmpty())
            specification = specification.and(
                    checkHeadTwin(
                            createTwinEntityBasicSearchSpecification(search.getHeadSearch(), userId),
                            search.getHeadSearch()
                    ));

        //CHILDREN TWINS CHECK
        if (null != search.getChildrenSearch() && !search.getChildrenSearch().isEmpty())
            specification = specification.and(
                    checkChildrenTwins(
                            createTwinEntityBasicSearchSpecification(search.getChildrenSearch(), userId),
                            search.getChildrenSearch()
                    ));

        return specification;
    }

    @Override
    protected UUID defaultSortField() {
        return SystemIds.TwinClassField.Base.CREATED_AT;
    }

    /**
     * Twin listings are newest-first: the entity default sort is CREATED_AT DESC (matches the
     * historical createdAt-desc endpoint default, now independent of the pagination query sort).
     */
    @Override
    protected SortDirection defaultSortDirection() {
        return SortDirection.DESC;
    }

    /**
     * Sort fields are twin class field ids: bulk-warm their metadata so the per-field
     * {@link #createSortSpecification} lookups hit the persistence context, not the DB.
     */
    @Override
    protected void preloadSortFields(Set<UUID> sortFields) {
        twinClassFieldService.preloadTwinClassFields(sortFields);
    }

    @Override
    public Specification<TwinEntity> createSortSpecification(UUID twinClassFieldId, SortDirection sortDirection, Locale locale) throws ServiceException {
        if (twinClassFieldId == null)
            return (root, query, cb) -> cb.conjunction();
        boolean ascending = sortDirection != SortDirection.DESC;

        var basicField = TwinEntity.BasicField.convertOrNull(twinClassFieldId);
        if (basicField != null) {
            switch (basicField) {
                case NAME:
                    return toSortSpecification(ascending, TwinEntity.Fields.name);
                case DESCRIPTION:
                    return toSortSpecification(ascending, TwinEntity.Fields.description);
                case CREATED_AT:
                    return toSortSpecification(ascending, TwinEntity.Fields.createdAt);
                case EXTERNAL_ID:
                    return toSortSpecification(ascending, TwinEntity.Fields.externalId);
                case SORT_ORDER:
                    return toSortSpecification(ascending, TwinEntity.Fields.sortOrder);
                case FLAVOR_DATA_LIST_OPTION_ID:
                    return I18nSpecification.toSortSpecificationDirect(ascending, locale, TwinEntity.Fields.flavorDataListOptionSpecOnly, DataListOptionEntity.Fields.optionI18nTranslationsSpecOnly);
                case TWIN_CLASS_ID:
                    return I18nSpecification.toSortSpecificationDirect(ascending, locale, TwinEntity.Fields.twinClass, TwinClassEntity.Fields.nameI18nTranslationsSpecOnly);
                case TWIN_STATUS_ID:
                    return I18nSpecification.toSortSpecificationDirect(ascending, locale, TwinEntity.Fields.twinStatus, TwinStatusEntity.Fields.nameI18nTranslationsSpecOnly);
                case OWNER_USER_ID:
                    return toSortSpecification(ascending, TwinEntity.Fields.ownerUser, UserEntity.Fields.name);
                case ASSIGNEE_USER_ID:
                    return toSortSpecification(ascending, TwinEntity.Fields.assignerUserSpecOnly, UserEntity.Fields.name);
                case CREATOR_USER_ID:
                    return toSortSpecification(ascending, TwinEntity.Fields.createdByUserSpecOnly, UserEntity.Fields.name);
                default:
                    throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "Field " + twinClassFieldId + " is not groupable");
            }
        }

        // Default: dynamic field via TwinSorter featurer
        TwinClassFieldEntity twinClassField = twinClassFieldService.findEntitySafe(twinClassFieldId);
        TwinSorter fieldSorter = featurerService.getFeaturer(twinClassField.getTwinSorterFeaturerId(), TwinSorter.class);
        var sortFn = fieldSorter.createSort(twinClassField.getTwinSorterParams(), twinClassField, toHibernateDirection(sortDirection));
        return sortFn.apply((root, query, cb) -> cb.conjunction());
    }

    @Override
    public String convertToEntityField(UUID twinClassFieldId) throws ServiceException {
        var basicField = TwinEntity.BasicField.convertOrNull(twinClassFieldId);
        if (basicField == TwinEntity.BasicField.HEAD_TWIN_ID
                || basicField == TwinEntity.BasicField.FLAVOR_DATA_LIST_OPTION_ID
                || basicField == TwinEntity.BasicField.TWIN_CLASS_ID
                || basicField == TwinEntity.BasicField.TWIN_STATUS_ID
                || basicField == TwinEntity.BasicField.OWNER_USER_ID
                || basicField == TwinEntity.BasicField.ASSIGNEE_USER_ID
                || basicField == TwinEntity.BasicField.CREATOR_USER_ID)
            return basicField.getName();
        throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "Field " + twinClassFieldId + " is not groupable");
    }

    @Override
    public void mapGroupedField(TwinEntity entity, UUID field, Object value) {
        if (field.equals(SystemIds.TwinClassField.Base.TWIN_CLASS_ID))
            entity.setTwinClassId((UUID) value);
        else if (field.equals(SystemIds.TwinClassField.Base.STATUS_ID))
            entity.setTwinStatusId((UUID) value);
        else if (field.equals(SystemIds.TwinClassField.Base.OWNER_USER_ID))
            entity.setOwnerUserId((UUID) value);
        else if (field.equals(SystemIds.TwinClassField.Base.FLAVOR_ID))
            entity.setFlavorDataListOptionId((UUID) value);
        else if (field.equals(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID))
            entity.setAssignerUserId((UUID) value);
        else if (field.equals(SystemIds.TwinClassField.Base.CREATOR_USER_ID))
            entity.setCreatedByUserId((UUID) value);
        else if (field.equals(SystemIds.TwinClassField.Base.HEAD_ID))
            entity.setHeadTwinId((UUID) value);
        else {
            // dynamic twin class field — store the grouped value generically for the count DTO;
            // one entry per field, so several dynamic dimensions survive the round trip
            if (entity.getGroupedFieldValues() == null)
                entity.setGroupedFieldValues(new HashMap<>());
            entity.getGroupedFieldValues().put(field, value);
        }
    }

    private static org.hibernate.query.SortDirection toHibernateDirection(SortDirection direction) {
        return direction == SortDirection.DESC
                ? org.hibernate.query.SortDirection.DESCENDING
                : org.hibernate.query.SortDirection.ASCENDING;
    }

    protected void detectSystemClassSearchCheck(BasicSearch basicSearch) throws ServiceException {
        if (basicSearch.getDbuMembershipCheck() != null) {
            return;
        }
        if (CollectionUtils.isEmpty(basicSearch.getTwinClassIdList())) {
            basicSearch
                    .addTwinClassId(List.of(SystemIds.TwinClass.BUSINESS_ACCOUNT, SystemIds.TwinClass.USER), true)
                    .setDbuMembershipCheck(DBUMembershipCheck.BLOCKED);
            return;
        }
        DBUMembershipCheck detectedCheck = DBUMembershipCheck.BLOCKED;
        for (UUID twinClassId : basicSearch.getTwinClassIdList()) {
            detectedCheck = dbuService.detectSystemTwinsDBUMembershipCheck(twinClassId);
            if (detectedCheck != DBUMembershipCheck.BLOCKED && basicSearch.getTwinClassIdList().size() > 1) {
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_INCORRECT, "mixed search is not allowed");
            }
        }
        basicSearch.setDbuMembershipCheck(detectedCheck);
    }

    public Map<UUID, Long> countByGroupFields(BasicSearch basicSearch, TwinEntity.BasicField basicField) throws ServiceException {
        return countByGroupFields(basicSearch, basicField.getId());
    }

    /**
     * Provider path for twin grouping: basic system field -> direct root field (reusing the
     * {@link #convertToEntityField(UUID)} groupable whitelist); dynamic twin class field ->
     * {@link org.twins.core.featurer.fieldtyper.storage.TwinFieldStorage#countGroup}. Provider order
     * matches the {@code groupFields} iteration (the row columns are read back in that order).
     */
    @Override
    protected List<GroupExpressionProvider<TwinEntity>> resolveGroupProviders(BasicSearch search, Set<UUID> groupFields) throws ServiceException {
        List<GroupExpressionProvider<TwinEntity>> providers = new ArrayList<>(groupFields.size());
        for (UUID fieldId : groupFields) {
            TwinEntity.BasicField basicField = TwinEntity.BasicField.convertOrNull(fieldId);
            if (basicField != null) {
                providers.add(GroupExpressionProvider.ofField(convertToEntityField(fieldId)));
            } else {
                providers.add(countGroup(twinClassFieldService.findEntitySafe(fieldId)));
            }
        }
        return providers;
    }

    private GroupExpressionProvider<TwinEntity> countGroup(TwinClassFieldEntity field) throws ServiceException {
        FieldTyper fieldTyper = featurerService.getFeaturer(field.getFieldTyperFeaturerId(), FieldTyper.class);
        GroupExpressionProvider<TwinEntity> group = fieldTyper.getStorage(field).countGroup(field);
        if (group == null) {
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                    "Field " + field.getId() + " is not countable; " + field.logShort());
        }
        return group;
    }

    /**
     * Public facade over the contract filter method (kept under the historical name — many
     * cross-package callers, e.g. UserSearchService child-twin subqueries).
     */
    public Specification<TwinEntity> createTwinEntitySearchSpecification(BasicSearch basicSearch) throws ServiceException {
        return createFilterSpecification(basicSearch);
    }

    //***********************************************************************//
    //todo clarify about offset and multiplicity of size.                    //
    // because in the repository pagination is paginated                     //
    // of25 + sz10 = pg2 (21-30) can expect 26-35?                           //
    // of8 + s10 = pg0 (1-10) can expect 9-18?                               //
    // if it is a multiple, then of30 + sz10 = pg3 (31-40) - everything is ok//
    //***********************************************************************//

    public PaginationResult<TwinEntity> findTwins(BasicSearch basicSearch, SimplePagination pagination) throws ServiceException {
        return findTwins(basicSearch, null, pagination);
    }

    /**
     * Free search execution. Twin-specifics over the base {@code search(S, SimplePagination, Map)}:
     * the DBU system-class check runs upfront (even for DOMAIN_TWINS_VIEW_ALL holders), and sorts
     * arrive as {@link TwinSort} — converted to the standard ordered field→direction map. With no
     * explicit sorts the entity default (CREATED_AT DESC) applies; the pagination query sort is
     * ignored.
     */
    public PaginationResult<TwinEntity> findTwins(BasicSearch basicSearch, List<TwinSort> sorts, SimplePagination pagination) throws ServiceException {
        detectSystemClassSearchCheck(basicSearch);
        Map<UUID, SortDirection> sortMap = toSortDirectionMap(sorts);
        if (sortMap.isEmpty())
            return search(basicSearch, pagination);
        return search(basicSearch, pagination, sortMap);
    }

    //todo THIS IS TEMPORAL SOLUTION FOR WORKING TWIN SEARCH V3
    // without sorting
    public PaginationResult<TwinEntity> findTwins(List<BasicSearch> basicSearches, SimplePagination pagination) throws ServiceException {
        if (basicSearches.size() == 1) {
            return findTwins(basicSearches.getFirst(), pagination);
        }
        Set<TwinEntity> alreadyLoaded = new LinkedHashSet<>();
        for (BasicSearch basicSearch : basicSearches) {
            detectSystemClassSearchCheck(basicSearch);
            Specification<TwinEntity> spec = createTwinEntitySearchSpecification(basicSearch);
            // no per-search sorting: the merged result is sorted in memory below (createdAt desc)
            List<TwinEntity> ret = twinRepository.findAll(spec);
            alreadyLoaded.addAll(ret);
        }
        pagination.setTotalElements(alreadyLoaded.size());
        List<TwinEntity> all = alreadyLoaded.stream()
                .sorted(Comparator.comparing(TwinEntity::getCreatedAt).reversed())
                .collect(Collectors.toList());
        PaginationUtils.validPagination(pagination);
        int offset = pagination.getOffset();
        int limit = pagination.getLimit();
        int fromIndex = Math.min(offset, all.size());
        int toIndex = Math.min(offset + limit, all.size());
        List<TwinEntity> pageContent = all.subList(fromIndex, toIndex);
        return PaginationUtils.convertInPaginationResult(pageContent, pagination);
    }

    public <GT> Map<GT, Long> countGroupBy(BasicSearch basicSearch, String groupFieldName) throws ServiceException {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Object[]> query = cb.createQuery(Object[].class);
        Root<TwinEntity> root = query.from(TwinEntity.class);
        Path<GT> groupField = root.get(groupFieldName);
        Specification<TwinEntity> spec = createTwinEntitySearchSpecification(basicSearch);
        query.multiselect(groupField, cb.count(root));
        query.where(spec.toPredicate(root, query, cb));
        query.groupBy(groupField);
        List<Object[]> results = entityManager.createQuery(query).getResultList();
        Map<GT, Long> resultMap = new HashMap<>();
        for (Object[] result : results) resultMap.put((GT) result[0], (Long) result[1]);
        return resultMap;
    }

    /**
     * Same query as {@link #findTwins(BasicSearch, List, SimplePagination)}, including its sort,
     * but the offset does not have to be a multiple of the limit.
     */
    public PaginationResult<TwinEntity> findTwinsUnaligned(BasicSearch basicSearch, List<TwinSort> sorts, SimplePagination pagination) throws ServiceException {
        if (pagination.getLimit() < 1)
            throw new ServiceException(ErrorCodeTwins.PAGINATION_LIMIT_ERROR);
        if (pagination.getOffset() < 0)
            throw new ServiceException(ErrorCodeTwins.PAGINATION_ERROR, "pagination offset cannot be negative");
        detectSystemClassSearchCheck(basicSearch);
        Map<UUID, SortDirection> sortMap = toSortDirectionMap(sorts);
        // addClientSorting clears the pagination query sort inside, so the pageable stays unsorted
        // and the Specification orders (client/default sorts + the id tie breaker) rule the query
        Specification<TwinEntity> spec = addClientSorting(sortMap.isEmpty() ? defaultSortMap() : sortMap, pagination, createTwinEntitySearchSpecification(basicSearch));
        spec = addSortTieBreaker(spec);
        Pageable pageable = new OffsetLimitPageRequest(pagination.getOffset(), pagination.getLimit(), Sort.unsorted());
        Page<TwinEntity> ret = twinRepository.findAll(spec, pageable);
        return PaginationUtils.convertInPaginationResult(ret, pagination);
    }

    /** TwinSort list → ordered field→direction map (the standard client-sort shape). */
    private static Map<UUID, SortDirection> toSortDirectionMap(List<TwinSort> sorts) {
        if (CollectionUtils.isEmpty(sorts))
            return Collections.emptyMap();
        Map<UUID, SortDirection> sortMap = new LinkedHashMap<>();
        for (TwinSort sort : sorts)
            if (sort.getTwinClassFieldId() != null)
                sortMap.put(sort.getTwinClassFieldId(),
                        sort.getDirection() == org.hibernate.query.SortDirection.DESCENDING ? SortDirection.DESC : SortDirection.ASC);
        return sortMap;
    }
}
