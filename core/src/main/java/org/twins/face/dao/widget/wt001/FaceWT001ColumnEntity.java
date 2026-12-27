package org.twins.face.dao.widget.wt001;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.twins.core.dao.face.FaceMultiVariantEntity;
import org.twins.core.dao.twin.TwinPointerValidatorRuleEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.face.enums.widget.FaceWT001ColumnVisibility;

import java.util.UUID;

@Getter
@Setter
@Accessors(chain = true)
@FieldNameConstants
@Entity
@Table(name = "face_wt001_column")
public class FaceWT001ColumnEntity implements FaceMultiVariantEntity {
    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "face_wt001_id")
    private UUID faceWT001Id;

    @Column(name = "twin_pointer_validator_rule_id")
    private UUID twinPointerValidatorRuleId;

    @Column(name = "twin_class_field_id")
    private UUID twinClassFieldId;

    /**
     * How the client renders this field's value inside the widget — a client-owned vocabulary interpreted per
     * field type. The server stores and serves it as is; null = the default rendering for the field type.
     */
    @Column(name = "display_mode")
    private String displayMode;

    @Column(name = "`order`")
    @Basic
    private Integer order;

    @Column(name = "label_i18n_id")
    private UUID labelI18nId;

    @Column(name = "visibility", nullable = false)
    @Enumerated(EnumType.STRING)
    private FaceWT001ColumnVisibility visibility;

    @Column(name = "active", nullable = false)
    private Boolean active;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "face_wt001_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001Entity faceWT001SpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_pointer_validator_rule_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinPointerValidatorRuleEntity twinPointerValidatorRuleSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinPointerValidatorRuleEntity twinPointerValidatorRule;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_class_field_id", nullable = false, insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassFieldEntity twinClassFieldSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassFieldEntity twinClassField;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001Entity faceWT001;

    @Override
    public String easyLog(Level level) {
        return "faceWT001Column[" + id + "]";
    }
}
