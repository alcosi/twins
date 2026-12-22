package org.twins.face.dao.page.pg002;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.kit.Kit;
import org.twins.core.dao.face.FaceCounterBadgeOwner;
import org.twins.core.dao.face.FaceMultiVariantEntity;
import org.twins.core.dao.resource.ResourceEntity;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dao.twin.TwinPointerValidatorRuleEntity;

import java.util.UUID;

@Getter
@Setter
@Accessors(chain = true)
@FieldNameConstants
@Entity
@Table(name = "face_pg002_tab")
public class FacePG002TabEntity implements FaceMultiVariantEntity, FaceCounterBadgeOwner {
    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "face_pg002_id")
    private UUID facePG002Id;

    @Column(name = "twin_pointer_validator_rule_id")
    private UUID twinPointerValidatorRuleId;

    @Column(name = "title_i18n_id")
    private UUID titleI18nId;

    @Column(name = "style_classes")
    private String styleClasses;

    @Column(name = "active", nullable = false)
    private Boolean active;

    @Column(name = "icon_resource_id")
    private UUID iconResourceId;

    @Column(name = "counter_twin_search_id")
    private UUID counterTwinSearchId;

    @Column(name = "counter_aggregate")
    private Boolean counterAggregate = true;

    @Column(name = "parent_face_pg002_tab_id")
    private UUID parentFaceTabId;

    @Column(name = "`order`")
    private Integer order;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "face_pg002_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FacePG002Entity facePG002SpecOnly;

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
    @JoinColumn(name = "icon_resource_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private ResourceEntity iconResourceSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "counter_twin_search_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinSearchEntity counterTwinSearchSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_face_pg002_tab_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FacePG002TabEntity parentFaceTabSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private ResourceEntity iconResource;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinSearchEntity counterTwinSearch;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<FacePG002TabWidgetEntity, UUID> widgets;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<FacePG002TabEntity, UUID> children;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FacePG002Entity facePG002;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FacePG002TabEntity parentFaceTab;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Long counter;

    @Override
    public String easyLog(Level level) {
        switch (level) {
            case SHORT:
                return "facePG002Tab[" + facePG002Id + "]";
            default:
                return "facePG002Tab[id:" + facePG002Id + "]";
        }
    }
}
