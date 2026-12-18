package org.twins.core.dao.space;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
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

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne
    @JoinColumn(name = "twin_id", insertable = false, updatable = false, nullable = false)
    private TwinEntity twin;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne
    @JoinColumn(name = "permission_schema_id", insertable = false, updatable = false)
    private PermissionSchemaEntity permissionSchema;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne
    @JoinColumn(name = "twinflow_schema_id", insertable = false, updatable = false)
    private TwinflowSchemaEntity twinflowSchema;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne
    @JoinColumn(name = "twin_class_schema_id", insertable = false, updatable = false)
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
