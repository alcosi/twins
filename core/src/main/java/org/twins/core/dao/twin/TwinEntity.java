package org.twins.core.dao.twin;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;
import org.cambium.common.EasyLoggable;
import org.cambium.common.ValidationResult;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.common.util.LTreeUtils;
import org.cambium.common.util.UuidUtils;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.Type;
import org.hibernate.generator.EventType;
import org.twins.core.dao.LtreeUserType;
import org.twins.core.dao.ResettableTransientState;
import org.twins.core.dao.action.ActionRestrictionReasonEntity;
import org.twins.core.dao.attachment.TwinAttachmentEntity;
import org.twins.core.dao.businessaccount.BusinessAccountUserEntity;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.domain.DomainBusinessAccountEntity;
import org.twins.core.dao.domain.DomainUserEntity;
import org.twins.core.dao.face.FaceEntity;
import org.twins.core.dao.permission.PermissionEntity;
import org.twins.core.dao.permission.PermissionSchemaEntity;
import org.twins.core.dao.resource.ResourceEntity;
import org.twins.core.dao.space.SpaceEntity;
import org.twins.core.dao.space.SpaceRoleUserEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinflow.TwinflowEntity;
import org.twins.core.dao.twinflow.TwinflowTransitionEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.Identifiable;
import org.twins.core.domain.TwinAttachmentsCount;
import org.twins.core.domain.field.rule.FieldRulesApplyResult;
import org.twins.core.enums.action.TwinAction;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.status.StatusType;
import org.twins.core.enums.twin.LoadState;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.service.twinlink.TwinLinkService;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.*;
import java.util.function.Function;

/**
 * JPA entity for a Twin.
 *
 * <p><b>Caching is forbidden.</b> Do NOT cache instances of this class beyond a single
 * HTTP request / transaction boundary. Concretely: never apply {@code @Cacheable},
 * never store instances in static fields, singleton beans, or long-lived collections,
 * and never pass them across {@code @Async} boundaries without copying.
 *
 * <p>Reason: this entity carries request-scoped {@code @Transient} permission state —
 * {@link #twinFieldEditability} and {@link #twinFieldViewability} — populated by
 * {@code TwinService.loadFieldEditability / loadFieldViewability}. These maps hold
 * the per-user, per-field access decision for the current {@code ApiUser}. If an
 * instance leaks to another user (via shared cache, async pool, or any cross-request
 * reuse), that user inherits the original user's permission decisions — a horizontal
 * privilege escalation.
 *
 * <p>Hibernate L1 (persistence context) is transaction-scoped and therefore safe; the
 * risk appears only when application code explicitly caches the entity, returns it
 * from a {@code @RequestScope}/{@code @SessionScope} bean, or hands it to an executor
 * that does not propagate {@code AuthService}'s {@code ThreadLocal ApiUser}.
 *
 * <p>{@link #resetTransientState()} exists for the future case where explicit cleanup
 * is required, but currently has no callers — assume it is not invoked.
 */
@Entity
@Accessors(chain = true)
@Data
@Table(name = "twin")
@FieldNameConstants
@DynamicUpdate
public class TwinEntity implements Cloneable, EasyLoggable, ResettableTransientState, Identifiable<UUID> {
    @Id
    private UUID id;

    @PrePersist
    protected void onCreate() {
        id = UuidUtils.ifNullGenerate(id);
    }

    @Column(name = "twin_class_id")
    private UUID twinClassId;

    @Column(name = "head_twin_id")
    private UUID headTwinId;

    // user defined order key within siblings of the same head (lexicographic, byte-order sortable);
    // null = not manually ordered (sorts after ordered siblings)
    @Column(name = "sort_order")
    private String sortOrder;

    @Column(name = "hierarchy_tree", columnDefinition = "ltree")
    @Type(value = LtreeUserType.class)
    private String hierarchyTree;

    @Column(name = "external_id")
    private String externalId;

    /**
     * The alias produced by the twin class alias generator featurer. Set once before the INSERT at creation
     * (the generator is not re-run on class change yet). The same value is stored in twin_alias: either as the
     * system alias it is copied from (D/C/B/S/K/T) or as an extra row of type M.
     */
    @Column(name = "main_alias")
    private String mainAlias;

    @Column(name = "owner_business_account_id")
    private UUID ownerBusinessAccountId;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    @Column(name = "view_permission_id")
    private UUID viewPermissionId;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "view_permission_id", insertable = false, updatable = false)
    private PermissionEntity viewPermission;

    @Column(name = "view_permission_custom")
    private Boolean viewPermissionCustom = false;

    //materialized
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "permission_schema_id", updatable = false, insertable = false)
    private UUID permissionSchemaId;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "permission_schema_id", insertable = false, updatable = false)
    private PermissionSchemaEntity permissionSchemaSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private PermissionSchemaEntity permissionSchema;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "permission_schema_space_id")
    private UUID permissionSchemaSpaceId;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "twinflow_schema_space_id")
    private UUID twinflowSchemaSpaceId;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "twin_class_schema_space_id")
    private UUID twinClassSchemaSpaceId;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "alias_space_id")
    private UUID aliasSpaceId;

    // the space register row (table space) of alias_space_id, loaded on demand: TwinService.loadAliasSpace
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private SpaceEntity aliasSpace;

    @Column(name = "twin_status_id")
    private UUID twinStatusId;

    @Column(name = "flavor_data_list_option_id")
    private UUID flavorDataListOptionId;

    @Deprecated //for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flavor_data_list_option_id", insertable = false, updatable = false)
    private DataListOptionEntity flavorDataListOptionSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private DataListOptionEntity flavorDataListOption;

    @Column(name = "icon_resource_id")
    private UUID iconResourceId;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "icon_resource_id", insertable = false, updatable = false)
    private ResourceEntity iconResourceSpecOnly;

    // resolved display icon (own, or the twin class fallback), loaded on demand: TwinService.loadIconResource
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private ResourceEntity iconResource;

    @Column(name = "name")
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "assigner_user_id")
    private UUID assignerUserId;

    @Column(name = "created_at")
    private Timestamp createdAt;

    @Column(name = "page_face_id")
    private UUID pageFaceId;

    @Column(name = "navbar_face_id")
    private UUID navbarFaceId;

    @Column(name = "head_hierarchy_counter_direct_children", insertable = false, updatable = false)
    private Integer headHierarchyCounterDirectChildren;

    /** Trigger-maintained total of minutes logged on this twin (see worklog table). Read-only for the app. */
    @Column(name = "worklog_total", insertable = false, updatable = false)
    private Long worklogTotal;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "twin_class_id", referencedColumnName = "id", insertable = false, updatable = false, nullable = false)
    private TwinClassEntity twinClass;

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
    private boolean createElseUpdate = false;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private LoadState markersLoadState = LoadState.NOT_LOADED; // needed for load markers

//    @ManyToOne(fetch = FetchType.EAGER)
//    @JoinColumn(name = "head_twin_id", referencedColumnName = "id", insertable = false, updatable = false, nullable = true)
//    private TwinEntity headTwin;

//    @ManyToOne
//    @JoinColumn(name = "owner_business_account_id", insertable = false, updatable = false)
//    private BusinessAccountEntity ownerBusinessAccount;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne
    @JoinColumn(name = "twin_status_id", insertable = false, updatable = false, nullable = false)
    private TwinStatusEntity twinStatus;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id", insertable = false, updatable = false, nullable = false)
    private UserEntity createdByUserSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private UserEntity createdByUser;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigner_user_id", insertable = false, updatable = false)
    private UserEntity assignerUserSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private UserEntity assignerUser;

    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne
    @JoinColumn(name = "owner_user_id", insertable = false, updatable = false)
    private UserEntity ownerUser;


    //needed for specification
//    @Deprecated
//    @OneToMany(fetch = FetchType.LAZY)
//    @JoinColumn(name = "id", referencedColumnName = "head_twin_id", insertable = false, updatable = false)
//    @EqualsAndHashCode.Exclude
//    private Collection<TwinEntity> childrenTwins;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "permission_schema_space_id", insertable = false, updatable = false)
    private TwinEntity permissionSchemaSpaceSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<TwinTagEntity> tagsSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<TwinMarkerEntity> markersSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "src_twin_id", insertable = false, updatable = false)
    private Collection<TwinLinkEntity> linksBySrcTwinIdSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "dst_twin_id", insertable = false, updatable = false)
    private Collection<TwinLinkEntity> linksByDstTwinIdSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<TwinFieldSimpleEntity> fieldsSimpleSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<SpaceRoleUserEntity> spaceRoleUsersSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<TwinFieldBooleanEntity> fieldsBooleanSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<TwinFieldTimestampEntity> fieldsTimestampSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<TwinFieldDataListEntity> fieldsListSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<TwinFieldUserEntity> fieldsUserSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<TwinFieldTwinClassEntity> fieldsTwinClassListSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<TwinFieldDecimalEntity> fieldsDecimalSpecOnly;

    @Deprecated // for specification only
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<TwinTouchEntity> touchesSpecOnly;

    @Deprecated // for specification only (search by last change time)
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "twin_id", insertable = false, updatable = false)
    private Collection<TwinLastChangeEntity> lastChangesSpecOnly;

    @Deprecated // for specification only (USER & BA twins)
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Set<DomainUserEntity> domainUsersSpecOnly;

    @Deprecated // for specification only (USER & BA twins)
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Set<BusinessAccountUserEntity> businessAccountUsersUserTwinsSpecOnly;

    @Deprecated // for specification only (USER & BA twins)
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_account_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Set<BusinessAccountUserEntity> businessAccountUsersBusinessAccountTwinsSpecOnly;

    @Deprecated // for specification only (USER & BA twins)
    @Getter(AccessLevel.NONE)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    @OneToMany(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_account_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Set<DomainBusinessAccountEntity> domainBusinessAccountsSpecOnly;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinEntity spaceTwin;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinEntity headTwin;

    // Group API: scratch map for "group by dynamic field" dimensions (not persisted).
    // Key is the twin class field grouped by; value is the storage value of that field
    // for the group (text, decimal, boolean, timestamp, or datalist option id). One entry
    // per dynamic group field, so several dynamic dimensions can be read back at once.
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<UUID, Object> groupedFieldValues;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinflowEntity twinflow;

    /*
     we have to use TwinClassFieldId as key, not Id. because of case when we load not missing fields
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinFieldSimpleEntity, UUID> twinFieldSimpleKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinFieldSimpleNonIndexedEntity, UUID> twinFieldSimpleNonIndexedKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<TwinFieldI18nEntity, UUID, UUID> twinFieldI18nKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinFieldBooleanEntity, UUID> twinFieldBooleanKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinFieldTimestampEntity, UUID> twinFieldTimestampKit;

    /*
     we have to use TwinClassFieldId as key, not id. Also, multiple values supported, that is why kit inside a ki
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<TwinFieldDataListEntity, UUID, UUID> twinFieldDatalistKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<TwinFieldUserEntity, UUID, UUID> twinFieldUserKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<SpaceRoleUserEntity, UUID, UUID> twinFieldSpaceUserKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<TwinFieldTwinClassEntity, UUID, UUID> twinFieldTwinClassKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private KitGrouped<TwinFieldAttributeEntity, UUID, UUID> twinFieldAttributeKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinFieldDecimalEntity, UUID> twinFieldDecimalKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<UUID, BigDecimal> twinFieldCalculated;

    // Marks calculated fields whose operand data has been bulk-loaded by their TwinFieldStorage
    // (the storage does not write the field's own value into twinFieldCalculated — that is the
    // FieldTyper's job — so this separate set is the storage's "isLoaded" signal).
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Set<UUID> twinFieldCalcStorageLoaded;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<UUID, Boolean> twinFieldEditability;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<UUID, Boolean> twinFieldViewability;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private FieldRulesApplyResult fieldRulesApplyResult;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<FieldValue, UUID> fieldValuesKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<FieldValue, UUID> baseFieldValuesKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinLinkService.FindTwinLinksResult twinLinks;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinflowTransitionEntity, UUID> validTransitionsKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinAttachmentEntity, UUID> attachmentKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<DataListOptionEntity, UUID> twinMarkerKit;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<DataListOptionEntity, UUID> twinTagKit;

    /**
     * All alias rows of the twin (archived included, see TwinAliasCollectionFilterArchivedMode), keyed by alias id.
     * One twin may have several rows of the same type (an archived one + the current one), so the type is not a key.
     */
    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinAliasEntity, UUID> twinAliases;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinEntity, UUID> segments;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Set<TwinAction> actions;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<TwinAction, UUID> actionsRestricted;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<TwinAction, ActionRestrictionReasonEntity> actionsRestrictedReasons;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private TwinAttachmentsCount twinAttachmentsCount;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Kit<TwinClassEntity, UUID> creatableChildTwinClasses;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<String, ValidationResult> twinValidatorResultCache;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Set<UUID> headTwinsIdSet;

    @Transient
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Map<UUID, Optional<TwinEntity>> pointers;

    public TwinEntity getPointer(UUID pointerId) {
        if (pointers == null) return null;
        Optional<TwinEntity> cached = pointers.get(pointerId);
        return cached != null ? cached.orElse(null) : null;
    }

    public boolean hasPointer(UUID pointerId) {
        return pointers != null && pointers.containsKey(pointerId);
    }

    public TwinEntity addPointer(UUID pointerId, TwinEntity pointedTwin) {
        if (pointers == null) pointers = new HashMap<>();
        pointers.put(pointerId, Optional.ofNullable(pointedTwin));
        return this;
    }

    public boolean isSketch() {
        return SystemIds.TwinStatus.SKETCH.equals(twinStatusId) || twinStatus.getType().equals(StatusType.SKETCH);
    }

    public Set<UUID> getHeadTwinsIdSet() {
        if (null == headTwinsIdSet && null != hierarchyTree) {
            headTwinsIdSet = LTreeUtils.toUuidsSortedSet(hierarchyTree, true);
        }
        return headTwinsIdSet;
    }

    @Override
    public String toString() {
        return logDetailed();
    }

    public String easyLog(Level level) {
        return switch (level) {
            case SHORT -> "twin[" + id + "]";
            case NORMAL ->
                    "twin[id:" + id + ", " + (twinClass == null ? "twinClassId:" + twinClassId : twinClass.logNormal()) + "]";
            default ->
                    "twin[id:" + id + ", " + (twinClass == null ? "twinClassId:" + twinClassId : twinClass.logNormal()) + ", " + (twinStatus == null ? "twinStatusId:" + twinStatusId : twinStatus.logNormal()) + "]";
        };

    }

    public enum BasicField {
        NAME(Fields.name, SystemIds.TwinClassField.Base.NAME, TwinEntity::getName, true, false, true),
        DESCRIPTION(Fields.description, SystemIds.TwinClassField.Base.DESCRIPTION, TwinEntity::getDescription, true, false, true),
        EXTERNAL_ID(Fields.externalId, SystemIds.TwinClassField.Base.EXTERNAL_ID, TwinEntity::getExternalId, true, false, true),
        OWNER_USER_ID(Fields.ownerUserId, SystemIds.TwinClassField.Base.OWNER_USER_ID, TwinEntity::getOwnerUserId, true, true, true),
        FLAVOR_DATA_LIST_OPTION_ID(Fields.flavorDataListOptionId, SystemIds.TwinClassField.Base.FLAVOR_ID, TwinEntity::getFlavorDataListOptionId, true, true, true),
        TWIN_CLASS_ID(Fields.twinClassId, SystemIds.TwinClassField.Base.TWIN_CLASS_ID, TwinEntity::getTwinClassId, true, true, true),
        ASSIGNEE_USER_ID(Fields.assignerUserId, SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID, TwinEntity::getAssignerUserId, true, true, true),
        HEAD_TWIN_ID(Fields.headTwinId, SystemIds.TwinClassField.Base.HEAD_ID, TwinEntity::getHeadTwinId, true, true, false),
        CREATOR_USER_ID(Fields.createdByUserId, SystemIds.TwinClassField.Base.CREATOR_USER_ID, TwinEntity::getCreatedByUserId, true, true, true),
        TWIN_STATUS_ID(Fields.twinStatusId, SystemIds.TwinClassField.Base.STATUS_ID, TwinEntity::getTwinStatusId, true, true, true),
        CREATED_AT(Fields.createdAt, SystemIds.TwinClassField.Base.CREATED_AT, TwinEntity::getCreatedAt, true, false, true),
        ID(Fields.id, SystemIds.TwinClassField.Base.ID, TwinEntity::getId, true, false, false),
        // materialized space columns, no twin_class_field DB row (see SystemIds.TwinClassField.Base)
        ALIAS_SPACE_ID(Fields.aliasSpaceId, SystemIds.TwinClassField.Base.ALIAS_SPACE_ID, TwinEntity::getAliasSpaceId, true, false, false),
        PERMISSION_SCHEMA_SPACE_ID(Fields.permissionSchemaSpaceId, SystemIds.TwinClassField.Base.PERMISSION_SCHEMA_SPACE_ID, TwinEntity::getPermissionSchemaSpaceId, true, false, false),
        TWINFLOW_SCHEMA_SPACE_ID(Fields.twinflowSchemaSpaceId, SystemIds.TwinClassField.Base.TWINFLOW_SCHEMA_SPACE_ID, TwinEntity::getTwinflowSchemaSpaceId, true, false, false),
        TWIN_CLASS_SCHEMA_SPACE_ID(Fields.twinClassSchemaSpaceId, SystemIds.TwinClassField.Base.TWIN_CLASS_SCHEMA_SPACE_ID, TwinEntity::getTwinClassSchemaSpaceId, true, false, false),
        SORT_ORDER(Fields.sortOrder, SystemIds.TwinClassField.Base.SORT_ORDER, TwinEntity::getSortOrder, true, false, true),
        MAIN_ALIAS(Fields.mainAlias, SystemIds.TwinClassField.Base.MAIN_ALIAS, TwinEntity::getMainAlias, true, false, true),
        TAGS(Fields.twinTagKit, SystemIds.TwinClassField.Base.TAGS, TwinEntity::getTwinTagKit, false, true, false),
        MARKERS(Fields.twinMarkerKit, SystemIds.TwinClassField.Base.MARKERS, TwinEntity::getTwinMarkerKit, false, true, false);

        @Getter
        private final String name;
        @Getter
        private final UUID id;
        /**
         * True when the value lives in a {@code twin} column; false when it lives in a kit loaded
         * separately (tags, markers). Column-backed fields group as a root field in SQL and read
         * their group key straight from the twin; kit-backed ones go through their field storage.
         */
        @Getter
        private final boolean twinColumn;
        /**
         * Whether the field may serve as a group dimension (the /group count API and the grouped
         * search levels). Mirrors the TwinFieldStorage.countGroup contract for base fields.
         */
        @Getter
        private final boolean groupable;
        /**
         * Whether the field may serve as a sort key.
         */
        @Getter
        private final boolean sortable;
        private final Function<TwinEntity, Object> functionGetValue;

        BasicField(String name, UUID id, Function<TwinEntity, Object> functionGetValue, boolean twinColumn, boolean groupable, boolean sortable) {
            this.name = name;
            this.id = id;
            this.functionGetValue = functionGetValue;
            this.twinColumn = twinColumn;
            this.groupable = groupable;
            this.sortable = sortable;
        }

        public static BasicField convertOrNull(UUID twinClassFieldId) {
            for (BasicField field : values()) {
                if (field.id.equals(twinClassFieldId))
                    return field;
            }
            return null;
        }

        /**
         * The raw column/kit value (id, scalar or kit) — NOT a typed FieldValue. Typed group-key
         * values are built through TwinFieldService.getFieldValue (the field typer's deserializeValue).
         */
        public Object getRawValue(TwinEntity twinEntity) {
            return functionGetValue.apply(twinEntity);
        }
    }

    public TwinEntity clone() {
        return new TwinEntity()
                .setId(id)
                .setTwinClassId(twinClassId)
                .setTwinClass(twinClass)
                .setTwinStatusId(twinStatusId)
                .setTwinStatus(twinStatus)
                .setName(name)
                .setAssignerUserId(assignerUserId)
                .setAssignerUser(assignerUser)
                .setCreatedByUserId(createdByUserId)
                .setCreatedByUser(createdByUser)
                .setCreatedAt(createdAt)
                .setHeadTwinId(headTwinId)
                .setHeadTwin(headTwin)
                .setHierarchyTree(hierarchyTree)
                .setOwnerUserId(ownerUserId)
                .setOwnerBusinessAccountId(ownerBusinessAccountId)
                .setPermissionSchemaSpaceId(permissionSchemaSpaceId)
                .setTwinflowSchemaSpaceId(twinflowSchemaSpaceId)
                .setTwinClassSchemaSpaceId(twinClassSchemaSpaceId)
                .setAliasSpaceId(aliasSpaceId)
                .setViewPermissionId(viewPermissionId)
                .setViewPermissionCustom(viewPermissionCustom)
                .setExternalId(externalId)
                .setDescription(description)
                .setSpaceTwin(spaceTwin);
    }

    public TwinEntity resetTransientState() {
        pageFace = null;
        navbarFace = null;

        markersLoadState = LoadState.NOT_LOADED;

        spaceTwin = null;
        aliasSpace = null;
        iconResource = null;
        if (headTwin != null) {
            headTwin.resetTransientState();
            headTwin = null;
        }
        twinflow = null;

        // Kits — core fields
        twinFieldSimpleKit = null;
        twinFieldSimpleNonIndexedKit = null;
        twinFieldI18nKit = null;
        twinFieldBooleanKit = null;
        twinFieldDatalistKit = null;
        twinFieldUserKit = null;
        twinFieldSpaceUserKit = null;
        twinFieldTwinClassKit = null;
        twinFieldAttributeKit = null;
        twinFieldDecimalKit = null;
        twinFieldTimestampKit = null;
        twinFieldEditability = null;
        twinFieldViewability = null;

        // Calculated
        twinFieldCalculated = null;
        fieldValuesKit = null;
        baseFieldValuesKit = null;

        // Links / transitions
        twinLinks = null;
        validTransitionsKit = null;

        // Attachments / markers / tags
        attachmentKit = null;
        twinMarkerKit = null;
        twinTagKit = null;

        // Aliases / segments
        twinAliases = null;
        segments = null;

        // Actions / counters
        actions = null;
        actionsRestricted = null;
        actionsRestrictedReasons = null;
        twinAttachmentsCount = null;

        // Permissions / creation helpers
        creatableChildTwinClasses = null;

        // TwinValidators
        twinValidatorResultCache = null;

        // rules
        fieldRulesApplyResult = null;

        // Pointer-featurer results cache (see Pointer.point / Pointer.load)
        pointers = null;
        return this;
    }

    public TwinEntity resetLoadedFields() {
        if (headTwin != null) {
            headTwin.resetLoadedFields();
        }
        // Kits — core fields
        twinFieldSimpleKit = null;
        twinFieldSimpleNonIndexedKit = null;
        twinFieldI18nKit = null;
        twinFieldBooleanKit = null;
        twinFieldDatalistKit = null;
        twinFieldUserKit = null;
        twinFieldSpaceUserKit = null;
        twinFieldTwinClassKit = null;
        twinFieldAttributeKit = null;
        // Calculated
        twinFieldCalculated = null;
        fieldValuesKit = null;
        baseFieldValuesKit = null;
        // Links
        twinLinks = null;
        // todo
        return this;
    }

    public TwinEntity resetCalculatedFields() {
        if (headTwin != null) {
            headTwin.resetCalculatedFields();
        }
        twinFieldCalculated = null;
        twinFieldCalcStorageLoaded = null;
        twinFieldAttributeKit = null;
        fieldValuesKit = null;
        baseFieldValuesKit = null;
        return this;
    }
}
