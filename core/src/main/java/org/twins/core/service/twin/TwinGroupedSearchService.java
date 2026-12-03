package org.twins.core.service.twin;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.TwinSort;
import org.twins.core.domain.twin.TwinGroupLevel;
import org.twins.core.domain.twin.TwinGroupedSearch;
import org.twins.core.domain.twin.TwinGroupedSearchResult;
import org.twins.core.domain.twin.TwinMemberSort;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.GroupSort;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.*;

import static org.twins.core.dao.specifications.CommonSpecification.toSortSpecification;

@Service
@RequiredArgsConstructor
public class TwinGroupedSearchService {
    public static final int MAX_TWINS = 5_000;

    private final TwinSearchService twinSearchService;
    private final TwinClassFieldService twinClassFieldService;
    private final TwinService twinService;
    private final TwinFieldService twinFieldService;
    private final AuthService authService;
    private final I18nService i18nService;

    @Transactional(readOnly = true, rollbackFor = Throwable.class)
    public TwinGroupedSearchResult search(TwinGroupedSearch request) throws ServiceException {
        if (request == null || request.getSearch() == null) {
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "search is required");
        }
        // any mix of classes is fine: the search runs as-is, grouping reads keys from whatever twins match
        List<TwinGroupLevel> levels = resolveLevels(request.getLevels());

        ApiUser apiUser = authService.getApiUser();
        // built before findAllUnpaged: an invalid member sort must fail before the fetch
        Specification<TwinEntity> leavesOrder = memberOrder(request.getMemberSorts(), apiUser.getLocale());
        twinSearchService.prepareSearch(request.getSearch());
        List<TwinEntity> twins = twinSearchService.findAllUnpaged(request.getSearch(), leavesOrder, MAX_TWINS);

        // canonical batch load: every dynamic field value (FieldValueLink included) lands in twin.fieldValuesKit
        twinService.loadFieldsValues(twins);
        // demand-driven bulk load of the base-field level values: each level field's own storage
        // bulk-fills its slice — kits (tags, markers) or lazy relations (user, head, flavor) —
        // so the per-twin loads inside the typers' deserializeValue stay query-free and nothing
        // unrequested is loaded. Status/class are eager, scalars ride the twin row.
        twinService.loadFields(twins, levelFieldIds(levels));
        TwinTreeAssembler.Assembly assembly = TwinTreeAssembler.assemble(twins, levels, twinFieldService::getFieldValue);
        // VALUE sorts compare the localized names of the i18n-backed keys (statuses, classes,
        // datalist options) — one bulk translate before the sort, so no N+1
        Map<UUID, String> localizedNames = i18nService.translateToLocale(TwinTreeAssembler.localizedKeyIds(assembly.all()), apiUser.getLocale());
        TwinTreeAssembler.sort(assembly.roots(), levels, localizedNames);
        return new TwinGroupedSearchResult().setGroups(assembly.roots());
    }

    private List<TwinGroupLevel> resolveLevels(List<TwinGroupLevel> levels) throws ServiceException {
        // size (1..3) and non-null elements are bean-validated on TwinGroupedSearchRqDTOv1
        if (levels == null) {
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "levels are required");
        }
        Set<UUID> seen = new HashSet<>();
        List<UUID> fieldIds = new ArrayList<>();
        for (TwinGroupLevel level : levels) {
            if (!seen.add(level.getTwinClassFieldId())) {
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "duplicate group level " + level.getTwinClassFieldId());
            }
            fieldIds.add(level.getTwinClassFieldId());
        }
        // base fields are regular twin_class_field rows of the global ancestor class: one load covers all levels
        Kit<TwinClassFieldEntity, UUID> fields = loadFieldEntities(fieldIds);
        for (TwinGroupLevel level : levels) {
            TwinClassFieldEntity field = fields.get(level.getTwinClassFieldId());
            twinFieldService.checkGroupable(field);
            level.setTwinClassField(field);
            if (level.getSort() == null) {
                level.setSort(GroupSort.VALUE);
            }
            if (level.getDirection() == null) {
                level.setDirection(SortDirection.ASC);
            }
        }
        return levels;
    }

    private Kit<TwinClassFieldEntity, UUID> loadFieldEntities(List<UUID> fieldIds) throws ServiceException {
        if (fieldIds.isEmpty()) {
            return Kit.emptyKit();
        }
        return twinClassFieldService.findEntitiesSafe(fieldIds);
    }

    private static Set<UUID> levelFieldIds(List<TwinGroupLevel> levels) {
        Set<UUID> ids = new LinkedHashSet<>();
        for (TwinGroupLevel level : levels) {
            ids.add(level.getTwinClassFieldId());
        }
        return ids;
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
        for (TwinMemberSort sort : effective) {
            if (sort.getFieldId() == null) {
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "memberSorts field is required");
            }
            // fail fast before the fetch (createSortSpecification repeats the same guard, but it is
            // the fetch-time path — a bad member sort must not cost a search)
            TwinEntity.BasicField basicField = TwinEntity.BasicField.convertOrNull(sort.getFieldId());
            if (basicField != null && !basicField.isSortable()) {
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                        "member sort field " + sort.getFieldId() + " is not sortable");
            }
            spec = spec.and(twinSearchService.createSortSpecification(new TwinSort().setTwinClassFieldId(sort.getFieldId()), sort.getDirection(), locale));
        }
        return spec.and(toSortSpecification(true, TwinEntity.Fields.id));
    }
}
