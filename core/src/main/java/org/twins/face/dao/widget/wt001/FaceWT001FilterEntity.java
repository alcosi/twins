package org.twins.face.dao.widget.wt001;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.twins.core.dao.face.FaceMultiVariantEntity;
import org.twins.core.dao.twin.TwinPointerValidatorRuleEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

import java.util.UUID;

/**
 * One row = one twin class field of a WT001 filter form ({@code face_wt001_filter_form_field}).
 * The API still exposes the row as a filter field; the chain form that narrows a link field's
 * dropdown is {@link #chainFilterForm}.
 */
@Getter
@Setter
@Accessors(chain = true)
@FieldNameConstants
@Entity
@Table(name = "face_wt001_filter_form_field")
public class FaceWT001FilterEntity implements FaceMultiVariantEntity {
    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "face_wt001_filter_form_id")
    private UUID faceWT001FilterFormId;

    @Column(name = "twin_pointer_validator_rule_id")
    private UUID twinPointerValidatorRuleId;

    @Column(name = "twin_class_field_id")
    private UUID twinClassFieldId;

    @Column(name = "`order`")
    @Basic
    private Integer order;

    @Column(name = "label_i18n_id")
    private UUID labelI18nId;

    /**
     * Abstract reference (no FK on purpose) to a pre-configured search narrowing the filter's
     * dropdown options; the referenced config type (twin_search / user_search / data_list_option_search)
     * is resolved by the FE from the field type. Null for scalar fields.
     */
    @Column(name = "search_id")
    private UUID searchId;

    @Column(name = "active", nullable = false)
    private Boolean active;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "face_wt001_filter_form_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterFormEntity faceWT001FilterFormSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterFormEntity faceWT001FilterForm;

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

    /**
     * The chain filter form that narrows this field's dropdown. Structural link, no variant
     * filtering here (the entity can be cached): the form mapper checks the twin context at
     * mapping time. Linked by {@code FaceWT001FilterFormService.collectChainFilterForms}.
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterFormEntity chainFilterForm;

    @Override
    public String easyLog(Level level) {
        return "faceWT001Filter[" + id + "]";
    }
}
