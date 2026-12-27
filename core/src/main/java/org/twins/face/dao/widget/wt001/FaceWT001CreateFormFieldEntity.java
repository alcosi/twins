package org.twins.face.dao.widget.wt001;

import io.hypersistence.utils.hibernate.type.basic.PostgreSQLHStoreType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.hibernate.annotations.Type;
import org.twins.core.dao.context.ContextEntity;
import org.twins.core.dao.face.FaceMultiVariantEntity;
import org.twins.core.dao.twin.TwinPointerValidatorRuleEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

import java.util.HashMap;
import java.util.UUID;

/**
 * One row = settings of one twin class field inside a WT001 create form ({@code face_wt001_create_form}).
 * The preset value is a {@code FieldInitializer} featurer (the same columns as on {@code twin_class_field});
 * {@code forceRequired} can only make a class-optional field required for this form; {@link #mode} defines
 * how the field takes part in the form (see {@link FaceWT001CreateFormFieldMode}).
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

    /**
     * Abstract reference (no FK on purpose) to a pre-configured search narrowing the dropdown options
     * of the field (a link field the user picks a value for, the head field {@code base_head} among
     * them); the referenced config type (twin_search / user_search / data_list_option_search) is
     * resolved by the FE from the field type. Null for scalar fields.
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
     * The chain create form bound to the field ({@code face_wt001_create_form}): the form opened from this
     * field (the "+ create" affordance) — the twin created through it is sent as the value of exactly this
     * field. A chain, not a tree: the chain continues through a field of the chain form itself. Null => the
     * field opens no form. The bound form must belong to the same widget as the form of the field (a DB rule).
     */
    @Column(name = "chain_face_wt001_create_form_id")
    private UUID chainFaceWT001CreateFormId;

    /**
     * The filter form bound to the field ({@code face_wt001_filter_form}): the panel that narrows the
     * dropdown options of the field — a field the user picks a twin for, the head field {@code base_head}
     * among them. Null => the field has no filter form. The bound form must belong to the same widget as
     * the form of the field (a DB rule). A filter form bound here is not a top-level filter panel of the
     * widget: it is served nested into the field only.
     */
    @Column(name = "chain_face_wt001_filter_form_id")
    private UUID chainFaceWT001FilterFormId;

    // NOT NULL: every row names its FieldInitializer featurer; a row without a preset names the null initializer (5301)
    @Column(name = "field_initializer_featurer_id")
    private Integer fieldInitializerFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "field_initializer_params", columnDefinition = "hstore")
    private HashMap<String, String> fieldInitializerParams;

    /**
     * Twin pointer the field initializer's root twin is resolved from — against the twin of the request
     * (the face context), null in flows without one. Passed to the initializer as the root twin
     * ({@code FieldInitializer.tryToInitializeValue(twin, rootTwin, ...)}); the {@code FieldInitializerRootTwin}
     * initializer returns it as the value — the {@code base_head} field row of a create form is built this
     * way (the resolved twin becomes the head of the created twin). Null when the initializer needs no
     * root twin.
     */
    @Column(name = "field_initializer_root_twin_pointer_id")
    private UUID fieldInitializerRootTwinPointerId;

    @Column(name = "force_required")
    private Boolean forceRequired;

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

    @Enumerated(EnumType.STRING)
    @Column(name = "mode")
    private FaceWT001CreateFormFieldMode mode;

    @Column(name = "active", nullable = false)
    private Boolean active;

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

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chain_face_wt001_create_form_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001CreateFormEntity chainFaceWT001CreateFormSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chain_face_wt001_filter_form_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterFormEntity chainFaceWT001FilterFormSpecOnly;

    // the filter form bound to the field: the panel narrowing the dropdown options of the field
    // (chain_face_wt001_filter_form_id). A STRUCTURAL link, like chainCreateForm - no variant filtering
    // here (the entity can be cached, it carries no request-dependent data): the form service checks the
    // twin context when it assembles the create form configs (filterVariant). Linked from the filter forms
    // kit of the widget by FaceWT001CreateFormService.collectChainFilterForms (together with loadFields);
    // null when the field has no filter form bound or the bound form is not among the active filter forms
    // of the widget
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterFormEntity chainFilterForm;

    // the chain create form opened from this field (the "+ create" affordance, chain_face_wt001_create_form_id):
    // the twin created through it is sent as the value of exactly this field (a chain, not a tree: the chain
    // continues through a field of the chain form itself). A STRUCTURAL link, like chainFilterForm - no variant
    // filtering here (the entity can be cached, it carries no request-dependent data): the form service checks
    // the twin context when it assembles the create form configs (filterVariant). Linked from the create forms
    // kit of the widget by FaceWT001CreateFormService.collectChainCreateForms (together with loadFields); null
    // when the field has no chain form bound or the bound form is not among the active create forms of the widget
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001CreateFormEntity chainCreateForm;

    @Override
    public String easyLog(EasyLoggable.Level level) {
        return "faceWT001CreateFormField[" + id + "]";
    }
}
