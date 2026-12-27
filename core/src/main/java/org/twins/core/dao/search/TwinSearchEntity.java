
package org.twins.core.dao.search;

import io.hypersistence.utils.hibernate.type.basic.PostgreSQLHStoreType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.cambium.common.kit.Kit;
import org.hibernate.annotations.Type;
import org.twins.core.dao.annotation.ConfiguredSearch;
import org.twins.core.dao.permission.PermissionEntity;
import org.twins.core.domain.Identifiable;
import org.twins.core.featurer.FeaturerTwins;

import java.sql.Timestamp;
import java.util.HashMap;
import java.util.UUID;

@Entity
@Data
@Accessors(chain = true)
@Table(name = "twin_search")
@FieldNameConstants
public class TwinSearchEntity implements EasyLoggable, ConfiguredSearch, Identifiable<UUID> {
    @Id
    private UUID id;

    @Column(name = "name")
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "permission_id")
    private UUID permissionId;

    /** Nullable: NULL means a global (system) search, readable cross-domain. */
    @Column(name = "domain_id")
    private UUID domainId;

    @Column(name = "twin_search_alias_id")
    private UUID twinSearchAliasId;

    @Column(name = "force_sorting")
    private Boolean forceSorting;

    @Column(name = "created_at")
    private Timestamp createdAt;

    @Column(name = "head_twin_search_id")
    private UUID headTwinSearchId;

    @Column(name = "twin_search_executor_featurer_id")
    private Integer twinSearchExecutorFeaturerId = FeaturerTwins.ID_5701;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "twin_search_executor_params", columnDefinition = "hstore")
    private HashMap<String, String> twinSearchExecutorParams;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "permission_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private PermissionEntity permissionSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_search_alias_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinSearchAliasEntity twinSearchAliasSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "head_twin_search_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinSearchEntity headTwinSearchSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    private PermissionEntity permission;

    @Transient
    @EqualsAndHashCode.Exclude
    private TwinSearchAliasEntity twinSearchAlias;

    @Transient
    @EqualsAndHashCode.Exclude
    private TwinSearchEntity headTwinSearch;

    @Transient
    @EqualsAndHashCode.Exclude
    private Kit<TwinSearchPredicateEntity, UUID> searchPredicateKit;

    @Transient
    @EqualsAndHashCode.Exclude
    private Kit<TwinSearchSortEntity,UUID> sortKit;

    /** Sorting is stored as twin_search_sort rows (one TwinSorter per twin class field), not on the header. */
    @Override
    public Integer getSorterFeaturerId() {
        return null;
    }

    @Override
    public HashMap<String, String> getSorterParams() {
        return null;
    }

    public String easyLog(Level level)  {
        switch (level) {
            case SHORT:
                return "twinSearch[" + id + "]";
            default:
                return "twinSearch[id:" + id + ", alias:" + twinSearchAliasId + "]";
        }

    }
}

