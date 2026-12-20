package org.twins.face.dao.widget.wt001;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.twins.core.dao.face.FaceMultiVariantEntity;
import org.twins.core.dao.twin.TwinPointerValidatorRuleEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;

import java.util.UUID;

@Getter
@Setter
@Accessors(chain = true)
@FieldNameConstants
@Entity
@Table(name = "face_wt001_filter")
public class FaceWT001FilterEntity implements FaceMultiVariantEntity {
    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "face_wt001_id")
    private UUID faceWT001Id;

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
     * Parent filter: a nested (child) filter narrows the dropdown options of its parent filter
     * (e.g. a "project" filter's project list narrowed by a child filter on the project class).
     * A cascade is a chain, not a tree - at most one child per parent (unique constraint on
     * this column). Only correct when the parent filter's twinClassField points to a twin via
     * a link (validated in {@link org.twins.face.service.widget.FaceWT001FilterService#validateEntity});
     * the same-widget guarantee and cycle rejection are enforced by the DB
     * (V1.4.xxx.977.01).
     */
    @Column(name = "parent_face_wt001_filter_id")
    private UUID parentFaceFilterId;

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

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_face_wt001_filter_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterEntity parentFaceFilterSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassFieldEntity twinClassField;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001Entity faceWT001;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterEntity parentFaceFilter;

    /**
     * The nested (chain) filter narrowing this filter's dropdown options. Chain, not tree: at
     * most one nested filter per filter; loaded (with the whole chain) by
     * {@link org.twins.face.service.widget.FaceWT001FilterService#loadFilters}.
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceWT001FilterEntity chainFilter;

    @Override
    public String easyLog(Level level) {
        return "faceWT001Filter[" + id + "]";
    }
}
