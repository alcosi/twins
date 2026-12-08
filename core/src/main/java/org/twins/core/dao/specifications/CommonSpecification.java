package org.twins.core.dao.specifications;

import jakarta.persistence.criteria.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.Range;
import org.cambium.common.date.DataDateRange;
import org.cambium.common.date.DataTimeRange;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.math.IntegerRange;
import org.cambium.common.math.LongRange;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.LTreeUtils;
import org.cambium.common.util.Ternary;
import org.cambium.common.util.UuidUtils;
import org.jetbrains.annotations.NotNull;
import org.springframework.data.jpa.domain.Specification;
import org.twins.core.dao.businessaccount.BusinessAccountUserEntity;
import org.twins.core.dao.domain.DomainBusinessAccountEntity;
import org.twins.core.dao.domain.DomainUserEntity;
import org.twins.core.dao.permission.*;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.apiuser.DBUMembershipCheck;
import org.twins.core.service.SystemIdLookup;
import org.twins.core.service.twinclass.TwinClassService;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import static org.cambium.common.util.ArrayUtils.concatArray;
import static org.cambium.common.util.SpecificationUtils.collectionUuidsToSqlArray;
import static org.cambium.common.util.SpecificationUtils.getPredicate;
import static org.twins.core.enums.twinclass.OwnerType.*;

@Slf4j
public class CommonSpecification<T> extends AbstractSpecification<T> {

    public static final Character escapeChar = '\\';

    /**
     * Generates a Specification to check hierarchy of child elements based on the given parameters.
     * The method supports filtering based on a list of UUIDs, negating the condition,
     * finding root elements by NULLIFY_MARKER, and limiting the hierarchy depth.
     *
     * @param <T>            The type of the entities being queried.
     * @param ids            A collection of UUIDs representing the hierarchy roots to validate against.
     * @param not            A flag indicating whether to negate the result of the condition.
     * @param depthLimit     The maximum depth of the hierarchy to consider for the query. If null, defaults to unlimit.
     * @param ltreeFieldPath The path to the ltree field in the entity. Can be one or more strings representing a nested field path.
     * @return A Specification object that can be used in a JPA Criteria query to apply the hierarchy child check based on the given parameters.
     */
    public static <T> Specification<T> checkHierarchyChildren(Collection<UUID> ids, boolean not, Integer depthLimit, final String... ltreeFieldPath) {
        return (root, query, cb) -> {
            if (org.cambium.common.util.CollectionUtils.isEmpty(ids))
                return cb.conjunction();

            boolean hasNullifyMarker = ids.contains(UuidUtils.NULLIFY_MARKER);

            List<UUID> regularIds = hasNullifyMarker
                    ? ids.stream().filter(id -> !UuidUtils.NULLIFY_MARKER.equals(id)).toList()
                    : new ArrayList<>(ids);

            List<Predicate> allPredicates = new ArrayList<>();

            if (!regularIds.isEmpty()) {
                Range<Integer> range = null;
                if (depthLimit == null || depthLimit == 0)
                    range = Range.of(1, (int) Short.MAX_VALUE);
                else if (depthLimit > 0)
                    range = Range.of(1, depthLimit);
                else if (depthLimit < 0) {
                    range = Range.of(0, (int) Short.MAX_VALUE);
                }
                var preparedIds = LTreeUtils.findChildsLQuery(regularIds.stream().map(UUID::toString).collect(Collectors.toList()), range);
                Path<String> ltreePath = getFieldPath(root, JoinType.INNER, ltreeFieldPath);
                var ltreeIsInFunction = cb.function("hierarchy_check_lquery", Boolean.class, ltreePath, cb.literal(preparedIds));
                Predicate regularPredicate = not ? cb.isFalse(ltreeIsInFunction) : cb.isTrue(ltreeIsInFunction);
                allPredicates.add(regularPredicate);
            }
            if (hasNullifyMarker) {
                Path<String> ltreePath = getFieldPath(root, JoinType.INNER, ltreeFieldPath);
                var isRootFunction = cb.function("ltree_is_root", Boolean.class, ltreePath);

                Predicate isRootElement = cb.isTrue(isRootFunction);
                if (not) {
                    allPredicates.add(cb.isFalse(isRootFunction));
                } else {
                    allPredicates.add(isRootElement);
                }
            }
            if (allPredicates.isEmpty()) {
                return cb.conjunction();
            } else if (allPredicates.size() == 1) {
                return allPredicates.getFirst();
            } else {
                if (not) {
                    return cb.and(allPredicates.toArray(Predicate[]::new));
                } else {
                    return cb.or(allPredicates.toArray(Predicate[]::new));
                }
            }
        };
    }

    /**
     * Builds a JPA Specification to check if the hierarchy parent meets certain conditions,
     * such as belonging to a specified set of IDs or satisfying additional criteria like depth limit or null value inclusion.
     *
     * @param ids               A collection of UUIDs representing the hierarchy parent IDs to filter against.
     * @param not               A boolean indicating whether the result should exclude (`true`) or include (`false`) the IDs specified.
     * @param includeNullValues A boolean indicating whether entities with null in the hierarchy field should be included in the results.
     * @param depthLimit        An optional integer specifying the maximum depth to consider in the hierarchy traversal (default is 1 if null).
     * @param ltreeFiled        The name of the field storing the hierarchy (ltree) path.
     * @param ltreeRootIdFiled  The field representing the parent ID whose hierarchy is being queried.
     * @param ltreeRootClass    The entity class used as the root for the subquery.
     * @param ltreeRootPath     An array of strings representing the path to access fields in the ltree root entity.
     * @return A JPA Specification that can be used to apply the hierarchy parent check with the provided criteria.
     */
    protected static <T> @NotNull Specification<T> checkHierarchyParent(Collection<UUID> ids, boolean not, boolean includeNullValues, Integer depthLimit, String ltreeFiled, String ltreeRootIdFiled, Class ltreeRootClass, String... ltreeRootPath) {
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(ids))
                return cb.conjunction();
            var preparedDepthLimit = depthLimit == null || depthLimit <= 0 ? (int) Short.MAX_VALUE : depthLimit;
            Path<UUID> classIdPath = getFieldPath(root, includeNullValues ? JoinType.LEFT : JoinType.INNER, concatArray(ltreeRootPath, ltreeRootIdFiled));
            Subquery<UUID> subquery = query.subquery(UUID.class);
            var subqueryRoot = subquery.from(ltreeRootClass);
            subquery.select(cb.function("ltree_of_uuids_get_parents", UUID.class, subqueryRoot.get(ltreeFiled), cb.literal(preparedDepthLimit)));
            subquery.where(subqueryRoot.get(ltreeRootIdFiled).in(new ArrayList<>(ids)));
            Predicate idPredicate;
            if (not) {
                idPredicate = cb.not(classIdPath.in(subquery));
            } else {
                idPredicate = classIdPath.in(subquery);
            }
            if (includeNullValues) {
                return cb.or(idPredicate, classIdPath.isNull());
            } else {
                return idPredicate;
            }
        };
    }

    public static <T> Specification<T> checkClassId(final Collection<UUID> twinClassUuids, String... twinEntityFieldPath) {
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(twinClassUuids)) {
                return cb.conjunction();
            }
            From fromTwin = getReducedRoot(root, JoinType.INNER, twinEntityFieldPath);
            List<Predicate> predicates = twinClassUuids.stream().map(twinClassId -> cb.equal(fromTwin.get(TwinEntity.Fields.twinClassId), twinClassId)).toList();
            return getPredicate(cb, predicates, true);
        };
    }

    /**
     * Creates a JPA {@code Specification} to filter entities based on specified twin class UUIDs, API user permissions,
     * and optional twin entity field paths. This method dynamically builds predicates for domain, ownership,
     * and twin class associations to ensure proper filtering and access control.
     *
     * @param <T>                 the type of entity for which the specification is created
     * @param twinClassUuids      a collection of UUIDs representing specific twin classes to filter by; may be empty
     *                            or null to apply broader access control filtering
     * @param apiUser             an instance of {@code ApiUser} containing user, domain, and business account
     *                            details for permission evaluation
     * @param twinEntityFieldPath an optional array of strings representing the field path to navigate and join
     *                            related twin entity fields
     * @return a JPA {@code Specification} that filters entities based on twin class, ownership, and other criteria
     * derived from the provided API user and inputs
     * @throws ServiceException if there is an error during specification creation or validation
     */
    public static <T> Specification<T> checkClass(final Collection<UUID> twinClassUuids, final ApiUser apiUser, final DBUMembershipCheck dbuMembershipCheck, String... twinEntityFieldPath) throws ServiceException {
        UUID finalUserId = apiUser.isUserSpecified() ? apiUser.getUserId() : null;
        UUID finalBusinessAccountId = apiUser.isBusinessAccountSpecified() ? apiUser.getBusinessAccountId() : null;
        UUID finalDomainId = apiUser.getDomainId();

        return (root, query, cb) -> {
            From fromTwin = getReducedRoot(root, JoinType.INNER, twinEntityFieldPath);
            Join twinClass = getOrCreateJoin(fromTwin, TwinEntity.Fields.twinClass, JoinType.INNER);
            Predicate domain = cb.equal(twinClass.get(TwinClassEntity.Fields.domainId), finalDomainId);
            List<Predicate> predicates = List.of(cb.conjunction());
            if (!CollectionUtils.isEmpty(twinClassUuids))
                predicates = twinClassUuids.stream().map(twinClassId -> cb.equal(fromTwin.get(TwinEntity.Fields.twinClassId), twinClassId)).toList();
            Predicate joinPredicateSystemLevel = cb.equal(twinClass.get(TwinClassEntity.Fields.ownerType), SYSTEM);
            Predicate joinPredicateUserLevel = cb.or(
                    cb.equal(twinClass.get(TwinClassEntity.Fields.ownerType), USER),
                    cb.equal(twinClass.get(TwinClassEntity.Fields.ownerType), DOMAIN_USER),
                    cb.equal(twinClass.get(TwinClassEntity.Fields.ownerType), DOMAIN_BUSINESS_ACCOUNT_USER)
            );
            Predicate joinPredicateBusinessLevel = cb.or(
                    cb.equal(twinClass.get(TwinClassEntity.Fields.ownerType), BUSINESS_ACCOUNT),
                    cb.equal(twinClass.get(TwinClassEntity.Fields.ownerType), DOMAIN_BUSINESS_ACCOUNT),
                    cb.equal(twinClass.get(TwinClassEntity.Fields.ownerType), DOMAIN_BUSINESS_ACCOUNT_USER)
            );

            Predicate rootPredicateUser = cb.equal(fromTwin.get(TwinEntity.Fields.ownerUserId), finalUserId);
            Predicate rootPredicateBusiness = cb.equal(fromTwin.get(TwinEntity.Fields.ownerBusinessAccountId), finalBusinessAccountId);

            Predicate systemLevelPredicate = cb.isFalse(cb.literal(true));
            switch (dbuMembershipCheck) {
                case DBU_FOR_USER:
                    domain = cb.isNull(twinClass.get(TwinClassEntity.Fields.domainId));
                    Join domainUser = fromTwin.join(TwinEntity.Fields.domainUsersSpecOnly, JoinType.INNER);
                    Join businessAccountUser = fromTwin.join(TwinEntity.Fields.businessAccountUsersUserTwinsSpecOnly, JoinType.INNER);
                    Subquery<DomainBusinessAccountEntity> subqueryUsers = cb.createQuery().subquery(DomainBusinessAccountEntity.class);
                    Root<DomainBusinessAccountEntity> subRootUsers = subqueryUsers.from(DomainBusinessAccountEntity.class);
                    subqueryUsers.select(subRootUsers);
                    subqueryUsers.where(
                            cb.and(
                                    cb.equal(subRootUsers.get(DomainBusinessAccountEntity.Fields.domainId), finalDomainId),
                                    cb.equal(subRootUsers.get(DomainBusinessAccountEntity.Fields.businessAccountId), finalBusinessAccountId)
                            )
                    );
                    systemLevelPredicate = cb.and(
                            cb.equal(domainUser.get(DomainUserEntity.Fields.domainId), finalDomainId),
//                            cb.equal(domainUser.get(DomainUserEntity.Fields.userId), fromTwin.get(TwinEntity.Fields.id)),
                            cb.equal(businessAccountUser.get(BusinessAccountUserEntity.Fields.businessAccountId), finalBusinessAccountId),
//                            cb.equal(businessAccountUser.get(BusinessAccountUserEntity.Fields.userId), fromTwin.get(TwinEntity.Fields.id)),
                            cb.exists(subqueryUsers)
                    );
                    break;
                case DBU_FOR_BUSINESS_ACCOUNT:
                    domain = cb.or(
                            cb.equal(twinClass.get(TwinClassEntity.Fields.domainId), finalDomainId),
                            cb.isNull(twinClass.get(TwinClassEntity.Fields.domainId))
                    );
                    Join businessAccountUser2 = fromTwin.join(TwinEntity.Fields.businessAccountUsersBusinessAccountTwinsSpecOnly, JoinType.INNER);
                    Join domainBusinessAccount = fromTwin.join(TwinEntity.Fields.domainBusinessAccountsSpecOnly, JoinType.INNER);
                    Subquery<DomainUserEntity> subqueryBusinessAccount = cb.createQuery().subquery(DomainUserEntity.class);
                    Root<DomainUserEntity> subRootBusinessAccount = subqueryBusinessAccount.from(DomainUserEntity.class);
                    subqueryBusinessAccount.select(subRootBusinessAccount);
                    subqueryBusinessAccount.where(
                            cb.and(
                                    cb.equal(subRootBusinessAccount.get(DomainUserEntity.Fields.domainId), finalDomainId),
                                    cb.equal(subRootBusinessAccount.get(DomainUserEntity.Fields.userId), finalUserId)
                            )
                    );
                    systemLevelPredicate = cb.and(
                            cb.exists(subqueryBusinessAccount),
                            cb.equal(businessAccountUser2.get(BusinessAccountUserEntity.Fields.userId), finalUserId),
//                            cb.equal(businessAccountUser2.get(BusinessAccountUserEntity.Fields.businessAccountId), fromTwin.get(TwinEntity.Fields.id)),
                            cb.equal(domainBusinessAccount.get(DomainBusinessAccountEntity.Fields.domainId), finalDomainId)
//                            cb.equal(domainBusinessAccount2.get(DomainBusinessAccountEntity.Fields.businessAccountId), fromTwin.get(TwinEntity.Fields.id))
                    );
                    break;
                case DB:
                    // Join for business accounts linked to domain
                    Join domainBusinessAccountMap = fromTwin.join(TwinEntity.Fields.domainBusinessAccountsSpecOnly, JoinType.INNER);
                    List<Predicate> dbPredicates = new java.util.ArrayList<>();
                    dbPredicates.add(cb.equal(domainBusinessAccountMap.get(DomainBusinessAccountEntity.Fields.domainId), finalDomainId));
                    dbPredicates.add(cb.equal(domainBusinessAccountMap.get(DomainBusinessAccountEntity.Fields.businessAccountId), fromTwin.get(TwinEntity.Fields.id)));
                    systemLevelPredicate = cb.and(dbPredicates.toArray(new Predicate[0]));
                    break;
                case DU:
                    // Join for users linked to domain
                    Join domainUserDU = fromTwin.join(TwinEntity.Fields.domainUsersSpecOnly, JoinType.INNER);
                    systemLevelPredicate = cb.and(
                            cb.equal(domainUserDU.get(DomainUserEntity.Fields.domainId), finalDomainId)
//                            cb.equal(domainUserDU.get(DomainUserEntity.Fields.userId), fromTwin.get(TwinEntity.Fields.id))
                    );
                    break;
                case BU:
                    // Join for users linked to business account
                    Join businessAccountUserBU = fromTwin.join(TwinEntity.Fields.businessAccountUsersUserTwinsSpecOnly, JoinType.INNER);
                    systemLevelPredicate = cb.and(
                            cb.equal(businessAccountUserBU.get(BusinessAccountUserEntity.Fields.businessAccountId), finalBusinessAccountId)
//                            cb.equal(businessAccountUserBU.get(BusinessAccountUserEntity.Fields.userId), fromTwin.get(TwinEntity.Fields.id))
                    );
                    break;
                case SYSTEM_PUBLIC:
                    // System-global metadata (glossary etc.) — no domain, no DBU membership.
                    // Visible to any authenticated user, provided the TwinClass is SYSTEM-owned
                    // and has no domain (defensive: matches what bootstrap persists).
                    domain = cb.isNull(twinClass.get(TwinClassEntity.Fields.domainId));
                    systemLevelPredicate = cb.equal(twinClass.get(TwinClassEntity.Fields.ownerType), SYSTEM);
                    break;
            }

            return cb.and(
                    domain,
                    getPredicate(cb, predicates, true),
                    cb.or(
                            cb.and(joinPredicateUserLevel, rootPredicateUser),
                            cb.and(joinPredicateBusinessLevel, rootPredicateBusiness),
                            cb.and(joinPredicateSystemLevel, systemLevelPredicate)
                    )
            );
        };

    }

    /**
     * Creates a JPA {@code Specification} to check user permissions based on a given domain, business account,
     * user details, and associated user groups. Dynamically generates joins and applies a custom SQL function
     * for permission validation.
     *
     * @param <T>                 the type of the entity for which the specification is created
     * @param domainId            the UUID of the domain within which the permissions are being checked
     * @param businessAccountId   the UUID of the business account associated with the permissions
     * @param userId              the UUID of the user for whom permissions are being checked
     * @param userGroupsFootprint a set of UUIDs representing the groups the user belongs to
     * @param twinEntityFieldPath an optional array of strings representing the path to navigate and join
     *                            fields for the twin entity
     * @return a JPA {@code Specification} that evaluates whether the user has the necessary permissions,
     * based on the provided criteria
     * @throws ServiceException if there is an error during specification creation or permission validation
     */
    public static <
            T> Specification<T> checkPermissions(UUID domainId, UUID businessAccountId, UUID userId, UUID userGroupsFootprint, String...
            twinEntityFieldPath) throws ServiceException {
        return (root, query, cb) -> {
            From joinTwin = getReducedRoot(root, JoinType.INNER, twinEntityFieldPath);

            Join<TwinEntity, TwinEntity> permissionSchemaSpaceJoin = joinTwin.join(TwinEntity.Fields.permissionSchemaSpaceSpecOnly, JoinType.LEFT);

            Join<TwinEntity, PermissionEntity> viewPermissionJoin = joinTwin.join(TwinEntity.Fields.viewPermission, JoinType.LEFT);

            Join<PermissionEntity, PermissionMaterGlobalEntity> permissionMaterGlobalJoin = viewPermissionJoin.join(PermissionEntity.Fields.permissionMaterGlobals, JoinType.LEFT);
            permissionMaterGlobalJoin.on(
                    cb.and(
                            cb.equal(permissionMaterGlobalJoin.get(PermissionMaterGlobalEntity.Fields.userGroupFootprintId), userGroupsFootprint),
                            cb.gt(permissionMaterGlobalJoin.get(PermissionMaterGlobalEntity.Fields.grantsCount), 0)
                    )
            );

            Join<PermissionEntity, PermissionMaterUserGroupEntity> permissionMaterUserGroupJoin = viewPermissionJoin.join(PermissionEntity.Fields.permissionMaterUserGroups, JoinType.LEFT);
            permissionMaterUserGroupJoin.on(
                    cb.and(
                            cb.equal(permissionMaterUserGroupJoin.get(PermissionMaterUserGroupEntity.Fields.userGroupFootprintId), userGroupsFootprint),
                            cb.equal(permissionMaterUserGroupJoin.get(PermissionMaterUserGroupEntity.Fields.permissionSchemaId), joinTwin.get(TwinEntity.Fields.permissionSchemaId)),
                            cb.gt(permissionMaterUserGroupJoin.get(PermissionMaterUserGroupEntity.Fields.grantsCount), 0)
                    )
            );

            Join<PermissionEntity, PermissionMaterSpaceUserEntity> permissionMaterSpaceUserJoin = viewPermissionJoin.join(PermissionEntity.Fields.permissionMaterSpaceUsers, JoinType.LEFT);
            permissionMaterSpaceUserJoin.on(
                    cb.and(
                            cb.equal(permissionMaterSpaceUserJoin.get(PermissionMaterSpaceUserEntity.Fields.permissionSchemaId), joinTwin.get(TwinEntity.Fields.permissionSchemaId)),
                            cb.equal(permissionMaterSpaceUserJoin.get(PermissionMaterSpaceUserEntity.Fields.userId), userId),
                            cb.equal(permissionMaterSpaceUserJoin.get(PermissionMaterSpaceUserEntity.Fields.twinId), joinTwin.get(TwinEntity.Fields.permissionSchemaSpaceId)),
                            cb.gt(permissionMaterSpaceUserJoin.get(PermissionMaterSpaceUserEntity.Fields.grantsCount), 0)
                    )
            );

            Join<PermissionEntity, PermissionMaterSpaceUserGroupEntity> permissionMaterSpaceUserGroupJoin = viewPermissionJoin.join(PermissionEntity.Fields.permissionMaterSpaceUserGroups, JoinType.LEFT);
            permissionMaterSpaceUserGroupJoin.on(
                    cb.and(
                            cb.equal(permissionMaterSpaceUserGroupJoin.get(PermissionMaterSpaceUserGroupEntity.Fields.permissionSchemaId), joinTwin.get(TwinEntity.Fields.permissionSchemaId)),
                            cb.equal(permissionMaterSpaceUserGroupJoin.get(PermissionMaterSpaceUserGroupEntity.Fields.twinId), joinTwin.get(TwinEntity.Fields.permissionSchemaSpaceId)),
                            cb.equal(permissionMaterSpaceUserGroupJoin.get(PermissionMaterSpaceUserGroupEntity.Fields.userGroupFootprintId), userGroupsFootprint),
                            cb.gt(permissionMaterSpaceUserGroupJoin.get(PermissionMaterSpaceUserGroupEntity.Fields.grantsCount), 0)
                    )
            );

            Join<PermissionEntity, PermissionGrantTwinRoleEntity> permissionGrantTwinRoleJoin = viewPermissionJoin.join(PermissionEntity.Fields.permissionGrantTwinRoles, JoinType.LEFT);
            permissionGrantTwinRoleJoin.on(
                    cb.and(
                            cb.equal(permissionGrantTwinRoleJoin.get(PermissionGrantTwinRoleEntity.Fields.permissionSchemaId), joinTwin.get(TwinEntity.Fields.permissionSchemaId)),
                            cb.equal(permissionGrantTwinRoleJoin.get(PermissionGrantTwinRoleEntity.Fields.twinClassId), joinTwin.get(TwinEntity.Fields.twinClassId))
                    )
            );

            Predicate twinAssignee = cb.and(
                    cb.isTrue(permissionGrantTwinRoleJoin.get(PermissionGrantTwinRoleEntity.Fields.grantedToAssignee)),
                    cb.equal(joinTwin.get(TwinEntity.Fields.assignerUserId), userId)
            );

            Predicate twinCreator = cb.and(
                    cb.isTrue(permissionGrantTwinRoleJoin.get(PermissionGrantTwinRoleEntity.Fields.grantedToCreator)),
                    cb.equal(joinTwin.get(TwinEntity.Fields.createdByUserId), userId)
            );

            Predicate spaceAssignee = cb.and(
                    cb.isTrue(permissionGrantTwinRoleJoin.get(PermissionGrantTwinRoleEntity.Fields.grantedToSpaceAssignee)),
                    cb.equal(permissionSchemaSpaceJoin.get(TwinEntity.Fields.assignerUserId), userId)
            );

            Predicate spaceCreator = cb.and(
                    cb.isTrue(permissionGrantTwinRoleJoin.get(PermissionGrantTwinRoleEntity.Fields.grantedToSpaceCreator)),
                    cb.equal(permissionSchemaSpaceJoin.get(TwinEntity.Fields.createdByUserId), userId)
            );


            return cb.or(
                    cb.isNull(joinTwin.get(TwinEntity.Fields.viewPermissionId)),
                    cb.isNotNull(permissionMaterGlobalJoin.get(PermissionMaterGlobalEntity.Fields.permissionId)),
                    cb.isNotNull(permissionMaterUserGroupJoin.get(PermissionMaterUserGroupEntity.Fields.permissionId)),
                    cb.isNotNull(permissionMaterSpaceUserJoin.get(PermissionMaterSpaceUserEntity.Fields.permissionId)),
                    cb.isNotNull(permissionMaterSpaceUserGroupJoin.get(PermissionMaterSpaceUserGroupEntity.Fields.permissionId)),
                    twinAssignee,
                    twinCreator,
                    spaceAssignee,
                    spaceCreator
            );
        };
    }

    /**
     * Creates a JPA specification to filter entities based on a LocalDateTime field being between
     * a specified range. Dynamically generates joins as needed for the provided field path and
     * applies the filter conditions using a DataTimeRange object.
     *
     * @param <T>       the type of the entity for which the specification is created
     * @param range     an object containing the starting and ending LocalDateTime values defining
     *                  the range; can be null to apply no constraints
     * @param filedPath the hierarchical path representing the fields to navigate and join,
     *                  ending with the target field
     * @return a JPA {@code Specification} matching entities where the field is between the
     * specified range, or an unconstrained {@code Specification} if {@code range} is null
     */
    public static <T> Specification<T> checkFieldLocalDateTimeBetween(final DataTimeRange range, String...
            filedPath) {
        if (range == null) return (root, query, cb) -> cb.conjunction();
        else return checkFieldLocalDateTimeBetween(range.getFrom(), range.getTo(), filedPath);
    }

    /**
     * Creates a JPA specification to filter entities based on a LocalDateTime field being between a specified range.
     * It dynamically generates joins as needed for the provided field path and applies the filter conditions.
     *
     * @param <T>       the type of the entity for which the specification is created
     * @param from      the starting LocalDateTime for the range; if null, no lower bound is applied
     * @param to        the ending LocalDateTime for the range; if null, no upper bound is applied
     * @param filedPath the hierarchical path representing the fields to navigate and join, ending with the target field
     * @return a JPA {@code Specification} matching entities where the field is between the specified range,
     * or an unconstrained {@code Specification} if both {@code from} and {@code to} are null
     */
    public static <T> Specification<T> checkFieldLocalDateTimeBetween(final Timestamp from,
                                                                      final Timestamp to, String... filedPath) {
        return (root, query, cb) -> {
            Predicate predicate = cb.conjunction();
            if (from == null && to == null) return predicate;
            if (from != null) {
                Predicate tmpPredicate = predicate;
                predicate = createPredicateWithJoins(root, cb, from, (property, criteriaBuilder, filedValue) -> criteriaBuilder.and(tmpPredicate, criteriaBuilder.greaterThanOrEqualTo(property, filedValue)), JoinType.INNER, filedPath);
            }
            if (to != null) {
                Predicate tmpPredicate = predicate;
                predicate = createPredicateWithJoins(root, cb, to, (property, criteriaBuilder, filedValue) -> criteriaBuilder.and(tmpPredicate, criteriaBuilder.lessThanOrEqualTo(property, filedValue)), JoinType.INNER, filedPath);
            }
            return predicate;
        };
    }

    /**
     * Creates a JPA specification to filter entities based on a LocalDate (date-only) field being
     * between a specified range. Mirror of {@link #checkFieldLocalDateTimeBetween(DataTimeRange, String...)}
     * for date columns.
     *
     * @param <T>       the type of the entity for which the specification is created
     * @param range     an object containing the starting and ending LocalDate values defining
     *                  the range; can be null to apply no constraints
     * @param filedPath the hierarchical path representing the fields to navigate and join,
     *                  ending with the target field
     * @return a JPA {@code Specification} matching entities where the field is between the
     * specified range, or an unconstrained {@code Specification} if {@code range} is null
     */
    public static <T> Specification<T> checkFieldLocalDateBetween(final DataDateRange range, String... filedPath) {
        if (range == null) return (root, query, cb) -> cb.conjunction();
        else return checkFieldLocalDateBetween(range.getFrom(), range.getTo(), filedPath);
    }

    public static <T> Specification<T> checkFieldLocalDateBetween(final LocalDate from,
                                                                  final LocalDate to, String... filedPath) {
        return (root, query, cb) -> {
            Predicate predicate = cb.conjunction();
            if (from == null && to == null) return predicate;
            if (from != null) {
                Predicate tmpPredicate = predicate;
                predicate = createPredicateWithJoins(root, cb, from, (property, criteriaBuilder, filedValue) -> criteriaBuilder.and(tmpPredicate, criteriaBuilder.greaterThanOrEqualTo(property, filedValue)), JoinType.INNER, filedPath);
            }
            if (to != null) {
                Predicate tmpPredicate = predicate;
                predicate = createPredicateWithJoins(root, cb, to, (property, criteriaBuilder, filedValue) -> criteriaBuilder.and(tmpPredicate, criteriaBuilder.lessThanOrEqualTo(property, filedValue)), JoinType.INNER, filedPath);
            }
            return predicate;
        };
    }

    public static <T> Specification<T> checkUuidIn(final Collection<UUID> uuids, boolean not,
                                                   boolean includeNullValues, final String... uuidFieldPath) {
        var includeNull = includeNullValues || (uuids != null && uuids.contains(UuidUtils.NULLIFY_MARKER)); //todo resolve includeNullValues vs NULLIFY_MARKER
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(uuids)) return cb.conjunction();
            Path<UUID> fieldPath = getFieldPath(root, includeNull ? JoinType.LEFT : JoinType.INNER, uuidFieldPath);
            String arrayString = collectionUuidsToSqlArray(uuids);
            Expression<Boolean> anyExpression = cb.function("native_uuid_any", Boolean.class, fieldPath, cb.literal(arrayString));
            Predicate predicate = not ? cb.isFalse(anyExpression) : cb.isTrue(anyExpression);
            return includeNull ? cb.or(predicate, fieldPath.isNull()) : cb.and(predicate, fieldPath.isNotNull());
        };
    }

    /**
     * Membership filter against a related collection table (markers, tags, …) via EXISTS.
     * Must not JOIN the collection: a twin matching several values would be multiplied,
     * which breaks offset pagination and inflates {@code count(*)}.
     */
    public static <T, E> Specification<T> checkUuidExistsInRelated(final Collection<UUID> uuids, boolean not,
                                                                   Class<E> relatedEntityClass, String relatedTwinIdField,
                                                                   String relatedUuidField, String... twinIdFieldPath) {
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(uuids)) return cb.conjunction();
            Path<UUID> twinIdPath = getFieldPath(root, JoinType.INNER, twinIdFieldPath);
            Subquery<Long> subquery = query.subquery(Long.class);
            Root<E> subRoot = subquery.from(relatedEntityClass);
            String arrayString = collectionUuidsToSqlArray(uuids);
            Expression<Boolean> anyExpression = cb.function("native_uuid_any", Boolean.class, subRoot.get(relatedUuidField), cb.literal(arrayString));
            subquery.select(cb.literal(1L)).where(
                    cb.equal(subRoot.get(relatedTwinIdField), twinIdPath),
                    cb.isTrue(anyExpression)
            );
            Predicate exists = cb.exists(subquery);
            return not ? cb.not(exists) : exists;
        };
    }

    public static <T> Specification<T> checkTwinClassAndInheritable(final Collection<TwinClassService.ClassWithExtends> classes, boolean not,
                                                                    final String twinClassIdFieldPath, final String inheritableFieldPath) {
        return checkTwinClassAndInheritable(classes, not, new String[]{twinClassIdFieldPath}, new String[]{inheritableFieldPath});
    }

    public static <T> Specification<T> checkTwinClassAndInheritable(final Collection<TwinClassService.ClassWithExtends> classes, boolean not,
                                                                    final String[] twinClassIdFieldPath, final String[] inheritableFieldPath) {
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(classes))
                return cb.conjunction();

            Set<UUID> baseIds = new HashSet<>();
            Set<UUID> extendsIds = new HashSet<>();
            for (TwinClassService.ClassWithExtends item : classes) {
                baseIds.add(item.twinClassId());
                extendsIds.addAll(item.extendsTwinClassIds());
            }

            Path<UUID> twinClassPath = getFieldPath(root, JoinType.LEFT, twinClassIdFieldPath);
            Path<Boolean> inheritablePath = getFieldPath(root, JoinType.LEFT, inheritableFieldPath);

            Predicate baseIn = twinClassPath.in(baseIds);
            Predicate extendsInheritable = null;
            if (!extendsIds.isEmpty()) {
                Predicate inExtends = twinClassPath.in(extendsIds);
                Predicate inheritableTrue = cb.isTrue(inheritablePath);
                extendsInheritable = cb.and(inExtends, inheritableTrue);
            }

            Predicate result = extendsInheritable != null
                    ? cb.or(baseIn, extendsInheritable)
                    : baseIn;

            return not ? cb.not(result) : result;
        };
    }

    public static <T> Specification<T> checkUuid(final UUID uuid, boolean not,
                                                 boolean includeNullValues, final String... uuidFieldPath) {
        var includeNull = includeNullValues || UuidUtils.isNullifyMarker(uuid); //todo resolve includeNullValues vs NULLIFY_MARKER
        return (root, query, cb) -> {
            if (uuid == null) return cb.conjunction();
            Path<UUID> fieldPath = getFieldPath(root, includeNull ? JoinType.LEFT : JoinType.INNER, uuidFieldPath);
            Predicate predicate = not ? cb.equal(fieldPath, uuid).not() : cb.equal(fieldPath, uuid);
            return includeNull ? cb.or(predicate, fieldPath.isNull()) : cb.and(predicate, fieldPath.isNotNull());
        };
    }

    /**
     * Creates a JPA specification to filter entities by checking if the string value of a specified field path
     * matches a given pattern using a "like" comparison. The method dynamically generates joins as needed for the
     * specified field path and applies the case-sensitive "like" operator on the target field.
     *
     * @param <T>        the type of the entity for which the specification is created
     * @param fieldValue the string value to be matched against the target field; if null, no comparison is applied
     * @param filedPath  the hierarchical path representing the fields to navigate and join, ending with the target field
     * @return a JPA {@code Specification} for filtering entities where the target field matches the given string value;
     * if the parameters are invalid, returns a specification that imposes no filter conditions
     */
    public static <T> Specification<T> checkFieldStringLike(String fieldValue, String... filedPath) {
        return (root, query, cb) -> createPredicateWithJoins(root, cb, fieldValue, (property, criteriaBuilder, filedValue) -> criteriaBuilder.like(property, filedValue), JoinType.INNER, filedPath);
    }

    /**
     * Creates a JPA specification to filter entities by verifying if a specified UUID matches the field
     * specified by the provided entity field path. The method dynamically generates joins if required
     * by the field path and applies the equality condition on the target field.
     *
     * @param <T>        the type of the entity for which the specification is created
     * @param fieldValue the UUID value to be compared against the target field
     * @param filedPath  the hierarchical path representing the fields to navigate and join,
     *                   ending with the target field
     * @return a JPA {@code Specification} matching entities where the specified UUID equals the target field;
     * null-safe and returns appropriate predicates even when field paths are invalid or null
     */
    public static <T> Specification<T> checkFieldUuid(UUID fieldValue, String... filedPath) {
        return (root, query, cb) -> createPredicateWithJoins(root, cb, fieldValue, (property, criteriaBuilder, filedValue) -> criteriaBuilder.equal(property, filedValue), JoinType.INNER, filedPath);
    }

    /**
     * Combined {@code twinClass.id IN (...)} + {@code twinClass.domain_id} filter in one pass.
     *
     * <p>Single INNER join to {@code twinClass} (vs. two separate specifications each creating
     * their own join). Domain predicate widens to {@code OR domain_id IS NULL} when the requested
     * class set contains a system-public class ({@link SystemIdLookup#isTwinClassForSystemPublic}),
     * so global metadata Twins (e.g. TWINS_GLOSSARY) are returned alongside tenant-scoped ones.</p>
     *
     * @param twinClassUuids the classes to filter by; null/empty applies domain filter only
     * @param apiUser        the caller — supplies the domain id
     * @param twinEntityFieldPath optional path to navigate from the row root to the TwinEntity
     *                            (e.g. {@code "head"} when filtering head Twins); empty means
     *                            the row root itself is the TwinEntity
     */
    public static <T> Specification<T> checkClassWithDomain(
            Collection<UUID> twinClassUuids, ApiUser apiUser, String... twinEntityFieldPath) throws ServiceException {
        UUID domainId = apiUser.getDomainId();
        boolean includesSystemPublic = CollectionUtils.isNotEmpty(twinClassUuids)
                && twinClassUuids.stream().anyMatch(SystemIdLookup::isTwinClassForSystemPublic);
        return (root, query, cb) -> {
            From<?, ?> fromTwin = getReducedRoot(root, JoinType.INNER, twinEntityFieldPath);
            Join<?, ?> twinClass = getOrCreateJoin(fromTwin, TwinEntity.Fields.twinClass, JoinType.INNER);
            Expression<UUID> twinClassDomainId = twinClass.get(TwinClassEntity.Fields.domainId);
            Predicate classPredicate = CollectionUtils.isEmpty(twinClassUuids)
                    ? cb.conjunction()
                    : getPredicate(cb,
                            twinClassUuids.stream()
                                    .map(id -> cb.equal(fromTwin.get(TwinEntity.Fields.twinClassId), id))
                                    .toList(),
                            true);
            Predicate domainPredicate = cb.equal(twinClassDomainId, domainId);
            if (includesSystemPublic) {
                domainPredicate = cb.or(domainPredicate, cb.isNull(twinClassDomainId));
            }
            return cb.and(classPredicate, domainPredicate);
        };
    }


    //    Use checkFieldLikeIn
    @Deprecated
    public static <T> Specification<T> checkFieldLikeContainsIn(final Collection<String> search,
                                                                final boolean not, final boolean or, final String... fieldPath) {
        return checkFieldLikeIn(CollectionUtils.isEmpty(search) ? search : search.stream().map(it -> "%" + it + "%").collect(Collectors.toSet()), not, or, fieldPath);
    }

    public static <T> Specification<T> checkFieldLikeIn(final Collection<String> search, final boolean not,
                                                        final boolean or, final String... fieldPath) {
        return checkFieldLikeIn(search, not, or, false, fieldPath);
    }

    /**
     * Creates a JPA {@code Specification} to filter entities by checking if values in a collection of search terms
     * match (using a "LIKE" condition) the specified field. The method generates predicates dynamically, allowing for
     * case-insensitive comparison and logical combinations using "AND" or "OR".
     *
     * @param <T>       the type of the entity for which the specification is created
     * @param search    a collection of strings to be matched against the target field
     * @param not       a boolean indicating whether to apply a "NOT LIKE" condition instead of "LIKE"
     * @param or        a boolean indicating whether multiple predicates should be combined with "OR" (if true) or "AND" (if false)
     * @param fieldPath a hierarchical path representing the fields to navigate and join, ending with the target field
     * @return a JPA {@code Specification} matching entities where the field's value satisfies the "LIKE" condition for any
     * or all search terms, based on the logical combination specified by the parameters
     */
    public static <T> Specification<T> checkFieldLikeIn(final Collection<String> search, final boolean not,
                                                        final boolean or, boolean includeNullValues, final String... fieldPath) {
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(search))
                return cb.conjunction();

            List<Predicate> predicates = search.stream().map(name -> {
                Predicate predicate = cb.like(cb.lower(getFieldPath(root, includeNullValues ? JoinType.LEFT : JoinType.INNER, fieldPath)), name.toLowerCase(), escapeChar);
                if (not) predicate = cb.not(predicate);
                return predicate;
            }).toList();
            return getPredicate(cb, predicates, or);
        };
    }

    /**
     * Same matching semantics as {@link #checkFieldLikeIn(Collection, boolean, boolean, String...)}, but a pattern matches
     * when it hits the string field OR the integer field cast to text. Patterns are combined with OR.
     * Intended for "search by name or id" use cases.
     */
    public static <T> Specification<T> checkNameOrIdLikeIn(final Collection<String> search, final String nameField, final String idField) {
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(search))
                return cb.conjunction();

            List<Predicate> predicates = search.stream().map(pattern -> cb.or(
                    cb.like(cb.lower(root.get(nameField)), pattern.toLowerCase(), escapeChar),
                    cb.like(cb.lower(root.get(idField).as(String.class)), pattern.toLowerCase(), escapeChar))).toList();
            return getPredicate(cb, predicates, true);
        };
    }

    public static <T> Specification<T> checkFieldIn(final Collection<?> search, final boolean not,
                                                    final boolean or, boolean includeNullValues, final String... fieldPath) {
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(search))
                return cb.conjunction();

            List<Predicate> predicates = search.stream().map(name -> {
                Predicate predicate = cb.equal(getFieldPath(root, includeNullValues ? JoinType.LEFT : JoinType.INNER, fieldPath), name);
                if (not) predicate = cb.not(predicate);
                return predicate;
            }).toList();
            return getPredicate(cb, predicates, or);
        };
    }

    public static <T> Specification<T> checkFieldIn(final Collection<?> values, boolean not, final String field) {
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(values))
                return cb.conjunction();
            return not ? cb.not(root.get(field).in(values)) : root.get(field).in(values);
        };
    }

    public static <T> Specification<T> checkFieldLongRange(
            final LongRange range,
            final String... fieldPath) {
        return (root, query, cb) -> {
            if (range == null || (range.getFrom() == null && range.getTo() == null)) {
                return cb.conjunction();
            }

            List<Predicate> predicates = new ArrayList<>();
            Path<Long> field = getFieldPath(root, JoinType.INNER, fieldPath);

            if (range.getFrom() != null) {
                predicates.add(cb.greaterThanOrEqualTo(field, range.getFrom()));
            }
            if (range.getTo() != null) {
                predicates.add(cb.lessThanOrEqualTo(field, range.getTo()));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static <T> Specification<T> checkTernary(Ternary ternary, final String... fieldPath) {
        return (root, query, cb) -> {
            if (ternary == null)
                return cb.conjunction();
            return switch (ternary) {
                case ONLY -> cb.isTrue(getFieldPath(root, JoinType.INNER, fieldPath));
                case ONLY_NOT -> cb.isFalse(getFieldPath(root, JoinType.INNER, fieldPath));
                default -> cb.conjunction();
            };
        };
    }

    public static <T> Specification<T> checkQueryDistinct(Boolean distinct) {
        return (root, query, cb) -> {
            if (distinct != null) {
                query.distinct(distinct);
            }

            return cb.conjunction();
        };
    }

    public static <T> Specification<T> checkIntegerIn(final Set<Integer> ids, boolean not, final String field) {
        return (root, query, cb) -> {
            if (CollectionUtils.isEmpty(ids)) return cb.conjunction();
            return not ? cb.not(root.get(field).in(ids)) : root.get(field).in(ids);
        };
    }

    public static <T> Specification<T> checkFieldIntegerRange(
            final IntegerRange range,
            final String... fieldPath) {
        return (root, query, cb) -> {
            if (range == null || (range.getFrom() == null && range.getTo() == null)) {
                return cb.conjunction();
            }

            List<Predicate> predicates = new ArrayList<>();
            Path<Integer> field = getFieldPath(root, JoinType.INNER, fieldPath);

            if (range.getFrom() != null) {
                predicates.add(cb.greaterThanOrEqualTo(field, range.getFrom()));
            }
            if (range.getTo() != null) {
                predicates.add(cb.lessThanOrEqualTo(field, range.getTo()));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static <T, S extends SortField<?>> Specification<T> toSortSpecification(final SortOption<S> sort) {
        if (sort == null) return (root, query, cb) -> cb.conjunction();
        return sort.toSortSpecification();
    }

    public static <T> Specification<T> toSortSpecification(boolean ascending, String... fieldPath) {
        if (fieldPath == null)
            return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> {
            if (query.getResultType().equals(Long.class))
                return cb.conjunction();
            Path<?> sortPath = getFieldPath(root, JoinType.LEFT, fieldPath);
            List<Order> orders = new ArrayList<>(query.getOrderList());
            orders.add(ascending ? cb.asc(sortPath) : cb.desc(sortPath));
            query.orderBy(orders);
            return cb.conjunction();
        };
    }

    /**
     * {@link #toSortSpecification} variant for GROUP BY queries: SQL requires every ORDER BY
     * expression of a grouped query to be a grouping expression or an aggregate, so the sort
     * path is also appended to GROUP BY. The path must be functionally dependent on the existing
     * group columns (e.g. a to-one related entity attribute), otherwise the extra grouping
     * column would change the result cardinality — and only to-one joins are allowed here,
     * a to-many join would inflate COUNT.
     */
    public static <T> Specification<T> toSortSpecificationGrouped(boolean ascending, String... fieldPath) {
        if (fieldPath == null)
            return (root, query, cb) -> cb.conjunction();
        return (root, query, cb) -> {
            Path<?> sortPath = getFieldPath(root, JoinType.LEFT, fieldPath);
            List<Expression<?>> groupList = new ArrayList<>(query.getGroupList());
            if (!groupList.contains(sortPath))
                groupList.add(sortPath);
            query.groupBy(groupList);
            List<Order> orders = new ArrayList<>(query.getOrderList());
            orders.add(ascending ? cb.asc(sortPath) : cb.desc(sortPath));
            query.orderBy(orders);
            return cb.conjunction();
        };
    }
}
