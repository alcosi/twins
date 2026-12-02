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
import org.twins.core.domain.twin.TwinGroupLevel;
import org.twins.core.domain.twin.TwinGroupedSearch;
import org.twins.core.domain.twin.TwinGroupedSearchResult;
import org.twins.core.domain.twin.TwinMemberSort;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.twin.TwinGroupSort;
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

    private final TwinSearchServiceV2 twinSearchServiceV2;
    private final TwinClassFieldService twinClassFieldService;
    private final TwinService twinService;
    private final TwinFieldService twinFieldService;
    private final AuthService authService;
    private final I18nService i18nService;
    private final TwinTagService twinTagService;
    private final TwinMarkerService twinMarkerService;

    @Transactional(readOnly = true, rollbackFor = Throwable.class)
    public TwinGroupedSearchResult search(TwinGroupedSearch request) throws ServiceException {
        if (request == null || request.getSearch() == null) {
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "search is required");
        }
        // any mix of classes is fine: the search runs as-is, grouping reads keys from whatever twins match
        List<TwinGroupLevel> levels = resolveLevels(request.getLevels());

        ApiUser apiUser = authService.getApiUser();
        // built before findAllUnpaged: an invalid member sort must fail before the count
        Specification<TwinEntity> leavesOrder = memberOrder(request.getMemberSorts(), apiUser.getLocale());
        List<TwinEntity> twins = twinSearchServiceV2.findAllUnpaged(request.getSearch(), leavesOrder, MAX_TWINS);

        // level-driven batch loads: each loader runs only when a level actually reads its kit —
        // a dynamic level field rides twin.fieldValuesKit (the mapper reloads it for the response
        // on its own, gated by TwinFieldCollectionMode), tag/marker levels ride their own kits
        boolean dynamicLevel = false;
        boolean tagsLevel = false;
        boolean markersLevel = false;
        for (TwinGroupLevel level : levels) {
            TwinEntity.BasicField basicField = TwinEntity.BasicField.convertOrNull(level.getFieldId());
            if (basicField == null) {
                dynamicLevel = true;
            } else if (basicField == TwinEntity.BasicField.TAGS) {
                tagsLevel = true;
            } else if (basicField == TwinEntity.BasicField.MARKERS) {
                markersLevel = true;
            }
        }
        if (dynamicLevel) {
            twinService.loadFieldsValues(twins);
        }
        if (tagsLevel) {
            twinTagService.loadTags(twins);
        }
        if (markersLevel) {
            twinMarkerService.loadMarkers(twins);
        }
        // the level keys must be concrete BEFORE assembly: assembly shares the cached
        // FieldValueSingle instances with the group keys, so the kit swap has to happen first.
        // Only the level fields are materialized — one bulk load per entity type for the whole
        // batch (no N+1); the materialized base-field entities also backfill the twin relations
        // (assignerUser and siblings)
        twinFieldService.materializeFieldValues(twins, levels.stream().map(TwinGroupLevel::getField).toList());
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
            if (!seen.add(level.getFieldId())) {
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "duplicate group level " + level.getFieldId());
            }
            fieldIds.add(level.getFieldId());
        }
        // base fields are regular twin_class_field rows of the global ancestor class: one load covers all levels
        Kit<TwinClassFieldEntity, UUID> fields = loadFields(fieldIds);
        for (TwinGroupLevel level : levels) {
            TwinClassFieldEntity field = fields.get(level.getFieldId());
            twinFieldService.checkGroupable(field);
            level.setField(field);
            if (level.getSort() == null) {
                level.setSort(TwinGroupSort.VALUE_ASC);
            }
        }
        return levels;
    }

    private Kit<TwinClassFieldEntity, UUID> loadFields(List<UUID> fieldIds) throws ServiceException {
        if (fieldIds.isEmpty()) {
            return Kit.emptyKit();
        }
        return twinClassFieldService.findEntitiesSafe(fieldIds);
    }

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
            if (!TwinSearchServiceV2.isBasicSortFieldSupported(sort.getFieldId())) {
                throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                        "member sort field " + sort.getFieldId() + " is not sortable");
            }
            spec = spec.and(twinSearchServiceV2.createSortSpecification(sort.getFieldId(), sort.getDirection(), locale));
        }
        return spec.and(toSortSpecification(true, TwinEntity.Fields.id));
    }
}
