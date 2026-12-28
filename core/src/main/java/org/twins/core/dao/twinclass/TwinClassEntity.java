package org.twins.core.dao.twinclass;

import io.hypersistence.utils.hibernate.type.basic.PostgreSQLHStoreType;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.common.util.LTreeUtils;
import org.cambium.featurer.dao.FeaturerEntity;
import org.hibernate.annotations.Type;
import org.twins.core.dao.LtreeUserType;
import org.twins.core.dao.action.TwinActionPermissionEntity;
import org.twins.core.dao.action.TwinClassFieldPermissionEntity;
import org.twins.core.dao.attachment.TwinAttachmentActionAlienPermissionEntity;
import org.twins.core.dao.attachment.TwinAttachmentRestrictionEntity;
import org.twins.core.dao.comment.TwinCommentActionAlienPermissionEntity;
import org.twins.core.dao.comment.TwinCommentActionSelfEntity;
import org.twins.core.dao.datalist.DataListEntity;
import org.twins.core.dao.face.FaceEntity;
import org.twins.core.dao.i18n.I18nTranslationEntity;
import org.twins.core.dao.link.LinkEntity;
import org.twins.core.dao.permission.PermissionEntity;
import org.twins.core.dao.recompute.TwinRecomputeOnActionEntity;
import org.twins.core.dao.resource.ResourceEntity;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.dao.twinflow.TwinflowEntity;
import org.twins.core.dao.twinflow.TwinflowTransitionEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.dao.validator.*;
import org.twins.core.dao.worklog.WorklogActionAlienPermissionEntity;
import org.twins.core.dao.worklog.WorklogActionSelfEntity;
import org.twins.core.domain.Identifiable;
import org.twins.core.enums.action.TwinAction;
import org.twins.core.enums.action.TwinClassFieldAction;
import org.twins.core.enums.attachment.TwinAttachmentAction;
import org.twins.core.enums.comment.TwinCommentAction;
import org.twins.core.enums.twinclass.OwnerType;
import org.twins.core.enums.worklog.WorklogAction;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorage;

import java.sql.Timestamp;
import java.util.*;
import java.util.stream.Collectors;

@Entity
@Data
@Accessors(chain = true)
@Table(name = "twin_class")
@FieldNameConstants
public class TwinClassEntity implements EasyLoggable, Identifiable<UUID> {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        if (id == null) {
            this.id = UUID.nameUUIDFromBytes((key + domainId).getBytes());
        }
    }

    @Column(name = "domain_id")
    private UUID domainId;

    @Column(name = "key")
    private String key;

    @Column(name = "twin_class_freeze_id")
    private UUID twinClassFreezeId;

    @Column(name = "permission_schema_space")
    private Boolean permissionSchemaSpace;

    @Column(name = "twinflow_schema_space")
    private Boolean twinflowSchemaSpace;

    @Column(name = "twin_class_schema_space")
    private Boolean twinClassSchemaSpace;

    @Column(name = "alias_space")
    private Boolean aliasSpace;

    @Column(name = "view_permission_id")
    private UUID viewPermissionId;

    @Column(name = "create_permission_id")
    private UUID createPermissionId;

    @Column(name = "abstract")
    private Boolean abstractt;

    @Column(name = "name_i18n_id")
    private UUID nameI18NId;

    @Column(name = "description_i18n_id")
    private UUID descriptionI18NId;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "created_at")
    private Timestamp createdAt;

    @Column(name = "icon_light_resource_id")
    private UUID iconLightResourceId;

    @Column(name = "icon_dark_resource_id")
    private UUID iconDarkResourceId;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "icon_light_resource_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private ResourceEntity iconLightResourceSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "icon_dark_resource_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private ResourceEntity iconDarkResourceSpecOnly;

    @Column(name = "head_twin_class_id")
    private UUID headTwinClassId;

    @Column(name = "segment")
    private Boolean segment;

    @Column(name = "has_segments")
    private Boolean hasSegment;

    @Column(name = "extends_twin_class_id")
    private UUID extendsTwinClassId;

    @Column(name = "head_hierarchy_tree", columnDefinition = "ltree")
    @Type(value = LtreeUserType.class)
    private String headHierarchyTree;

    @Column(name = "extends_hierarchy_tree", columnDefinition = "ltree")
    @Type(value = LtreeUserType.class)
    private String extendsHierarchyTree;

    @Column(name = "marker_data_list_id")
    private UUID markerDataListId;

    @Column(name = "tag_data_list_id")
    private UUID tagDataListId;

    @Column(name = "flavor_data_list_id")
    private UUID flavorDataListId;

    @Column(name = "twin_class_owner_type_id")
    @Convert(converter = TwinClassOwnerTypeConverter.class)
    private OwnerType ownerType;

    @Column(name = "head_hunter_featurer_id")
    private Integer headHunterFeaturerId;

    @Column(name = "assignee_required")
    private Boolean assigneeRequired;

    @Column(name = "has_dynamic_markers")
    private Boolean hasDynamicMarkers;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "head_hunter_featurer_params", columnDefinition = "hstore")
    private HashMap<String, String> headHunterParams;

    /**
     * AliasGenerator featurer building the main alias of every twin of the class (mandatory, the default is
     * AliasGeneratorDefault). Same shape as headHunterFeaturerId/headHunterParams, no inheritance through extends.
     */
    @Column(name = "alias_generator_featurer_id")
    private Integer aliasGeneratorFeaturerId;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "alias_generator_params", columnDefinition = "hstore")
    private HashMap<String, String> aliasGeneratorParams;

    @Column(name = "page_face_id")
    private UUID pageFaceId;

    @Column(name = "navbar_face_id")
    private UUID navbarFaceId;

    @Column(name = "inherited_page_face_id", insertable = false, updatable = false)
    private UUID inheritedPageFaceId;

    @Column(name = "inherited_navbar_face_id", insertable = false, updatable = false)
    private UUID inheritedNavbarFaceId;

    @Column(name = "inherited_marker_data_list_id", insertable = false, updatable = false)
    private UUID inheritedMarkerDataListId;

    @Column(name = "inherited_tag_data_list_id", insertable = false, updatable = false)
    private UUID inheritedTagDataListId;

    @Column(name = "inherited_flavor_data_list_id", insertable = false, updatable = false)
    private UUID inheritedFlavorDataListId;

    // Populated by the twin_class_after_update_wrapper trigger: the class a flavor list is inherited
    // from (the nearest flavor-bearing ancestor). Read-only mirror of the DB column, used to tell
    // which descendants are actually affected when an ancestor's flavor list changes.
    @Column(name = "inherited_flavor_data_list_twin_class_id", insertable = false, updatable = false)
    private UUID inheritedFlavorDataListTwinClassId;

    @Column(name = "general_attachment_restriction_id")
    private UUID generalAttachmentRestrictionId;

    @Column(name = "comment_attachment_restriction_id")
    private UUID commentAttachmentRestrictionId;

    @Column(name = "external_id")
    private String externalId;

    @Column(name = "head_hierarchy_counter_direct_children", nullable = false)
    private Integer headHierarchyCounterDirectChildren;

    @Column(name = "extends_hierarchy_counter_direct_children", nullable = false)
    private Integer extendsHierarchyCounterDirectChildren;

    /**
     * Runtime instance count loaded from {@code twin_class_counter_register}. Not a column of {@code twin_class}.
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Integer twinCounter;

    @Type(PostgreSQLHStoreType.class)
    @Column(name = "external_properties", columnDefinition = "hstore")
    private Map<String, String> externalProperties;

    @Type(JsonType.class)
    @Column(name = "external_json", columnDefinition = "jsonb")
    private Map<String, Object> externalJson;

    @Column(name = "unique_name")
    private Boolean uniqueName;

//    @ManyToOne
//    @JoinColumn(name = "domain_id", insertable = false, updatable = false)
//    private DomainEntity domain;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private ResourceEntity iconLightResource;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private ResourceEntity iconDarkResource;

    // Direct join to i18n_translation by raw FK — skips intermediate i18n table.
    // HACK: @Access(PROPERTY) + NOOP getter/setter — FlushVisitor sees null, early return,
    // PersistentBag never instantiated in field → no "Found shared references" on non-unique referencedColumnName.
    // Criteria API still works — association metadata preserved by @OneToMany/@JoinColumn.
    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @Access(AccessType.PROPERTY)
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "i18n_id", referencedColumnName = "name_i18n_id", insertable = false, updatable = false)
    private List<I18nTranslationEntity> nameI18nTranslationsSpecOnly;

    public List<I18nTranslationEntity> getNameI18nTranslationsSpecOnly() {
        return null;
    }

    public void setNameI18nTranslationsSpecOnly(List<I18nTranslationEntity> value) {
        // NOOP — never store PersistentBag, so Hibernate flush visitor sees null
    }

    // Direct join to i18n_translation by raw FK — skips intermediate i18n table
    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @Access(AccessType.PROPERTY)
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "i18n_id", referencedColumnName = "description_i18n_id", insertable = false, updatable = false)
    private List<I18nTranslationEntity> descriptionI18nTranslationsSpecOnly;

    public List<I18nTranslationEntity> getDescriptionI18nTranslationsSpecOnly() {
        return null;
    }

    public void setDescriptionI18nTranslationsSpecOnly(List<I18nTranslationEntity> value) {
        // NOOP — never store PersistentBag, so Hibernate flush visitor sees null
    }

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "head_hunter_featurer_id", insertable = false, updatable = false)
    private FeaturerEntity headHunterFeaturerSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "alias_generator_featurer_id", insertable = false, updatable = false)
    private FeaturerEntity aliasGeneratorFeaturerSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "page_face_id", insertable = false, updatable = false)
    private FaceEntity pageFaceSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "navbar_face_id", insertable = false, updatable = false)
    private FaceEntity navbarFaceSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inherited_page_face_id", insertable = false, updatable = false)
    private FaceEntity inheritedPageFaceSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inherited_navbar_face_id", insertable = false, updatable = false)
    private FaceEntity inheritedNavbarFaceSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inherited_marker_data_list_id", insertable = false, updatable = false)
    private DataListEntity inheritedMarkerDataListSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inherited_tag_data_list_id", insertable = false, updatable = false)
    private DataListEntity inheritedTagDataListSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inherited_flavor_data_list_id", insertable = false, updatable = false)
    private DataListEntity inheritedFlavorDataListSpecOnly;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_class_freeze_id", insertable = false, updatable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassFreezeEntity twinClassFreeze;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "head_twin_class_id", insertable = false, updatable = false)
    private TwinClassEntity headTwinClassSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "extends_twin_class_id", insertable = false, updatable = false)
    private TwinClassEntity extendsTwinClassSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "marker_data_list_id", insertable = false, updatable = false)
    private DataListEntity markerDataListSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tag_data_list_id", insertable = false, updatable = false)
    private DataListEntity tagDataListSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flavor_data_list_id", insertable = false, updatable = false)
    private DataListEntity flavorDataListSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "view_permission_id", insertable = false, updatable = false)
    private PermissionEntity viewPermissionSpecOnly;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id", insertable = false, updatable = false, nullable = false)
    private UserEntity createdByUserSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Set<UUID> extendedClassIdSet;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Set<UUID> extendedClassIdSetExcludeCurrent;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Set<UUID> headHierarchyClassIdSet;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinClassEntity, UUID> headHierarchyChildClassKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinClassEntity, UUID> extendsHierarchyChildClassKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinflowEntity, UUID> twinflowKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinClassFieldEntity, UUID> twinClassFieldKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Set<TwinFieldStorage> fieldStorageSet;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinStatusEntity, UUID> twinStatusKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<LinkEntity, UUID> linksKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<LinkEntity, UUID> linksForwardKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<LinkEntity, UUID> linksBackwardKit;

    public void invalidateLinksKit() {
        linksKit = null;
        linksForwardKit = null;
        linksBackwardKit = null;
    }

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinActionPermissionEntity, TwinAction> actionsProtectedByPermission;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<TwinActionValidatorRuleEntity, UUID, TwinAction> actionsProtectedByValidatorRules;

    /**
     * TWINS-992: class-scoped edit permissions ({@code twin_class_field_permission}) resolved along the
     * extends chain — nearest class with a row wins; GLOBAL_ANCESTOR rows are the global default. Key =
     * twinClassFieldId. A row with null editPermissionId = explicitly no permission gate (a child class
     * relaxes an ancestor restriction). Null kit = not loaded yet; empty kit = loaded, nothing configured.
     * Deterministic class config — safe to (re)load on cache-shared class instances, same as
     * {@link #actionsProtectedByPermission}.
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<UUID, TwinClassFieldPermissionEntity> fieldEditPermissionKit;

    /**
     * TWINS-992: class-scoped {@code twin_class_field_action_validation_rule} rules resolved along the
     * extends chain — nearest class with rules for the field wins, take all of them; GLOBAL_ANCESTOR rows
     * are the global default. Key = twinClassFieldId → rules grouped by action. Null = not loaded yet.
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<UUID, KitGrouped<TwinClassFieldActionValidatorRuleEntity, UUID, TwinClassFieldAction>> fieldActionValidatorRules;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinCommentActionAlienPermissionEntity, TwinCommentAction> commentAlienActionsProtectedByPermission;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<TwinCommentActionAlienValidatorRuleEntity, UUID, TwinCommentAction> commentAlienActionsProtectedByValidatorRules;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinCommentActionSelfEntity, TwinCommentAction> commentSelfActionsRestriction;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<WorklogActionAlienPermissionEntity, WorklogAction> worklogAlienActionsProtectedByPermission;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<WorklogActionAlienValidatorRuleEntity, UUID, WorklogAction> worklogAlienActionsProtectedByValidatorRules;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<WorklogActionSelfEntity, WorklogAction> worklogSelfActionsRestriction;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinAttachmentActionAlienPermissionEntity, TwinAttachmentAction> attachmentAlienActionsProtectedByPermission;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<TwinAttachmentActionAlienValidatorRuleEntity, UUID, TwinAttachmentAction> attachmentAlienActionsProtectedByValidatorRules;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<TwinAttachmentActionSelfValidatorRuleEntity, UUID, TwinAttachmentAction> attachmentSelfActionsRestriction;

    /**
     * OnAction recompute rules (TWINS-893 new {@code twin_recompute_on_action} table) where this twin class
     * is the publisher, grouped by TwinAction. Loaded via {@code TwinClassService.loadRecomputeOnActionV2(...)};
     * null until loaded.
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<TwinRecomputeOnActionEntity, UUID, TwinAction> recomputeOnAction;

    //TODO m.b. move to Twinflow entity? services logic
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinflowTransitionEntity, UUID> transitionsKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private PermissionEntity viewPermission;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private PermissionEntity createPermission;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassEntity headTwinClass;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinClassEntity extendsTwinClass;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private DataListEntity markerDataList;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private DataListEntity tagDataList;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private DataListEntity flavorDataList;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceEntity pageFace;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FaceEntity navbarFace;


    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinAttachmentRestrictionEntity generalAttachmentRestriction;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinClassEntity, UUID> segmentTwinsClassKit;


    public Set<UUID> getExtendedClassIdSet() {
        if (null == extendedClassIdSet && null != getExtendsHierarchyTree()) {
            extendedClassIdSet = LTreeUtils.toUuidsSortedSet(extendsHierarchyTree, true);
        }
        return extendedClassIdSet;
    }

    public Set<UUID> getExtendedClassIdSetExcludeCurrent() {
        if (extendedClassIdSetExcludeCurrent != null)
            return extendedClassIdSetExcludeCurrent;
        if (extendsTwinClassId == null) {
            return Collections.emptySet();
        }
        extendedClassIdSetExcludeCurrent = getExtendedClassIdSet().stream().filter(t -> !id.equals(t)).collect(Collectors.toSet());
        return extendedClassIdSetExcludeCurrent;
    }

    public Set<UUID> getHeadHierarchyClassIdSet() {
        if (null == headHierarchyClassIdSet && null != getHeadHierarchyTree()) {
            headHierarchyClassIdSet = LTreeUtils.toUuidsSortedSet(headHierarchyTree, true);
        }
        return headHierarchyClassIdSet;
    }

    public String easyLog(Level level) {
        return switch (level) {
            case SHORT -> "twinClass[" + key + "]";
            default -> "twinClass[id:" + id + ", key:" + key + "]";
        };

    }

    public boolean isSpace() {
        return permissionSchemaSpace || twinflowSchemaSpace || twinClassSchemaSpace || aliasSpace;
    }


}
