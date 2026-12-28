package org.twins.core.dao.action;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.cambium.common.util.UuidUtils;
import org.twins.core.dao.permission.PermissionEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

import java.util.UUID;

/**
 * TWINS-992: class-scoped edit permission for a twin_class_field. Replaces the former
 * {@code twin_class_field.edit_permission_id} column — an inherited field is one row shared by the whole
 * class subtree (base fields are the GLOBAL_ANCESTOR extreme), so a per-class value had no place to live.
 * Resolution walks the extends chain, nearest class with a row wins; a row with NULL editPermissionId is an
 * explicit "no permission gate" (a child class can relax an ancestor restriction).
 * SQL-only configuration for now (no CRUD API) — see ai/plans/TWINS-992-plan.md D3/D5.
 */
@Entity
@Data
@FieldNameConstants
@Table(name = "twin_class_field_permission")
@Accessors(chain = true)
public class TwinClassFieldPermissionEntity implements EasyLoggable {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "twin_class_id")
    private UUID twinClassId;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_class_id", insertable = false, updatable = false, nullable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassEntity twinClassSpecOnly;

    @Transient
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private TwinClassEntity twinClass;

    @Column(name = "twin_class_field_id")
    private UUID twinClassFieldId;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_class_field_id", insertable = false, updatable = false, nullable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassFieldEntity twinClassFieldSpecOnly;

    @Transient
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private TwinClassFieldEntity twinClassField;

    /**
     * NULL = explicitly no permission gate — the row still wins the nearest-class resolution and relaxes
     * whatever an ancestor class configured for the field.
     */
    @Column(name = "edit_permission_id")
    private UUID editPermissionId;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "edit_permission_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private PermissionEntity editPermissionSpecOnly;

    @Transient
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private PermissionEntity editPermission;

    @Override
    public String easyLog(Level level) {
        return switch (level) {
            case SHORT -> "twinClassFieldPermission[" + id + "]";
            case NORMAL -> "twinClassFieldPermission[id:" + id + ", twinClassId:" + twinClassId + ", twinClassFieldId:" + twinClassFieldId + "]";
            default -> "twinClassFieldPermission[id:" + id + ", twinClassId:" + twinClassId
                    + ", twinClassFieldId:" + twinClassFieldId + ", editPermissionId:" + editPermissionId + "]";
        };
    }
}
