package org.twins.core.dao.space;

import jakarta.persistence.*;
import lombok.*;
import org.twins.core.dao.permission.PermissionSchemaEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassSchemaEntity;
import org.twins.core.dao.twinflow.TwinflowSchemaEntity;
import org.twins.core.domain.Identifiable;

import java.util.UUID;

@Entity
@Data
@Table(name = "space")
public class SpaceEntity implements Identifiable<UUID> {
    @Id
    @Column(name = "twin_id")
    private UUID twinId;

    @Column(name = "key")
    private String key;

    @Column(name = "permission_schema_id")
    private UUID permissionSchemaId;

    @Column(name = "twinflow_schema_id")
    private UUID twinflowSchemaId;

    @Column(name = "twin_class_schema_id")
    private UUID twinClassSchemaId;

    // the single space alias register: every twin inside the space takes the next number (S aliases).
    // Maintained by native SQL (TwinAliasCounterDao.reserveSpaceNumbers): read-only here, so a stale value
    // in the persistence context can never overwrite a freshly reserved block on flush
    @Column(name = "alias_counter", insertable = false, updatable = false)
    private Integer aliasCounter;

    @Column(name = "business_account_alias_counter")
    private Integer businessAccountAliasCounter;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false, nullable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinEntity twinSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinEntity twin;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "permission_schema_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private PermissionSchemaEntity permissionSchemaSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private PermissionSchemaEntity permissionSchema;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twinflow_schema_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinflowSchemaEntity twinflowSchemaSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinflowSchemaEntity twinflowSchema;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_class_schema_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassSchemaEntity twinClassSchemaSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassSchemaEntity twinClassSchema;

    /**
     * The id of a space is the id of its twin: this is what lets the register row take part in
     * {@code TwinChangesCollector} like every other {@link Identifiable} entity.
     */
    @Override
    public UUID getId() {
        return twinId;
    }

    @Override
    public SpaceEntity setId(UUID id) {
        this.twinId = id;
        return this;
    }
}
