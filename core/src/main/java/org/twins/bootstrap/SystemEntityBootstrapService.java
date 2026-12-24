package org.twins.bootstrap;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.twins.core.dao.datalist.DataListEntity;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.datalist.DataListOptionRepository;
import org.twins.core.dao.datalist.DataListRepository;
import org.twins.core.dao.i18n.I18nEntity;
import org.twins.core.dao.i18n.I18nRepository;
import org.twins.core.dao.i18n.I18nTranslationEntity;
import org.twins.core.dao.i18n.I18nTranslationRepository;
import org.twins.core.dao.link.LinkEntity;
import org.twins.core.dao.link.LinkRepository;
import org.twins.core.dao.permission.*;
import org.twins.core.dao.twin.*;
import org.twins.core.dao.twinclass.*;
import org.twins.core.dao.twinflow.TwinflowSchemaEntity;
import org.twins.core.dao.twinflow.TwinflowSchemaRepository;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.dao.user.UserGroupEntity;
import org.twins.core.dao.user.UserGroupRepository;
import org.twins.core.dao.user.UserRepository;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.i18n.I18nType;
import org.twins.core.enums.twinclass.OwnerType;
import org.twins.core.enums.user.UserGroupType;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

import static org.cambium.common.util.LTreeUtils.convertToLTreeFormat;
import static org.twins.bootstrap.SystemEntityBootstrapData.*;

/**
 * Spring service that persists all system entities (schemes, system user, TwinClasses,
 * TwinStatuses, TwinClassFields, Links, DataLists, template Twins) at app startup.
 *
 * <p>Bootstrap is triggered by {@link SystemEntityBootstrapRunner} on {@code ApplicationReadyEvent},
 * NOT by {@link jakarta.annotation.PostConstruct} — this guarantees execution even when
 * {@code spring.main.lazy-initialization=true} (PostConstruct on a lazy bean is skipped unless
 * the bean is injected somewhere).
 *
 * <p>All declarations live in {@link SystemEntityBootstrapData} — this class only contains
 * persistence logic. {@code bootstrap()} delegates to one private method per entity category,
 * so each can be read and edited in isolation.
 *
 * <p>Gated by {@code twins.system-entity.bootstrap.enabled} (default {@code true}). Set to
 * {@code false} in test profiles to skip the bootstrap (e.g. when the DB is pre-seeded
 * by fixtures or Flyway alone).
 */
@Service
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "twins.system-entity.bootstrap", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SystemEntityBootstrapService {
    final TwinRepository twinRepository;
    final TwinClassRepository twinClassRepository;
    final TwinStatusRepository twinStatusRepository;
    final UserRepository userRepository;
    final TwinClassFieldRepository twinClassFieldRepository;
    final TwinFieldSimpleRepository twinFieldSimpleRepository;
    final TwinFieldSimpleNonIndexedRepository twinFieldSimpleNonIndexedRepository;
    final TwinFieldBooleanRepository twinFieldBooleanRepository;
    final TwinFieldTimestampRepository twinFieldTimestampRepository;
    final TwinLinkRepository twinLinkRepository;
    final TwinClassFieldService twinClassFieldService;
    final EntitySmartService entitySmartService;
    private final I18nRepository i18nRepository;
    private final I18nTranslationRepository i18nTranslationRepository;
    private final TwinClassSchemaRepository twinClassSchemaRepository;
    private final PermissionSchemaRepository permissionSchemaRepository;
    private final TwinflowSchemaRepository twinflowSchemaRepository;
    private final LinkRepository linkRepository;
    private final DataListRepository dataListRepository;
    private final DataListOptionRepository dataListOptionRepository;
    private final PermissionGroupRepository permissionGroupRepository;
    private final PermissionRepository permissionRepository;
    private final UserGroupRepository userGroupRepository;
    private final PermissionGrantGlobalRepository permissionGrantGlobalRepository;

    /**
     * Entry point — invoked by {@link SystemEntityBootstrapRunner} on {@code ApplicationReadyEvent}.
     * Delegates to one private method per entity category. Each save uses
     * {@code SaveMode.ifNotPresentCreate} or plain upsert, so re-runs are idempotent.
     */
    public void bootstrap() throws ServiceException {
        bootstrapSchemes();
        bootstrapSystemUser();
        bootstrapSystemClasses();      // also seeds i18n for fields/statuses/link names
        bootstrapSystemLinks();
        bootstrapSystemDataLists();
        bootstrapSystemPermissions();  // also seeds i18n for permission name/description
        bootstrapSystemUserGroups();   // system user groups + their i18n
        bootstrapSystemUserGroupPermissions(); // reconcile global grants of system groups to code
        bootstrapSystemTwins();        // template Twins (USER, BUSINESS_ACCOUNT)
    }

    private void bootstrapSchemes() throws ServiceException {
        PermissionSchemaEntity permissionSchema = new PermissionSchemaEntity()
                .setId(SystemIds.PermissionScheme.DEFAULT)
                .setName("System permission schema")
                .setCreatedByUserId(SystemIds.User.SYSTEM)
                .setCreatedAt(Timestamp.from(Instant.now()));
        entitySmartService.save(SystemIds.PermissionScheme.DEFAULT, permissionSchema, permissionSchemaRepository, EntitySmartService.SaveMode.ifNotPresentCreate);

        TwinClassSchemaEntity twinClassSchemaEntity = new TwinClassSchemaEntity()
                .setId(SystemIds.TwinClassScheme.DEFAULT)
                .setName("System twinclass schema")
                .setCreatedByUserId(SystemIds.User.SYSTEM)
                .setCreatedAt(Timestamp.from(Instant.now()));
        entitySmartService.save(SystemIds.TwinClassScheme.DEFAULT, twinClassSchemaEntity, twinClassSchemaRepository, EntitySmartService.SaveMode.ifNotPresentCreate);

        TwinflowSchemaEntity twinflowSchemaEntity = new TwinflowSchemaEntity()
                .setId(SystemIds.TwinflowScheme.DEFAULT)
                .setName("System twinflow schema")
                .setCreatedByUserId(SystemIds.User.SYSTEM)
                .setCreatedAt(Timestamp.from(Instant.now()));
        entitySmartService.save(SystemIds.TwinflowScheme.DEFAULT, twinflowSchemaEntity, twinflowSchemaRepository, EntitySmartService.SaveMode.ifNotPresentCreate);
    }

    private void bootstrapSystemUser() throws ServiceException {
        UserEntity systemUser = new UserEntity()
                .setId(SystemIds.User.SYSTEM)
                .setName("SYSTEM")
                .setCreatedAt(Timestamp.from(Instant.now()));
        entitySmartService.save(SystemIds.User.SYSTEM, systemUser, userRepository, EntitySmartService.SaveMode.ifNotPresentCreate);
    }

    private void bootstrapSystemClasses() throws ServiceException {
        List<I18nEntity> i18nEntities = new ArrayList<>();
        List<I18nTranslationEntity> i18nTranslationEntities = new ArrayList<>();
        List<TwinStatusEntity> statusEntities = new ArrayList<>();
        List<TwinClassFieldEntity> fieldEntities = new ArrayList<>();

        for (SystemClass systemClass : SYSTEM_CLASSES) {
            TwinClassEntity twinClassEntity = new TwinClassEntity()
                    .setId(systemClass.id())
                    .setKey(systemClass.key())
                    .setOwnerType(OwnerType.SYSTEM)
                    .setCreatedByUserId(SystemIds.User.SYSTEM)
                    .setAbstractt(systemClass.abstractt())
                    .setExtendsHierarchyTree(convertToLTreeFormat(systemClass.id()))
                    .setAssigneeRequired(systemClass.assigneeRequired())
                    .setSegment(false)
                    .setHasSegment(false)
                    .setUniqueName(false)
                    .setHasDynamicMarkers(false)
                    .setHeadHierarchyCounterDirectChildren(0)
                    .setExtendsHierarchyCounterDirectChildren(0)
                    .setTwinCounter(0)
                    .setCreatedAt(Timestamp.from(Instant.now()));
            entitySmartService.save(twinClassEntity.getId(), twinClassEntity, twinClassRepository, EntitySmartService.SaveMode.saveAndLogOnException);

            for (SystemStatus status : systemClass.statuses()) {
                collectI18n(status.name(),        I18nType.TWIN_STATUS_NAME,        i18nEntities, i18nTranslationEntities);
                collectI18n(status.description(), I18nType.TWIN_STATUS_DESCRIPTION, i18nEntities, i18nTranslationEntities);
                statusEntities.add(new TwinStatusEntity()
                        .setId(status.id())
                        .setNameI18nId(status.name().i18nId())
                        .setDescriptionI18nId(status.description().i18nId())
                        .setTwinClassId(status.twinClassId())
                        .setInheritable(status.inheritable())
                        .setType(status.type()));
            }

            for (SystemField field : systemClass.fields()) {
                collectI18n(field.name(),        I18nType.TWIN_CLASS_FIELD_NAME,        i18nEntities, i18nTranslationEntities);
                collectI18n(field.description(), I18nType.TWIN_CLASS_FIELD_DESCRIPTION, i18nEntities, i18nTranslationEntities);
                fieldEntities.add(new TwinClassFieldEntity()
                        .setId(field.id())
                        .setTwinClassId(field.twinClassId())
                        .setKey(field.fieldKey())
                        .setNameI18nId(field.name() != null ? field.name().i18nId() : null)
                        .setDescriptionI18nId(field.description() != null ? field.description().i18nId() : null)
                        .setFieldTyperFeaturerId(field.fieldTyperId())
                        .setFieldInitializerFeaturerId(field.fieldInitializerFeaturerId())
                        .setTwinSorterFeaturerId(field.twinSorterFeaturerId())
                        .setRequired(field.required())
                        .setSystem(field.system())
                        .setInheritable(field.inheritable())
                        .setDependentField(false)
                        .setHasDependentFields(false)
                        .setProjectionField(false)
                        .setHasProjectedFields(false));
            }
        }

        // Link forward/backward i18n ride the same bulk save as class field/status i18n.
        for (SystemLink systemLink : SYSTEM_LINKS) {
            collectI18n(systemLink.forwardName(),  I18nType.LINK_FORWARD_NAME,  i18nEntities, i18nTranslationEntities);
            collectI18n(systemLink.backwardName(), I18nType.LINK_BACKWARD_NAME, i18nEntities, i18nTranslationEntities);
        }

        entitySmartService.saveAllAndLog(i18nEntities, i18nRepository);
        entitySmartService.saveAllAndLog(i18nTranslationEntities, i18nTranslationRepository);
        entitySmartService.saveAllAndLog(fieldEntities, twinClassFieldRepository);
        entitySmartService.saveAllAndLog(statusEntities, twinStatusRepository);
    }

    private void collectI18n(I18n i18n, I18nType type,
                             List<I18nEntity> i18nEntities,
                             List<I18nTranslationEntity> i18nTranslationEntities) {
        if (i18n == null) return;
        i18nEntities.add(new I18nEntity().setId(i18n.i18nId()).setType(type));
        i18nTranslationEntities.add(new I18nTranslationEntity()
                .setI18nId(i18n.i18nId())
                .setLocale(Locale.ENGLISH)
                .setTranslation(i18n.translation()));
    }

    private void bootstrapSystemLinks() {
        List<LinkEntity> linkEntities = new ArrayList<>();
        for (SystemLink systemLink : SYSTEM_LINKS) {
            linkEntities.add(new LinkEntity()
                    .setId(systemLink.id())
                    .setSrcTwinClassId(systemLink.srcTwinClassId())
                    .setDstTwinClassId(systemLink.dstTwinClassId())
                    .setForwardNameI18NId(systemLink.forwardName() != null ? systemLink.forwardName().i18nId() : null)
                    .setBackwardNameI18NId(systemLink.backwardName() != null ? systemLink.backwardName().i18nId() : null)
                    .setType(systemLink.type())
                    .setLinkStrengthId(systemLink.strength())
                    .setLinkerFeaturerId(FeaturerTwins.ID_3001)
                    .setSrcTwinClassInheritable(true)
                    .setDstTwinClassInheritable(true)
                    .setCreatedByUserId(SystemIds.User.SYSTEM));
        }
        entitySmartService.saveAllAndLog(linkEntities, linkRepository);
    }

    private void bootstrapSystemDataLists() {
        List<I18nEntity> i18nEntities = new ArrayList<>();
        List<I18nTranslationEntity> i18nTranslationEntities = new ArrayList<>();
        List<DataListEntity> dataListEntities = new ArrayList<>();
        List<DataListOptionEntity> dataListOptionEntities = new ArrayList<>();
        for (SystemDataList systemDataList : SYSTEM_DATA_LISTS) {
            collectI18n(systemDataList.name(),        I18nType.DATA_LIST_NAME,        i18nEntities, i18nTranslationEntities);
            collectI18n(systemDataList.description(), I18nType.DATA_LIST_DESCRIPTION, i18nEntities, i18nTranslationEntities);
            dataListEntities.add(new DataListEntity()
                    .setId(systemDataList.id())
                    .setKey(systemDataList.key())
                    .setNameI18nId(systemDataList.name() != null ? systemDataList.name().i18nId() : null)
                    .setDescriptionI18NId(systemDataList.description() != null ? systemDataList.description().i18nId() : null)
                    .setCreatedAt(Timestamp.from(Instant.now()))
                    .setUpdatedAt(Timestamp.from(Instant.now())));
            for (SystemDataListOption option : systemDataList.options()) {
                dataListOptionEntities.add(new DataListOptionEntity()
                        .setId(option.id())
                        .setDataListId(systemDataList.id())
                        .setOption(option.option())
                        .setStatus(option.status())
                        .setOrder(option.order())
                        .setCreatedAt(Timestamp.from(Instant.now())));
            }
        }
        entitySmartService.saveAllAndLog(i18nEntities, i18nRepository);
        entitySmartService.saveAllAndLog(i18nTranslationEntities, i18nTranslationRepository);
        entitySmartService.saveAllAndLog(dataListEntities, dataListRepository);
        entitySmartService.saveAllAndLog(dataListOptionEntities, dataListOptionRepository);
    }

    private void bootstrapSystemPermissions() throws ServiceException {
        // System permission group — all system permissions reference this as permission_group_id.
        PermissionGroupEntity permissionGroup = new PermissionGroupEntity()
                .setId(SystemIds.Permission.PERMISSION_GROUP_DEFAULT)
                .setKey("TWINS_GLOBAL_PERMISSIONS")
                .setName("Twins global permissions");
        entitySmartService.save(permissionGroup.getId(), permissionGroup, permissionGroupRepository, EntitySmartService.SaveMode.saveAndLogOnException);

        List<I18nEntity> i18nEntities = new ArrayList<>();
        List<I18nTranslationEntity> i18nTranslationEntities = new ArrayList<>();
        List<PermissionEntity> permissionEntities = new ArrayList<>();
        for (SystemPermission systemPermission : SYSTEM_PERMISSIONS) {
            collectI18n(systemPermission.name(),        I18nType.PERMISSION_NAME,        i18nEntities, i18nTranslationEntities);
            collectI18n(systemPermission.description(), I18nType.PERMISSION_DESCRIPTION, i18nEntities, i18nTranslationEntities);
            permissionEntities.add(new PermissionEntity()
                    .setId(systemPermission.id())
                    .setKey(systemPermission.key())
                    .setPermissionGroupId(SystemIds.Permission.PERMISSION_GROUP_DEFAULT)
                    .setNameI18NId(systemPermission.name() != null ? systemPermission.name().i18nId() : null)
                    .setDescriptionI18NId(systemPermission.description() != null ? systemPermission.description().i18nId() : null));
        }
        entitySmartService.saveAllAndLog(i18nEntities, i18nRepository);
        entitySmartService.saveAllAndLog(i18nTranslationEntities, i18nTranslationRepository);
        entitySmartService.saveAllAndLog(permissionEntities, permissionRepository);
    }

    /**
     * Upsert the system user groups declared in {@link SystemEntityBootstrapData#SYSTEM_USER_GROUPS}
     * (DOMAIN_ADMIN, DOMAIN_ADMIN_VIEWER) together with their name/description i18n. The groups are
     * global ({@code domain_id} / {@code business_account_id} are null) and of type
     * {@code systemScopeDomainManage}. Upsert (not ifNotPresentCreate) on purpose: it heals DBs where
     * the Flyway migrations partially landed (wrong/missing translations).
     */
    private void bootstrapSystemUserGroups() throws ServiceException {
        List<I18nEntity> i18nEntities = new ArrayList<>();
        List<I18nTranslationEntity> i18nTranslationEntities = new ArrayList<>();
        List<UserGroupEntity> userGroupEntities = new ArrayList<>();
        for (SystemUserGroup systemUserGroup : SYSTEM_USER_GROUPS) {
            collectI18n(systemUserGroup.name(),        I18nType.USER_GROUP_NAME,        i18nEntities, i18nTranslationEntities);
            collectI18n(systemUserGroup.description(), I18nType.USER_GROUP_DESCRIPTION, i18nEntities, i18nTranslationEntities);
            userGroupEntities.add(new UserGroupEntity()
                    .setId(systemUserGroup.id())
                    .setUserGroupTypeId(UserGroupType.systemScopeDomainManage)
                    .setNameI18NId(systemUserGroup.name() != null ? systemUserGroup.name().i18nId() : null)
                    .setDescriptionI18NId(systemUserGroup.description() != null ? systemUserGroup.description().i18nId() : null));
        }
        entitySmartService.saveAllAndLog(i18nEntities, i18nRepository);
        entitySmartService.saveAllAndLog(i18nTranslationEntities, i18nTranslationRepository);
        entitySmartService.saveAllAndLog(userGroupEntities, userGroupRepository);
    }

    /**
     * Reconcile the {@code permission_grant_global} set of every system user group to the canonical
     * set computed purely in code: {@link SystemEntityBootstrapData#SYSTEM_USER_GROUPS} grant rules
     * applied to {@link SystemEntityBootstrapData#SYSTEM_PERMISSIONS}. No permission lookup is
     * needed — every id and key lives in code and was just upserted by
     * {@link #bootstrapSystemPermissions()}.
     *
     * <p>Diff semantics (insert missing, delete stale) instead of wipe-and-recreate: grants feed
     * the {@code permission_mater_global} materialization via row triggers, so an unchanged set is
     * left completely untouched on restart. Rows that are not part of the canonical set (manually
     * granted permissions, orphaned DB permissions, duplicate pairs) are still removed — code
     * remains the single source of truth for system group grants.
     */
    private void bootstrapSystemUserGroupPermissions() {
        List<PermissionGrantGlobalEntity> existingGrants =
                permissionGrantGlobalRepository.findByUserGroupIdIn(SystemIds.UserGroup.ALL_SYSTEM_USER_GROUPS_SET);
        Set<GrantKey> existingKeys = new HashSet<>();
        for (PermissionGrantGlobalEntity grant : existingGrants)
            existingKeys.add(new GrantKey(grant.getUserGroupId(), grant.getPermissionId()));

        Timestamp now = Timestamp.from(Instant.now());
        Set<GrantKey> desiredKeys = new HashSet<>();
        List<PermissionGrantGlobalEntity> toInsert = new ArrayList<>();
        for (SystemUserGroup systemUserGroup : SYSTEM_USER_GROUPS) {
            for (SystemPermission systemPermission : SYSTEM_PERMISSIONS) {
                if (!isGrantedByRule(systemUserGroup.grantRule(), systemPermission)) continue;
                if (!desiredKeys.add(new GrantKey(systemUserGroup.id(), systemPermission.id()))) continue;
                if (existingKeys.contains(new GrantKey(systemUserGroup.id(), systemPermission.id()))) continue;
                PermissionGrantGlobalEntity grant = new PermissionGrantGlobalEntity(); // plain @Data setters — no chaining
                grant.setPermissionId(systemPermission.id());
                grant.setUserGroupId(systemUserGroup.id());
                grant.setGrantedByUserId(SystemIds.User.SYSTEM);
                grant.setGrantedAt(now);
                toInsert.add(grant);
            }
        }
        permissionGrantGlobalRepository.saveAll(toInsert);

        // Stale = not in the canonical set, or a duplicate of an already kept (group, permission) pair.
        Set<GrantKey> keptKeys = new HashSet<>();
        List<UUID> staleGrantIds = new ArrayList<>();
        for (PermissionGrantGlobalEntity grant : existingGrants) {
            GrantKey key = new GrantKey(grant.getUserGroupId(), grant.getPermissionId());
            if (!desiredKeys.contains(key) || !keptKeys.add(key))
                staleGrantIds.add(grant.getId());
        }
        if (!staleGrantIds.isEmpty())
            permissionGrantGlobalRepository.deleteAllById(staleGrantIds);

        log.info("System user group global grants reconciled from code: {} inserted, {} deleted, {} kept",
                toInsert.size(), staleGrantIds.size(), keptKeys.size());
    }

    /**
     * Decides whether the grant rule of a system user group admits a permission into the canonical
     * grant set. Static and package-private so the invariant tests can exercise it directly
     * (see {@code SystemEntityBootstrapDataTest}).
     */
    static boolean isGrantedByRule(SystemUserGroupGrantRule grantRule, SystemPermission permission) {
        if (SYSTEM_GROUP_GRANT_EXCLUDED_PERMISSIONS.contains(permission.id())) return false;
        return switch (grantRule) {
            case ALL_PERMISSIONS -> true;
            case VIEW_ONLY -> permission.key() != null
                    && (permission.key().endsWith(VIEW_PERMISSION_KEY_SUFFIX)
                        || permission.key().endsWith(MANAGE_PERMISSION_KEY_SUFFIX)
                        || VIEW_ONLY_EXTRA_PERMISSION_KEYS.contains(permission.key()));
        };
    }

    /** Identity of a {@code permission_grant_global} row regardless of its surrogate id. */
    private record GrantKey(UUID userGroupId, UUID permissionId) {}

    private void bootstrapSystemTwins() throws ServiceException {
        for (SystemTwin twin : SYSTEM_TEMPLATE_TWINS) {
            saveSystemTwin(twin, EntitySmartService.SaveMode.ifNotPresentCreate, false);
        }
    }

    /**
     * Persist a system Twin (and optionally its field values) directly via repositories — bypasses
     * TwinService on purpose: system Twins do not need permission checks, validation pipeline,
     * aliases creation, search index, or history records. Also avoids the request-scoped ApiUser
     * dependency that TwinService pulls in.
     *
     * <p>Used by both {@link #bootstrapSystemTwins()} (static templates) and
     * {@link GlossaryBootstrapService} (markdown-driven glossary Twins).
     *
     * @param twin          data record — fields routed to per-type tables by their record type
     * @param saveMode      {@code ifNotPresentCreate} for first-time bootstrap,
     *                      {@code saveAndLogOnException} for upsert / update
     * @param replaceFields if true, delete ALL existing field values for this Twin across all
     *                      per-type tables before inserting; if false (CREATE case), just insert
     */
    public void saveSystemTwin(SystemTwin twin,
                               EntitySmartService.SaveMode saveMode, boolean replaceFields) throws ServiceException {
        TwinEntity entity = new TwinEntity()
                .setId(twin.id())
                .setName(twin.name())
                .setDescription(twin.description())
                .setTwinClassId(twin.twinClassId())
                .setTwinStatusId(twin.twinStatusId())
                .setExternalId(twin.externalId())
                .setCreatedAt(Timestamp.from(Instant.now()))
                .setCreatedByUserId(twin.createdByUserId() != null ? twin.createdByUserId() : SystemIds.User.SYSTEM);
        entitySmartService.save(entity.getId(), entity, twinRepository, saveMode);

        if (twin.simpleFields().isEmpty() && twin.simpleNonIndexedFields().isEmpty()
                && twin.booleanFields().isEmpty() && twin.timestampFields().isEmpty()) return;
        if (replaceFields) {
            deleteSystemTwinFields(twin.id());
        }
        saveSystemTwinFields(twin.id(), twin);
    }

    /**
     * Bulk status transition for a set of Twins — one UPDATE statement regardless of how many
     * Twins participate. Used by glossary MARK_DELETE pass to replace a per-Twin save() loop.
     *
     * @param twinIds  Twins to transition (must already exist in DB)
     * @param statusId Target TwinStatus id
     * @return number of rows actually updated (Twins whose status changed)
     */
    public int setTwinStatusForTwins(Collection<UUID> twinIds, UUID statusId) {
        if (twinIds.isEmpty()) return 0;
        return twinRepository.updateStatusByIdIn(statusId, twinIds);
    }

    /**
     * Reconcile outgoing TwinLinks for a batch of system Twins. Used by glossary bootstrap to
     * materialize frontmatter {@code see_also} as {@code GLOSSARY_SEE_ALSO} TwinLink rows.
     *
     * <p>Links are persisted via a separate entry point (not inside {@link #saveSystemTwin}) on
     * purpose: the caller must first save all referenced destination Twins to avoid FK violations
     * on forward references, then call this method in a second pass.
     *
     * <p><b>Replace semantics:</b> for each distinct {@code linkId} present in {@code srcTwinIdToLinks},
     * all existing outgoing links of that type from any of the supplied source Twins are deleted in
     * one bulk statement, then the desired rows are inserted in one batch. Markdown is the source
     * of truth — same model as {@code replaceFields} on {@link #saveSystemTwin}. Bulk DELETE + bulk
     * INSERT keep this O(1) queries regardless of how many Twins participate in the pass.
     *
     * @param srcTwinIdToLinks Map of source Twin id → desired outgoing link set. Source Twins must
     *                         already exist in DB. Twins with empty link lists still get their
     *                         existing links of any present linkId removed.
     * @return counters: inserted + deleted row counts (for telemetry / result reporting)
     */
    public LinkReconcileResult saveSystemTwinLinksBatch(Map<UUID, List<SystemTwinLink>> srcTwinIdToLinks) {
        if (srcTwinIdToLinks.isEmpty()) return new LinkReconcileResult(0, 0);
        // Group source Twin ids by linkId so we issue one bulk DELETE per link type.
        Map<UUID, Set<UUID>> srcIdsByLinkId = new LinkedHashMap<>();
        for (Map.Entry<UUID, List<SystemTwinLink>> e : srcTwinIdToLinks.entrySet()) {
            UUID src = e.getKey();
            for (SystemTwinLink l : e.getValue()) {
                srcIdsByLinkId.computeIfAbsent(l.linkId(), k -> new LinkedHashSet<>()).add(src);
            }
        }
        int deleted = 0;
        for (Map.Entry<UUID, Set<UUID>> e : srcIdsByLinkId.entrySet()) {
            deleted += twinLinkRepository.deleteByLinkIdAndSrcTwinIdIn(e.getKey(), e.getValue());
        }
        // One bulk INSERT for all desired rows across every source Twin and linkId.
        Timestamp now = Timestamp.from(Instant.now());
        List<TwinLinkEntity> batch = new ArrayList<>();
        for (Map.Entry<UUID, List<SystemTwinLink>> e : srcTwinIdToLinks.entrySet()) {
            UUID src = e.getKey();
            for (SystemTwinLink l : e.getValue()) {
                if (l.dstTwinId() == null) continue;
                batch.add(new TwinLinkEntity()
                        .setSrcTwinId(src)
                        .setLinkId(l.linkId())
                        .setDstTwinId(l.dstTwinId())
                        .setCreatedByUserId(SystemIds.User.SYSTEM)
                        .setCreatedAt(now));
            }
        }
        if (!batch.isEmpty()) {
            twinLinkRepository.saveAll(batch);
        }
        return new LinkReconcileResult(batch.size(), deleted);
    }

    /**
     * Counters returned by {@link #saveSystemTwinLinksBatch}.
     */
    public record LinkReconcileResult(int inserted, int deleted) {
    }

    /**
     * Delete ALL field values for a Twin across every per-type table. Used before re-inserting
     * during UPDATE — the Twin owns its fields exclusively, so scoping by TwinClassFieldId is
     * unnecessary.
     */
    private void deleteSystemTwinFields(UUID twinId) {
        twinFieldSimpleRepository.deleteByTwinId(twinId);
        twinFieldSimpleNonIndexedRepository.deleteByTwinId(twinId);
        twinFieldBooleanRepository.deleteByTwinId(twinId);
        twinFieldTimestampRepository.deleteByTwinId(twinId);
    }

    /**
     * Insert field values — each list goes straight to its dedicated table. No type detection,
     * no typer routing, no instanceof: the record's destination table is encoded in its type.
     */
    private void saveSystemTwinFields(UUID twinId, SystemTwin twin) {
        if (!twin.simpleFields().isEmpty()) {
            List<TwinFieldSimpleEntity> batch = new ArrayList<>(twin.simpleFields().size());
            for (SystemTwinFieldSimple f : twin.simpleFields()) {
                if (f.value() == null || f.value().isBlank()) continue;
                batch.add(new TwinFieldSimpleEntity()
                        .setTwinId(twinId).setTwinClassFieldId(f.twinClassFieldId()).setValue(f.value()));
            }
            if (!batch.isEmpty()) twinFieldSimpleRepository.saveAll(batch);
        }
        if (!twin.simpleNonIndexedFields().isEmpty()) {
            List<TwinFieldSimpleNonIndexedEntity> batch = new ArrayList<>(twin.simpleNonIndexedFields().size());
            for (SystemTwinFieldSimpleNonIndexed f : twin.simpleNonIndexedFields()) {
                if (f.value() == null || f.value().isBlank()) continue;
                batch.add(new TwinFieldSimpleNonIndexedEntity()
                        .setTwinId(twinId).setTwinClassFieldId(f.twinClassFieldId()).setValue(f.value()));
            }
            if (!batch.isEmpty()) twinFieldSimpleNonIndexedRepository.saveAll(batch);
        }
        if (!twin.booleanFields().isEmpty()) {
            List<TwinFieldBooleanEntity> batch = new ArrayList<>(twin.booleanFields().size());
            for (SystemTwinFieldBoolean f : twin.booleanFields()) {
                if (f.value() == null) continue;
                batch.add(new TwinFieldBooleanEntity()
                        .setTwinId(twinId).setTwinClassFieldId(f.twinClassFieldId()).setValue(f.value()));
            }
            if (!batch.isEmpty()) twinFieldBooleanRepository.saveAll(batch);
        }
        if (!twin.timestampFields().isEmpty()) {
            List<TwinFieldTimestampEntity> batch = new ArrayList<>(twin.timestampFields().size());
            for (SystemTwinFieldTimestamp f : twin.timestampFields()) {
                if (f.value() == null) continue;
                batch.add(new TwinFieldTimestampEntity()
                        .setTwinId(twinId).setTwinClassFieldId(f.twinClassFieldId()).setValue(Timestamp.valueOf(f.value())));
            }
            if (!batch.isEmpty()) twinFieldTimestampRepository.saveAll(batch);
        }
    }
}
