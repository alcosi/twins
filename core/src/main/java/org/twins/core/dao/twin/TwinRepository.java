package org.twins.core.dao.twin;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.PagingAndSortingRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.EntryCount;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
public interface TwinRepository extends JpaRepository<TwinEntity, UUID>, JpaSpecificationExecutor<TwinEntity>, PagingAndSortingRepository<TwinEntity, UUID> {
    List<TwinEntity> findByTwinClassDomainId(UUID domainId);

    List<TwinEntity> findByOwnerBusinessAccountId(UUID businessAccount);

    List<TwinEntity> findByTwinClassId(UUID twinClassId);

    List<TwinEntity> findByIdIn(Collection<UUID> twinIds);

    // head reorder path (children of one head twin of one class - a head can hold children of
    // different classes, each class orders independently): full level load
    @Query("select t from TwinEntity t where t.headTwinId = :headTwinId and t.twinClassId = :twinClassId " +
            "order by t.sortOrder asc nulls last, t.createdAt desc, t.id asc")
    List<TwinEntity> findHeadSiblingsOrdered(@Param("twinClassId") UUID twinClassId, @Param("headTwinId") UUID headTwinId);

    // alias space prediction of the creation path: materialized alias_space_id of already saved twins in one query
    @Query("select t.id as id, t.aliasSpaceId as aliasSpaceId from TwinEntity t where t.id in :ids")
    List<TwinAliasSpaceView> findAliasSpaceViewByIdIn(@Param("ids") Collection<UUID> ids);

    interface TwinAliasSpaceView {
        UUID getId();

        UUID getAliasSpaceId();
    }

    // light reorder path: anchor keys only, no entity materialization
    @Query("select t.id as id, t.headTwinId as headTwinId, t.twinClassId as twinClassId, t.sortOrder as sortOrder from TwinEntity t where t.id in :ids")
    List<TwinSortOrderView> findSortOrderViewByIdIn(@Param("ids") Collection<UUID> ids);

    // light reorder path: level minimum and the smallest key after the anchor in one query
    @Query("select min(t.sortOrder) as minKey, min(case when t.sortOrder > :afterKey then t.sortOrder end) as nextKey " +
            "from TwinEntity t where t.headTwinId = :headTwinId and t.twinClassId = :twinClassId and t.sortOrder is not null and t.id not in :excludeIds")
    SortOrderBounds findSortOrderBounds(@Param("twinClassId") UUID twinClassId, @Param("headTwinId") UUID headTwinId, @Param("afterKey") String afterKey, @Param("excludeIds") Collection<UUID> excludeIds);

    interface TwinSortOrderView {
        UUID getId();

        UUID getHeadTwinId();

        UUID getTwinClassId();

        String getSortOrder();
    }

    // root reorder path (headless twins of one class in one business account): full level load
    @Query("select t from TwinEntity t where t.headTwinId is null and t.twinClassId = :twinClassId and t.ownerBusinessAccountId = :ownerBusinessAccountId " +
            "order by t.sortOrder asc nulls last, t.createdAt desc, t.id asc")
    List<TwinEntity> findRootSiblingsOrdered(@Param("twinClassId") UUID twinClassId, @Param("ownerBusinessAccountId") UUID ownerBusinessAccountId);

    // root reorder path: anchor keys only, no entity materialization; head_twin_id is null keeps
    // the projection root-only - a headed twin of the same class+BA is not a root sibling and must
    // fall into the generic "anchor is not a sibling" rejection
    @Query("select t.id as id, t.twinClassId as twinClassId, t.ownerBusinessAccountId as ownerBusinessAccountId, t.sortOrder as sortOrder from TwinEntity t " +
            "where t.id in :ids and t.headTwinId is null")
    List<TwinRootSortOrderView> findRootSortOrderViewByIdIn(@Param("ids") Collection<UUID> ids);

    // root reorder path: level minimum and the smallest key after the anchor in one query
    @Query("select min(t.sortOrder) as minKey, min(case when t.sortOrder > :afterKey then t.sortOrder end) as nextKey " +
            "from TwinEntity t where t.headTwinId is null and t.twinClassId = :twinClassId and t.ownerBusinessAccountId = :ownerBusinessAccountId and t.sortOrder is not null and t.id not in :excludeIds")
    SortOrderBounds findRootSortOrderBounds(@Param("twinClassId") UUID twinClassId, @Param("ownerBusinessAccountId") UUID ownerBusinessAccountId, @Param("afterKey") String afterKey, @Param("excludeIds") Collection<UUID> excludeIds);

    interface TwinRootSortOrderView {
        UUID getId();

        UUID getTwinClassId();

        UUID getOwnerBusinessAccountId();

        String getSortOrder();
    }

    interface SortOrderBounds {
        String getMinKey();

        String getNextKey();
    }

    boolean existsByTwinClassId(UUID twinClassId);

    @Modifying
    @Query("delete from TwinEntity te where te.ownerBusinessAccountId = :businessAccountId and te.twinClass.domainId = :domainId")
    int deleteAllByBusinessAccountIdAndDomainId(UUID businessAccountId, UUID domainId);

    @Query(value = "select distinct t.headTwinId from TwinEntity t where t.twinClassId = :twinClassId and t.headTwinId is not null")
    Set<UUID> findDistinctHeadTwinIdByTwinClassId(UUID twinClassId);

    @Query("select distinct t.headTwinId from TwinEntity t where t.id in :twinIds and t.headTwinId is not null")
    Set<UUID> findDistinctHeadTwinIdByIdIn(@Param("twinIds") Collection<UUID> twinIds);

    /**
     * Twins of the given classes owned by the given users - maps user ids to their user twins
     * (e.g. domain user twins keyed by owner_user_id, used by space-members search).
     */
    @Query("select t.id from TwinEntity t where t.ownerUserId in :userIds and t.twinClassId in :twinClassIds")
    Set<UUID> findIdsByOwnerIdInAndTwinClassIdIn(@Param("userIds") Collection<UUID> userIds, @Param("twinClassIds") Collection<UUID> twinClassIds);

    /**
     * Twins linked to the given twin in either direction (twin_link), the twin itself excluded.
     * Capped to {@code limit} rows (safety valve for hub twins; pass limit+1 to detect overflow).
     */
    @Query(value = "select tl.dst_twin_id from twin_link tl where tl.src_twin_id = :twinId and tl.dst_twin_id <> :twinId "
            + "union "
            + "select tl.src_twin_id from twin_link tl where tl.dst_twin_id = :twinId and tl.src_twin_id <> :twinId "
            + "limit :limit", nativeQuery = true)
    Set<UUID> findLinkedTwinIdsByTwinId(@Param("twinId") UUID twinId, @Param("limit") int limit);

    /**
     * Same as {@link #findLinkedTwinIdsByTwinId}, restricted to links whose opposite twin is of the given classes.
     */
    @Query(value = "select tl.dst_twin_id from twin_link tl join link l on l.id = tl.link_id "
            + "where tl.src_twin_id = :twinId and tl.dst_twin_id <> :twinId and l.dst_twin_class_id in (:twinClassIds) "
            + "union "
            + "select tl.src_twin_id from twin_link tl join link l on l.id = tl.link_id "
            + "where tl.dst_twin_id = :twinId and tl.src_twin_id <> :twinId and l.src_twin_class_id in (:twinClassIds) "
            + "limit :limit", nativeQuery = true)
    Set<UUID> findLinkedTwinIdsByTwinIdAndTwinClassIds(@Param("twinId") UUID twinId, @Param("twinClassIds") Collection<UUID> twinClassIds, @Param("limit") int limit);

    /**
     * Same as {@link #findLinkedTwinIdsByTwinId}, restricted to the given link types.
     */
    @Query(value = "select tl.dst_twin_id from twin_link tl "
            + "where tl.src_twin_id = :twinId and tl.dst_twin_id <> :twinId and tl.link_id in (:linkIds) "
            + "union "
            + "select tl.src_twin_id from twin_link tl "
            + "where tl.dst_twin_id = :twinId and tl.src_twin_id <> :twinId and tl.link_id in (:linkIds) "
            + "limit :limit", nativeQuery = true)
    Set<UUID> findLinkedTwinIdsByTwinIdAndLinkIds(@Param("twinId") UUID twinId, @Param("linkIds") Collection<UUID> linkIds, @Param("limit") int limit);

    /**
     * Same as {@link #findLinkedTwinIdsByTwinId}, restricted to the given link types whose opposite twin is of the given classes.
     */
    @Query(value = "select tl.dst_twin_id from twin_link tl join link l on l.id = tl.link_id "
            + "where tl.src_twin_id = :twinId and tl.dst_twin_id <> :twinId and l.dst_twin_class_id in (:twinClassIds) and tl.link_id in (:linkIds) "
            + "union "
            + "select tl.src_twin_id from twin_link tl join link l on l.id = tl.link_id "
            + "where tl.dst_twin_id = :twinId and tl.src_twin_id <> :twinId and l.src_twin_class_id in (:twinClassIds) and tl.link_id in (:linkIds) "
            + "limit :limit", nativeQuery = true)
    Set<UUID> findLinkedTwinIdsByTwinIdAndTwinClassIdsAndLinkIds(@Param("twinId") UUID twinId, @Param("twinClassIds") Collection<UUID> twinClassIds, @Param("linkIds") Collection<UUID> linkIds, @Param("limit") int limit);

    @Transactional
    @Modifying
    @Query(value = "update TwinEntity set headTwinId = :newVal where headTwinId = :oldVal and twinClassId = :twinClassId")
    void replaceHeadTwinForTwinsOfClass(@Param("twinClassId") UUID twinClassId, @Param("oldVal") UUID oldVal, @Param("newVal") UUID newVal);

    @Query(value = "select distinct t.flavorDataListOptionId from TwinEntity t where t.twinClassId in :twinClassIds and t.flavorDataListOptionId is not null")
    Set<UUID> findDistinctFlavorDataListOptionIdByTwinClassIdIn(@Param("twinClassIds") Collection<UUID> twinClassIds);

    // Flavor is mandatory on a twin once its class has a flavor list, so a flavor-list change must
    // not leave any twin without a flavor. This count detects such twins (NULL flavor) across all
    // affected classes so the update can be rejected instead of silently turning twins invalid.
    @Query(value = "select count(t) from TwinEntity t where t.twinClassId in :twinClassIds and t.flavorDataListOptionId is null")
    long countByTwinClassIdInAndFlavorDataListOptionIdIsNull(@Param("twinClassIds") Collection<UUID> twinClassIds);

    @Transactional
    @Modifying
    @Query(value = "update TwinEntity set flavorDataListOptionId = :newVal where twinClassId in :twinClassIds and flavorDataListOptionId = :oldVal")
    int replaceFlavorForTwinsOfClassIn(@Param("twinClassIds") Collection<UUID> twinClassIds, @Param("oldVal") UUID oldVal, @Param("newVal") UUID newVal);

    @Transactional
    @Modifying
    @Query(value = "update TwinEntity set flavorDataListOptionId = null where twinClassId in :twinClassIds and flavorDataListOptionId is not null")
    int clearFlavorForTwinsOfClassIn(@Param("twinClassIds") Collection<UUID> twinClassIds);

    // Back-fill a flavor onto twins that currently have none. Used when a flavor list is enabled/
    // changed and the caller passes a default flavor for flavor-less twins via the NULLIFY_MARKER key
    // of the replaceMap. Flavor is mandatory, so these twins cannot be left NULL.
    @Transactional
    @Modifying
    @Query(value = "update TwinEntity set flavorDataListOptionId = :newVal where twinClassId in :twinClassIds and flavorDataListOptionId is null")
    int setFlavorForTwinsWithoutFlavorIn(@Param("twinClassIds") Collection<UUID> twinClassIds, @Param("newVal") UUID newVal);

    // Bulk-delete twins whose flavor is one of the obsolete, unmapped options. Flavor is a mandatory
    // scalar on the twin (unlike marker/tag, which live in a separate join table), so an obsolete
    // unmapped flavor cannot be cleared — the twins holding it are deleted. This is the flavor
    // equivalent of marker's deleteByTwin_TwinClassIdAndMarkerDataListOptionIdIn, used by the relink
    // under the delete strategy (or when a flavor is explicitly mapped to NULLIFY_MARKER).
    @Transactional
    @Modifying
    @Query(value = "delete from TwinEntity te where te.twinClassId in :twinClassIds and te.flavorDataListOptionId in :oldFlavors")
    int deleteTwinsByTwinClassIdInAndFlavorDataListOptionIdIn(@Param("twinClassIds") Collection<UUID> twinClassIds, @Param("oldFlavors") Collection<UUID> oldFlavors);

    /**
     * Bulk status transition: one UPDATE for any number of Twins. Used by glossary MARK_DELETE
     * pass — replaces a per-Twin {@code entitySmartService.save()} loop with a single statement.
     */
    @Transactional
    @Modifying
    @Query(value = "update TwinEntity set twinStatusId = :statusId where id in :twinIds")
    int updateStatusByIdIn(@Param("statusId") UUID statusId, @Param("twinIds") Collection<UUID> twinIds);

    @Query(value = "select t.id from TwinEntity t where t.twinClassId = :twinClassId and t.id in :ids")
    Set<UUID> findIdByTwinClassIdAndIdIn(@Param("twinClassId") UUID twinClassId, @Param("ids") Collection<UUID> ids);

    <T> List<T> findByHeadTwinIdInAndTwinClassIdIn(Collection<UUID> headTwinIds, Collection<UUID> twinClassIds, Class<T> clazz);

    @Query(value = "select t from TwinEntity t where t.headTwinId in :headTwinIds and t.twinClass.segment = true ")
    List<TwinEntity> findSegments(Collection<UUID> headTwinIds);

    @Query(value = "select h from TwinEntity t, TwinEntity h where t.id = :twinId and t.headTwinId = h.id")
    TwinEntity findHeadTwin(@Param("twinId") UUID twinId);

    @Query(value = "select count(p) from permission_schema_detect_mismatches() p", nativeQuery = true)
    long countPermissionSchemaMismatches();

    @Query(value = "SELECT t.owner_business_account_id AS id, COUNT(t) AS count FROM twin t JOIN twin_class tc on t.twin_class_id = tc.id WHERE t.owner_business_account_id IN :businessAccountIds and tc.domain_id = :domainId GROUP BY t.owner_business_account_id",
            nativeQuery = true)
    List<EntryCount> countTwinsInBusinessAccounts(@Param("businessAccountIds") Collection<UUID> businessAccountIds, @Param("domainId") UUID domainId);

    @Modifying
    @Transactional
    @Query(value = "UPDATE twin t SET twin_status_id = :statusId FROM twin_link tl JOIN twin t2 ON tl.dst_twin_id = t2.id WHERE t.id = tl.src_twin_id AND t2.hierarchy_tree <@ CAST(:hierarchyTree AS ltree) AND tl.link_id = :linkId AND t.twin_class_id = :twinClassId", nativeQuery = true)
    int updateTwinStatusByTwinClassIdAndLinkId(@Param("twinId") UUID twinId, @Param("hierarchyTree") String hierarchyTree, @Param("linkId") UUID linkId, @Param("twinClassId") UUID twinClassId, @Param("statusId") UUID statusId);

    @Modifying
    @Transactional
    @Query("UPDATE TwinEntity t SET t.twinStatusId = :statusId " +
           "WHERE t.id IN (SELECT tl2.srcTwinId FROM TwinLinkEntity tl2 " +
           "WHERE tl2.linkId = :secondLinkId " +
           "AND tl2.dstTwinId IN (SELECT tl1.srcTwinId FROM TwinLinkEntity tl1 " +
           "WHERE tl1.dstTwinId = :twinId AND tl1.linkId = :firstLinkId)) " +
           "AND t.twinClassId = :twinClassId")
    int updateTwinStatusByTwoLinks(@Param("twinId") UUID twinId, @Param("firstLinkId") UUID firstLinkId, @Param("secondLinkId") UUID secondLinkId, @Param("twinClassId") UUID twinClassId, @Param("statusId") UUID statusId);

    @Modifying
    @Transactional
    @Query("UPDATE TwinEntity t SET t.twinStatusId = :statusId " +
           "WHERE t.id IN (SELECT tl2.dstTwinId FROM TwinLinkEntity tl2 " +
           "WHERE tl2.linkId = :secondLinkId " +
           "AND tl2.srcTwinId IN (SELECT tl1.dstTwinId FROM TwinLinkEntity tl1 " +
           "WHERE tl1.srcTwinId = :twinId AND tl1.linkId = :firstLinkId)) " +
           "AND (:twinClassId IS NULL OR t.twinClassId = :twinClassId)")
    int updateTwinStatusByTwoLinksForward(@Param("twinId") UUID twinId, @Param("firstLinkId") UUID firstLinkId, @Param("secondLinkId") UUID secondLinkId, @Param("twinClassId") UUID twinClassId, @Param("statusId") UUID statusId);

    @Modifying
    @Transactional
    @Query("UPDATE TwinEntity t SET t.twinStatusId = :statusId " +
           "WHERE t.headTwinId IN (SELECT tl.srcTwinId FROM TwinLinkEntity tl " +
           "WHERE tl.dstTwinId = :twinId AND tl.linkId = :linkId) " +
           "AND t.twinClassId = :twinClassId")
    int updateTwinStatusByLinkAndHeadTwinChildren(@Param("twinId") UUID twinId, @Param("linkId") UUID linkId, @Param("twinClassId") UUID twinClassId, @Param("statusId") UUID statusId);

    @Modifying
    @Transactional
    @Query("UPDATE TwinEntity t SET t.twinStatusId = :statusId " +
           "WHERE t.id IN (SELECT tl.dstTwinId FROM TwinLinkEntity tl " +
           "WHERE tl.srcTwinId = :headTwinId " +
           "AND tl.linkId = :linkId) " +
           "AND (:twinClassId IS NULL OR t.twinClassId = :twinClassId)")
    int updateTwinStatusByHeadThenLinkId(@Param("twinId") UUID twinId, @Param("headTwinId") UUID headTwinId, @Param("linkId") UUID linkId, @Param("twinClassId") UUID twinClassId, @Param("statusId") UUID statusId);

    @Modifying
    @Transactional
    @Query("UPDATE TwinEntity t SET t.twinStatusId = :statusId " +
           "WHERE t.id IN (SELECT tl.dstTwinId FROM TwinLinkEntity tl " +
           "WHERE tl.srcTwinId = :twinId AND tl.linkId = :linkId) " +
           "AND (:twinClassId IS NULL OR t.twinClassId = :twinClassId)")
    int updateTwinStatusBySrcTwinIdAndLinkId(@Param("twinId") UUID twinId, @Param("linkId") UUID linkId, @Param("twinClassId") UUID twinClassId, @Param("statusId") UUID statusId);

    @Modifying
    @Transactional
    @Query("UPDATE TwinEntity project SET project.twinStatusId = :statusId " +
           "WHERE project.id IN (SELECT task.headTwinId FROM TwinEntity task " +
           "WHERE task.id IN (SELECT tl.dstTwinId FROM TwinLinkEntity tl " +
           "WHERE tl.srcTwinId = :twinId AND tl.linkId = :linkId)) " +
           "AND project.twinClassId = :twinClassId")
    int updateTwinStatusByLinkAndHead(@Param("twinId") UUID twinId, @Param("linkId") UUID linkId, @Param("twinClassId") UUID twinClassId, @Param("statusId") UUID statusId);

    @Modifying
    @Transactional
    @Query(value = "UPDATE twin t SET twin_status_id = :statusId WHERE CAST(:hierarchyTree AS ltree) <@ t.hierarchy_tree AND t.id != :twinId AND (:maxDepth < 0 OR nlevel(t.hierarchy_tree) - nlevel(CAST(:hierarchyTree AS ltree)) <= :maxDepth) AND t.twin_class_id = :twinClassId", nativeQuery = true)
    int updateTwinStatusByHeadAncestors(@Param("twinId") UUID twinId, @Param("hierarchyTree") String hierarchyTree, @Param("maxDepth") int maxDepth, @Param("twinClassId") UUID twinClassId, @Param("statusId") UUID statusId);

    @Modifying
    @Transactional
    @Query(value = "UPDATE twin t SET twin_status_id = :statusId WHERE t.hierarchy_tree <@ CAST(:hierarchyTree AS ltree) AND t.id != :twinId AND (:maxDepth < 0 OR nlevel(CAST(:hierarchyTree AS ltree)) - nlevel(t.hierarchy_tree) <= :maxDepth) AND t.twin_class_id = :twinClassId", nativeQuery = true)
    int updateTwinStatusByHeadDescendants(@Param("twinId") UUID twinId, @Param("hierarchyTree") String hierarchyTree, @Param("maxDepth") int maxDepth, @Param("twinClassId") UUID twinClassId, @Param("statusId") UUID statusId);

    @Modifying
    @Transactional
    @Query("UPDATE TwinEntity t SET t.twinStatusId = :statusId " +
           "WHERE t.id IN (SELECT tl.srcTwinId FROM TwinLinkEntity tl " +
           "WHERE tl.dstTwinId = :twinId AND tl.linkId = :linkId)")
    int updateTwinStatusByDstTwinIdAndLinkId(@Param("twinId") UUID twinId, @Param("linkId") UUID linkId, @Param("statusId") UUID statusId);

    @Modifying
    @Transactional
    @Query("UPDATE TwinEntity head SET head.twinStatusId = :headStatusId " +
           "WHERE head.id = :headTwinId " +
           "AND (:headTwinClassId IS NULL OR head.twinClassId = :headTwinClassId) " +
           "AND NOT EXISTS (" +
           "SELECT child.id FROM TwinEntity child " +
           "WHERE child.headTwinId = :headTwinId " +
           "AND child.id <> :currentTwinId " +
           "AND child.twinStatusId IN :childrenStatuses)")
    int updateHeadStatusIfNoChildrenInStatuses(
            @Param("headTwinId") UUID headTwinId,
            @Param("currentTwinId") UUID currentTwinId,
            @Param("childrenStatuses") Collection<UUID> childrenStatuses,
            @Param("headTwinClassId") UUID headTwinClassId,
            @Param("headStatusId") UUID headStatusId);

    @Modifying
    @Transactional
    @Query("UPDATE TwinEntity dst SET dst.twinStatusId = :dstStatusId " +
           "WHERE dst.id IN (" +
           "  SELECT tl.dstTwinId FROM TwinLinkEntity tl " +
           "  WHERE tl.srcTwinId = :currentTwinId " +
           "  AND tl.linkId = :linkId" +
           ") " +
           "AND NOT EXISTS (" +
           "  SELECT tl2.id FROM TwinLinkEntity tl2 " +
           "  JOIN TwinEntity src ON src.id = tl2.srcTwinId " +
           "  WHERE tl2.dstTwinId = dst.id " +
           "  AND tl2.linkId = :linkId " +
           "  AND tl2.srcTwinId <> :currentTwinId " +
           "  AND src.twinStatusId IN :srcTwinsStatuses)")
    int updateDstTwinStatusByLinkIfNoLinkedTwinsInStatuses(
            @Param("currentTwinId") UUID currentTwinId,
            @Param("linkId") UUID linkId,
            @Param("srcTwinsStatuses") Collection<UUID> srcTwinsStatuses,
            @Param("dstStatusId") UUID dstStatusId);

    @Query("select case when count(child) > 0 then true else false end " +
           "from TwinEntity child " +
           "where child.headTwinId in (" +
           "  select tl.srcTwinId from TwinLinkEntity tl " +
           "  where tl.dstTwinId = :twinId and tl.linkId = :linkId" +
           ") " +
           "and child.twinStatusId in :statusIds")
    boolean existsChildrenByBackwardLinkAndStatuses(
            @Param("twinId") UUID twinId,
            @Param("linkId") UUID linkId,
            @Param("statusIds") Collection<UUID> statusIds);

    @Query("select distinct tl.dstTwinId, t from TwinEntity t, TwinLinkEntity tl "
            + "where tl.dstTwinId in :linkDstTwinIds "
            + "and tl.linkId = :linkId "
            + "and t.ownerBusinessAccountId = :ownerBusinessAccountId "
            + "and t.headTwinId in ("
            + "select tl2.srcTwinId from TwinLinkEntity tl2 "
            + "where tl2.dstTwinId = tl.dstTwinId and tl2.linkId = :linkId)")
    List<Object[]> findDstTwinIdAndTwinsByHeadOfLinkSrcTowardDstTwins(
            @Param("linkDstTwinIds") Collection<UUID> linkDstTwinIds,
            @Param("linkId") UUID linkId,
            @Param("ownerBusinessAccountId") UUID ownerBusinessAccountId);

    @Query("select distinct tl.dstTwinId, t from TwinEntity t, TwinLinkEntity tl "
            + "where tl.dstTwinId in :linkDstTwinIds "
            + "and tl.linkId = :linkId "
            + "and t.ownerBusinessAccountId = :ownerBusinessAccountId "
            + "and t.headTwinId in ("
            + "select tl2.srcTwinId from TwinLinkEntity tl2 "
            + "where tl2.dstTwinId = tl.dstTwinId and tl2.linkId = :linkId) "
            + "and t.twinStatusId in :statusIds")
    List<Object[]> findDstTwinIdAndTwinsByHeadOfLinkSrcTowardDstTwinsStatusesIncluded(
            @Param("linkDstTwinIds") Collection<UUID> linkDstTwinIds,
            @Param("linkId") UUID linkId,
            @Param("ownerBusinessAccountId") UUID ownerBusinessAccountId,
            @Param("statusIds") Collection<UUID> statusIds);

    @Query("select distinct tl.dstTwinId, t from TwinEntity t, TwinLinkEntity tl "
            + "where tl.dstTwinId in :linkDstTwinIds "
            + "and tl.linkId = :linkId "
            + "and t.ownerBusinessAccountId = :ownerBusinessAccountId "
            + "and t.headTwinId in ("
            + "select tl2.srcTwinId from TwinLinkEntity tl2 "
            + "where tl2.dstTwinId = tl.dstTwinId and tl2.linkId = :linkId) "
            + "and t.twinStatusId not in :statusIds")
    List<Object[]> findDstTwinIdAndTwinsByHeadOfLinkSrcTowardDstTwinsStatusesExcluded(
            @Param("linkDstTwinIds") Collection<UUID> linkDstTwinIds,
            @Param("linkId") UUID linkId,
            @Param("ownerBusinessAccountId") UUID ownerBusinessAccountId,
            @Param("statusIds") Collection<UUID> statusIds);


    @Query(value = "SELECT twins_quota_get(:twinClassSchemaSpaceId, :domainId, :businessAccountId, :twinClassId)", nativeQuery = true)
    Integer getTwinsQuota(@Param("twinClassSchemaSpaceId") UUID twinClassSchemaSpaceId, @Param("domainId") UUID domainId, @Param("businessAccountId") UUID businessAccountId, @Param("twinClassId") UUID twinClassId);

    @Query(value = """
            SELECT COUNT(*)
            FROM twin t
            WHERE t.owner_business_account_id IS NOT DISTINCT FROM :businessAccountId
              AND t.twin_class_id = :twinClassId
              AND t.twin_class_schema_space_id IS NOT DISTINCT FROM :twinClassSchemaSpaceId
        """, nativeQuery = true)
    long countTwinsByQuotaKey(@Param("twinClassSchemaSpaceId") UUID twinClassSchemaSpaceId, @Param("businessAccountId") UUID businessAccountId, @Param("twinClassId") UUID twinClassId);

    @Query(value = "select count(child) from TwinEntity child where child.headTwinId=:headTwinId and not child.twinStatusId in :childrenTwinStatusIdList")
    long countChildrenTwinsWithStatusNotIn(@Param("headTwinId") UUID headTwinId, @Param("childrenTwinStatusIdList") Collection<UUID> childrenTwinStatusIdList);

    @Query(value = "select count(child) from TwinEntity child where child.headTwinId=:headTwinId and child.twinStatusId in :childrenTwinStatusIdList")
    long countChildrenTwinsWithStatusIn(@Param("headTwinId") UUID headTwinId, @Param("childrenTwinStatusIdList") Collection<UUID> childrenTwinStatusIdList);

    @Query(value = """
        select new org.twins.core.dao.twin.TwinFieldCalcProjection(child.headTwinId, cast(count(child) as bigdecimal))
        from TwinEntity child
        where child.headTwinId in :headTwinIdList and child.twinStatusId in :childrenTwinStatusIdList
        group by child.headTwinId
        """)
    List<TwinFieldCalcProjection> countChildrenTwinsWithStatusIn(
            @Param("headTwinIdList") Collection<UUID> headTwinIdList,
            @Param("childrenTwinStatusIdList") Collection<UUID> childrenTwinStatusIdList);

    @Query(value = """
        select new org.twins.core.dao.twin.TwinFieldCalcProjection(child.headTwinId, cast(count(child) as bigdecimal))
        from TwinEntity child
        where child.headTwinId in :headTwinIdList and not child.twinStatusId in :childrenTwinStatusIdList
        group by child.headTwinId
        """)
    List<TwinFieldCalcProjection> countChildrenTwinsWithStatusNotIn(
            @Param("headTwinIdList") Collection<UUID> headTwinIdList,
            @Param("childrenTwinStatusIdList") Collection<UUID> childrenTwinStatusIdList);

    @Query(value = """
        select new org.twins.core.dao.twin.TwinFieldCalcProjection(tl.dstTwinId, cast(count(tl) as bigdecimal))
        from TwinLinkEntity tl
        join TwinEntity t on t.id = tl.srcTwinId
        where tl.dstTwinId in :dstTwinIdList and tl.linkId in :linkIds and t.twinStatusId in :linkedTwinStatusIdList
        group by tl.dstTwinId
        """)
    List<TwinFieldCalcProjection> countLinkedTwinsByBackwardLinkWithStatusIn(
            @Param("dstTwinIdList") Collection<UUID> dstTwinIdList,
            @Param("linkIds") Collection<UUID> linkIds,
            @Param("linkedTwinStatusIdList") Collection<UUID> linkedTwinStatusIdList);

    @Query(value = """
        select new org.twins.core.dao.twin.TwinFieldCalcProjection(tl.dstTwinId, cast(count(tl) as bigdecimal))
        from TwinLinkEntity tl
        join TwinEntity t on t.id = tl.srcTwinId
        where tl.dstTwinId in :dstTwinIdList and tl.linkId in :linkIds and t.twinStatusId not in :linkedTwinStatusIdList
        group by tl.dstTwinId
        """)
    List<TwinFieldCalcProjection> countLinkedTwinsByBackwardLinkWithStatusNotIn(
            @Param("dstTwinIdList") Collection<UUID> dstTwinIdList,
            @Param("linkIds") Collection<UUID> linkIds,
            @Param("linkedTwinStatusIdList") Collection<UUID> linkedTwinStatusIdList);

    @Query(value = "select id from TwinEntity where id in (:ids) and twinClassId = :headTwinClassId")
    UUID getHeadTwinIdOfClass(@Param("ids") Set<UUID> ids, @Param("headTwinClassId") UUID headTwinClassId);
}
