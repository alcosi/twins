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
import org.twins.core.domain.GroupResult;
import org.twins.core.domain.apiuser.DBUMembershipCheck;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.domain.search.TwinGroupField;
import org.twins.core.domain.search.TwinSort;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.twin.sorter.TwinSorter;
import org.twins.core.mappers.rest.mappercontext.EntityRef;
import org.twins.core.service.EntitySearchService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.domain.DBUService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.core.service.usergroup.UserGroupService;

import java.util.*;
import java.util.stream.Collectors;

import static org.twins.core.dao.specifications.CommonSpecification.checkClassWithDomain;
import static org.twins.core.dao.specifications.CommonSpecification.toSortSpecificationGrouped;
import static org.twins.core.dao.specifications.twin.TwinSpecification.*;

/**
 * Twin free-search service (merged ex TwinSearchService + TwinSearchServiceV2): the standard
 * {@link EntitySearchService} heir — sort fields are {@link TwinSort} keys (twinClassFieldId with
 * batch-preloaded metadata), group fields are twinClassFieldIds, both including the system
 * base-field pseudo ids; see docs/configured_search_architecture.md, "Accepted differences".
 *
 * <p>Standard part (free search/count): {@link #createFilterSpecification},
 * {@link #createSortSpecification} (basic fields, i18n joins and dynamic-field TwinSorter),
 * group counting via {@code twin_class_field} storages. Plain {@code count}/{@code exists}/
 * {@code countBatch} come from the base class.</p>
 *
 * <p>Twin-specific free executions: the paged free search is the standard base
 * {@code search(S, SimplePagination, Map)} pipeline — twin specifics are the {@link #prepareSearch}
 * hook (the upfront DBU system-class check), the CREATED_AT DESC entity default, {@link TwinSort}
 * sort keys with batch-preloaded field metadata and the {@link #pageable} seam accepting unaligned
 * offsets (concat executor child windows). The only extra execution is the temporal multi-search
 * merge ({@link #findTwins(List, Map, SimplePagination)}). Search objects stay sort-free: sorting is
 * always an explicit execution parameter (the same object drives count queries, where ORDER BY is
 * meaningless).</p>
 *
 * <p>Saved-search execution ({@code twin_search}/{@code twin_search_predicate} expansion and the
 * TwinSearchExecutor pipeline) lives in {@link TwinSearchConfigService}; alias resolution and
 * dispatch lives in {@link org.twins.core.service.search.TwinSearchAliasService}.</p>
 */
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@RequiredArgsConstructor
public class TwinSearchService extends EntitySearchService<BasicSearch, TwinEntity, TwinSort, TwinGroupField> {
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
    @Lazy
    private final TwinLinkEmptyGroupService twinLinkEmptyGroupService;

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

        // The DOMAIN_TWINS_VIEW_ALL bypass must be gated exactly like the per-entity read check
        // (TwinService.isEntityReadDenied) and TwinAccessSpecificationFactory: an ungated bypass here
        // returned twins of other business accounts, which the DTO mapping then failed to load.
        if (permissionService.currentUserCanViewAllTwinsInDomain() || !search.isCheckViewPermission()) {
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
    protected TwinSort defaultSortField() {
        return new TwinSort().setTwinClassFieldId(SystemIds.TwinClassField.Base.CREATED_AT);
    }

    /**
     * Free-search hook: the DBU system-class check runs upfront, even for DOMAIN_TWINS_VIEW_ALL
     * holders (system USER/BUSINESS_ACCOUNT twins must be excluded from a classless free search).
     */
    @Override
    protected void prepareSearch(BasicSearch search) throws ServiceException {
        detectSystemClassSearchCheck(search);
    }

    /**
     * Twin listings are newest-first: the entity default sort is CREATED_AT DESC (matches the
     * historical createdAt-desc endpoint default).
     */
    @Override
    protected SortDirection defaultSortDirection() {
        return SortDirection.DESC;
    }

    /**
     * Sort keys are {@link TwinSort}: batch-fill their field metadata in one IN query, so the
     * per-field {@link #createSortSpecification} reads the attached entity without any DB hit.
     */
    @Override
    protected void preloadSortFields(Set<TwinSort> sortFields) throws ServiceException {
        loadTwinClassField(sortFields);
    }

    /**
     * Twin accepts unaligned offsets (concat executor child windows are not multiples of the
     * limit), so the strict page-index conversion is replaced by an offset-based pageable.
     */
    @Override
    protected Pageable pageable(SimplePagination pagination) throws ServiceException {
        PaginationUtils.validatePagination(pagination);
        return new OffsetLimitPageRequest(pagination.getOffset(), pagination.getLimit(), Sort.unsorted());
    }

    /**
     * Uniform {@link TwinSorter} delegation: the only basic-field logic left is the metadata
     * guard ({@link TwinEntity.BasicField#isSortable()}); every field — base system or dynamic
     * twin class field — is ordered by its configured sorter featurer (base user/status/class/
     * flavor fields carry their own dedicated sorters). The metadata normally arrives preloaded
     * in the sort key (batch-filled by preloadSortFields); the fallback covers bare keys built
     * on the spot (e.g. the entity default sort entry).
     */
    @Override
    public Specification<TwinEntity> createSortSpecification(TwinSort twinSort, SortDirection sortDirection, Locale locale) throws ServiceException {
        if (twinSort == null || twinSort.getTwinClassFieldId() == null)
            return (root, query, cb) -> cb.conjunction();
        UUID twinClassFieldId = twinSort.getTwinClassFieldId();
        var basicField = TwinEntity.BasicField.convertOrNull(twinClassFieldId);
        if (basicField != null && !basicField.isSortable())
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "Field " + twinClassFieldId + " is not sortable");

        TwinClassFieldEntity twinClassField = twinSort.getTwinClassField() != null
                ? twinSort.getTwinClassField()
                : twinClassFieldService.findEntitySafe(twinClassFieldId);
        TwinSorter fieldSorter = featurerService.getFeaturer(twinClassField.getTwinSorterFeaturerId(), TwinSorter.class);
        var sortFn = fieldSorter.createSort(twinClassField.getTwinSorterParams(), twinClassField, toHibernateDirection(sortDirection));
        return sortFn.apply((root, query, cb) -> cb.conjunction());
    }

    @Override
    public String convertToEntityField(TwinGroupField groupField) throws ServiceException {
        UUID twinClassFieldId = groupField.getTwinClassFieldId();
        var basicField = TwinEntity.BasicField.convertOrNull(twinClassFieldId);
        if (basicField != null && basicField.isTwinColumn() && basicField.isGroupable())
            return basicField.getName();
        throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "Field " + twinClassFieldId + " is not groupable");
    }

    /**
     * Display-aware VALUE ordering for twin group fields: i18n-named dimensions (class, status,
     * flavor option) order by their translated name in the user locale; user dimensions order by
     * the user name. Other group fields (head twin, dynamic twin class fields) keep the raw group
     * column order (null spec).
     */
    @Override
    protected Specification<TwinEntity> createGroupSortFieldSpecification(TwinGroupField groupField, SortDirection direction) throws ServiceException {
        var basicField = TwinEntity.BasicField.convertOrNull(groupField.getTwinClassFieldId());
        if (basicField == null)
            return null; // dynamic twin class field — raw provider value order
        boolean ascending = direction != SortDirection.DESC;
        Locale locale = authService.getApiUser().getLocale();
        switch (basicField) {
            case TWIN_CLASS_ID:
                return I18nSpecification.toSortSpecificationGroupedDirect(ascending, locale, TwinEntity.Fields.twinClass, TwinClassEntity.Fields.nameI18nTranslationsSpecOnly);
            case TWIN_STATUS_ID:
                return I18nSpecification.toSortSpecificationGroupedDirect(ascending, locale, TwinEntity.Fields.twinStatus, TwinStatusEntity.Fields.nameI18nTranslationsSpecOnly);
            case FLAVOR_DATA_LIST_OPTION_ID:
                return I18nSpecification.toSortSpecificationGroupedDirect(ascending, locale, TwinEntity.Fields.flavorDataListOptionSpecOnly, DataListOptionEntity.Fields.optionI18nTranslationsSpecOnly);
            case OWNER_USER_ID:
                return toSortSpecificationGrouped(ascending, TwinEntity.Fields.ownerUser, UserEntity.Fields.name);
            case ASSIGNEE_USER_ID:
                return toSortSpecificationGrouped(ascending, TwinEntity.Fields.assignerUserSpecOnly, UserEntity.Fields.name);
            case CREATOR_USER_ID:
                return toSortSpecificationGrouped(ascending, TwinEntity.Fields.createdByUserSpecOnly, UserEntity.Fields.name);
            default:
                return null; // HEAD_TWIN_ID — raw group column order
        }
    }

    @Override
    public void mapGroupedField(TwinEntity entity, TwinGroupField field, Object value) throws ServiceException {
        UUID fieldId = field.getTwinClassFieldId();
        if (fieldId.equals(SystemIds.TwinClassField.Base.TWIN_CLASS_ID))
            entity.setTwinClassId((UUID) value);
        else if (fieldId.equals(SystemIds.TwinClassField.Base.STATUS_ID))
            entity.setTwinStatusId((UUID) value);
        else if (fieldId.equals(SystemIds.TwinClassField.Base.OWNER_USER_ID))
            entity.setOwnerUserId((UUID) value);
        else if (fieldId.equals(SystemIds.TwinClassField.Base.FLAVOR_ID))
            entity.setFlavorDataListOptionId((UUID) value);
        else if (fieldId.equals(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID))
            entity.setAssignerUserId((UUID) value);
        else if (fieldId.equals(SystemIds.TwinClassField.Base.CREATOR_USER_ID))
            entity.setCreatedByUserId((UUID) value);
        else if (fieldId.equals(SystemIds.TwinClassField.Base.HEAD_ID))
            entity.setHeadTwinId((UUID) value);
        else {
            // dynamic twin class field — store the grouped value generically for the count DTO;
            // one entry per field, so several dynamic dimensions survive the round trip
            if (entity.getGroupedFieldValues() == null)
                entity.setGroupedFieldValues(new HashMap<>());
            entity.getGroupedFieldValues().put(fieldId, wrapGroupedValue(field.getTwinClassField(), value));
        }
    }

    /**
     * Entity-referencing dynamic group values (data list option / user / linked twin ids) are wrapped into
     * an EntityRef right at fill time — the ref carries the referenced entity class declared by the field
     * storage, so the REST mapper postpones it into relatedObjects without re-reading the field
     * metadata. Scalar group values (text/number/boolean/timestamp) stay raw. The metadata is attached
     * to the group field by resolveGroupProviders, which always runs before this mapping.
     */
    private Object wrapGroupedValue(TwinClassFieldEntity twinClassField, Object value) throws ServiceException {
        if (!(value instanceof UUID id) || twinClassField == null)
            return value;
        Class<?> entityClass = twinClassFieldService.fieldReferencedEntityType(twinClassField);
        return entityClass == null ? value : new EntityRef(entityClass, id);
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

    public Map<UUID, Long> groupByFields(BasicSearch basicSearch, TwinEntity.BasicField basicField) throws ServiceException {
        return countGroupBy(basicSearch, convertToEntityField(TwinGroupField.of(basicField.getId())));
    }

    /**
     * The base {@link EntitySearchService#groupByFields(Object, Object)} contract puts raw group values
     * into a {@code Map<GF, Long>} — legal only when the group value IS a GF (enum-GF searches). For twin
     * the group value is a plain id/scalar and cannot become a TwinGroupField key, so the base method is
     * disabled here; use {@link #groupByFields(BasicSearch, TwinEntity.BasicField)} or the Set/pagination
     * variants instead. (Without this override the base implementation dies on a {@code (GF) result[0]} cast.)
     */
    @Override
    public Map<TwinGroupField, Long> groupByFields(BasicSearch search, TwinGroupField groupField) throws ServiceException {
        throw new UnsupportedOperationException("Twin group values are not TwinGroupField instances; use groupByFields(BasicSearch, TwinEntity.BasicField) or the Set/pagination variants");
    }

    /**
     * Link grouping of a single head twin also returns the head's readable far twins that no
     * matching row points to yet, with count 0. Other group requests keep the row-only groups.
     */
    @Override
    public PaginationResult<GroupResult<TwinEntity, TwinGroupField>> groupByFields(BasicSearch search, Set<TwinGroupField> groupFields, GroupSort sort, SortDirection direction, SimplePagination pagination) throws ServiceException {
        if (twinLinkEmptyGroupService.applies(search, groupFields))
            return twinLinkEmptyGroupService.group(search, groupFields, sort, direction, pagination);
        return super.groupByFields(search, groupFields, sort, direction, pagination);
    }

    /**
     * Uniform provider path for twin grouping: every field — base system or dynamic twin class
     * field — resolves through {@link org.twins.core.featurer.fieldtyper.storage.TwinFieldStorage#countGroup}
     * (base fields are backed by TwinFieldStorageTwin metadata, tags/markers/links/dynamic fields
     * by their own storages). Provider order matches {@code groupFields} (the row columns are
     * read back in that order).
     */
    @Override
    protected List<GroupExpressionProvider<TwinEntity>> resolveGroupProviders(BasicSearch search, List<TwinGroupField> groupFields) throws ServiceException {
        loadTwinClassFields(groupFields);
        List<GroupExpressionProvider<TwinEntity>> providers = new ArrayList<>(groupFields.size());
        for (TwinGroupField groupField : groupFields)
            providers.add(countGroup(groupField.getTwinClassField()));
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

    //todo THIS IS TEMPORAL SOLUTION FOR WORKING TWIN SEARCH V3
    // a single search runs the standard pipeline; several searches are merged and sorted in memory
    public PaginationResult<TwinEntity> findTwins(List<BasicSearch> basicSearches, Map<TwinSort, SortDirection> sorts, SimplePagination pagination) throws ServiceException {
        if (basicSearches.size() == 1) {
            return search(basicSearches.getFirst(), pagination, sorts);
        }
        Comparator<TwinEntity> comparator = mergedSearchComparator(sorts);
        Set<TwinEntity> alreadyLoaded = new LinkedHashSet<>();
        for (BasicSearch basicSearch : basicSearches) {
            prepareSearch(basicSearch);
            Specification<TwinEntity> spec = createTwinEntitySearchSpecification(basicSearch);
            // no per-search sorting: the merged result is sorted in memory below
            List<TwinEntity> ret = twinRepository.findAll(spec);
            alreadyLoaded.addAll(ret);
        }
        pagination.setTotalElements(alreadyLoaded.size());
        List<TwinEntity> all = alreadyLoaded.stream()
                .sorted(comparator)
                .collect(Collectors.toList());
        PaginationUtils.validPagination(pagination);
        int offset = pagination.getOffset();
        int limit = pagination.getLimit();
        int fromIndex = Math.min(offset, all.size());
        int toIndex = Math.min(offset + limit, all.size());
        List<TwinEntity> pageContent = all.subList(fromIndex, toIndex);
        return PaginationUtils.convertInPaginationResult(pageContent, pagination);
    }

    /**
     * In-memory order for the merged multi-search result. Only own twin columns can be compared
     * here (no sorter featurer runs in memory); nulls go last. Without sorts the entity default
     * (CREATED_AT DESC) applies; the id closes the order like the SQL tie breaker.
     */
    static Comparator<TwinEntity> mergedSearchComparator(Map<TwinSort, SortDirection> sorts) throws ServiceException {
        Map<TwinSort, SortDirection> effective = sorts == null || sorts.isEmpty()
                ? Map.of(new TwinSort().setTwinClassFieldId(SystemIds.TwinClassField.Base.CREATED_AT), SortDirection.DESC)
                : sorts;
        Comparator<TwinEntity> comparator = null;
        for (Map.Entry<TwinSort, SortDirection> entry : effective.entrySet()) {
            UUID twinClassFieldId = entry.getKey().getTwinClassFieldId();
            TwinEntity.BasicField field = TwinEntity.BasicField.convertOrNull(twinClassFieldId);
            if (field == null || !field.isTwinColumn() || !field.isSortable())
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                        "Field " + twinClassFieldId + " is not sortable for a multi-search query");
            Comparator<Comparable> valueOrder = entry.getValue() == SortDirection.DESC
                    ? Comparator.<Comparable>reverseOrder()
                    : Comparator.<Comparable>naturalOrder();
            Comparator<TwinEntity> fieldComparator = Comparator.comparing(
                    twin -> (Comparable) field.getRawValue(twin), Comparator.nullsLast(valueOrder));
            comparator = comparator == null ? fieldComparator : comparator.thenComparing(fieldComparator);
        }
        return comparator.thenComparing(TwinEntity::getId);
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

    public void loadTwinClassField(Collection<TwinSort> twinSorts) throws ServiceException {
        twinClassFieldService.load(
                twinSorts,
                TwinSort::getTwinClassFieldId,
                TwinSort::getTwinClassField,
                TwinSort::setTwinClassField);
    }

    public void loadTwinClassFields(Collection<TwinGroupField> groupFields) throws ServiceException {
        twinClassFieldService.load(
                groupFields,
                TwinGroupField::getTwinClassFieldId,
                TwinGroupField::getTwinClassField,
                TwinGroupField::setTwinClassField);
    }
}
