package org.twins.face.dao.widget.wt001;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.cambium.common.kit.Kit;
import org.twins.core.dao.face.FaceMultiVariantEntity;
import org.twins.core.dao.twin.TwinPointerValidatorRuleEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;

import java.util.Map;
import java.util.UUID;

/**
 * One row = a filter panel of a WT001 widget ({@code face_wt001_filter_form}), with the settings of
 * its fields in {@link #fields} ({@code face_wt001_filter_form_field}). A null
 * {@link #chainFaceWT001FilterFormFieldId} is a top-level panel; otherwise this form narrows the
 * dropdown of that field. Multi-variant config: the row is rendered when its validator rule (if any)
 * is valid for the current twin.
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

    @Column(name = "twin_class_id")
    private UUID twinClassId;

    // null => a top-level filter form of the widget; otherwise this form narrows the dropdown of the field
    // (a chain, not a tree: one form per field, continuing through a field of the chain form itself)
    @Column(name = "chain_face_wt001_filter_form_field_id")
    private UUID chainFaceWT001FilterFormFieldId;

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

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_class_id", nullable = false, insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassEntity twinClassSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassEntity twinClass;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chain_face_wt001_filter_form_field_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterFormFieldEntity chainFaceWT001FilterFormFieldSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterFormFieldEntity chainFaceWT001FilterFormField;

    /**
     * The chain filter forms of THIS form's fields, keyed by the form field id. Built by
     * {@link org.twins.face.service.widget.FaceWT001FilterFormService#collectChainFilterForms}
     * when the fields load. No variant filtering here: the entity can be cached. Empty when no
     * field of the form has a chain form bound, null until the fields are loaded.
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<UUID, FaceWT001FilterFormEntity> chainFormByFieldId;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<FaceWT001FilterFormFieldEntity, UUID> fields;

    @Override
    public String easyLog(EasyLoggable.Level level) {
        return "faceWT001FilterForm[" + id + "]";
    }
}
