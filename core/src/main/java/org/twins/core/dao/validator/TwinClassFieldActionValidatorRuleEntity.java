package org.twins.core.dao.validator;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import org.cambium.common.EasyLoggable;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.enums.action.TwinClassFieldAction;

import java.util.UUID;

@Entity
@Data
@Table(name = "twin_class_field_action_validation_rule")
@Accessors(chain = true)
public class TwinClassFieldActionValidatorRuleEntity implements ContainsTwinValidatorSet, EasyLoggable {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    /**
     * The class the rule is configured on. TWINS-992: an inherited field is one row shared by the whole
     * class subtree (base fields are the GLOBAL_ANCESTOR extreme), so a rule needs the class dimension to
     * be per-class configurable. Backfilled with the field's own class; a row on GLOBAL_ANCESTOR is the
     * global default for all classes.
     */
    @Column(name = "twin_class_id")
    private UUID twinClassId;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_class_id", insertable = false, updatable = false, nullable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassEntity twinClassSpecOnly;

    @Column(name = "twin_class_field_id")
    private UUID twinClassFieldId;

    @Column(name = "twin_class_field_action_id")
    @Enumerated(EnumType.STRING)
    private TwinClassFieldAction twinClassFieldAction;

    @Column(name = "`order`")
    @Basic
    private Integer order;

    @Column(name = "active")
    private boolean isActive;

    @Column(name = "twin_validator_set_id")
    private UUID twinValidatorSetId;

    @Transient
    private TwinValidatorSetEntity twinValidatorSet;

    @Transient
    @EqualsAndHashCode.Exclude
    private Kit<TwinValidatorEntity, UUID> twinValidatorKit;

    @Transient
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private TwinClassFieldEntity twinClassField;

    @Transient
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private TwinClassEntity twinClass;

    @Override
    public String easyLog(Level level) {
        return switch (level) {
            case SHORT -> "twinClassFieldActionValidatorRule[" + id + "]";
            case NORMAL -> "twinClassFieldActionValidatorRule[id:" + id + ", twinClassId:" + twinClassId + ", twinClassFieldId:" + twinClassFieldId + "]";
            default ->
                    "twinClassFieldActionValidatorRule[id:" + id + ", twinClassId:" + twinClassId + ", twinClassFieldId:" + twinClassFieldId + ", twinValidatorSetId:" + twinValidatorSetId + "]";
        };
    }
}
