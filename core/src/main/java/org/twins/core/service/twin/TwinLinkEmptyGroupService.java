package org.twins.core.service.twin;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.PaginationResult;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.PaginationUtils;
import org.cambium.common.util.UuidUtils;
import org.cambium.featurer.FeaturerService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.twins.core.dao.link.LinkEntity;
import org.twins.core.dao.specifications.GroupQueryExecutor;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinLinkEntity;
import org.twins.core.dao.twin.TwinLinkRepository;
import org.twins.core.dao.twin.TwinRepository;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.domain.TwinFieldClause;
import org.twins.core.domain.TwinFieldFilter;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.domain.search.TwinFieldSearch;
import org.twins.core.domain.search.TwinFieldValueSearchId;
import org.twins.core.domain.search.TwinGroupField;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.FieldTyperLink;
import org.twins.core.mappers.rest.mappercontext.EntityRef;
import org.twins.core.service.link.LinkService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.*;

/**
 * Adds empty groups for link grouping inside one head twin.
 * The group query sees only rows that match the search, so a far twin with no
 * matching row never becomes a group. When the search is limited to one head and
 * one class, and the group field is a link, this service also returns the head's
 * readable far twins of that link with count 0. Link ids and classes come from
 * field metadata.
 */
@Service
@RequiredArgsConstructor
public class TwinLinkEmptyGroupService {
    @Lazy
    private final TwinSearchService twinSearchService;
    private final TwinClassFieldService twinClassFieldService;
    private final TwinClassService twinClassService;
    private final LinkService linkService;
    private final TwinLinkRepository twinLinkRepository;
    private final TwinRepository twinRepository;
    @Lazy
    private final FeaturerService featurerService;

    public boolean applies(BasicSearch search, Set<TwinGroupField> groupFields) throws ServiceException {
        if (search == null || groupFields == null || groupFields.size() != 1)
            return false;
        if (search.getHeadTwinIdList() == null || search.getHeadTwinIdList().size() != 1)
            return false;
        if (search.getTwinClassIdList() == null || search.getTwinClassIdList().size() != 1)
            return false;
        TwinGroupField groupField = groupFields.iterator().next();
        twinSearchService.loadTwinClassFields(groupFields);
        TwinClassFieldEntity field = groupField.getTwinClassField();
        if (field == null || !Objects.equals(field.getFieldTyperFeaturerId(), FeaturerTwins.ID_1310))
            return false;
        UUID searchClassId = search.getTwinClassIdList().iterator().next();
        if (searchClassId.equals(field.getTwinClassId()))
            return true;
        TwinClassEntity searchClass = twinClassService.findEntitySafe(searchClassId);
        Set<UUID> hierarchy = searchClass.getExtendedClassIdSet();
        return hierarchy != null && hierarchy.contains(field.getTwinClassId());
    }

    public PaginationResult<GroupResult<TwinEntity, TwinGroupField>> group(
            BasicSearch search,
            Set<TwinGroupField> groupFields,
            GroupSort sort,
            SortDirection direction,
            SimplePagination pagination) throws ServiceException {
        PaginationUtils.validatePagination(pagination);
        TwinGroupField groupField = groupFields.iterator().next();
        twinSearchService.loadTwinClassFields(groupFields);
        UUID fieldId = groupField.getTwinClassFieldId();
        UUID headId = search.getHeadTwinIdList().iterator().next();
        LinkField groupLink = resolveLinkField(groupField.getTwinClassField());

        List<GroupResult<TwinEntity, TwinGroupField>> groups = new ArrayList<>(twinSearchService.groupByFields(search, groupFields));
        Map<UUID, String> names = new HashMap<>();
        Set<UUID> present = new HashSet<>();
        for (GroupResult<TwinEntity, TwinGroupField> group : groups) {
            UUID groupId = groupValue(group, fieldId);
            if (groupId != null)
                present.add(groupId);
        }

        for (TwinEntity candidate : loadCandidates(headId, groupLink, fieldId, search.getFieldsFilter())) {
            names.put(candidate.getId(), candidate.getName());
            if (present.add(candidate.getId()))
                groups.add(emptyGroup(groupField, candidate.getId()));
        }
        loadMissingNames(present, names);

        if (groups.size() > GroupQueryExecutor.MAX_GROUPS) {
            throw new ServiceException(ErrorCodeTwins.GROUP_COUNT_LIMIT_EXCEEDED,
                    "Group query produces more than " + GroupQueryExecutor.MAX_GROUPS + " groups — narrow the search criteria or choose lower-cardinality group fields");
        }

        GroupSort effectiveSort = sort == null ? GroupSort.COUNT : sort;
        SortDirection effectiveDirection = direction == null ? SortDirection.DESC : direction;
        groups.sort(groupComparator(fieldId, names, effectiveSort, effectiveDirection));

        int from = Math.min(pagination.getOffset(), groups.size());
        int to = Math.min(from + pagination.getLimit(), groups.size());
        PaginationResult<GroupResult<TwinEntity, TwinGroupField>> result = new PaginationResult<>();
        result
                .setList(new ArrayList<>(groups.subList(from, to)))
                .setTotal(groups.size())
                .setOffset(pagination.getOffset())
                .setLimit(pagination.getLimit());
        return result;
    }

    private List<TwinEntity> loadCandidates(UUID headId, LinkField groupLink, UUID groupFieldId, TwinFieldFilter fieldsFilter) throws ServiceException {
        List<TwinEntity> candidates = searchHeadTwins(headId, groupLink.farClassId(), groupLink.farClassInheritable());
        if (candidates.isEmpty())
            return candidates;

        IdScope groupScope = idScope(fieldsFilter, groupFieldId);
        List<LinkNarrow> narrows = linkNarrows(fieldsFilter, groupFieldId);
        List<CandidateLink> candidateLinks = new ArrayList<>();
        for (LinkNarrow narrow : narrows) {
            LinkField candidateLink = candidateLinkField(groupLink.farClassId(), narrow);
            if (candidateLink == null)
                return List.of();
            candidateLinks.add(new CandidateLink(candidateLink, narrow.scope(), farIdsByCandidate(candidates, candidateLink)));
        }

        List<TwinEntity> filtered = new ArrayList<>();
        for (TwinEntity candidate : candidates) {
            if (!groupScope.allows(candidate.getId()))
                continue;
            boolean matchesNarrows = true;
            for (CandidateLink candidateLink : candidateLinks) {
                if (!matches(candidateLink.farIds().getOrDefault(candidate.getId(), Set.of()), candidateLink.scope())) {
                    matchesNarrows = false;
                    break;
                }
            }
            if (matchesNarrows)
                filtered.add(candidate);
        }
        return filtered;
    }

    private List<TwinEntity> searchHeadTwins(UUID headId, UUID twinClassId, boolean inheritable) throws ServiceException {
        BasicSearch childSearch = twinSearchService.newSearch();
        childSearch.addHeadTwinId(headId);
        if (inheritable)
            childSearch.addTwinClassExtendsHierarchyContainsId(twinClassId);
        else
            childSearch.addTwinClassId(twinClassId, false);
        return twinSearchService.search(childSearch);
    }

    private List<LinkNarrow> linkNarrows(TwinFieldFilter fieldsFilter, UUID groupFieldId) throws ServiceException {
        if (fieldsFilter == null || fieldsFilter.isEmpty())
            return List.of();
        Map<UUID, TwinClassFieldEntity> fields = new LinkedHashMap<>();
        for (TwinFieldClause clause : fieldsFilter.getClauses()) {
            if (clause == null || CollectionUtils.isEmpty(clause.getConditions()))
                continue;
            for (TwinFieldSearch condition : clause.getConditions()) {
                if (!(condition instanceof TwinFieldValueSearchId) || condition.getTwinClassFieldEntity() == null)
                    continue;
                TwinClassFieldEntity field = condition.getTwinClassFieldEntity();
                if (groupFieldId.equals(field.getId()))
                    continue;
                if (field.getFieldTyperFeaturerId() == null)
                    field = twinClassFieldService.findEntitySafe(field.getId());
                if (Objects.equals(field.getFieldTyperFeaturerId(), FeaturerTwins.ID_1310))
                    fields.put(field.getId(), field);
            }
        }
        List<LinkNarrow> narrows = new ArrayList<>();
        for (TwinClassFieldEntity field : fields.values()) {
            IdScope scope = idScope(fieldsFilter, field.getId());
            if (scope.restricted() || !scope.exclude().isEmpty() || scope.excludeUnset())
                narrows.add(new LinkNarrow(field, resolveLinkField(field), scope));
        }
        return narrows;
    }

    private LinkField candidateLinkField(UUID candidateClassId, LinkNarrow narrow) throws ServiceException {
        TwinClassEntity candidateClass = twinClassService.findEntitySafe(candidateClassId);
        Set<UUID> classIds = candidateClass.getExtendedClassIdSet();
        if (CollectionUtils.isEmpty(classIds))
            classIds = Set.of(candidateClassId);
        List<LinkField> matches = new ArrayList<>();
        for (TwinClassFieldEntity field : twinClassFieldService.findByTwinClassIdIn(classIds)) {
            if (!Objects.equals(field.getFieldTyperFeaturerId(), FeaturerTwins.ID_1310))
                continue;
            LinkField linkField = resolveLinkField(field);
            if (narrow.link().farClassId().equals(linkField.farClassId()))
                matches.add(linkField);
        }
        if (matches.size() == 1)
            return matches.get(0);
        List<LinkField> sameKey = matches.stream()
                .filter(match -> Objects.equals(match.key(), narrow.field().getKey()))
                .toList();
        return sameKey.size() == 1 ? sameKey.get(0) : null;
    }

    private Map<UUID, Set<UUID>> farIdsByCandidate(List<TwinEntity> candidates, LinkField linkField) {
        Set<UUID> candidateIds = new HashSet<>();
        for (TwinEntity candidate : candidates)
            candidateIds.add(candidate.getId());
        Map<UUID, Set<UUID>> farIds = new HashMap<>();
        List<TwinLinkEntity> links = linkField.forward()
                ? twinLinkRepository.findBySrcTwinIdInAndLinkId(candidateIds, linkField.linkId())
                : twinLinkRepository.findByDstTwinIdInAndLinkId(candidateIds, linkField.linkId());
        for (TwinLinkEntity link : links) {
            UUID candidateId = linkField.forward() ? link.getSrcTwinId() : link.getDstTwinId();
            UUID farId = linkField.forward() ? link.getDstTwinId() : link.getSrcTwinId();
            farIds.computeIfAbsent(candidateId, key -> new HashSet<>()).add(farId);
        }
        return farIds;
    }

    private LinkField resolveLinkField(TwinClassFieldEntity field) throws ServiceException {
        FieldTyperLink typer = featurerService.getFeaturer(field.getFieldTyperFeaturerId(), FieldTyperLink.class);
        var properties = featurerService.extractProperties(typer, field.getFieldTyperParams());
        UUID linkId = typer.getLinkId(properties);
        boolean forward = Boolean.TRUE.equals(FieldTyperLink.isForward.extract(properties));
        LinkEntity link = linkService.findEntitySafe(linkId);
        UUID farClassId = forward ? link.getDstTwinClassId() : link.getSrcTwinClassId();
        boolean inheritable = Boolean.TRUE.equals(forward ? link.getDstTwinClassInheritable() : link.getSrcTwinClassInheritable());
        return new LinkField(field.getKey(), linkId, forward, farClassId, inheritable);
    }

    private static boolean matches(Set<UUID> farIds, IdScope scope) {
        if (farIds.isEmpty())
            return scope.allows(null);
        for (UUID farId : farIds) {
            if (scope.allows(farId))
                return true;
        }
        return false;
    }

    private GroupResult<TwinEntity, TwinGroupField> emptyGroup(TwinGroupField groupField, UUID twinId) throws ServiceException {
        TwinEntity entity = new TwinEntity();
        twinSearchService.mapGroupedField(entity, groupField, twinId);
        return new GroupResult<TwinEntity, TwinGroupField>()
                .setEntity(entity)
                .setCount(0L)
                .setGroupFields(new LinkedHashSet<>(List.of(groupField)));
    }

    private void loadMissingNames(Set<UUID> groupIds, Map<UUID, String> names) {
        Set<UUID> missing = new HashSet<>();
        for (UUID groupId : groupIds) {
            if (!names.containsKey(groupId))
                missing.add(groupId);
        }
        if (missing.isEmpty())
            return;
        for (TwinEntity twin : twinRepository.findAllById(missing))
            names.put(twin.getId(), twin.getName());
    }

    private static UUID groupValue(GroupResult<TwinEntity, TwinGroupField> group, UUID fieldId) {
        if (group.getEntity() == null || group.getEntity().getGroupedFieldValues() == null)
            return null;
        Object value = group.getEntity().getGroupedFieldValues().get(fieldId);
        if (value instanceof EntityRef ref)
            return ref.getId();
        if (value instanceof UUID id)
            return id;
        return null;
    }

    private static Comparator<GroupResult<TwinEntity, TwinGroupField>> groupComparator(
            UUID fieldId, Map<UUID, String> names, GroupSort sort, SortDirection direction) {
        Comparator<UUID> idOrder = Comparator.nullsLast(Comparator.naturalOrder());
        if (sort == GroupSort.VALUE) {
            Comparator<String> nameOrder = direction == SortDirection.DESC
                    ? Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER.reversed())
                    : Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER);
            return Comparator
                    .comparing((GroupResult<TwinEntity, TwinGroupField> group) -> displayName(groupValue(group, fieldId), names), nameOrder)
                    .thenComparing(group -> groupValue(group, fieldId), idOrder);
        }
        Comparator<Long> countOrder = direction == SortDirection.ASC
                ? Comparator.naturalOrder()
                : Comparator.reverseOrder();
        return Comparator
                .comparing(GroupResult<TwinEntity, TwinGroupField>::getCount, countOrder)
                .thenComparing(group -> groupValue(group, fieldId), idOrder);
    }

    private static String displayName(UUID groupId, Map<UUID, String> names) {
        if (groupId == null)
            return null;
        String name = names.get(groupId);
        return name == null ? groupId.toString() : name;
    }

    /**
     * Reads link-id clauses for one field. A clause restricts candidates only when every
     * condition in it is an id search of that field.
     */
    static IdScope idScope(TwinFieldFilter fieldsFilter, UUID fieldId) {
        IdScope scope = IdScope.unrestricted();
        if (fieldsFilter == null || fieldsFilter.isEmpty())
            return scope;
        for (TwinFieldClause clause : fieldsFilter.getClauses()) {
            if (clause == null || CollectionUtils.isEmpty(clause.getConditions()))
                continue;
            IdScope clauseScope = clauseScope(clause, fieldId);
            if (clauseScope != null)
                scope = scope.and(clauseScope);
        }
        return scope;
    }

    private static IdScope clauseScope(TwinFieldClause clause, UUID fieldId) {
        Set<UUID> include = new HashSet<>();
        Set<UUID> exclude = new HashSet<>();
        boolean includeUnset = false;
        boolean excludeUnset = false;
        boolean restricted = false;
        boolean sawField = false;
        for (TwinFieldSearch condition : clause.getConditions()) {
            if (condition == null || condition.getTwinClassFieldEntity() == null
                    || !fieldId.equals(condition.getTwinClassFieldEntity().getId())
                    || !(condition instanceof TwinFieldValueSearchId idSearch)) {
                return null;
            }
            sawField = true;
            if (CollectionUtils.isNotEmpty(idSearch.getIdList())) {
                restricted = true;
                for (UUID id : idSearch.getIdList()) {
                    if (UuidUtils.NULLIFY_MARKER.equals(id))
                        includeUnset = true;
                    else
                        include.add(id);
                }
            }
            if (CollectionUtils.isNotEmpty(idSearch.getIdExcludeList())) {
                for (UUID id : idSearch.getIdExcludeList()) {
                    if (UuidUtils.NULLIFY_MARKER.equals(id))
                        excludeUnset = true;
                    else
                        exclude.add(id);
                }
            }
        }
        if (!sawField)
            return null;
        return new IdScope(restricted, include, includeUnset, exclude, excludeUnset);
    }

    private record LinkField(String key, UUID linkId, boolean forward, UUID farClassId, boolean farClassInheritable) {
    }

    private record LinkNarrow(TwinClassFieldEntity field, LinkField link, IdScope scope) {
    }

    private record CandidateLink(LinkField link, IdScope scope, Map<UUID, Set<UUID>> farIds) {
    }

    record IdScope(boolean restricted, Set<UUID> include, boolean includeUnset, Set<UUID> exclude, boolean excludeUnset) {
        static IdScope unrestricted() {
            return new IdScope(false, Set.of(), false, Set.of(), false);
        }

        boolean allows(UUID value) {
            if (value == null) {
                if (excludeUnset)
                    return false;
                return !restricted || includeUnset;
            }
            if (exclude.contains(value))
                return false;
            return !restricted || include.contains(value);
        }

        IdScope and(IdScope other) {
            boolean nextRestricted = restricted || other.restricted;
            Set<UUID> nextInclude;
            boolean nextIncludeUnset;
            if (!restricted) {
                nextInclude = other.include;
                nextIncludeUnset = other.includeUnset;
            } else if (!other.restricted) {
                nextInclude = include;
                nextIncludeUnset = includeUnset;
            } else {
                nextInclude = new HashSet<>(include);
                nextInclude.retainAll(other.include);
                nextIncludeUnset = includeUnset && other.includeUnset;
            }
            Set<UUID> nextExclude = new HashSet<>(exclude);
            nextExclude.addAll(other.exclude);
            return new IdScope(nextRestricted, nextInclude, nextIncludeUnset, nextExclude, excludeUnset || other.excludeUnset);
        }
    }
}
