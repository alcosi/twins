package org.twins.core.service.twin;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.TwinSort;
import org.twins.core.domain.twin.*;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.GroupSort;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.value.*;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.*;

import static org.twins.core.dao.specifications.CommonSpecification.toSortSpecification;

@Slf4j
@Service
@RequiredArgsConstructor
public class TwinGroupedSearchService {
    public static final int MAX_TWINS = 5_000;
    /**
     * Hard cap on the total leaf placements of one grouped search: multi-value levels (link m:n,
     * tags, markers) place one twin into several nodes, so k1 x k2 x k3 placements can explode far
     * beyond MAX_TWINS. The assembly fails with 400 GROUP_COUNT_LIMIT_EXCEEDED past the cap.
     */
    public static final int MAX_PLACEMENTS = 100_000;

    private final TwinSearchService twinSearchService;
    private final TwinClassFieldService twinClassFieldService;
    private final TwinService twinService;
    private final TwinFieldService twinFieldService;
    private final AuthService authService;
    private final I18nService i18nService;

    @Transactional(readOnly = true, rollbackFor = Throwable.class)
    public TwinGroupedSearchResult search(TwinGroupedSearch groupedSearch) throws ServiceException {
        if (groupedSearch == null || groupedSearch.getSearch() == null) {
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "search is required");
        }
        // any mix of classes is fine: the search runs as-is, grouping reads keys from whatever twins match
        resolveSearchTree(groupedSearch);

        ApiUser apiUser = authService.getApiUser();
        // built before findAllUnpaged: an invalid member sort must fail before the fetch
        Specification<TwinEntity> leavesOrder = memberOrder(groupedSearch.getMemberSorts(), apiUser.getLocale());
        // findAllUnpaged runs the prepareSearch hook itself (the DBU system-class guard applies)
        long fetchStart = System.nanoTime();
        List<TwinEntity> twins = twinSearchService.findAllUnpaged(groupedSearch.getSearch(), leavesOrder, MAX_TWINS);
        long fetchMs = (System.nanoTime() - fetchStart) / 1_000_000;

        twinService.loadFields(twins, groupedSearch.getAllLevelFields());
        TwinGroupedSearchResult result = assemble(groupedSearch, twins, fetchMs);
        // VALUE sorts compare the localized names of the i18n-backed keys (statuses, classes,
        // datalist options) — one bulk translate before the sort, so no N+1
        Map<UUID, String> localizedNames = i18nService.translateToLocale(localizedKeyIds(result.getAllGroups()), apiUser.getLocale());
        sort(result.getGroups(), groupedSearch.getLevels(), localizedNames);
        return result.setSortedGroups(result.getGroups());
    }

    private void resolveSearchTree(TwinGroupedSearch groupedSearch) throws ServiceException {
        // size (1..3) and non-null elements are bean-validated on TwinGroupedSearchRqDTOv1
        if (groupedSearch.getLevels() == null) {
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "levels are required");
        }
        loadTwinClassField(groupedSearch.getLevels());
        Set<UUID> seen = new HashSet<>();
        for (TwinGroupLevel level : groupedSearch.getLevels()) {
            twinFieldService.checkGroupable(level.getTwinClassField());
            if (!seen.add(level.getTwinClassFieldId())) {
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "duplicate group level " + level.getTwinClassFieldId());
            }
            if (groupedSearch.getAllLevelFields() == null)
                groupedSearch.setAllLevelFields(new HashSet<>());
            groupedSearch.getAllLevelFields().add(level.getTwinClassField());
            if (level.getSort() == null) {
                level.setSort(GroupSort.VALUE);
            }
            if (level.getDirection() == null) {
                level.setDirection(SortDirection.ASC);
            }
        }
    }


    /**
     * Leaf order: the client member sorts (any sortable field — the uniform TwinSorter delegation
     * of {@link TwinSearchService#createSortSpecification} applies), then the id ASC tie breaker.
     * Empty member sorts mean createdAt DESC.
     */
    private Specification<TwinEntity> memberOrder(List<TwinMemberSort> memberSorts, Locale locale) throws ServiceException {
        // at most 2 non-null elements — bean-validated on TwinGroupedSearchRqDTOv1
        List<TwinMemberSort> effective = memberSorts == null || memberSorts.isEmpty()
                ? List.of(new TwinMemberSort()
                .setFieldId(SystemIds.TwinClassField.Base.CREATED_AT)
                .setDirection(SortDirection.DESC))
                : memberSorts;
        Specification<TwinEntity> spec = (root, query, cb) -> cb.conjunction();
        Set<UUID> seen = new HashSet<>();
        for (TwinMemberSort sort : effective) {
            if (sort.getFieldId() == null) {
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "memberSorts field is required");
            }
            if (!seen.add(sort.getFieldId())) {
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                        "member sort field " + sort.getFieldId() + " is duplicated");
            }
            // fail fast before the fetch (createSortSpecification repeats the same guard, but it is
            // the fetch-time path — a bad member sort must not cost a search)
            TwinEntity.BasicField basicField = TwinEntity.BasicField.convertOrNull(sort.getFieldId());
            if (basicField != null && !basicField.isSortable()) {
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                        "member sort field " + sort.getFieldId() + " is not sortable");
            }
            // an omitted direction is ASC — stated here, not delegated to the sorter's null handling
            SortDirection direction = sort.getDirection() == null ? SortDirection.ASC : sort.getDirection();
            spec = spec.and(twinSearchService.createSortSpecification(new TwinSort().setTwinClassFieldId(sort.getFieldId()), direction, locale));
        }
        return spec.and(toSortSpecification(true, TwinEntity.Fields.id));
    }

    public void loadTwinClassField(List<TwinGroupLevel> levels) throws ServiceException {
        twinClassFieldService.load(
                levels,
                TwinGroupLevel::getTwinClassFieldId,
                TwinGroupLevel::getTwinClassField,
                TwinGroupLevel::setTwinClassField);
    }

    /**
     * Walks every twin down the levels, finding or creating a node per key, and places the twin into
     * the leaf node. A level with several keys (datalist, link) puts the twin into every matching
     * branch, so the leaf placements total is capped by {@link #MAX_PLACEMENTS}. The result carries
     * the root groups plus every group of every level as a flat list (allGroups — for batch
     * key-entity loading and i18n id collection without a second tree walk).
     */
    private TwinGroupedSearchResult assemble(TwinGroupedSearch groupedSearch, List<TwinEntity> twins, long fetchMs) throws ServiceException {
        Bucket root = new Bucket();
        Set<UUID> seen = new HashSet<>();
        List<TwinGroupLevel> levels = groupedSearch.getLevels();
        int placements = 0;
        for (TwinEntity twin : twins) {
            if (twin == null || twin.getId() == null || !seen.add(twin.getId())) {
                continue;
            }
            placements += place(root, twin, levels, 0);
            if (placements > MAX_PLACEMENTS) {
                throw new ServiceException(ErrorCodeTwins.GROUP_COUNT_LIMIT_EXCEEDED,
                        "grouped search tree exceeds the placements hard cap (" + MAX_PLACEMENTS + ")");
            }
        }
        TwinGroupedSearchResult result = new TwinGroupedSearchResult();
        result.setGroups(toGroups(root.children.values(), 0, levels, result.getAllGroups()));
        log.info("Grouped search stats: twinsFetched={}, groups={}, leafPlacements={}, fetchMs={}",
                twins.size(), result.getAllGroups().size(), placements, fetchMs);
        return result;
    }

    /**
     * Places one twin down the levels and returns the number of leaf placements it added (1 for
     * single-key levels on every level, several when a level has several keys).
     */
    private int place(Bucket node, TwinEntity twin, List<TwinGroupLevel> levels, int levelIndex) throws ServiceException {
        // a twin visits each node at most once (the input is distinct, and the keys of a level are
        // distinct), so the visit itself is the count increment
        node.count++;
        if (levelIndex == levels.size()) {
            node.twins.add(twin);
            return 1;
        }
        TwinGroupLevel level = levels.get(levelIndex);
        int placed = 0;
        for (FieldValueSingle keyValue : level.extractKeys(twinFieldService.getFieldValue(twin, level.getTwinClassField()))) {
            Bucket child = node.children.computeIfAbsent(keyValue.getScalarValue(), key -> new Bucket());
            if (child.keyValue == null) {
                child.keyValue = keyValue;
            }
            placed += place(child, twin, levels, levelIndex + 1);
        }
        return placed;
    }

    private static List<TwinGroup> toGroups(Iterable<Bucket> buckets, int levelIndex, List<TwinGroupLevel> levels, List<TwinGroup> all) {
        boolean last = levelIndex == levels.size() - 1;
        List<TwinGroup> groups = new ArrayList<>();
        for (Bucket bucket : buckets) {
            TwinGroup group = new TwinGroup()
                    .setKeyValue(bucket.keyValue)
                    .setCount(bucket.count);
            all.add(group);
            if (last) {
                group.setTwins(bucket.twins);
            } else {
                group.setGroups(toGroups(bucket.children.values(), levelIndex + 1, levels, all));
            }
            groups.add(group);
        }
        return groups;
    }

    /**
     * Sorts every sibling list by its level's sort. VALUE sorts compare the display names of the key
     * entities, so the entities must be attached to the key values and the localized names of the
     * i18n-backed keys ({@link #localizedKeyIds}) bulk-translated before this call; the empty key is
     * always last.
     */
    private static void sort(List<TwinGroup> roots, List<TwinGroupLevel> levels, Map<UUID, String> localizedNames) {
        sort(roots, levels, localizedNames, 0);
    }

    private static void sort(List<TwinGroup> groups, List<TwinGroupLevel> levels, Map<UUID, String> localizedNames, int levelIndex) {
        if (groups == null || groups.isEmpty() || levelIndex >= levels.size()) {
            return;
        }
        groups.sort(order(levels.get(levelIndex), localizedNames));
        for (TwinGroup group : groups) {
            sort(group.getGroups(), levels, localizedNames, levelIndex + 1);
        }
    }

    private static Comparator<TwinGroup> order(TwinGroupLevel level, Map<UUID, String> localizedNames) {
        GroupSort sort = level.getSort() == null ? GroupSort.VALUE : level.getSort();
        boolean ascending = level.getDirection() != SortDirection.DESC;
        return switch (sort) {
            case VALUE -> values(ascending, localizedNames);
            case COUNT -> counts(ascending);
        };
    }

    private static Comparator<TwinGroup> counts(boolean ascending) {
        return (left, right) -> {
            int byCount = Integer.compare(left.getCount(), right.getCount());
            if (!ascending) {
                byCount = -byCount;
            }
            if (byCount != 0) {
                return byCount;
            }
            return compareRaw(left.getKey(), right.getKey(), true);
        };
    }

    /**
     * The i18n ids behind the localized key names of every group (statuses, classes and datalist
     * options have no plain name column) — the caller bulk-translates them once before sorting.
     * Users and twins carry a plain name column, scalar keys the value itself, so they contribute
     * nothing.
     */
    private static Set<UUID> localizedKeyIds(List<TwinGroup> groups) {
        Set<UUID> i18nIds = new LinkedHashSet<>();
        for (TwinGroup group : groups) {
            UUID i18nId = keyI18nId(group);
            if (i18nId != null) {
                i18nIds.add(i18nId);
            }
        }
        return i18nIds;
    }

    private static UUID keyI18nId(TwinGroup group) {
        if (group.getKeyValue() instanceof FieldValueStatus status && status.getValue() != null) {
            return status.getValue().getNameI18nId();
        }
        if (group.getKeyValue() instanceof FieldValueTwinClassSingle twinClass && twinClass.getValue() != null) {
            return twinClass.getValue().getNameI18NId();
        }
        if (group.getKeyValue() instanceof FieldValueSelectSingle option && option.getValue() != null) {
            return option.getValue().getOptionI18nId();
        }
        return null;
    }

    /**
     * Orders groups by the value the user sees: the entity name for user and twin keys, the localized
     * i18n name for status, class and datalist-option keys, and the scalar itself for text, date and
     * boolean keys. Equal values fall back to the raw key, so the order stays deterministic; the
     * empty key is always last.
     */
    private static Comparator<TwinGroup> values(boolean ascending, Map<UUID, String> localizedNames) {
        return (left, right) -> {
            int byValue = compareRaw(displayValue(left, localizedNames), displayValue(right, localizedNames), ascending);
            if (byValue != 0) {
                return byValue;
            }
            return compareRaw(left.getKey(), right.getKey(), true);
        };
    }

    private static Object displayValue(TwinGroup group, Map<UUID, String> localizedNames) {
        if (group.getKeyValue() instanceof FieldValueUserSingle user && user.getValue() != null) {
            return user.getValue().getName();
        }
        if (group.getKeyValue() instanceof FieldValueLinkSingle link && link.getValue() != null) {
            return link.getValue().getName();
        }
        if (group.getKeyValue() instanceof FieldValueStatus status && status.getValue() != null) {
            return localized(status.getValue().getNameI18nId(), status.getValue().getKey(), localizedNames);
        }
        if (group.getKeyValue() instanceof FieldValueTwinClassSingle twinClass && twinClass.getValue() != null) {
            return localized(twinClass.getValue().getNameI18NId(), twinClass.getValue().getKey(), localizedNames);
        }
        if (group.getKeyValue() instanceof FieldValueSelectSingle option && option.getValue() != null) {
            return localized(option.getValue().getOptionI18nId(), option.getValue().getOption(), localizedNames);
        }
        return group.getKey();
    }

    /**
     * The localized display name with the business key as the fallback: a null i18n id means the
     * entity was never localized, and translateToLocale fills missing translations with empty strings.
     */
    private static String localized(UUID i18nId, String businessKey, Map<UUID, String> localizedNames) {
        String name = i18nId == null ? null : localizedNames.get(i18nId);
        return name == null || name.isBlank() ? businessKey : name;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int compareRaw(Object left, Object right, boolean ascending) {
        if (left == null || right == null) {
            return nullsLast(left, right);
        }
        int compared;
        if (left instanceof Comparable comparable && left.getClass().isInstance(right)) {
            compared = comparable.compareTo(right);
        } else {
            compared = String.valueOf(left).compareTo(String.valueOf(right));
        }
        return ascending ? compared : -compared;
    }

    private static int nullsLast(Object left, Object right) {
        if (left == right) {
            return 0;
        }
        if (left == null) {
            return 1;
        }
        if (right == null) {
            return -1;
        }
        return 0;
    }

    private static final class Bucket {
        private FieldValueSingle keyValue;
        private final LinkedHashMap<Object, Bucket> children = new LinkedHashMap<>();
        private final List<TwinEntity> twins = new ArrayList<>();
        private int count;
    }

}
