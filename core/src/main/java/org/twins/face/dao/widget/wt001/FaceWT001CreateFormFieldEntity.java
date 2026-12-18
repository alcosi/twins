package org.twins.face.dao.widget.wt001;

import io.hypersistence.utils.hibernate.type.basic.PostgreSQLHStoreType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.hibernate.annotations.Type;
import org.twins.core.dao.face.FaceMultiVariantEntity;
import org.twins.core.dao.twin.TwinPointerValidatorRuleEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

import java.util.HashMap;
import java.util.UUID;

/**
 * One row = settings of one twin class field inside a WT001 create form ({@code face_wt001_create_form}).
 * The preset value is a {@code FieldInitializer} featurer (the same columns as on {@code twin_class_field});
 * {@code forceRequired} can only make a class-optional field required for this form; {@code editable = false}
 * locks the preset for the user; {@code visible = false} hides the field from the form, its preset is still
 * sent on twin create.
 */
@Getter
@Setter
@Accessors(chain = true)
@FieldNameConstants
@Entity
@Table(name = "face_wt001_create_form_field")
public class FaceWT001CreateFormFieldEntity implements FaceMultiVariantEntity {
    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "face_wt001_create_form_id")
    private UUID faceWT001CreateFormId;

    @Column(name = "twin_pointer_validator_rule_id")
    private UUID twinPointerValidatorRuleId;

    @Column(name = "`order`")
    @Basic
    private Integer order;

    @Column(name = "twin_class_field_id")
    private UUID twinClassFieldId;

    @Column(name = "label_i18n_id")
    private UUID labelI18nId;

    // null => the form field has no preset
    @Column(name = "field_initializer_featurer_id")
    private Integer fieldInitializerFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "field_initializer_params", columnDefinition = "hstore")
    private HashMap<String, String> fieldInitializerParams;

    @Column(name = "force_required")
    private Boolean forceRequired;

    @Column(name = "editable")
    private Boolean editable;

    @Column(name = "visible")
    private Boolean visible;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "face_wt001_create_form_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001CreateFormEntity faceWT001CreateFormSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001CreateFormEntity faceWT001CreateForm;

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

    @Override
    public String easyLog(EasyLoggable.Level level) {
        return "faceWT001CreateFormField[" + id + "]";
    }
}
