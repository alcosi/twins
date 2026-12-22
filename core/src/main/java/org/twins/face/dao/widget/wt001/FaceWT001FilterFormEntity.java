package org.twins.face.dao.widget.wt001;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.cambium.common.kit.Kit;
import org.twins.core.dao.face.FaceMultiVariantEntity;
import org.twins.core.dao.twin.TwinPointerValidatorRuleEntity;

import java.util.UUID;

/**
 * One row = a filter panel of a WT001 widget ({@code face_wt001_filter_form}), with the settings of
 * its fields in {@link #fields} ({@code face_wt001_filter_form_field}). A true {@link #root} is a
 * top-level panel of the widget; otherwise the form is reached only as the chain filter form of a
 * field. Multi-variant config: the row is rendered when its validator rule (if any) is valid for the
 * current twin.
 */
@Getter
@Setter
@Accessors(chain = true)
@FieldNameConstants
@Entity
@Table(name = "face_wt001_filter_form")
public class FaceWT001FilterFormEntity implements FaceMultiVariantEntity {
    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "face_wt001_id")
    private UUID faceWT001Id;

    @Column(name = "twin_pointer_validator_rule_id")
    private UUID twinPointerValidatorRuleId;

    @Column(name = "`order`")
    @Basic
    private Integer order;

    @Column(name = "label_i18n_id")
    private UUID labelI18nId;

    // true => the form is listed among the top-level filter forms of the widget (rootFilterForms); false => the
    // form is reached only as the chain filter form of a field. Independent of the chain binding: one form can
    // be a root and the chain form of several fields at the same time
    @Column(name = "root", nullable = false)
    private Boolean root;

    @Column(name = "active", nullable = false)
    private Boolean active;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "face_wt001_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001Entity faceWT001SpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001Entity faceWT001;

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

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<FaceWT001FilterFormFieldEntity, UUID> fields;

    @Override
    public String easyLog(EasyLoggable.Level level) {
        return "faceWT001FilterForm[" + id + "]";
    }
}
