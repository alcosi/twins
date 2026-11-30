package org.twins.core.dao.twin;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.kit.Kit;
import org.twins.core.dao.validator.ContainsTwinValidatorSet;
import org.twins.core.dao.validator.TwinValidatorEntity;
import org.twins.core.dao.validator.TwinValidatorSetEntity;
import org.twins.core.domain.Identifiable;

import java.util.UUID;

@Data
@Entity
@Accessors(chain = true)
@Table(name = "twin_pointer_validator_rule")
@FieldNameConstants
public class TwinPointerValidatorRuleEntity implements ContainsTwinValidatorSet, Identifiable<UUID> {
    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "twin_pointer_id")
    private UUID twinPointerId;

    @Column(name = "twin_validator_set_id")
    private UUID twinValidatorSetId;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_pointer_id", insertable = false, updatable = false)
    private TwinPointerEntity twinPointerSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_validator_set_id", insertable = false, updatable = false)
    private TwinValidatorSetEntity twinValidatorSetSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinPointerEntity twinPointer;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinValidatorSetEntity twinValidatorSet;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinValidatorEntity, UUID> twinValidatorKit;

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "twinPointerValidatorRule[" + id + "]";
            default:
                return "twinPointerValidatorRule[id:" + id + ", twinPointerId:" + twinPointerId + "]";
        }
    }
}
