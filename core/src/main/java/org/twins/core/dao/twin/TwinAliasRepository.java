package org.twins.core.dao.twin;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.twins.core.enums.twin.TwinAliasType;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface TwinAliasRepository extends CrudRepository<TwinAliasEntity, UUID>, JpaSpecificationExecutor<TwinAliasEntity> {

    List<TwinAliasEntity> findAllByTwinId(UUID twinId);

    List<TwinAliasEntity> findAllByTwinIdIn(Collection<UUID> twinIds);

    @Query("SELECT t FROM TwinAliasEntity t WHERE t.alias = :alias AND " +
            "(t.domainId = :domainId OR t.domainId IS NULL) AND " +
            "(t.businessAccountId = :businessAccountId OR t.businessAccountId IS NULL) AND " +
            "(t.userId = :userId OR t.userId IS NULL)")
    TwinAliasEntity findByAlias(@Param("alias") String alias,
                                @Param("domainId") UUID domainId,
                                @Param("businessAccountId") UUID businessAccountId,
                                @Param("userId") UUID userId);

    @Query("SELECT t.twinSpecOnly FROM TwinAliasEntity t WHERE t.alias = :alias AND " +
            "(t.domainId = :domainId OR t.domainId IS NULL) AND " +
            "(t.businessAccountId = :businessAccountId OR t.businessAccountId IS NULL) AND " +
            "(t.userId = :userId OR t.userId IS NULL)")
    TwinEntity findTwinByAlias(@Param("alias") String alias,
                                @Param("domainId") UUID domainId,
                                @Param("businessAccountId") UUID businessAccountId,
                                @Param("userId") UUID userId);

    /**
     * Not filtered by {@code archived}: an alias is unique in its context, so the twin has at most one row of the
     * type that is not archived, and the archived one is still a valid way to reach the twin.
     */
    @Query("SELECT t FROM TwinAliasEntity t WHERE t.twinId = :twinId AND t.aliasTypeId = :aliasType")
    TwinAliasEntity findByTwinIdAndType(@Param("twinId") UUID twinId, @Param("aliasType") TwinAliasType aliasType);

    @Query("SELECT t.id FROM TwinAliasEntity t WHERE t.businessAccountId = :businessAccountId AND t.domainId = :domainId")
    List<UUID> findAllByBusinessAccountIdAndDomainId(@Param("businessAccountId") UUID businessAccountId, @Param("domainId") UUID domainId);
}
