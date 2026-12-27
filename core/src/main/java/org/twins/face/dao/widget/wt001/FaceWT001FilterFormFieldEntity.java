package org.twins.face.dao.widget.wt001;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.twins.core.dao.context.ContextEntity;
import org.twins.core.dao.face.FaceMultiVariantEntity;
import org.twins.core.dao.twin.TwinPointerValidatorRuleEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

import java.util.UUID;

/**
 * One row = one twin class field of a WT001 filter form ({@code face_wt001_filter_form_field}).
 * The chain form that narrows a link field's dropdown is {@link #chainFilterForm}.
 */
@Getter
@Setter
@Accessors(chain = true)
@FieldNameConstants
@Entity
@Table(name = "face_wt001_filter_form_field")
public class FaceWT001FilterFormFieldEntity implements FaceMultiVariantEntity {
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

    /**
     * The configured search context feeding the {@code searchParams} companion of the field's search (the §6
     * convention): its collected values are what the FE re-sends as the params of the dropdown search. Null =
     * no context, the empty params only.
     */
    @Column(name = "search_context_id")
    private UUID searchContextId;

    /**
     * The chain filter form bound to the field ({@code face_wt001_filter_form}): the panel that narrows the
     * dropdown options of the field (a field the user picks a twin for). A chain, not a tree: the chain
     * continues through a field of the chain form itself. Null => the field has no chain form. The bound form
     * must belong to the same widget as the form of the field (a DB rule).
     */
    @Column(name = "chain_face_wt001_filter_form_id")
    private UUID chainFaceWT001FilterFormId;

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

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "search_context_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private ContextEntity searchContextSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private ContextEntity searchContext;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chain_face_wt001_filter_form_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterFormEntity chainFaceWT001FilterFormSpecOnly;

    /**
     * The chain filter form bound to the field (chain_face_wt001_filter_form_id): the panel that narrows this
     * field's dropdown. Structural link, no variant filtering here (the entity can be cached): the form service
     * checks the twin context when it assembles the filter form configs. Linked from the filter forms kit of
     * the widget by {@code FaceWT001FilterFormService.collectChainFilterForms}; null when the field has no chain
     * form bound or the bound form is not among the active filter forms of the widget.
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterFormEntity chainFilterForm;

    @Override
    public String easyLog(Level level) {
        return "faceWT001FilterFormField[" + id + "]";
    }
}
