package org.twins.core.dao.specifications.twin;

import jakarta.persistence.criteria.*;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.UuidUtils;
import org.hibernate.query.sqm.tree.expression.SqmExpression;
import org.hibernate.query.sqm.tree.expression.ValueBindJpaCriteriaParameter;
import org.hibernate.query.sqm.tree.predicate.SqmComparisonPredicate;
import org.springframework.data.jpa.domain.Specification;
import org.twins.core.dao.space.SpaceRoleUserEntity;
import org.twins.core.dao.specifications.AbstractTwinEntityBasicSearchSpecification;
import org.twins.core.dao.twin.*;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.twinclass.TwinClassFreezeEntity;
import org.twins.core.domain.search.*;
import org.twins.core.exception.ErrorCodeTwins;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

import static org.cambium.common.util.SpecificationUtils.getPredicate;

@Slf4j
public class TwinSpecification extends AbstractTwinEntityBasicSearchSpecification<TwinEntity> {

    public static Specification<TwinEntity> checkHeadTwin(Specification<TwinEntity> headSpecification, TwinSearch headSearch) {
        return (root, query, cb) -> {
            if (null == headSpecification) return cb.conjunction();
            Subquery<UUID> subquery = query.subquery(UUID.class);
            Root<TwinEntity> subRoot = subquery.from(TwinEntity.class);

            List<Predicate> classPredicates = new ArrayList<>();
            Predicate classPredicate = null;
            if (!CollectionUtils.isEmpty(headSearch.getTwinClassIdList())) {
                for (UUID twinClassId : headSearch.getTwinClassIdList())
                    classPredicates.add(cb.equal(subRoot.get(TwinEntity.Fields.twinClassId), twinClassId));
                classPredicate = getPredicate(cb, classPredicates, true);
            }
            subquery.select(subRoot.get(TwinEntity.Fields.id)).where(
                    headSpecification.toPredicate(subRoot, query, cb),
                    null != classPredicate ? classPredicate : cb.conjunction()
            );
            return cb.in(root.get(TwinEntity.Fields.headTwinId)).value(subquery);
        };
    }

    public static Specification<TwinEntity> checkChildrenTwins(Specification<TwinEntity> childrenSpecification, TwinSearch childrenSearch) {
        return (root, query, cb) -> {
            if (null == childrenSpecification) return cb.conjunction();
            Subquery<UUID> subquery = query.subquery(UUID.class);
            Root<TwinEntity> subRoot = subquery.from(TwinEntity.class);
            List<Predicate> classPredicates = new ArrayList<>();
            Predicate classPredicate = null;
            if (!CollectionUtils.isEmpty(childrenSearch.getTwinClassIdList())) {
                for (UUID twinClassId : childrenSearch.getTwinClassIdList())
                    classPredicates.add(cb.equal(subRoot.get(TwinEntity.Fields.twinClassId), twinClassId));
                classPredicate = getPredicate(cb, classPredicates, true);
            }
            subquery.select(subRoot.get(TwinEntity.Fields.headTwinId)).where(
                    childrenSpecification.toPredicate(subRoot, query, cb),
                    null != classPredicate ? classPredicate : cb.conjunction()
            );
            return cb.in(root.get(TwinEntity.Fields.id)).value(subquery);
        };
    }

    /**
     * Checks twin status with consideration of freeze status from twin class.
     * If twin class has freeze status (twinClassFreezeId is not null), it has priority over twin's native status.
     *
     * @param statusIdList          list of status ids to check (include)
     * @param statusIdExcludeList   list of status ids to exclude
     * @param checkFreezeStatus     if true, freeze status from twin class will be considered
     * @return specification for status check with freeze consideration
     */
    public static Specification<TwinEntity> checkStatusIdWithFreeze(Set<UUID> statusIdList, Set<UUID> statusIdExcludeList, boolean checkFreezeStatus) {
        return (root, query, cb) -> {
            if (!checkFreezeStatus) {
                // Use standard logic without freeze consideration
                Predicate include = CollectionUtils.isEmpty(statusIdList)
                    ? cb.conjunction()
                    : root.get(TwinEntity.Fields.twinStatusId).in(statusIdList);
                Predicate exclude = CollectionUtils.isEmpty(statusIdExcludeList)
                    ? cb.conjunction()
                    : cb.not(root.get(TwinEntity.Fields.twinStatusId).in(statusIdExcludeList));
                return cb.and(include, exclude);
            }

            // With freeze consideration: use COALESCE(twinClassFreeze.twinStatusId, twin.twinStatusId)
            // Join chain: twin -> twin_class (INNER) -> twin_class_freeze (LEFT)
            Join twinClassJoin = getOrCreateJoin(root, TwinEntity.Fields.twinClass, JoinType.INNER);
            Join twinClassFreezeJoin = getOrCreateJoin(twinClassJoin, TwinClassEntity.Fields.twinClassFreeze, JoinType.LEFT);

            Expression<UUID> effectiveStatus = cb.coalesce(
                twinClassFreezeJoin.get(TwinClassFreezeEntity.Fields.twinStatusId),
                root.get(TwinEntity.Fields.twinStatusId)
            );

            Predicate include = CollectionUtils.isEmpty(statusIdList)
                ? cb.conjunction()
                : effectiveStatus.in(statusIdList);
            Predicate exclude = CollectionUtils.isEmpty(statusIdExcludeList)
                ? cb.conjunction()
                : cb.not(effectiveStatus.in(statusIdExcludeList));
            return cb.and(include, exclude);
        };
    }


    public static Specification<TwinEntity> checkFieldNumeric(final TwinFieldValueSearchNumeric search) throws ServiceException {
        return (root, query, cb) -> {
            if(search.isEmptySearch()) return cb.conjunction();
            Join<TwinEntity, TwinFieldSimpleEntity> twinFieldSimpleJoin = getOrCreateFieldJoin(root, cb, search.getTwinClassFieldEntity().getId(), TwinEntity.Fields.fieldsSimpleSpecOnly, JoinType.INNER);
            // convert string to double in DB for math compare
            Expression<Double> numericValue = cb.function("text2double", Double.class, twinFieldSimpleJoin.get(TwinFieldSimpleEntity.Fields.value));

            List<Predicate> predicates = new ArrayList<>();
            if (search.getLessThen() != null)
                predicates.add(cb.lessThan(numericValue, cb.literal(search.getLessThen())));

            if (search.getMoreThen() != null)
                predicates.add(cb.greaterThan(numericValue, cb.literal(search.getMoreThen())));

            Predicate lessAndMore = null;
            if (!predicates.isEmpty())
                lessAndMore = getPredicate(cb, predicates, false);

            Predicate equals = null;
            if (search.getEquals() != null)
                equals = cb.equal(numericValue, cb.literal(search.getEquals()));

            Predicate finalPredicate = cb.conjunction();
            if (null != equals && null != lessAndMore) {
                predicates = new ArrayList<>();
                predicates.add(lessAndMore);
                predicates.add(equals);
                finalPredicate = getPredicate(cb, predicates, true);
            } else if (null != equals)
                finalPredicate = equals;
            else if (null != lessAndMore)
                finalPredicate = lessAndMore;
            return finalPredicate;
        };
    }

    public static Specification<TwinEntity> checkFieldDecimal(final TwinFieldValueSearchNumeric search) throws ServiceException {
        return (root, query, cb) -> {
            if(search.isEmptySearch()) return cb.conjunction();
            Join<TwinEntity, TwinFieldDecimalEntity> twinFieldDecimalJoin = getOrCreateFieldJoin(root, cb, search.getTwinClassFieldEntity().getId(), TwinEntity.Fields.fieldsDecimalSpecOnly, JoinType.INNER);
            Expression<BigDecimal> decimalValue = twinFieldDecimalJoin.get(TwinFieldDecimalEntity.Fields.value);

            List<Predicate> predicates = new ArrayList<>();
            if (search.getLessThen() != null)
                predicates.add(cb.lessThan(decimalValue, cb.literal(BigDecimal.valueOf(search.getLessThen()))));

            if (search.getMoreThen() != null)
                predicates.add(cb.greaterThan(decimalValue, cb.literal(BigDecimal.valueOf(search.getMoreThen()))));

            Predicate lessAndMore = null;
            if (!predicates.isEmpty())
                lessAndMore = getPredicate(cb, predicates, false);

            Predicate equals = null;
            if (search.getEquals() != null)
                equals = cb.equal(decimalValue, cb.literal(BigDecimal.valueOf(search.getEquals())));

            Predicate finalPredicate = cb.conjunction();
            if (null != equals && null != lessAndMore) {
                predicates = new ArrayList<>();
                predicates.add(lessAndMore);
                predicates.add(equals);
                finalPredicate = getPredicate(cb, predicates, true);
            } else if (null != equals)
                finalPredicate = equals;
            else if (null != lessAndMore)
                finalPredicate = lessAndMore;
            return finalPredicate;
        };
    }

    /**
     * Same numeric range predicate as {@link #checkFieldDecimal}, against a calculated value
     * rather than a stored {@code twin_field_decimal} row.
     */
    public static Specification<TwinEntity> checkCalculatedNumeric(
            final TwinFieldValueSearchNumeric search,
            final CalculatedNumericValue valueFactory) {
        return (root, query, cb) -> {
            if (search.isEmptySearch()) return cb.conjunction();
            Expression<BigDecimal> decimalValue = valueFactory.value(root, query, cb);

            List<Predicate> predicates = new ArrayList<>();
            if (search.getLessThen() != null)
                predicates.add(cb.lessThan(decimalValue, cb.literal(BigDecimal.valueOf(search.getLessThen()))));

            if (search.getMoreThen() != null)
                predicates.add(cb.greaterThan(decimalValue, cb.literal(BigDecimal.valueOf(search.getMoreThen()))));

            Predicate lessAndMore = null;
            if (!predicates.isEmpty())
                lessAndMore = getPredicate(cb, predicates, false);

            Predicate equals = null;
            if (search.getEquals() != null)
                equals = cb.equal(decimalValue, cb.literal(BigDecimal.valueOf(search.getEquals())));

            Predicate finalPredicate = cb.conjunction();
            if (null != equals && null != lessAndMore) {
                predicates = new ArrayList<>();
                predicates.add(lessAndMore);
                predicates.add(equals);
                finalPredicate = getPredicate(cb, predicates, true);
            } else if (null != equals)
                finalPredicate = equals;
            else if (null != lessAndMore)
                finalPredicate = lessAndMore;
            return finalPredicate;
        };
    }

    @FunctionalInterface
    public interface CalculatedNumericValue {
        Expression<BigDecimal> value(Root<TwinEntity> root, CriteriaQuery<?> query, CriteriaBuilder cb);
    }

    public static Specification<TwinEntity> checkFieldDate(final TwinFieldValueSearchDate search, final String... fieldPath) {
        return (root, query, cb) -> {
            if (search.isEmptySearch()) return cb.conjunction();

            Join<TwinEntity, TwinFieldSimpleEntity> twinFieldSimpleJoin = getOrCreateFieldJoin(root, cb, search.getTwinClassFieldEntity().getId(), TwinEntity.Fields.fieldsSimpleSpecOnly, JoinType.INNER);

            Expression<String> stringValue = twinFieldSimpleJoin.get(TwinFieldSimpleEntity.Fields.value);
            Expression<LocalDateTime> dateTimeValue = cb.function("text2timestamp", LocalDateTime.class, stringValue);

            Predicate valuePredicate = cb.conjunction();
            if (search.getLessThenOrEquals() != null || search.getMoreThenOrEquals() != null || search.getEquals() != null) {
                if(!search.isEmpty())
                    valuePredicate = cb.and(cb.isNotNull(stringValue), cb.notEqual(stringValue, cb.literal("")));

                boolean hasRange = false;
                Predicate rangePredicate = cb.conjunction();
                if (search.getLessThenOrEquals() != null) {
                    rangePredicate = cb.and(rangePredicate, cb.lessThan(dateTimeValue, cb.literal(search.getLessThenOrEquals())));
                    hasRange = true;
                }
                if (search.getMoreThenOrEquals() != null) {
                    rangePredicate = cb.and(rangePredicate, cb.greaterThan(dateTimeValue, cb.literal(search.getMoreThenOrEquals())));
                    hasRange = true;
                }

                if (search.getEquals() != null) {
                    Predicate equalsPredicate = cb.equal(dateTimeValue, cb.literal(search.getEquals()));
                    if (hasRange) {
                        valuePredicate = cb.and(valuePredicate, cb.or(rangePredicate, equalsPredicate));
                    } else {
                        valuePredicate = cb.and(valuePredicate, equalsPredicate);
                    }
                } else if (hasRange) {
                    valuePredicate = cb.and(valuePredicate, rangePredicate);
                }
            }
            if (search.isEmpty())
                return cb.or(valuePredicate, cb.or(cb.equal(stringValue, cb.literal("")), cb.isNull(stringValue)));

            return valuePredicate;
        };
    }


    public static Specification<TwinEntity> checkFieldUuidIn(final TwinFieldValueSearchId search, final String... fieldPath) {
        return (root, query, cb) -> {
            Path<UUID> fieldExpression = getFieldPath(root, JoinType.INNER, fieldPath);

            Predicate include;
            if (CollectionUtils.isNotEmpty(search.getIdList())) include = fieldExpression.in(search.getIdList());
            else include = cb.conjunction();

            Predicate exclude;
            if (CollectionUtils.isNotEmpty(search.getIdExcludeList())) exclude = cb.not(fieldExpression.in(search.getIdExcludeList()));
            else exclude = cb.conjunction();

            return cb.and(include, exclude);
        };
    }

    public static Specification<TwinEntity> checkFieldText(final TwinFieldValueSearchText search, final String... fieldPath) {
        return (root, query, cb) -> {
            if(search.isEmptySearch()) return cb.conjunction();
            Path<String> fieldExpression;
            if (fieldPath.length > 0 && TwinEntity.Fields.fieldsSimpleSpecOnly.equals(fieldPath[0])) {
                Join<TwinEntity, TwinFieldSimpleEntity> twinFieldSimpleJoin = getOrCreateFieldJoin(root, cb, search.getTwinClassFieldEntity().getId(), fieldPath[0], JoinType.INNER);
                fieldExpression = twinFieldSimpleJoin.get(fieldPath[1]);
            } else if(fieldPath.length > 0) {
                fieldExpression = getFieldPath(root, JoinType.INNER, fieldPath);
            } else {
                return cb.conjunction();
            }

            List<Predicate> predicatesAny = new ArrayList<>();
            if (CollectionUtils.isNotEmpty(search.getValueLikeAnyOfList()))
                for (String value : search.getValueLikeAnyOfList())
                    predicatesAny.add(cb.like(fieldExpression, value, escapeChar));
            List<Predicate> predicatesAll = new ArrayList<>();
            if (CollectionUtils.isNotEmpty(search.getValueLikeAllOfList()))
                for (String value : search.getValueLikeAllOfList())
                    predicatesAll.add(cb.like(fieldExpression, value, escapeChar));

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
            if (CollectionUtils.isNotEmpty(search.getValueLikeNoAnyOfList()))
                for (String value : search.getValueLikeNoAnyOfList())
                    excludePredicatesAny.add(cb.notLike(fieldExpression, value, escapeChar));
            List<Predicate> excludePredicatesAll = new ArrayList<>();
            if (CollectionUtils.isNotEmpty(search.getValueLikeNoAllOfList()))
                for (String value : search.getValueLikeNoAllOfList())
                    excludePredicatesAll.add(cb.notLike(fieldExpression, value, escapeChar));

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

    //TODO    Need a load test to compare subquery execution speed with join
    /**
     * Twin search by a datalist-typed field ({@code FieldTyperList} heirs: the selectListV1 / selectLongV1 fields).
     * <p>
     * The NULLIFY_MARKER uuid (ffffffff-ffff-ffff-ffff-ffffffffffff) in a list stands for the "no value" state of
     * the field: the twin has no twin_field_data_list row of the field at all — the same twins as the "not set"
     * group of the group API. In an include list ({@code optionsAnyOfList} / {@code optionsAllOfList}) it matches
     * the twins without any value, in an exclude list ({@code optionsNoAnyOfList} / {@code optionsNoAllOfList}) —
     * the twins with at least one value. The marker must be the only element of its list; a marker in an include
     * list can not be combined with real option ids of another include list ("no value" and "has the option" is
     * a contradiction) and can not be sent in an include list and in an exclude list of one search at the same
     * time. A marker in an include list combines with exclude lists as expected — a twin without any value has
     * nothing to exclude.
     * <p>
     * The storage is joined with a LEFT join, so twins without any value stay in the row set for the "no value"
     * search. Every other search adds an explicit "has at least one value" predicate (its former inner join
     * semantic) instead of relying on the join type: {@link #getOrCreateFieldJoin} reuses the first join created
     * for the field whatever join type is requested next, so the result must not depend on that join type.
     */
    public static Specification<TwinEntity> checkFieldList(final TwinFieldValueSearchList search) throws ServiceException {
        TwinClassFieldEntity twinClassField = search.getTwinClassFieldEntity();
        validateNullifyMarkerIsNotMixed(twinClassField, search.getOptionsAnyOfList(), "optionsAnyOfList");
        validateNullifyMarkerIsNotMixed(twinClassField, search.getOptionsAllOfList(), "optionsAllOfList");
        validateNullifyMarkerIsNotMixed(twinClassField, search.getOptionsNoAnyOfList(), "optionsNoAnyOfList");
        validateNullifyMarkerIsNotMixed(twinClassField, search.getOptionsNoAllOfList(), "optionsNoAllOfList");
        boolean includeEmpty = containsNullifyMarker(search.getOptionsAnyOfList()) || containsNullifyMarker(search.getOptionsAllOfList());
        boolean excludeEmpty = containsNullifyMarker(search.getOptionsNoAnyOfList()) || containsNullifyMarker(search.getOptionsNoAllOfList());
        // the flags above carry the marker meaning — the predicates deal with the real option ids only
        Set<UUID> optionsAnyOfList = stripNullifyMarker(search.getOptionsAnyOfList());
        Set<UUID> optionsAllOfList = stripNullifyMarker(search.getOptionsAllOfList());
        Set<UUID> optionsNoAnyOfList = stripNullifyMarker(search.getOptionsNoAnyOfList());
        Set<UUID> optionsNoAllOfList = stripNullifyMarker(search.getOptionsNoAllOfList());
        if (includeEmpty && excludeEmpty)
            throw new ServiceException(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT,
                    twinClassField.logNormal() + " NULLIFY_MARKER can not be used in include and exclude lists at the same time");
        if (includeEmpty && (CollectionUtils.isNotEmpty(optionsAnyOfList) || CollectionUtils.isNotEmpty(optionsAllOfList)))
            throw new ServiceException(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT,
                    twinClassField.logNormal() + " NULLIFY_MARKER can not be combined with option ids of another include list");
        return (root, query, cb) -> {
            if(search.isEmptySearch()) return cb.conjunction();
            Join<TwinEntity, TwinFieldDataListEntity> twinFieldListJoin = getOrCreateFieldJoin(root, cb, twinClassField.getId(), TwinEntity.Fields.fieldsListSpecOnly, JoinType.LEFT);
            Path<UUID> storedTwinId = twinFieldListJoin.get(TwinFieldBaseEntity.Fields.twinId); // null exactly when the twin has no value of the field

            Predicate includeAny = cb.conjunction();
            if (includeEmpty)
                includeAny = cb.isNull(storedTwinId);
            else if (CollectionUtils.isNotEmpty(optionsAnyOfList))
                includeAny = twinFieldListJoin.get(TwinFieldDataListEntity.Fields.dataListOptionId).in(optionsAnyOfList);

            Predicate includeAll = cb.conjunction();
            if (CollectionUtils.isNotEmpty(optionsAllOfList)) {
                List<Predicate> allOfPredicates = new ArrayList<>();
                for (UUID option : optionsAllOfList) {
                    Join<TwinEntity, TwinFieldDataListEntity> twinFieldJoinForAll = root.join(TwinEntity.Fields.fieldsListSpecOnly, JoinType.INNER);
                    twinFieldJoinForAll.on(
                            cb.equal(twinFieldJoinForAll.get(TwinFieldBaseEntity.Fields.twinClassFieldId), search.getTwinClassFieldEntity().getId()),
                            cb.equal(twinFieldJoinForAll.get(TwinFieldDataListEntity.Fields.dataListOptionId), option)
                    );
                    allOfPredicates.add(cb.isNotNull(twinFieldJoinForAll));
                }
                includeAll = getPredicate(cb, allOfPredicates, false);
                cb.and(allOfPredicates.toArray(new Predicate[0]));
            }

            Predicate include = cb.and(includeAny, includeAll);


            Predicate excludeAny = cb.conjunction();
            if (CollectionUtils.isNotEmpty(optionsNoAnyOfList))
                excludeAny = cb.not(twinFieldListJoin.get(TwinFieldDataListEntity.Fields.dataListOptionId).in(optionsNoAnyOfList));
            if (excludeEmpty)
                excludeAny = cb.and(excludeAny, cb.isNotNull(storedTwinId));
            else if (includeEmpty && CollectionUtils.isNotEmpty(optionsNoAnyOfList))
                // a twin without any value has nothing to exclude — the exclusion must not drop its null row
                excludeAny = cb.or(cb.isNull(storedTwinId), excludeAny);


            Predicate excludeAll = cb.conjunction();
            if (CollectionUtils.isNotEmpty(optionsNoAllOfList)) {
                List<Predicate> noAllOfPredicates = new ArrayList<>();
                for (UUID option : optionsNoAllOfList) {
                    Join<TwinEntity, TwinFieldDataListEntity> twinFieldJoinForNoAll = root.join(TwinEntity.Fields.fieldsListSpecOnly, JoinType.LEFT);
                    twinFieldJoinForNoAll.on(
                            cb.equal(twinFieldJoinForNoAll.get(TwinFieldBaseEntity.Fields.twinClassFieldId), search.getTwinClassFieldEntity().getId()),
                            cb.equal(twinFieldJoinForNoAll.get(TwinFieldDataListEntity.Fields.dataListOptionId), option)
                    );
                    noAllOfPredicates.add(cb.isNotNull(twinFieldJoinForNoAll));
                }
                excludeAll = cb.not(getPredicate(cb, noAllOfPredicates, false));
            }

            Predicate exclude = cb.and(excludeAny, excludeAll);

            // a search without the marker in an include list keeps its former inner join semantic: the twin has at least one value of the field
            Predicate hasValue = includeEmpty ? cb.conjunction() : cb.isNotNull(storedTwinId);
            return cb.and(include, exclude, hasValue);

        };
    }

    public static Specification<TwinEntity> checkFieldBoolean(final TwinFieldValueSearchBoolean search) {
        return (root, query, cb) -> {
            if (search.isEmptySearch()) {
                return cb.conjunction();
            }

            return getPredicateForBoolean(root, cb , search);
        };
    }

    public static Specification<TwinEntity> checkFieldBooleanWithPhantoms(final TwinFieldValueSearchBoolean search, Boolean defaultValue) {
        return (root, query, cb) -> {
            if (search.isEmptySearch()) {
                return cb.conjunction();
            } else if (search.getValue().equals(defaultValue)) {
                //  left join twin_field_boolean
                Join<TwinEntity, TwinFieldBooleanEntity> tfbJoin = getOrCreateFieldJoin(root, cb, search.getTwinClassFieldEntity().getId(), TwinEntity.Fields.fieldsBooleanSpecOnly, JoinType.LEFT);

                Predicate missingBooleanRecord = cb.isNull(tfbJoin.get(TwinFieldBaseEntity.Fields.twinId));
                Predicate valueEqualsSearch = cb.equal(tfbJoin.get(TwinFieldBooleanEntity.Fields.value), search.getValue());

                //  equivalent to inner join twin_class_field (we don't have list of TwinClassFieldEntity fields to join them)
                Subquery<Long> tcfExists = query.subquery(Long.class);
                Root<TwinClassFieldEntity> tcfRoot = tcfExists.from(TwinClassFieldEntity.class);
                tcfExists.select(cb.literal(1L));
                tcfExists.where(
                        cb.equal(tcfRoot.get(TwinClassFieldEntity.Fields.id), search.getTwinClassFieldEntity().getId()),
                        cb.equal(tcfRoot.get(TwinClassFieldEntity.Fields.twinClassId), root.get(TwinEntity.Fields.twinClassId))
                );

                return cb.and(cb.exists(tcfExists), cb.or(missingBooleanRecord, valueEqualsSearch));
            } else {
                return getPredicateForBoolean(root, cb, search);
            }
        };
    }

    private static Predicate getPredicateForBoolean(Root<TwinEntity> root, CriteriaBuilder cb, final TwinFieldValueSearchBoolean search) {
        Join<TwinEntity, TwinFieldBooleanEntity> twinFieldBooleanJoin = getOrCreateFieldJoin(root, cb, search.getTwinClassFieldEntity().getId(), TwinEntity.Fields.fieldsBooleanSpecOnly, JoinType.INNER);

        Expression<Boolean> booleanField = twinFieldBooleanJoin.get(TwinFieldBooleanEntity.Fields.value);

        return cb.equal(booleanField, search.getValue());
    }

    public static Specification<TwinEntity> checkFieldTimestamp(TwinFieldValueSearchDate search) {
        return (root, query, cb) -> {
            // Special case: empty=false with no parameters means "is not null" search
            boolean isNotNullSearch = !search.isEmpty() && search.getEquals() == null &&
                    search.getLessThenOrEquals() == null && search.getMoreThenOrEquals() == null;

            JoinType joinType = (search.isEmpty() || isNotNullSearch) ? JoinType.LEFT : JoinType.INNER;
            Join<TwinEntity, TwinFieldTimestampEntity> join = getOrCreateFieldJoin(root, cb, search.getTwinClassFieldEntity().getId(), TwinEntity.Fields.fieldsTimestampSpecOnly, joinType);

            Expression<Timestamp> timestampField = join.get(TwinFieldTimestampEntity.Fields.value);
            java.util.List<Predicate> predicates = new java.util.ArrayList<>();

            if (search.getEquals() != null)
                predicates.add(cb.equal(timestampField, convertToTimestamp(search.getEquals())));
            if (search.getLessThenOrEquals() != null)
                predicates.add(cb.lessThanOrEqualTo(timestampField, convertToTimestamp(search.getLessThenOrEquals())));
            if (search.getMoreThenOrEquals() != null)
                predicates.add(cb.greaterThanOrEqualTo(timestampField, convertToTimestamp(search.getMoreThenOrEquals())));

            // For isNotNullSearch (empty=false with no parameters), add isNotNull check
            if (isNotNullSearch) {
                return cb.isNotNull(timestampField);
            }

            Predicate valuePredicate = predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
            if (search.isEmpty())
                return cb.or(valuePredicate, cb.isNull(timestampField));
            return valuePredicate;
        };
    }

    private static Timestamp convertToTimestamp(java.time.LocalDateTime localDateTime) {
        return Timestamp.valueOf(localDateTime);
    }

    public static Specification<TwinEntity> checkFieldTwinClassList(final TwinFieldValueSearchTwinClassList search) {
        return (root, query, cb) -> {
            if(search.isEmptySearch()) {
                return cb.conjunction();
            }

            Join<TwinEntity, TwinFieldTwinClassEntity> twinFieldTwinClassJoin = getOrCreateFieldJoin(root, cb, search.getTwinClassFieldEntity().getId(), TwinEntity.Fields.fieldsTwinClassListSpecOnly, JoinType.INNER);

            Predicate includeAny;
            if (CollectionUtils.isNotEmpty(search.getIdIncludeAnySet())) {
                includeAny = twinFieldTwinClassJoin.get(TwinFieldTwinClassEntity.Fields.twinClassId).in(search.getIdIncludeAnySet());
            } else {
                includeAny = cb.conjunction();
            }

            Predicate includeAll;
            if (CollectionUtils.isNotEmpty(search.getIdIncludeAllSet())) {
                List<Predicate> includeAllPredicates = new ArrayList<>();
                for (UUID id : search.getIdIncludeAllSet()) {
                    Subquery<Long> subquery = cb.createQuery().subquery(Long.class);
                    Root<TwinFieldTwinClassEntity> subRoot = subquery.from(TwinFieldTwinClassEntity.class);
                    subquery.select(cb.literal(1L));
                    subquery.where(
                            cb.equal(subRoot.get(TwinFieldBaseEntity.Fields.twinId), root.get(TwinEntity.Fields.id)),
                            cb.equal(subRoot.get(TwinFieldBaseEntity.Fields.twinClassFieldId), search.getTwinClassFieldEntity().getId()),
                            cb.equal(subRoot.get(TwinFieldTwinClassEntity.Fields.twinClassId), id)
                    );
                    includeAllPredicates.add(cb.exists(subquery));
                }
                includeAll = cb.and(includeAllPredicates.toArray(new Predicate[0]));
            } else {
                includeAll = cb.conjunction();
            }

            Predicate excludeAny;
            if (CollectionUtils.isNotEmpty(search.getIdExcludeAnySet())) {
                Subquery<UUID> excludeAnySubquery = cb.createQuery().subquery(UUID.class);
                Root<TwinFieldTwinClassEntity> excludeAnyRoot = excludeAnySubquery.from(TwinFieldTwinClassEntity.class);
                excludeAnySubquery.select(excludeAnyRoot.get(TwinFieldBaseEntity.Fields.twinId));
                excludeAnySubquery.where(
                        cb.equal(excludeAnyRoot.get(TwinFieldBaseEntity.Fields.twinId), root.get(TwinEntity.Fields.id)),
                        cb.equal(excludeAnyRoot.get(TwinFieldBaseEntity.Fields.twinClassFieldId), search.getTwinClassFieldEntity().getId()),
                        excludeAnyRoot.get(TwinFieldTwinClassEntity.Fields.twinClassId).in(search.getIdExcludeAnySet())
                );

                excludeAny = cb.not(cb.exists(excludeAnySubquery));
            } else {
                excludeAny = cb.conjunction();
            }

            Predicate excludeAll;
            if (CollectionUtils.isNotEmpty(search.getIdExcludeAllSet())) {
                List<Predicate> excludeAllConditions = new ArrayList<>();
                for (UUID id : search.getIdExcludeAllSet()) {
                    Subquery<Long> excludeAllSubquery = cb.createQuery().subquery(Long.class);
                    Root<TwinFieldTwinClassEntity> excludeAllRoot = excludeAllSubquery.from(TwinFieldTwinClassEntity.class);
                    excludeAllSubquery.select(cb.literal(1L));
                    excludeAllSubquery.where(
                            cb.equal(excludeAllRoot.get(TwinFieldBaseEntity.Fields.twinId), root.get(TwinEntity.Fields.id)),
                            cb.equal(excludeAllRoot.get(TwinFieldBaseEntity.Fields.twinClassFieldId), search.getTwinClassFieldEntity().getId()),
                            cb.equal(excludeAllRoot.get(TwinFieldTwinClassEntity.Fields.twinClassId), id)
                    );
                    excludeAllConditions.add(cb.exists(excludeAllSubquery));
                }

                excludeAll = cb.not(cb.and(excludeAllConditions.toArray(new Predicate[0])));
            } else {
                excludeAll = cb.conjunction();
            }

            Predicate include = cb.and(includeAny, includeAll);
            Predicate exclude = cb.and(excludeAny, excludeAll);

            return cb.and(include, exclude);
        };
    }

    /**
     * Twin search by a user-typed field ({@code FieldTyperUser} / {@code FieldTyperUserIncrement}: the selectUserV1
     * fields). The NULLIFY_MARKER uuid in a list stands for the "no value" state of the field — the twin has no
     * twin_field_user row of the field at all: in {@code idList} it matches the twins without any value, in
     * {@code idExcludeList} — the twins with at least one user. The marker must be the only element of its list
     * and can not be sent in both lists at the same time. The join and the "has at least one value" predicate
     * follow {@link #checkFieldList}.
     */
    public static Specification<TwinEntity> checkFieldUser(final TwinFieldValueSearchUser search) throws ServiceException {
        TwinClassFieldEntity twinClassField = search.getTwinClassFieldEntity();
        validateNullifyMarkerIsNotMixed(twinClassField, search.getIdList(), "idList");
        validateNullifyMarkerIsNotMixed(twinClassField, search.getIdExcludeList(), "idExcludeList");
        boolean includeEmpty = containsNullifyMarker(search.getIdList());
        boolean excludeEmpty = containsNullifyMarker(search.getIdExcludeList());
        if (includeEmpty && excludeEmpty)
            throw new ServiceException(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT,
                    twinClassField.logNormal() + " NULLIFY_MARKER can not be used in both idList and idExcludeList at the same time");
        Set<UUID> idList = stripNullifyMarker(search.getIdList());
        Set<UUID> idExcludeList = stripNullifyMarker(search.getIdExcludeList());
        return (root, query, cb) -> {
            if(search.isEmptySearch()) return cb.conjunction();
            Join<TwinEntity, TwinFieldUserEntity> twinFieldUserJoin = getOrCreateFieldJoin(root, cb, twinClassField.getId(), TwinEntity.Fields.fieldsUserSpecOnly, JoinType.LEFT);
            Path<UUID> storedTwinId = twinFieldUserJoin.get(TwinFieldBaseEntity.Fields.twinId); // null exactly when the twin has no value of the field

            Predicate include;
            if (includeEmpty) {
                include = cb.isNull(storedTwinId);
            } else if (CollectionUtils.isNotEmpty(idList)) {
                include = twinFieldUserJoin.get(TwinFieldUserEntity.Fields.userId).in(idList);
            } else {
                include = cb.conjunction();
            }

            Predicate exclude = cb.conjunction();
            if (CollectionUtils.isNotEmpty(idExcludeList)) {
                // a twin without any value has nothing to exclude — the exclusion must not drop its null row
                Predicate notExcludedUsers = cb.not(twinFieldUserJoin.get(TwinFieldUserEntity.Fields.userId).in(idExcludeList));
                exclude = includeEmpty ? cb.or(cb.isNull(storedTwinId), notExcludedUsers) : notExcludedUsers;
            }
            if (excludeEmpty)
                exclude = cb.and(exclude, cb.isNotNull(storedTwinId));

            // a search without the marker in idList keeps its former inner join semantic: the twin has at least one user of the field
            Predicate hasValue = includeEmpty ? cb.conjunction() : cb.isNotNull(storedTwinId);
            return cb.and(include, exclude, hasValue);
        };
    }

    /**
     * Search by a link-typed field (FieldTyperLink, featurer 1310). The searched twin is always the link src,
     * the search value ids are matched against twin_link.dst_twin_id (dst-only match — see the limitation note
     * in {@code FieldTyperLink.searchBy}). The NULLIFY_MARKER uuid inside idList/idExcludeList carries the
     * "no link at all" / "at least one link" semantics: it must be the only element of its list and can not be
     * sent in both lists at the same time (validated eagerly here, the same way as the marker of the datalist
     * and the user field search — see {@link #checkFieldList}).
     */
    public static Specification<TwinEntity> checkFieldLink(final TwinFieldValueSearchId search, final UUID linkId) throws ServiceException {
        TwinClassFieldEntity twinClassField = search.getTwinClassFieldEntity();
        validateNullifyMarkerIsNotMixed(twinClassField, search.getIdList(), "idList");
        validateNullifyMarkerIsNotMixed(twinClassField, search.getIdExcludeList(), "idExcludeList");
        if (containsNullifyMarker(search.getIdList()) && containsNullifyMarker(search.getIdExcludeList()))
            throw new ServiceException(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT,
                    twinClassField.logNormal() + " NULLIFY_MARKER can not be used in both idList and idExcludeList at the same time");
        return (root, query, cb) -> {
            if (search.isEmptySearch())
                return cb.conjunction();
            Set<UUID> idList = stripNullifyMarker(search.getIdList());
            Set<UUID> idExcludeList = stripNullifyMarker(search.getIdExcludeList());
            boolean includeEmpty = containsNullifyMarker(search.getIdList());
            boolean excludeEmpty = containsNullifyMarker(search.getIdExcludeList());
            List<Predicate> predicates = new ArrayList<>();
            if (includeEmpty)
                // no twin_link of this link_id from the twin at all, regardless of dst
                predicates.add(cb.not(existsTwinLink(root, query, cb, linkId, null)));
            else if (CollectionUtils.isNotEmpty(idList))
                predicates.add(existsTwinLink(root, query, cb, linkId, idList));
            if (excludeEmpty)
                // mirror of the include marker: the field is not empty (at least one link of this link_id)
                predicates.add(existsTwinLink(root, query, cb, linkId, null));
            else if (CollectionUtils.isNotEmpty(idExcludeList))
                predicates.add(cb.not(existsTwinLink(root, query, cb, linkId, idExcludeList)));
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static Predicate existsTwinLink(Root<TwinEntity> root, CriteriaQuery<?> query, CriteriaBuilder cb, UUID linkId, Set<UUID> dstTwinIds) {
        Subquery<Long> subquery = query.subquery(Long.class);
        Root<TwinLinkEntity> linkRoot = subquery.from(TwinLinkEntity.class);
        subquery.select(cb.literal(1L));
        List<Predicate> predicates = new ArrayList<>();
        predicates.add(cb.equal(linkRoot.get(TwinLinkEntity.Fields.srcTwinId), root.get(TwinEntity.Fields.id)));
        predicates.add(cb.equal(linkRoot.get(TwinLinkEntity.Fields.linkId), linkId));
        if (CollectionUtils.isNotEmpty(dstTwinIds))
            predicates.add(linkRoot.get(TwinLinkEntity.Fields.dstTwinId).in(dstTwinIds));
        subquery.where(predicates.toArray(new Predicate[0]));
        return cb.exists(subquery);
    }

    private static boolean containsNullifyMarker(Set<UUID> ids) {
        return ids != null && ids.contains(UuidUtils.NULLIFY_MARKER);
    }

    private static Set<UUID> stripNullifyMarker(Set<UUID> ids) {
        if (ids == null || !ids.contains(UuidUtils.NULLIFY_MARKER))
            return ids;
        Set<UUID> stripped = new HashSet<>(ids);
        stripped.remove(UuidUtils.NULLIFY_MARKER);
        return stripped;
    }

    /**
     * The NULLIFY_MARKER must be the only element of its list: "no value at all" is not combined with
     * concrete ids of the same list.
     */
    private static void validateNullifyMarkerIsNotMixed(TwinClassFieldEntity twinClassField, Set<UUID> ids, String listName) throws ServiceException {
        if (ids != null && ids.contains(UuidUtils.NULLIFY_MARKER) && ids.size() > 1)
            throw new ServiceException(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT,
                    twinClassField.logNormal() + " NULLIFY_MARKER can not be combined with other ids in " + listName);
    }

    public static Specification<TwinEntity> checkSpaceRoleUser(final TwinFieldValueSearchSpaceRoleUser search) {
        return (root, query, cb) -> {
            if(search.isEmptySearch()) return cb.conjunction();

            Join<TwinEntity, SpaceRoleUserEntity> spaceRoleUserJoin = root.join(TwinEntity.Fields.spaceRoleUsersSpecOnly, JoinType.INNER);

            Predicate roleInclude = cb.conjunction();
            if (CollectionUtils.isNotEmpty(search.getRoleIdList())) {
                roleInclude = spaceRoleUserJoin.get(SpaceRoleUserEntity.Fields.spaceRoleId).in(search.getRoleIdList());
            }

            Predicate roleExclude = cb.conjunction();
            if (CollectionUtils.isNotEmpty(search.getRoleIdExcludeList())) {
                roleExclude = cb.not(spaceRoleUserJoin.get(SpaceRoleUserEntity.Fields.spaceRoleId).in(search.getRoleIdExcludeList()));
            }

            Predicate userInclude = cb.conjunction();
            if (CollectionUtils.isNotEmpty(search.getUserIdList())) {
                userInclude = spaceRoleUserJoin.get(SpaceRoleUserEntity.Fields.userId).in(search.getUserIdList());
            }

            Predicate userExclude = cb.conjunction();
            if (CollectionUtils.isNotEmpty(search.getUserIdExcludeList())) {
                userExclude = cb.not(spaceRoleUserJoin.get(SpaceRoleUserEntity.Fields.userId).in(search.getUserIdExcludeList()));
            }

            return cb.and(roleInclude, roleExclude, userInclude, userExclude);
        };
    }

    /**
     * Top-level (not tied to a twin class field) filter by space_role_user membership.
     * For each criterion builds an EXISTS subquery: twin has a space_role_user row with
     * the given spaceRoleId and one of the userIdList. Criteria are OR-joined.
     */
    public static Specification<TwinEntity> checkSpaceRoleUsersMembership(final List<TwinSearchBySpaceRoleUser> searchList) {
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(searchList)) return cb.conjunction();
            List<Predicate> predicates = new ArrayList<>();
            for (TwinSearchBySpaceRoleUser search : searchList) {
                if (search.isEmpty()) continue;
                Subquery<UUID> subquery = query.subquery(UUID.class);
                Root<SpaceRoleUserEntity> subRoot = subquery.from(SpaceRoleUserEntity.class);
                List<Predicate> conditions = new ArrayList<>();
                conditions.add(cb.equal(subRoot.get(SpaceRoleUserEntity.Fields.twinId), root.get(TwinEntity.Fields.id)));
                if (search.getSpaceRoleId() != null)
                    conditions.add(cb.equal(subRoot.get(SpaceRoleUserEntity.Fields.spaceRoleId), search.getSpaceRoleId()));
                if (CollectionUtils.isNotEmpty(search.getUserIdList()))
                    conditions.add(subRoot.get(SpaceRoleUserEntity.Fields.userId).in(search.getUserIdList()));
                subquery.select(subRoot.get(SpaceRoleUserEntity.Fields.id))
                        .where(conditions.toArray(new Predicate[0]));
                predicates.add(cb.exists(subquery));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.or(predicates.toArray(new Predicate[0]));
        };
    }

    /**
     * Retrieves an existing JOIN or creates a new LEFT JOIN to the specified field table.
     *
     * @param root        The root entity (TwinEntity)
     * @param cb          The CriteriaBuilder
     * @param fieldId     The UUID of the twinClassFieldId
     * @param fieldTable  The name of the field table (e.g., fieldsBoolean, fieldsSimple)
     * @return The Join object
     */
    public static <T> Join<TwinEntity, T> getOrCreateFieldJoin(Root<TwinEntity> root, CriteriaBuilder cb, UUID fieldId, String fieldTable) {
        return getOrCreateFieldJoin(root, cb, fieldId, fieldTable, JoinType.LEFT);
    }

    /**
     * Retrieves an existing JOIN or creates a new JOIN to the specified field table.
     * Reuses join when the same fieldTable and fieldId are already joined (avoids duplicate joins in multi-field search).
     *
     * @param root        The root entity (TwinEntity)
     * @param cb          The CriteriaBuilder
     * @param fieldId     The UUID of the twinClassFieldId
     * @param fieldTable  The name of the field table (e.g., fieldsBoolean, fieldsSimple)
     * @param joinType    INNER or LEFT
     * @return The Join object
     */
    public static <T> Join<TwinEntity, T> getOrCreateFieldJoin(Root<TwinEntity> root, CriteriaBuilder cb, UUID fieldId, String fieldTable, JoinType joinType) {
        Join<TwinEntity, T> tfJoin = null;
        for (Join<TwinEntity, ?> join : root.getJoins()) {
            if (join.getAttribute().getName().equals(fieldTable)) {
                Predicate onPredicate = join.getOn();
                if (onPredicate instanceof SqmComparisonPredicate) {
                    SqmComparisonPredicate comparison = (SqmComparisonPredicate) onPredicate;
                    if (comparison.getLeftHandExpression().toString().contains("twinClassFieldId")) {
                        SqmExpression<?> rightExpression = comparison.getRightHandExpression();
                        if (rightExpression instanceof ValueBindJpaCriteriaParameter) {
                            ValueBindJpaCriteriaParameter<?> param = (ValueBindJpaCriteriaParameter<?>) rightExpression;
                            Object paramValue = param.getValue();
                            if (paramValue instanceof UUID && fieldId.equals(paramValue)) {
                                tfJoin = (Join<TwinEntity, T>) join;
                                break;
                            }
                        }
                    }
                }
            }
        }
        if (tfJoin == null) {
            tfJoin = root.join(fieldTable, joinType);
            tfJoin.on(cb.equal(tfJoin.get("twinClassFieldId"), fieldId));
        }
        return tfJoin;
    }

    /**
     * Retrieves an existing JOIN or creates a new JOIN to a kit-backed collection (tags, markers).
     * Unlike {@link #getOrCreateFieldJoin} no ON twinClassFieldId filter is added: those row types
     * have no field discriminator — every row of the collection belongs to the single pseudo field.
     *
     * @param root       The root entity (TwinEntity)
     * @param collection The collection attribute name (e.g., tagsSpecOnly, markersSpecOnly)
     * @param joinType   INNER or LEFT
     * @return The Join object
     */
    public static <T> Join<TwinEntity, T> getOrCreateCollectionJoin(Root<TwinEntity> root, String collection, JoinType joinType) {
        return (Join<TwinEntity, T>) getOrCreateJoin(root, collection, joinType);
    }
}
