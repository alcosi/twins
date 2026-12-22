package org.twins.core.dao.specifications;

import jakarta.persistence.criteria.*;
import org.apache.commons.collections4.MapUtils;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.LTreeUtils;
import org.springframework.data.jpa.domain.Specification;
import org.twins.core.dao.twin.*;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.TwinFieldClause;
import org.twins.core.domain.TwinFieldFilter;
import org.twins.core.domain.search.*;
import org.twins.core.enums.twin.Touch;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

import static org.cambium.common.util.ArrayUtils.concatArray;
import static org.cambium.common.util.SpecificationUtils.getPredicate;
import static org.twins.core.dao.specifications.twin.TwinSpecification.checkSpaceRoleUsersMembership;
import static org.twins.core.dao.specifications.twin.TwinSpecification.checkStatusIdWithFreeze;

public abstract class AbstractTwinEntityBasicSearchSpecification<T> extends CommonSpecification<T> {

    public static <T> Specification<T> createTwinEntityBasicSearchSpecification(TwinSearch twinSearch, UUID userId, String... twinsEntityFieldPath) throws ServiceException {

        String[] idFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.id);
        String[] nameFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.name);
        String[] descriptionFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.description);
        String[] externalIdFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.externalId);
        String[] mainAliasFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.mainAlias);
        String[] assignerUserIdFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.assignerUserId);
        String[] assignerUserNameFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.assignerUserSpecOnly, UserEntity.Fields.name);
        String[] createdByUserIdFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.createdByUserId);
        String[] createdByUserNameFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.createdByUserSpecOnly, UserEntity.Fields.name);
        String[] ownerBusinessAccountIdFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.ownerBusinessAccountId);
        String[] headTwinIdFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.headTwinId);
        String[] hierarchyTreeFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.hierarchyTree);
        String[] twinClassIdFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.twinClassId);
        String[] twinClassFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.twinClass);
        String[] twinClassExtendsHierarchyTreeFieldPath = concatArray(twinClassFieldPath, TwinClassEntity.Fields.extendsHierarchyTree);
        String[] createdAtFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.createdAt);
        String[] headHierarchyCounterDirectChildrenFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.headHierarchyCounterDirectChildren);
        String[] flavorDataListOptionIdFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.flavorDataListOptionId);
        String[] touchFieldPath = concatArray(twinsEntityFieldPath, TwinEntity.Fields.touchesSpecOnly);

        HierarchySearch hierarchyChildrenSearch = Objects.requireNonNullElse(twinSearch.getHierarchyChildrenSearch(), HierarchySearch.EMPTY);

        var commonSpecifications = new Specification[] {
                checkTwinLinks(twinSearch, false,twinsEntityFieldPath),
                checkTwinLinks(twinSearch, true, twinsEntityFieldPath),
                checkUuidIn(twinSearch.getTwinIdList(), false, false, idFieldPath),
                checkUuidIn(twinSearch.getTwinIdExcludeList(), true, false, idFieldPath),
                checkFieldLikeIn(twinSearch.getTwinNameLikeList(), false, true, nameFieldPath),
                checkFieldLikeIn(twinSearch.getTwinNameNotLikeList(), true, true, nameFieldPath),
                checkFieldLikeIn(twinSearch.getTwinDescriptionLikeList(), false, true, descriptionFieldPath),
                checkFieldLikeIn(twinSearch.getTwinDescriptionNotLikeList(), true, true, descriptionFieldPath),
                checkFieldLikeIn(twinSearch.getExternalIdList(), false, true, externalIdFieldPath),
                checkFieldLikeIn(twinSearch.getExternalIdExcludeList(), true, true, externalIdFieldPath),
                checkFieldLikeIn(twinSearch.getMainAliasList(), false, true, mainAliasFieldPath),
                checkUuidIn(twinSearch.getAssigneeUserIdList(), false, false, assignerUserIdFieldPath),
                checkUuidIn(twinSearch.getAssigneeUserIdExcludeList(), true, true, assignerUserIdFieldPath),
                checkFieldLikeIn(twinSearch.getAssigneeUserNameList(), false, true, assignerUserNameFieldPath),
                checkFieldLikeIn(twinSearch.getAssigneeUserNameExcludeList(), true, true, assignerUserNameFieldPath),
                checkUuidIn(twinSearch.getCreatedByUserIdList(), false, false, createdByUserIdFieldPath),
                checkUuidIn(twinSearch.getCreatedByUserIdExcludeList(), true, true, createdByUserIdFieldPath),
                checkFieldLikeIn(twinSearch.getCreatedByUserNameList(), false, true, createdByUserNameFieldPath),
                checkFieldLikeIn(twinSearch.getCreatedByUserNameExcludeList(), true, true, createdByUserNameFieldPath),
                checkUuidIn(twinSearch.getOwnerBusinessAccountIdList(), false, false, ownerBusinessAccountIdFieldPath),
                checkUuidIn(twinSearch.getOwnerBusinessAccountIdExcludeList(), true, true, ownerBusinessAccountIdFieldPath),
                checkSpaceRoleUsersMembership(twinSearch.getSpaceRoleUsersList()),
                checkStatusIdWithFreeze(twinSearch.getStatusIdList(), twinSearch.getStatusIdExcludeList(), twinSearch.isCheckFreezeStatus()),
                checkUuidIn(twinSearch.getHeadTwinIdList(), false, false, headTwinIdFieldPath),
                checkUuidIn(twinSearch.getTwinClassIdExcludeList(), true, false, twinClassIdFieldPath),
                checkUuidExistsInRelated(twinSearch.getTagDataListOptionIdList(), false, TwinTagEntity.class, TwinTagEntity.Fields.twinId, TwinTagEntity.Fields.tagDataListOptionId, idFieldPath),
                checkUuidExistsInRelated(twinSearch.getTagDataListOptionIdExcludeList(), true, TwinTagEntity.class, TwinTagEntity.Fields.twinId, TwinTagEntity.Fields.tagDataListOptionId, idFieldPath),
                checkHierarchyContainsAny(twinSearch.getHierarchyTreeContainsIdList(), hierarchyTreeFieldPath),
                checkUuidExistsInRelated(twinSearch.getMarkerDataListOptionIdList(), false, TwinMarkerEntity.class, TwinMarkerEntity.Fields.twinId, TwinMarkerEntity.Fields.markerDataListOptionId, idFieldPath),
                checkUuidExistsInRelated(twinSearch.getMarkerDataListOptionIdExcludeList(), true, TwinMarkerEntity.class, TwinMarkerEntity.Fields.twinId, TwinMarkerEntity.Fields.markerDataListOptionId, idFieldPath),
                checkUuidIn(twinSearch.getFlavorDataListOptionIdList(), false, false, flavorDataListOptionIdFieldPath),
                checkUuidIn(twinSearch.getFlavorDataListOptionIdExcludeList(), true, true, flavorDataListOptionIdFieldPath),
                checkUuidIn(twinSearch.getHeadTwinClassIdList(), false, false, concatArray(twinClassFieldPath, TwinClassEntity.Fields.headTwinClassId)),
                checkHierarchyContainsAny(twinSearch.getTwinClassExtendsHierarchyContainsIdList(), twinClassExtendsHierarchyTreeFieldPath),
                checkTouchSearch(userId,false,twinSearch.getTouchList(),touchFieldPath),
                checkTouchSearch(userId,true,twinSearch.getTouchExcludeList(),touchFieldPath),
                checkFieldLocalDateTimeBetween(twinSearch.getCreatedAt(), TwinEntity.Fields.createdAt),
                checkHierarchyChildren(hierarchyChildrenSearch.getIdList(), false,  hierarchyChildrenSearch.getDepth(), hierarchyTreeFieldPath),
                checkQueryDistinct(twinSearch.getDistinct()),
                checkFieldIntegerRange(twinSearch.getHeadHierarchyCounterDirectChildrenRange(), headHierarchyCounterDirectChildrenFieldPath)
        };

        return Specification.allOf(concatArray(commonSpecifications, getTwinSearchFieldsSpecifications(twinSearch.getFieldsFilter())));
    }

    protected static <T> Specification<T> checkHierarchyContainsAny(final Set<UUID> hierarchyTreeContainsIdList, String... hierarchyFieldPath) {
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(hierarchyTreeContainsIdList)) return cb.conjunction();
            List<Predicate> predicates = hierarchyTreeContainsIdList.stream().map(id -> {
                Path hierarchyTreeExpression = getFieldPath(root, JoinType.INNER, hierarchyFieldPath);
                return cb.isTrue(cb.function("hierarchy_check_lquery", Boolean.class, hierarchyTreeExpression, cb.literal(LTreeUtils.matchInTheMiddle(id))));

            }).toList();
            return getPredicate(cb, predicates, true);
        };
    }

    protected static <T> Specification<T> checkTouchSearch(UUID userId, boolean exclude, Collection<Touch> touchCollection, String... touchFieldPath) {
        return (root, q, cb) -> {
            if (touchCollection == null || touchCollection.isEmpty()) {
                return cb.conjunction();
            }
            Join touchJoin = (Join) getReducedRoot(root, JoinType.LEFT, touchFieldPath);
            Predicate onUserId = cb.equal(touchJoin.get(TwinTouchEntity.Fields.userId), userId);
            Predicate onTouchId = touchJoin.get(TwinTouchEntity.Fields.touchId).in(touchCollection);
            touchJoin.on(cb.and(onUserId, onTouchId));
            Predicate touchIsNull = cb.isNull(touchJoin.get(TwinTouchEntity.Fields.touchId));
            return exclude ? cb.and(touchIsNull) : cb.and(cb.not(touchIsNull));
        };
    }

    protected static Specification[] getTwinSearchFieldsSpecifications(TwinFieldFilter fieldsFilter) throws ServiceException {
        if (fieldsFilter == null || fieldsFilter.isEmpty()) {
            return new Specification[0];
        }
        List<TwinFieldClause> clauses = fieldsFilter.getClauses();
        if (clauses == null || clauses.isEmpty()) {
            return new Specification[0];
        }
        List<Specification> result = new ArrayList<>();
        for (TwinFieldClause clause : clauses) {
            if (CollectionUtils.isEmpty(clause.getConditions())) {
                continue;
            }
            // the conditions of one clause are OR-ed; a search value rejected by a field typer
            // (ServiceException) fails the whole search with that error as is
            Specification clauseSpec = null;
            for (TwinFieldSearch fieldSearch : clause.getConditions()) {
                Specification conditionSpec;
                if (fieldSearch instanceof TwinFieldValueSearch valueSearch) {
                    conditionSpec = valueSearch.getFieldTyper().searchBy(valueSearch);
                } else if (fieldSearch instanceof TwinFieldLastChangeSearch lastChangeSearch) {
                    conditionSpec = checkTwinFieldLastChange(lastChangeSearch);
                } else {
                    conditionSpec = (Specification<TwinEntity>) (root, query, cb) -> cb.conjunction();
                }
                clauseSpec = clauseSpec == null ? conditionSpec : clauseSpec.or(conditionSpec);
            }
            result.add(clauseSpec);
        }
        return result.toArray(new Specification[0]);
    }

    protected static Specification<TwinEntity> checkTwinFieldLastChange(final TwinFieldLastChangeSearch search) {
        return (root, query, cb) -> {
            if (search == null) {
                return cb.conjunction();
            }

            Join<TwinEntity, TwinLastChangeEntity> join = root.join(TwinEntity.Fields.lastChangesSpecOnly, JoinType.INNER);
            join.on(cb.equal(join.get(TwinLastChangeEntity.Fields.twinClassFieldId), search.getTwinClassFieldEntity().getId()));

            Path<Timestamp> lastChangedAt = join.get(TwinLastChangeEntity.Fields.lastChangedAt);

            if (search instanceof TwinFieldLastChangeSearchRange range) {
                List<Predicate> predicates = new ArrayList<>();
                if (range.getEquals() != null) {
                    predicates.add(cb.equal(lastChangedAt, Timestamp.valueOf(range.getEquals())));
                }
                if (range.getLessThenOrEquals() != null) {
                    predicates.add(cb.lessThanOrEqualTo(lastChangedAt, Timestamp.valueOf(range.getLessThenOrEquals())));
                }
                if (range.getMoreThenOrEquals() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(lastChangedAt, Timestamp.valueOf(range.getMoreThenOrEquals())));
                }
                return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
            }

            if (search instanceof TwinFieldLastChangeSearchBefore before) {
                LocalDateTime threshold = LocalDateTime.now().minusSeconds(before.getLessThenSecondsAgo());
                return cb.greaterThanOrEqualTo(lastChangedAt, Timestamp.valueOf(threshold));
            }

            return cb.conjunction();
        };
    }

    protected static Specification checkTwinLinks(TwinSearch twinSearch, boolean srcElseDst, String... twinsEntityFieldPath) {
        return (root, query, cb) -> {

            From twinsJoin = getReducedRoot(root, JoinType.INNER, twinsEntityFieldPath);

            String targetJoinFieldName = srcElseDst ? TwinEntity.Fields.linksByDstTwinIdSpecOnly : TwinEntity.Fields.linksBySrcTwinIdSpecOnly;
            String searchDirectionFieldName = srcElseDst ? TwinLinkEntity.Fields.srcTwinId : TwinLinkEntity.Fields.dstTwinId;
            Map<UUID, Set<UUID>> linksAnyOfList = srcElseDst ? twinSearch.getSrcLinksAnyOfList() : twinSearch.getDstLinksAnyOfList();
            Map<UUID, Set<UUID>> linksAllOfList = srcElseDst ? twinSearch.getSrcLinksAllOfList() : twinSearch.getDstLinksAllOfList();
            Map<UUID, Set<UUID>> linksNoAnyOfList = srcElseDst ? twinSearch.getSrcLinksNoAnyOfList() : twinSearch.getDstLinksNoAnyOfList();
            Map<UUID, Set<UUID>> linksNoAllOfList = srcElseDst ? twinSearch.getSrcLinksNoAllOfList() : twinSearch.getDstLinksNoAllOfList();

            List<Predicate> predicatesAny = new ArrayList<>();
            if (MapUtils.isNotEmpty(linksAnyOfList)) {
                Join<TwinEntity, TwinLinkEntity> linkTwinInnerJoin = twinsJoin.join(targetJoinFieldName, JoinType.INNER);
                for (Map.Entry<UUID, Set<UUID>> entry : linksAnyOfList.entrySet()) {
                    Predicate linkCondition = cb.equal(linkTwinInnerJoin.get(TwinLinkEntity.Fields.linkId), entry.getKey());
                    Predicate searchDirectionTwinCondition = entry.getValue().isEmpty() ? cb.conjunction() : linkTwinInnerJoin.get(searchDirectionFieldName).in(entry.getValue());
                    predicatesAny.add(cb.and(linkCondition, searchDirectionTwinCondition));
                }
            }

            List<Predicate> predicatesAll = new ArrayList<>();
            if (MapUtils.isNotEmpty(linksAllOfList)) {
                for (Map.Entry<UUID, Set<UUID>> entry : linksAllOfList.entrySet()) {
                    Join linkTwinInner = twinsJoin.join(targetJoinFieldName, JoinType.INNER);
                    Predicate searchDirectionTwinCondition = entry.getValue().isEmpty() ? cb.conjunction() : linkTwinInner.get(searchDirectionFieldName).in(entry.getValue());
                    linkTwinInner.on(searchDirectionTwinCondition);
                    Predicate linkCondition = cb.equal(linkTwinInner.get(TwinLinkEntity.Fields.linkId), entry.getKey());
                    predicatesAll.add(cb.and(linkCondition));
                }
            }

            Predicate include;
            if (!predicatesAny.isEmpty() && !predicatesAll.isEmpty())
                include = cb.and(cb.or(predicatesAny.toArray(new Predicate[0])), cb.and(predicatesAll.toArray(new Predicate[0])));
            else if (!predicatesAny.isEmpty())
                include = cb.or(predicatesAny.toArray(new Predicate[0]));
            else if (!predicatesAll.isEmpty())
                include = cb.and(predicatesAll.toArray(new Predicate[0]));
            else
                include = cb.conjunction();

            List<Predicate> excludePredicatesAny = new ArrayList<>();
            if (MapUtils.isNotEmpty(linksNoAnyOfList)) {
                for (Map.Entry<UUID, Set<UUID>> entry : linksNoAnyOfList.entrySet()) {
                    Join linkTwinInnerJoin = twinsJoin.join(targetJoinFieldName, JoinType.LEFT);
                    Predicate onLink = cb.equal(linkTwinInnerJoin.get(TwinLinkEntity.Fields.linkId), entry.getKey());
                    Predicate onDirection = entry.getValue().isEmpty() ? cb.conjunction() : linkTwinInnerJoin.get(searchDirectionFieldName).in(entry.getValue());
                    linkTwinInnerJoin.on(onLink, onDirection);
                    excludePredicatesAny.add(cb.isNull(linkTwinInnerJoin.get(srcElseDst ? TwinLinkEntity.Fields.dstTwinId : TwinLinkEntity.Fields.srcTwinId)));
                }
            }

            List<Predicate> excludePredicatesAll = new ArrayList<>();
            if (MapUtils.isNotEmpty(linksNoAllOfList)) {
                for (Map.Entry<UUID, Set<UUID>> entry : linksNoAllOfList.entrySet()) {
                    Join linkTwinInnerJoin = twinsJoin.join(targetJoinFieldName, JoinType.LEFT);
                    Predicate onLink = cb.equal(linkTwinInnerJoin.get(TwinLinkEntity.Fields.linkId), entry.getKey());
                    Predicate onDirection = entry.getValue().isEmpty() ? cb.conjunction() : linkTwinInnerJoin.get(searchDirectionFieldName).in(entry.getValue());
                    linkTwinInnerJoin.on(onLink, onDirection);
                    excludePredicatesAll.add(cb.isNull(linkTwinInnerJoin.get(srcElseDst ? TwinLinkEntity.Fields.dstTwinId : TwinLinkEntity.Fields.srcTwinId)));
                }
            }

            Predicate exclude;
            if (!excludePredicatesAny.isEmpty() && !excludePredicatesAll.isEmpty())
                exclude = cb.and(cb.or(excludePredicatesAny.toArray(new Predicate[0])), cb.and(excludePredicatesAll.toArray(new Predicate[0])));
            else if (!excludePredicatesAny.isEmpty())
                exclude = cb.or(excludePredicatesAny.toArray(new Predicate[0]));
            else if (!excludePredicatesAll.isEmpty())
                exclude = cb.and(excludePredicatesAll.toArray(new Predicate[0]));
            else
                exclude = cb.conjunction();

            return cb.and(include, exclude);
        };
    }
}
