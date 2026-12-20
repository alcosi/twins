package org.twins.face.dao.widget.wt001;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.cambium.common.kit.Kit;
import org.twins.core.dao.face.FaceMultiVariantEntity;
import org.twins.core.dao.twin.TwinPointerEntity;
import org.twins.core.dao.twin.TwinPointerValidatorRuleEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;

import java.util.Map;
import java.util.UUID;

/**
 * One row = a twin class that can be created from the WT001 table (a "create form"), with the
 * settings of its fields in {@link #fields} ({@code face_wt001_create_form_field}). Multi-variant
 * config: the row is rendered when its validator rule (if any) is valid for the current twin.
 */
@Getter
@Setter
@Accessors(chain = true)
@FieldNameConstants
@Entity
@Table(name = "face_wt001_create_form")
public class FaceWT001CreateFormEntity implements FaceMultiVariantEntity {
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

    // null => the head is not needed
    @Column(name = "head_twin_pointer_id")
    private UUID headTwinPointerId;

    // null => a top-level create form of the widget; otherwise this form is the chain create form opened from the
    // field (the "+ create" affordance on the field): the twin created through it is sent as the value of exactly
    // this field (a chain, not a tree: one form per field, continuing through a field of the chain form itself)
    @Column(name = "chain_face_wt001_create_form_field_id")
    private UUID chainFaceWT001CreateFormFieldId;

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
    @JoinColumn(name = "head_twin_pointer_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinPointerEntity headTwinPointerSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinPointerEntity headTwinPointer;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chain_face_wt001_create_form_field_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001CreateFormFieldEntity chainFaceWT001CreateFormFieldSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001CreateFormFieldEntity chainFaceWT001CreateFormField;

    /**
     * The chain create forms of THIS form's fields, keyed by the form field id - the structural view built by
     * {@link FaceWT001CreateFormService#collectChainCreateForms} from the forms of the widget when the fields
     * load ({@link FaceWT001CreateFormService#loadFields}); the fields take their {@code chainCreateForm}
     * transient from it. NO variant filtering here: the entity can be cached, so it carries no
     * request-dependent data - the twin-context check happens at mapping time. Empty when no field of the form
     * has a chain form bound, null until the fields are loaded.
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<UUID, FaceWT001CreateFormEntity> chainFormByFieldId;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<FaceWT001CreateFormFieldEntity, UUID> fields;

    @Override
    public String easyLog(EasyLoggable.Level level) {
        return "faceWT001CreateForm[" + id + "]";
    }
}
