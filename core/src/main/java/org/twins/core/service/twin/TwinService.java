package org.twins.core.service.twin;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.MapUtils;
import org.cambium.common.EasyLoggable;
import org.cambium.common.ValidationResult;
import org.cambium.common.exception.*;
import org.cambium.common.kit.DuplicateKeyMode;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.common.kit.KitGroupedObj;
import org.cambium.common.util.*;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.ScopeNotActiveException;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.EntryCount;
import org.twins.core.dao.QuotaKey;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.draft.DraftTwinPersistEntity;
import org.twins.core.dao.error.ErrorEntity;
import org.twins.core.dao.error.ErrorRepository;
import org.twins.core.dao.twin.*;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.twinflow.TwinflowEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.dao.validator.TwinClassFieldActionValidatorRuleEntity;
import org.twins.core.domain.*;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.domain.twinclass.FieldValidateItem;
import org.twins.core.domain.twinoperation.*;
import org.twins.core.enums.action.TwinAction;
import org.twins.core.enums.action.TwinClassFieldAction;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.factory.FactoryLauncher;
import org.twins.core.enums.history.HistoryType;
import org.twins.core.enums.twin.TwinCreateStrategy;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperList;
import org.twins.core.featurer.fieldtyper.storage.*;
import org.twins.core.featurer.fieldtyper.value.*;
import org.twins.core.service.SystemIdLookup;
import org.twins.core.service.TwinChangesService;
import org.twins.core.service.attachment.AttachmentService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.comment.CommentService;
import org.twins.core.service.datalist.DataListOptionService;
import org.twins.core.service.domain.DomainBusinessAccountService;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.history.ChangesRecorder;
import org.twins.core.service.history.HistoryService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.permission.PermissionSchemaService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.recompute.TwinRecomputeService;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.space.SpaceService;
import org.twins.core.service.twinclass.TwinClassFreezeService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.twinclassfield.TwinClassFieldPermissionService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.core.service.twinclassfield.TwinClassFieldValidatorService;
import org.twins.core.service.twinfield.TwinFieldAttributeService;
import org.twins.core.service.twinfield.TwinFieldRuleExecutionService;
import org.twins.core.service.twinflow.TwinflowFactoryService;
import org.twins.core.service.twinflow.TwinflowService;
import org.twins.core.service.twinflow.TwinflowTransitionService;
import org.twins.core.service.twinlink.TwinLinkService;
import org.twins.core.service.twinstatus.TwinStatusService;
import org.twins.core.service.twinstatus.TwinStatusTriggerService;
import org.twins.core.service.twinvalidator.TwinValidatorSetService;
import org.twins.core.service.user.UserService;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.twins.core.featurer.fieldtyper.FieldTyperList.LIST_SPLITTER;

//Log calls that took more then 2 seconds
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Lazy
@Slf4j
@Service
@RequiredArgsConstructor
public class TwinService extends EntitySecureFindServiceImpl<TwinEntity> {

    // resolve AOP problem: one-service self-invocation methods
    @Autowired
    private TwinService self;


    private final TwinRepository twinRepository;
    private final TwinSortOrderService twinSortOrderService;
    private final TwinFieldSimpleRepository twinFieldSimpleRepository;
    private final TwinFieldSimpleNonIndexedRepository twinFieldSimpleNonIndexedRepository;
    private final TwinFieldUserRepository twinFieldUserRepository;
    private final TwinFieldDataListRepository twinFieldDataListRepository;
    private final TwinFieldI18nRepository twinFieldI18nRepository;
    private final TwinFieldBooleanRepository twinFieldBooleanRepository;
    private final TwinFieldTwinClassListRepository twinFieldTwinClassListRepository;
    private final TwinFieldDecimalRepository twinFieldDecimalRepository;
    private final TwinFieldTimestampRepository twinFieldTimestampRepository;
    private final TwinClassFieldService twinClassFieldService;
    // TWINS-992: class-scoped field edit permissions (twin_class_field_permission)
    private final TwinClassFieldPermissionService twinClassFieldPermissionService;
    // request-scoped: ids of the not-yet-persisted twins of the current create batch, see resolveTwinReferences
    private final TemporalIdContext temporalIdContext;
    @Lazy
    private final TwinClassFieldValidatorService twinClassFieldValidatorService;
    private final EntitySmartService entitySmartService;
    private final TwinflowService twinflowService;
    private final TwinStatusTriggerService twinStatusTriggerService;
    private final TwinClassService twinClassService;
    private final TwinClassFreezeService twinClassFreezeService;
    @Lazy
    private final PermissionService permissionService;
    @Lazy
    private final PermissionSchemaService permissionSchemaService;
    @Lazy
    private final TwinHeadService twinHeadService;
    private final TwinStatusService twinStatusService;
    private final FeaturerService featurerService;
    private final AttachmentService attachmentService;
    private final ResourceService resourceService;
    @Lazy
    private final TwinLinkService twinLinkService;
    @Lazy
    private final TwinMarkerService twinMarkerService;
    @Lazy
    private final AuthService authService;
    private final TwinChangesService twinChangesService;
    @Lazy
    private final HistoryService historyService;
    @Lazy
    private final TwinTagService twinTagService;
    @Lazy
    private final TwinAliasService twinAliasService;
    @Lazy
    private final SpaceService spaceService;
    @Lazy
    private final TwinFieldAttributeService twinFieldAttributeService;
    @Lazy
    private final TwinValidatorSetService twinValidatorSetService;
    @Lazy
    private final FaceService faceService;
    @Lazy
    private final TwinflowTransitionService twinflowTransitionService;
    private final UserService userService;
    private final DataListOptionService dataListOptionService;
    @Autowired
    private TwinflowFactoryService twinflowFactoryService;
    @Autowired
    private I18nService i18nService;
    @Autowired
    private CommentService commentService;
    @Autowired
    private TwinSearchService twinSearchService;
    @Lazy
    @Autowired
    private ErrorRepository errorRepository;
    @Autowired
    private DomainBusinessAccountService domainBusinessAccountService;
    @Autowired
    private TwinFieldRuleExecutionService twinFieldRuleExecutionService;
    @Autowired
    private TwinActionService twinActionService;
    @Autowired
    private TwinRecomputeService twinRecomputeService;


    public static Map<UUID, List<TwinEntity>> toClassMap(List<TwinEntity> twinEntityList) {
        Map<UUID, List<TwinEntity>> ret = new HashMap<>();
        for (TwinEntity twinEntity : twinEntityList) {
            List<TwinEntity> twinsGroupedByClass = ret.computeIfAbsent(twinEntity.getTwinClassId(), k -> new ArrayList<>());
            twinsGroupedByClass.add(twinEntity);
        }
        return ret;
    }

    @Override
    public CrudRepository<TwinEntity, UUID> entityRepository() {
        return twinRepository;
    }

    @Override
    public Function<TwinEntity, UUID> entityGetIdFunction() {
        return TwinEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        if (entity.getTwinClass().getDomainId() != null //system twinClasses can be out of any domain
                && !entity.getTwinClass().getDomainId().equals(apiUser.getDomain().getId())) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.easyLog(EasyLoggable.Level.NORMAL) + " is not allowed for " + apiUser.getDomain().easyLog(EasyLoggable.Level.NORMAL));
            return true;
        }
        if (permissionService.currentUserCanViewAllTwinsInDomain())
            return false;
        if (entity.getTwinClass().getOwnerType().isBusinessAccountLevel()
                && entity.getOwnerBusinessAccountId() != null //for twin_templates owner will not be filled
                && !entity.getOwnerBusinessAccountId().equals(apiUser.getBusinessAccount().getId())) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.easyLog(EasyLoggable.Level.NORMAL) + " is not allowed for " + apiUser.getBusinessAccount().easyLog(EasyLoggable.Level.NORMAL));
            return true;
        }
        if (entity.getTwinClass().getOwnerType().isUserLevel()
                && entity.getOwnerUserId() != null //for twin_templates owner will not be filled
                && !entity.getOwnerUserId().equals(apiUser.getUser().getId())) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.easyLog(EasyLoggable.Level.NORMAL) + " is not allowed for " + apiUser.getUser().easyLog(EasyLoggable.Level.NORMAL));
            return true;
        }
        if (entity.getTwinClass().getOwnerType().isSystemLevel()) {
            if (SystemIdLookup.isTwinClassForUser(entity.getTwinClassId()))
                return false;  //todo check if entity.id is in domain businessAccount users scope. should be cached
            if (SystemIdLookup.isTwinClassForBusinessAccount(entity.getTwinClassId()))
                return false;  //todo check if entity.id is in domain businessAccount users scope. should be cached
            return false;
        }
        //todo check permission schema
        return false;
    }

    @Override
    public boolean validateEntity(TwinEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entity.getTwinClassId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty twinClassId");
        if (entity.getTwinStatusId() == null)
            return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " empty twinStatusId");
        switch (entityValidateMode) {
            case beforeSave:
                if (entity.getTwinClass() == null)
                    entity.setTwinClass(twinClassService.findEntitySafe(entity.getTwinClassId()));
                if (entity.getTwinStatus() == null)
                    entity.setTwinStatus(twinStatusService.findEntitySafe(entity.getTwinStatusId()));
                checkAssignee(entity);
                checkNameUniqueness(entity);
                checkFlavorDataListOption(entity);
                if (entity.getCreatedAt() == null)
                    entity.setCreatedAt(Timestamp.from(Instant.now()));
                if (entity.getCreatedByUserId() == null)
                    entity.setCreatedByUserId(authService.getApiUser().getUserId());
            default:
                if (!twinClassService.isInstanceOf(entity.getTwinClass(), entity.getTwinStatus().getTwinClassId()))
                    return logErrorAndReturnFalse(entity.easyLog(EasyLoggable.Level.NORMAL) + " incorrect twinStatusId[" + entity.getTwinStatusId() + "]");
        }
        return true;
    }

    private void checkFlavorDataListOption(TwinEntity entity) throws ServiceException {
        TwinClassEntity twinClass = entity.getTwinClass();
        UUID expectedDataListId = twinClass.getFlavorDataListId() != null
                ? twinClass.getFlavorDataListId()
                : twinClass.getInheritedFlavorDataListId();
        // class does not manage flavors — nothing to validate against, no point querying the option
        if (expectedDataListId == null && entity.getFlavorDataListOptionId() == null) {
            return;
        } else if (expectedDataListId == null && entity.getFlavorDataListOptionId() != null) {
            throw new ServiceException(ErrorCodeTwins.DATALIST_OPTION_IS_NOT_VALID_FOR_LIST,
                    entity.easyLog(EasyLoggable.Level.NORMAL) + " given class does not configured with flavor support");
        } else if (expectedDataListId != null && entity.getFlavorDataListOptionId() == null) {
            throw new ServiceException(ErrorCodeTwins.DATALIST_OPTION_IS_NOT_VALID_FOR_LIST,
                    entity.easyLog(EasyLoggable.Level.NORMAL) + " missed flavor id");
        }
        if (entity.getFlavorDataListOption() == null)
            entity.setFlavorDataListOption(dataListOptionService.findEntitySafe(entity.getFlavorDataListOptionId()));
        if (!expectedDataListId.equals(entity.getFlavorDataListOption().getDataListId()))
            throw new ServiceException(ErrorCodeTwins.DATALIST_OPTION_IS_NOT_VALID_FOR_LIST,
                    entity.logNormal() + " incorrect flavorDataListOptionId[" + entity.getFlavorDataListOptionId() + "]");
    }

    public TwinEntity findTwinByAlias(String twinAlias) throws ServiceException {
        return twinAliasService.findTwinByAlias(twinAlias);
    }

    public TwinEntity findHeadTwin(UUID twinId) {
        TwinEntity headTwin = twinRepository.findHeadTwin(twinId);
        if (headTwin == null)
            return null;
        if (isEntityReadDenied(headTwin))
            return null;
        return headTwin;
    }

    public UUID getTwinStatusId(TwinEntity twinEntity) {
        if (twinEntity.getTwinClass().getTwinClassFreezeId() != null) {
            return twinEntity.getTwinClass().getTwinClassFreeze().getTwinStatusId();
        }
        return twinEntity.getTwinStatusId();
    }

    public FieldValue getTwinFieldValue(TwinField twinField) throws ServiceException {
        if (twinField == null)
            return null;
        if (twinField.getTwin().getFieldValuesKit() != null) {
            var value = twinField.getTwin().getFieldValuesKit().get(twinField.getTwinClassFieldId());
            if (value != null)
                return value;
        }
        return deserializeValue(twinField);
    }

    public FieldValue deserializeValue(TwinField twinField) throws ServiceException {
        if (twinField == null)
            return null;
        FieldTyper fieldTyper = featurerService.getFeaturer(twinField.getTwinClassField().getFieldTyperFeaturerId(), FieldTyper.class);
        return fieldTyper.deserializeValue(twinField);
    }

    /**
     * @param twinEntity       - twin
     * @param twinClassFieldId - class field id
     * @return null - if twinClassFieldId does not belong to twins class
     * FieldValue.isFilled = false in case when field is not filled for given twin in DB
     * //TODO cache field values inside twin
     * @throws ServiceException
     */
    public FieldValue getTwinFieldValue(TwinEntity twinEntity, UUID twinClassFieldId) throws ServiceException {
        return getTwinFieldValue(getTwinFieldOrNull(twinEntity, twinClassFieldId));
    }

    public FieldValue getTwinFieldValue(TwinEntity twinEntity, TwinClassFieldEntity twinClassField) throws ServiceException {
        return getTwinFieldValue(wrapField(twinEntity, twinClassField));
    }


    public void loadTwinFields(TwinEntity twinEntity) throws ServiceException {
        loadTwinFields(Collections.singletonList(twinEntity));
    }

    public boolean areFieldsOfTwinClassFieldExists(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        boolean result = false;
        FieldTyper fieldTyper = featurerService.getFeaturer(twinClassFieldEntity.getFieldTyperFeaturerId(), FieldTyper.class);
        TwinFieldStorage storage = fieldTyper.getStorage(twinClassFieldEntity);
        return storage.hasStrictValues(twinClassFieldEntity.getId());
    }

    /**
     * Loading all twins fields with minimum db query count
     *
     * @param twinEntityList
     */
    public void loadTwinFields(Collection<TwinEntity> twinEntityList) throws ServiceException {
        Map<TwinFieldStorage, Kit<TwinEntity, UUID>> needFieldLoad = new HashMap<>();

        KitGroupedObj<TwinEntity, UUID, UUID, TwinClassEntity> twinsGroupedByClass = new KitGroupedObj<>(
                twinEntityList, TwinEntity::getId, TwinEntity::getTwinClassId, TwinEntity::getTwinClass);
        twinClassFieldService.loadTwinClassFields(twinsGroupedByClass.getGroupingObjectMap().values());

        for (TwinClassEntity twinClassEntity : twinsGroupedByClass.getGroupingObjectMap().values()) {
            twinClassFieldService.loadFieldStorages(twinClassEntity);
            for (TwinEntity twinEntity : twinsGroupedByClass.getGrouped(twinClassEntity.getId())) {
                for (var fieldStorage : twinClassEntity.getFieldStorageSet()) {
                    if (!fieldStorage.isLoaded(twinEntity)) {
                        needFieldLoad.computeIfAbsent(fieldStorage, k -> new Kit<>(TwinEntity::getId))
                                .add(twinEntity);
                    }
                }
            }
        }

        if (needFieldLoad.isEmpty())
            return;

        for (var needLoadEntry : needFieldLoad.entrySet()) {
            TwinFieldStorage twinFieldsStorage = needLoadEntry.getKey();
            if (KitUtils.isNotEmpty(needLoadEntry.getValue())) {
                twinFieldsStorage.load(needLoadEntry.getValue());
            }
        }
    }

    public void loadTwinFields(Collection<TwinEntity> twinEntityList, TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        Kit<TwinEntity, UUID> needFieldLoad = new Kit<>(TwinEntity::getId);
        FieldTyper fieldTyper = featurerService.getFeaturer(twinClassFieldEntity.getFieldTyperFeaturerId(), FieldTyper.class);
        //storage hashCode is important here, this will help to do bulk load
        TwinFieldStorage fieldStorage = fieldTyper.getStorage(twinClassFieldEntity);
        for (TwinEntity twinEntity : twinEntityList) {
            if (!fieldStorage.isLoaded(twinEntity)) {
                needFieldLoad.add(twinEntity);
            }
        }

        if (needFieldLoad.isEmpty())
            return;

        fieldStorage.load(needFieldLoad);
    }

    public TwinField wrapField(TwinEntity twinEntity, UUID twinClassFieldId) throws ServiceException {
        TwinClassFieldEntity twinClassField = twinClassFieldService.findEntitySafe(twinClassFieldId);
        if (twinClassField == null)
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_KEY_UNKNOWN, "unknown twinClassFieldId[" + twinClassFieldId + "]");
        return wrapField(twinEntity, twinClassField);
    }


    public TwinField wrapField(UUID twinId, String fieldKey) throws ServiceException {
        TwinEntity twinEntity = entitySmartService.findById(twinId, twinRepository, EntitySmartService.FindMode.ifEmptyThrows);
        TwinClassFieldEntity twinClassField = twinClassFieldService.findByTwinClassIdAndKeyIncludeParents(twinEntity.getTwinClass(), fieldKey);
        if (twinClassField == null)
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_KEY_UNKNOWN, "unknown fieldKey[" + fieldKey + "] for twin["
                    + twinId + "] of class[" + twinEntity.getTwinClass().getKey() + " : " + twinEntity.getTwinClassId() + "]");
        return wrapField(twinEntity, twinClassField);
    }

    public TwinField wrapField(TwinEntity twinEntity, TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        if (twinClassFieldService.isInvalidForClass(twinEntity.getTwinClass(), twinClassFieldEntity))
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_KEY_UNKNOWN, twinClassFieldEntity.logShort()
                    + "is nou suitable for " + twinEntity.logNormal());
        return new TwinField(twinEntity, twinClassFieldEntity);
    }

    @Transactional(rollbackFor = Throwable.class)
    public TwinCreateResult createTwin(TwinCreate twinCreate) throws ServiceException {
        TwinCreateStage stage = TwinCreateStage.of(twinCreate);
        TwinChangesCollector twinChangesCollector = new TwinChangesCollector();
        createTwins(stage, twinChangesCollector);
        TwinEntity twinEntity = saveStageWithAliases(stage, twinChangesCollector).getFirst();
        return new TwinCreateResult()
                .setCreatedTwin(twinEntity)
                .setTwinAliasEntityList(new ArrayList<>(twinEntity.getTwinAliases().getList()));
    }

    //faster, but don't call it form method annotated by @transactional
    public TwinBatchCreateResult createTwinsAsync(List<TwinCreate> twinCreates) throws ServiceException {
        List<TwinEntity> twins = self.createTwins(twinCreates);
        return makeBatchCreateResult(twins);
    }

    @Transactional(rollbackFor = Throwable.class)
    protected List<TwinEntity> createTwins(List<TwinCreate> twinCreates) throws ServiceException {
        var createStages = splitOnStages(twinCreates);
        log.info("{} twins will be created in {} stages", twinCreates.size(), createStages.size());
        List<TwinEntity> ret = new ArrayList<>();
        for (int i = 0; i < createStages.size(); i++) {
            var level = createStages.get(i);
            log.info("processing stage {} with {} twins", (i + 1), level.size());
            var twins = self.createTwins(level);
            ret.addAll(twins);
        }
        return ret;
    }

    /**
     * Loads the {@code space} register rows referenced by {@link TwinEntity#getAliasSpaceId()} into
     * {@link TwinEntity#getAliasSpace()} with one query. Every space twin gets its row at creation
     * ({@link SpaceService#createSpaces}), so a missing row is a data error and fails like any other dangling
     * reference of the generic load.
     */
    public void loadAliasSpace(TwinEntity src) throws ServiceException {
        loadAliasSpace(Collections.singletonList(src));
    }

    public void loadAliasSpace(Collection<TwinEntity> srcCollection) throws ServiceException {
        spaceService.load(srcCollection,
                TwinEntity::getAliasSpaceId,
                TwinEntity::getAliasSpace,
                TwinEntity::setAliasSpace);
    }

    /**
     * Saves the prepared stage of twins together with their aliases (inside the transaction of the caller):
     * alias numbers are reserved and {@code twin.mainAlias} is set before the INSERT, the space register rows of the
     * new space twins are collected into the changes collector (saved right after the twins), the alias rows are
     * inserted after the twins. Twins of owner types without system aliases are saved without aliases.
     *
     * @return saved twins, each with {@link TwinEntity#getTwinAliases()} filled
     */
    private List<TwinEntity> saveStageWithAliases(TwinCreateStage stage, TwinChangesCollector twinChangesCollector) throws ServiceException {
        List<TwinAliasEntity> aliasRows;
        try {
            aliasRows = twinAliasService.defineMainAliases(stage);
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            // e.g. a duplicate alias value of a custom generator: fail with the dedicated code instead of a raw 500
            log.error("Alias number reservation failed for the stage", e);
            throw new ServiceException(ErrorCodeTwins.ERROR_TWIN_ALIASES_CREATION, "Alias number reservation failed: " + e.getMessage());
        }
        // register rows of the new space twins: saved by applyChanges right after the twins, so the next stages
        // already find them when they reserve the S numbers of the children of the space
        spaceService.createSpaces(stage.getEntities(), aliasRows, twinChangesCollector);
        TwinChangesApplyResult result = twinChangesService.applyChanges(twinChangesCollector);
        List<TwinEntity> twins = new ArrayList<>();
        for (TwinCreate twinCreate : stage)
            twins.add(result.getById(TwinEntity.class, TwinEntity::getId, twinCreate.getTwinId()));
        try {
            twinAliasService.createAliases(aliasRows, twins);
        } catch (Exception e) {
            log.error("Alias row insertion failed for the stage", e);
            throw new ServiceException(ErrorCodeTwins.ERROR_TWIN_ALIASES_CREATION,
                    "Alias row insertion failed: " + e.getMessage() + " " + failedAliasTwins(aliasRows, e));
        }
        for (TwinEntity twinEntity : twins)
            twinStatusTriggerService.runTwinStatusTriggers(twinEntity, null, twinEntity.getTwinStatus(), twinChangesCollector);
        twinChangesService.savePostponedTriggers(twinChangesCollector.getPostponedTriggers());
        //todo mark all uncommited drafts as out-of-dated if they have current twin head deletion
        return twins;
    }

    /**
     * Twins to name in the error of a failed alias insert. The DB error quotes the rejected row (e.g.
     * {@code Key (domain_id, alias_value)=(..., TOOL-C50) already exists}), so the report is narrowed to the twins
     * carrying the quoted alias value or twin id; when nothing matches, every twin of the insert is named.
     */
    public static String failedAliasTwins(List<TwinAliasEntity> aliasRows, Exception e) {
        StringBuilder errorText = new StringBuilder();
        for (Throwable cause = e; cause != null; cause = cause.getCause())
            if (cause.getMessage() != null)
                errorText.append(cause.getMessage()).append('\n');
        Set<UUID> failedTwinIds = new LinkedHashSet<>();
        Set<UUID> allTwinIds = new LinkedHashSet<>();
        for (TwinAliasEntity row : aliasRows) {
            allTwinIds.add(row.getTwinId());
            // the quoted values come as a bracketed list: "=(value_1, value_2)", so a value is matched whole
            boolean quoted = errorText.indexOf("(" + row.getTwinId() + ")") >= 0
                    || (row.getAlias() != null
                        && (errorText.indexOf("(" + row.getAlias() + ",") >= 0
                            || errorText.indexOf(", " + row.getAlias() + ")") >= 0));
            if (quoted)
                failedTwinIds.add(row.getTwinId());
        }
        return "(twins: " + (failedTwinIds.isEmpty() ? allTwinIds : failedTwinIds) + ")";
    }

    @Transactional(rollbackFor = Throwable.class)
    protected List<TwinEntity> createTwins(TwinCreateStage twinsCreateStage) throws ServiceException {
        TwinChangesCollector twinChangesCollector = new TwinChangesCollector();
        createTwins(twinsCreateStage, twinChangesCollector);
        return saveStageWithAliases(twinsCreateStage, twinChangesCollector);
    }

    public void createTwins(TwinCreateStage twinCreateStage, TwinChangesCollector twinChangesCollector) throws ServiceException {
        var twinEntities = twinCreateStage.getEntities();
        loadClass(twinEntities);
        twinCreateStage.freeze();
        setHeadSafe(twinCreateStage.getEntitiesGroupedByClass()); // for permission schema load
        //we can call a bulk load for all fields, because initFields method will loop them anyway
        loadFieldEditability(twinEntities);
        checkCreatePermission(twinCreateStage.getTwinCreates().stream().filter(TwinCreate::isCheckCreatePermission).map(TwinCreate::getTwinEntity).toList());
        checkTwinClassQuota(twinEntities);
        createTwinEntity(twinCreateStage);
        // create placement moves: keys are assigned before the INSERT, so the created rows are born ordered
        Kit<TwinCreate, UUID> sortOrderMoves = new Kit<>(TwinSortOrderService.TWIN_CREATE_KEY, DuplicateKeyMode.REPLACE);
        for (TwinCreate twinCreate : twinCreateStage)
            if (twinCreate.getAfterTwinId() != null)
                sortOrderMoves.add(twinCreate);
//        twinflowService.loadTwinflow(twinEntities);
        for (TwinCreate twinCreate : twinCreateStage) {
            TwinEntity twinEntity = twinCreate.getTwinEntity();
            initFields(twinCreate); //todo support batch
            detectSketchMode(twinCreate); // we have to detect mode before calling on-create factory
            detectStatus(twinCreate);
            runFactoryOnCreate(twinCreate, twinChangesCollector);
            validateFieldsOnCreate(twinCreate);
            reDetectStatus(twinCreate); // we have to re detect status one more time, after final field validation
            validateAndCollect(twinEntity, twinChangesCollector);
        }
        saveTwinFields(twinCreateStage, twinChangesCollector);
        twinRecomputeService.triggerAffected(twinChangesCollector);
        for (TwinCreate twinCreate : twinCreateStage) {
            TwinEntity twinEntity = twinCreate.getTwinEntity();
            if (CollectionUtils.isNotEmpty(twinCreate.getAttachmentEntityList())) {
                attachmentService.checkAndSetAttachmentTwin(twinCreate.getAttachmentEntityList(), twinEntity);
                attachmentService.addAttachments(twinCreate.getAttachmentEntityList(), twinChangesCollector);
            }
            if (CollectionUtils.isNotEmpty(twinCreate.getLinksCreateList())) {
                twinLinkService.addLinks(twinEntity, twinCreate.getLinksCreateList(), twinChangesCollector);
            }
            if (CollectionUtils.isNotEmpty(twinCreate.getMarkersAdd())) {
                twinMarkerService.addMarkers(twinEntity, twinCreate.getMarkersAdd(), twinChangesCollector);
            }
            if (CollectionUtils.isNotEmpty(twinCreate.getTagsAddNew()) || CollectionUtils.isNotEmpty(twinCreate.getTagsAddExisted())) {
                twinTagService.createTags(twinEntity, twinCreate.getTagsAddNew(), twinCreate.getTagsAddExisted(), twinChangesCollector);
            }
            if (CollectionUtils.isNotEmpty(twinCreate.getTwinFieldAttributeEntityList())) {
                twinFieldAttributeService.addAttributes(twinEntity, twinCreate.getTwinFieldAttributeEntityList(), twinChangesCollector);
            }
            if (CollectionUtils.isNotEmpty(twinCreate.getCommentsAdd())) {
                commentService.createComment(twinEntity, twinCreate.getCommentsAdd(), twinChangesCollector);
            }
            runFactoryAfterCreate(twinCreate, twinChangesCollector);
        }
        if (sortOrderMoves.isNotEmpty())
            twinSortOrderService.reorderCreatedTwins(sortOrderMoves); // keys ride with the INSERT done by applyChanges
    }

    private static ArrayList<TwinEntity> initIds(TwinCreateStage twinCreateList) {
        var twinEntities = new ArrayList<TwinEntity>();
        for (var twinCreate : twinCreateList) {
            var entity = twinCreate.getTwinEntity();
            if (entity.getId() == null) {
                entity.setId(UuidUtils.generate());
            }
            twinEntities.add(entity);
        }
        return twinEntities;
    }

    /**
     * Wraps already saved twins (with aliases) into the batch result.
     */
    public TwinBatchCreateResult makeBatchCreateResult(List<TwinEntity> twins) {
        TwinBatchCreateResult twinBatchCreateResult = new TwinBatchCreateResult();
        for (TwinEntity twin : twins)
            twinBatchCreateResult.getTwinCreateResultList().add(
                    new TwinCreateResult()
                            .setCreatedTwin(twin)
                            .setTwinAliasEntityList(
                                    twin.getTwinAliases() == null ?
                                            new ArrayList<>() :
                                            new ArrayList<>(twin.getTwinAliases().getList())));
        return twinBatchCreateResult;
    }

    @Transactional
    public TwinEntity createTwin(TwinEntity twinEntity) throws ServiceException {
        TwinChangesCollector twinChangesCollector = new TwinChangesCollector();
        validateAndCollect(twinEntity, twinChangesCollector);
        twinChangesService.applyChanges(twinChangesCollector);
        return twinEntity;
    }

    public void createTwin(TwinCreate twinCreate, TwinChangesCollector twinChangesCollector) throws ServiceException {
        createTwins(TwinCreateStage.of(twinCreate), twinChangesCollector);
    }

    private void detectSketchMode(TwinCreate twinCreate) throws ServiceException {
        switch (twinCreate.getCreateStrategy()) {
            case SKETCH:
                twinCreate.setSketchMode(true);
                break;
            case STRICT:
                twinCreate.setSketchMode(false);
                break;
            case AUTO:
                // This is a "preprocess" flag only for detect on-create factory. In rare cases some values can be loaded during on-create factory run.
                // The final decision will be taken only on a validation step.
                // Also, AUTO mode leads to do 2 loops on twin class fields (here and in validation method)
                twinCreate.setSketchMode(!isAllRequiredFieldsFilled(twinCreate));
                break;
        }
    }

    private void detectStatus(TwinCreate twinCreate) throws ServiceException {
        var twinEntity = twinCreate.getTwinEntity();
        if (twinCreate.getSketchMode()) {
            setInitSketchStatus(twinEntity);
        } else if (twinEntity.getTwinStatusId() == null) {
            setInitStatus(twinEntity);
        }
    }

    private void reDetectStatus(TwinCreate twinCreate) throws ServiceException {
        if (twinCreate.getCreateStrategy() != TwinCreateStrategy.AUTO)
            return;
        var twinEntity = twinCreate.getTwinEntity();
        boolean isPreviousStatusSketch = twinEntity.isSketch();
        if (twinCreate.getSketchMode().equals(isPreviousStatusSketch))
            return; //nothing to redetect

        if (twinCreate.getSketchMode()) { // now it's a sketch, but before it was no
            log.info("Status was redetected for sketch");
            setInitSketchStatus(twinEntity);
        } else { // now it's a normal twin, but before it was a sketch
            log.info("Status was redetected for normal twin");
            setInitStatus(twinEntity);
        }
    }

    private void initFields(TwinCreate twinCreate) throws ServiceException {
        twinClassFieldService.loadTwinClassFields(twinCreate.getTwinEntity().getTwinClass());
        if (twinCreate.getFields() == null) {
            twinCreate.setFields(new LinkedHashMap<>());
        }
        // We will try to init all fields (not only required).
        // If you want to fill default values only in required fields, check this flag in some fieldInitializer
        for (TwinClassFieldEntity twinClassFieldEntity : twinCreate.getTwinEntity().getTwinClass().getTwinClassFieldKit().getCollection()) {
            initFieldValue(twinCreate.getTwinEntity(), twinCreate.getFields(), twinClassFieldEntity);
        }
    }

    private void initFieldValue(TwinEntity twinEntity, Map<UUID, FieldValue> fields, TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        var fieldValue = getFieldValueSafe(fields, twinClassFieldEntity);
        var fieldTyper = featurerService.getFeaturer(twinClassFieldEntity.getFieldTyperFeaturerId(), FieldTyper.class);
        if (fieldValue == null) { //not sure that this is a good idea
            fieldValue = fieldTyper.tryToInitializeValue(twinEntity, twinClassFieldEntity);
            if (fieldValue != null && fieldValue.isNotEmpty()) {
                fields.put(twinClassFieldEntity.getId(), fieldValue);
            }
        } else {
            fieldTyper.tryToOverrideValue(twinEntity, fieldValue);
        }
    }

    private void setHeadSafe(KitGroupedObj<TwinEntity, UUID, UUID, TwinClassEntity> twinsGroupedByClass) throws ServiceException {
        var twinToCheck = new KitGrouped<>(TwinEntity::getId, TwinEntity::getHeadTwinId);
        for (var entry : twinsGroupedByClass.getGroupedList()) {
            var twinClass = entry.getLeft();
            var twins = entry.getRight();
            twinToCheck.clear();
            for (var twin : twins) {
                if (twinClass.getHeadTwinClassId() != null && twin.getHeadTwinId() == null) {
                    throw new ServiceException(ErrorCodeTwins.HEAD_TWIN_NOT_SPECIFIED, "head twin is required for " + twinClass.logShort());
                } else if (twin.getHeadTwin() != null) {
                    continue;
                } else if (twinClass.getHeadTwinClassId() != null) {
                    twinToCheck.add(twin);
                } else {
                    twin.setPermissionSchemaId(authService.getApiUser().getUser().getDetectedPermissionSchemaId());
                }
            }
            if (KitUtils.isNotEmpty(twinToCheck)) {
                var validHeads = twinHeadService.checkValidHeadsForClass(twinToCheck.getGroupedKeySet(), twinClass);
                for (var twin : twinToCheck) {
                    var headTwin = validHeads.get(twin.getHeadTwinId());
                    TwinHeadService.setHead(twin, headTwin);
                }
            }
        }
    }


    public static UUID getPermissionSchemaSpaceId(TwinEntity headTwin) {
        if (headTwin.getTwinClass() == null) {
            return null; //will be detected on db level
        }
        return Boolean.TRUE.equals(headTwin.getTwinClass().getPermissionSchemaSpace()) ?
                headTwin.getId() : headTwin.getPermissionSchemaSpaceId();
    }

    public void createTwinEntity(TwinCreateStage twinCreates) throws ServiceException {
        for (var twinCreate : twinCreates) {
            var twinEntity = twinCreate.getTwinEntity();
            if (twinEntity.getId() == null)
                twinEntity.setId(UuidUtils.generate()); // this id is necessary for fields and links. Because the entity is not stored currently
            twinEntity.setCreateElseUpdate(true);
            fillOwner(twinEntity);
            if (twinEntity.getHeadTwinId() == null && twinEntity.getHierarchyTree() == null) {
                TwinHeadService.initRootHierarchy(twinEntity);
            }
        }
    }

    private void setInitStatus(TwinEntity twinEntity) throws ServiceException {
        TwinflowEntity twinflowEntity = twinflowService.loadTwinflow(twinEntity);
        twinflowService.loadInitialTwinStatus(twinflowEntity);
        twinEntity
                .setTwinStatusId(twinflowEntity.getInitialTwinStatusId())
                .setTwinStatus(twinflowEntity.getInitialTwinStatus());
    }

    public void setInitSketchStatus(TwinEntity twinEntity) throws ServiceException {
        TwinflowEntity twinflowEntity = twinflowService.loadTwinflow(twinEntity);
        var sketchStatus = twinflowService.getInitSketchStatusSafe(twinflowEntity);
        twinEntity
                .setTwinStatus(sketchStatus)
                .setTwinStatusId(sketchStatus.getId());
    }

    public void checkDeletePermission(Collection<TwinEntity> twinCollection) throws ServiceException {
        if (CollectionUtils.isEmpty(twinCollection))
            return;
        for (var twinEntity : twinCollection) {
            checkCrossBusinessAccountAccess(twinEntity);
        }
        twinActionService.checkAllowed(twinCollection, TwinAction.DELETE);
    }

    public void checkDeletePermission(TwinEntity twinEntity) throws ServiceException {
        checkCrossBusinessAccountAccess(twinEntity);
        twinActionService.checkAllowed(twinEntity, TwinAction.DELETE);
    }

    public void checkUpdatePermission(TwinEntity twinEntity) throws ServiceException {
        checkUpdatePermission(Collections.singletonList(twinEntity));
    }

    public void checkUpdatePermission(Collection<TwinEntity> twinCollection) throws ServiceException {
        checkTwinActionAllowed(twinCollection, TwinAction.EDIT);
    }

    public void checkUpdatePermissionBatch(Collection<TwinUpdate> twinCollection) throws ServiceException {
        List<TwinEntity> needEditCheck = null;
        List<TwinEntity> needAttachmentAddCheck = null;
        for (var twinUpdate : twinCollection) {
            if (!twinUpdate.isChanged() || !twinUpdate.isCheckEditPermission())
                continue;
            TwinEntity dbTwin = twinUpdate.getDbTwinEntity();
            if (twinUpdate.isAttachmentCUDOnly()) {
                if (needAttachmentAddCheck == null)
                    needAttachmentAddCheck = new ArrayList<>();
                needAttachmentAddCheck.add(dbTwin);
            } else {
                if (needEditCheck == null)
                    needEditCheck = new ArrayList<>();
                needEditCheck.add(dbTwin);
            }
            twinUpdate.setCheckEditPermission(false); //this is safe here, because checkUpdatePermission does not need this flag any more
        }
        checkTwinActionAllowed(needEditCheck, TwinAction.EDIT);
        checkTwinActionAllowed(needAttachmentAddCheck, TwinAction.ATTACHMENT_ADD);
    }

    private void checkTwinActionAllowed(Collection<TwinEntity> twinCollection, TwinAction action) throws ServiceException {
        if (CollectionUtils.isEmpty(twinCollection) || permissionService.currentUserHasPermission(Permissions.DOMAIN_TWINS_CREATE_ANY))
            return;
        for (var twinEntity : twinCollection) {
            checkCrossBusinessAccountAccess(twinEntity);
        }
        twinActionService.checkAllowed(twinCollection, action);
    }

    private void checkCrossBusinessAccountAccess(TwinEntity twinEntity) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        if (twinEntity.getTwinClass().getOwnerType().isBusinessAccountLevel() && twinEntity.getOwnerBusinessAccountId() != null) {
            if (!apiUser.isBusinessAccountSpecified() || !apiUser.getBusinessAccountId().equals(twinEntity.getOwnerBusinessAccountId()))
                throw new ServiceException(ErrorCodeTwins.TWIN_ACTION_ACCESS_DENIED, "incorrect business account");
        }
    }

    public void checkCreatePermission(List<TwinEntity> twinEntities) throws ServiceException {
        if (permissionService.currentUserHasPermission(Permissions.DOMAIN_TWINS_CREATE_ANY))
            return;
        var twinsGroupedByClass = new KitGroupedObj<>(
                twinEntities,
                TwinEntity::getId,
                TwinEntity::getTwinClassId,
                TwinEntity::getTwinClass);
        Set<UUID> missedPermissions = null;
        for (var entry : twinsGroupedByClass.getGroupedList()) {
            var twinClass = entry.getLeft();
            var twins = entry.getRight();
            var createPermissionId = twinClass.getCreatePermissionId();
            if (createPermissionId == null)
                continue;
            var permissionDetectKeys = permissionService.convertToDetectKeys(twins);
            for (var samePermissionGroupEntry : permissionDetectKeys.entrySet()) {
                if (!permissionService.hasPermission(samePermissionGroupEntry.getKey(), createPermissionId)) {
                    missedPermissions = CollectionUtils.safeAdd(missedPermissions, createPermissionId);
                }
            }
        }
        if (CollectionUtils.isNotEmpty(missedPermissions))
            throw new ServiceException(ErrorCodeTwins.TWIN_CREATE_ACCESS_DENIED, "{} does not have permissions [{}] to create",
                    authService.getApiUser().getUser().logNormal(),
                    StringUtils.join(missedPermissions, ","));
    }

    public void checkTwinClassQuota(Collection<TwinEntity> twinEntities) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        if (!apiUser.isBusinessAccountSpecified()) {
            return;
        }

        UUID domainId = apiUser.getDomainId();
        UUID businessAccountId = apiUser.getBusinessAccountId();

        if (twinEntities.isEmpty()) {
            return;
        }

        var errors = new ArrayList<String>();

        Map<QuotaKey, List<TwinEntity>> groupedBySpaceAndClass = twinEntities.stream().collect(Collectors.groupingBy(t -> new QuotaKey(t.getTwinClassSchemaSpaceId(), t.getTwinClassId())));

        for (var entry : groupedBySpaceAndClass.entrySet()) {
            QuotaKey key = entry.getKey();
            var twins = entry.getValue();
            var twinClass = twins.getFirst().getTwinClass();

            Integer twinsQuota = twinRepository.getTwinsQuota(key.twinClassSchemaSpaceId(), domainId, businessAccountId, key.twinClassId());
            if (twinsQuota == null) {
                continue;
            }

            long currentCount = twinRepository.countTwinsByQuotaKey(key.twinClassSchemaSpaceId(), businessAccountId, key.twinClassId());
            log.info("Checking quota for {}, spaceId={}, currentCount={}, adding={}, quota={}",
                    twinClass.logNormal(), key.twinClassSchemaSpaceId(), currentCount, twins.size(), twinsQuota);

            if (currentCount + twins.size() > twinsQuota) {
                errors.add(twinClass.logNormal() + (key.twinClassSchemaSpaceId() != null ? " (space: " + key.twinClassSchemaSpaceId() + ")" : "") + ": current=" + currentCount + ", adding=" + twins.size() + ", quota=" + twinsQuota);
            }
        }

        if (!errors.isEmpty()) {
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_QUOTA_EXCEEDED, "Twin class quota exceeded for business account [" + businessAccountId + "]: " + String.join("; ", errors));
        }
    }

    public TwinEntity fillOwner(TwinEntity twinEntity) throws ServiceException {
        TwinClassEntity twinClassEntity = twinEntity.getTwinClass();
        ApiUser apiUser = authService.getApiUser();
        switch (twinClassEntity.getOwnerType()) {
            case DOMAIN:
                //twin will not be owned neither businessAccount, neither user
                break;
            case BUSINESS_ACCOUNT:
            case DOMAIN_BUSINESS_ACCOUNT:
                if (!apiUser.isBusinessAccountSpecified())
                    throw new ServiceException(ErrorCodeTwins.BUSINESS_ACCOUNT_UNKNOWN, twinClassEntity.logNormal() + " can not be created without businessAccount owner");
                twinEntity
                        .setOwnerBusinessAccountId(apiUser.getBusinessAccountId())
                        .setOwnerUserId(null);
                break;
            case USER:
            case DOMAIN_USER:
                if (!apiUser.isUserSpecified())
                    throw new ServiceException(ErrorCodeTwins.USER_UNKNOWN, twinClassEntity.logNormal() + " can not be created without user owner");
                twinEntity
                        .setOwnerUserId(apiUser.getUserId())
                        .setOwnerBusinessAccountId(null);
        }
        return twinEntity;
    }

    public void checkAssignee(TwinEntity twinEntity) throws ServiceException {
        checkAssignee(twinEntity, twinEntity.getAssignerUserId());
    }

    private void checkNameUniqueness(TwinEntity twinEntity) throws ServiceException {

        var twinClass = twinEntity.getTwinClass();
        if (Boolean.TRUE.equals(twinClass.getUniqueName())) {
            var name = twinEntity.getName();
            if (name == null) return;
            var basicSearch = new BasicSearch();
            basicSearch
                    .setTwinNameLikeList(Set.of(name))
                    .setTwinClassIdList(Set.of(twinClass.getId()));
            if (!twinEntity.isCreateElseUpdate()) {
                basicSearch.setTwinIdExcludeList(Set.of(twinEntity.getId()));
            }
            if (twinSearchService.exists(basicSearch)) {
                throw new ServiceException(ErrorCodeTwins.TWIN_NAME_IS_NOT_UNIQUE);
            }
        }
    }

    public void checkAssignee(TwinEntity twinEntity, UUID userId) throws ServiceException {
        if (Boolean.TRUE.equals(twinEntity.getTwinClass().getAssigneeRequired()) && userId == null) {
            throw new ServiceException(
                    ErrorCodeTwins.TWIN_ASSIGNEE_REQUIRED,
                    "Assignee is required for " + twinEntity.getTwinClass().logShort()
            );
        }

        if (null == userId)
            return;
        TwinClassEntity twinClassEntity = twinEntity.getTwinClass();
        switch (twinClassEntity.getOwnerType()) {
            case DOMAIN:
                if (!userService.checkUserRegisteredInDomain(userId, twinClassEntity.getDomainId()))
                    throw new ServiceException(ErrorCodeTwins.DOMAIN_USER_NOT_EXISTS, "Assignee for " + twinEntity.logNormal() + " user[" + userId + "] does not registered in domain[" + twinClassEntity.getDomainId() + "]");
                break;
            case BUSINESS_ACCOUNT:
                if (!userService.checkUserRegisteredInBusinessAccount(userId, twinEntity.getOwnerBusinessAccountId()))
                    throw new ServiceException(ErrorCodeTwins.BUSINESS_ACCOUNT_USER_NOT_EXISTS, "Assignee for " + twinEntity.logNormal() + " user[" + userId + "] does not registered in business account[" + twinEntity.getOwnerBusinessAccountId() + "]");
                break;
            case DOMAIN_BUSINESS_ACCOUNT:
                if (!userService.checkUserRegisteredInDomainAndBusinessAccount(userId, twinEntity.getOwnerBusinessAccountId(), twinClassEntity.getDomainId()))
                    throw new ServiceException(ErrorCodeTwins.DOMAIN_OR_BUSINESS_ACCOUNT_USER_NOT_EXISTS, "Assignee for " + twinEntity.logNormal() + " user[" + userId + "] does not registered in business account[" + twinEntity.getOwnerBusinessAccountId() + "] or in domain[" + twinClassEntity.getDomainId() + "]");
                break;
            case USER:
            case DOMAIN_USER:
                if (!userId.equals(twinEntity.getOwnerUserId()))
                    throw new ServiceException(ErrorCodeTwins.DOMAIN_OR_BUSINESS_ACCOUNT_USER_NOT_EXISTS, "Assignee for " + twinEntity.logNormal() + " - user[" + userId + "] - is not the owner of the twin");
        }
    }

    private void validateAndCollect(TwinEntity twinEntity, TwinChangesCollector twinChangesCollector) throws ServiceException {
        validateEntityAndThrow(twinEntity, EntitySmartService.EntityValidateMode.beforeSave);
        twinChangesCollector.add(twinEntity);
        if (twinChangesCollector.isHistoryCollectorEnabled())
            twinChangesCollector.getHistoryCollector(twinEntity).add(HistoryType.twinCreated, null);
    }

    public void saveTwinFields(TwinCreateStage twinCreateStage, TwinChangesCollector twinChangesCollector) throws ServiceException {
        var hasFields = new ArrayList<TwinEntity>();
        for (var twinCreate : twinCreateStage) {
            if (MapUtils.isNotEmpty(twinCreate.getFields())) {
                hasFields.add(twinCreate.getTwinEntity());
            }
        }
        if (CollectionUtils.isEmpty(hasFields)) {
            return;
        }
        loadTwinFields(hasFields);
        for (var twinEntity : hasFields) {
            var fields = twinCreateStage.getTwinCreate(twinEntity.getId()).getFields();
            for (TwinClassFieldEntity twinClassFieldEntity : twinEntity.getTwinClass().getTwinClassFieldKit().getCollection()) {
                serializeFieldValue(twinEntity, fields, twinChangesCollector, twinClassFieldEntity);
            }
            for (var twinClassFieldId : fields.keySet()) {
                if (SystemIdLookup.isSystemField(twinClassFieldId)) {
                    TwinClassFieldEntity twinClassFieldEntity = twinClassFieldService.getBaseField(twinClassFieldId);
                    serializeFieldValue(twinEntity, fields, twinChangesCollector, twinClassFieldEntity);
                }
            }
        }
    }

    public void serializeFieldValue(TwinEntity twinEntity, Map<UUID, FieldValue> fields, TwinChangesCollector twinChangesCollector, TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        var fieldValue = getFieldValueSafe(fields, twinClassFieldEntity);
        serializeFieldValue(twinEntity, fieldValue, twinChangesCollector);
    }

    public void serializeFieldValue(TwinEntity twinEntity, FieldValue fieldValue, TwinChangesCollector twinChangesCollector) throws ServiceException {
        if (fieldValue == null || fieldValue.isUndefined()) //hope all fields are already initiated
            return;
        var fieldTyper = featurerService.getFeaturer(fieldValue.getTwinClassField().getFieldTyperFeaturerId(), FieldTyper.class);
        fieldTyper.serializeValue(twinEntity, fieldValue, twinChangesCollector);
    }

    public void updateTwinFields(TwinEntity twinEntity, List<FieldValue> values) throws ServiceException {
        TwinChangesCollector twinChangesCollector = new TwinChangesCollector();
        updateTwinFields(twinEntity, values, twinChangesCollector);
        twinChangesService.applyChanges(twinChangesCollector);
    }

    public void updateTwinFields(TwinEntity twinEntity, List<FieldValue> values, TwinChangesCollector twinChangesCollector) throws ServiceException {
        TwinField twinField;
        for (FieldValue fieldValue : values) {
            twinField = wrapField(twinEntity, fieldValue.getTwinClassField());
            serializeFieldValue(twinEntity, fieldValue, twinChangesCollector);
        }
    }

    // transactional entry points: without an outer tx the pg_advisory_xact_lock in TwinSortOrderService
    // releases at statement end (silently no-op) and reorder+renumber writes lose their atomicity.
    // Internal self-calls bypass the proxy and join the caller tx; external callers join via REQUIRED.
    @Transactional(rollbackFor = Throwable.class)
    public void updateTwin(TwinUpdate twinUpdate) throws ServiceException {
        updateTwin(List.of(twinUpdate), false);
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinEntity> updateTwin(List<TwinUpdate> twinUpdates, boolean validateAll) throws ServiceException {
        TwinChangesCollector twinChangesCollector = new TwinChangesCollector();
        updateTwin(twinUpdates, twinChangesCollector, validateAll);
        twinChangesService.applyChanges(twinChangesCollector);
        return twinUpdates.stream().map(TwinUpdate::getDbTwinEntity).map(TwinEntity::resetCalculatedFields).toList();
    }

    @Transactional(rollbackFor = Throwable.class)
    public void updateTwin(List<TwinUpdate> twinUpdates, TwinChangesCollector twinChangesCollector, boolean validateAll) throws ServiceException {
        TwinBatchFieldValidationException batchFieldValidationException = null;
        var twinUpdatesWithFields = twinUpdates.stream().filter(twinUpdate -> MapUtils.isNotEmpty(twinUpdate.getFields())).map(TwinUpdate::getDbTwinEntity).toList();
        loadFieldEditability(twinUpdatesWithFields);
        // Preload all field storages for the whole batch in one query per storage type;
        // per-twin singleton loads in validate/dropUnchangedFields then become no-ops.
        loadFieldsValues(twinUpdatesWithFields);
        checkUpdatePermissionBatch(twinUpdates);
        // batch mode: collect reorder moves, apply once after the loop (one level lock + load per level)
        Kit<TwinUpdate, UUID> sortOrderMoves = twinUpdates.size() > 1
                ? new Kit<>(TwinSortOrderService.TWIN_UPDATE_KEY, DuplicateKeyMode.REPLACE)
                : null;
        for (TwinUpdate twinUpdate : twinUpdates) {
            if (!twinUpdate.isChanged()) continue;
            ChangesRecorder<TwinEntity, TwinEntity> changesRecorder = new ChangesRecorder<>(
                    twinUpdate.getDbTwinEntity(),
                    twinUpdate.getTwinEntity(),
                    twinUpdate.getDbTwinEntity(),
                    twinChangesCollector.getHistoryCollector(twinUpdate.getDbTwinEntity()));
            try {
                updateTwin(twinUpdate, twinChangesCollector, changesRecorder, sortOrderMoves);
            } catch (TwinFieldValidationException validationException) {
                if (batchFieldValidationException == null)
                    batchFieldValidationException = new TwinBatchFieldValidationException(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT);
                batchFieldValidationException.addInvalidFields(validationException.getTwinId(), validationException.getInvalidFields());
                if (!validateAll || twinUpdates.size() == 1) {
                    break;
                }
            }
        }
        if (batchFieldValidationException != null) {
            throw batchFieldValidationException;
        }
        if (sortOrderMoves != null && sortOrderMoves.isNotEmpty())
            twinSortOrderService.reorderTwins(sortOrderMoves);
        twinRecomputeService.triggerAffected(twinChangesCollector);
    }

    public void updateTwin(TwinUpdate twinUpdate, TwinChangesCollector twinChangesCollector, ChangesRecorder<TwinEntity, ?> twinChangesRecorder) throws ServiceException {
        updateTwin(twinUpdate, twinChangesCollector, twinChangesRecorder, null);
    }

    /**
     * @param sortOrderMoves optional batch collector: when not null, the reorder move is collected
     *                       there instead of being executed inline (caller applies the batch via
     *                       {@link TwinSortOrderService#reorderTwins} once)
     */
    public void updateTwin(TwinUpdate twinUpdate, TwinChangesCollector twinChangesCollector, ChangesRecorder<TwinEntity, ?> twinChangesRecorder, Kit<TwinUpdate, UUID> sortOrderMoves) throws ServiceException {
        if (!twinUpdate.isChanged())
            return;
        if (twinUpdate.isCheckEditPermission())
            checkUpdatePermissionBatch(Collections.singletonList(twinUpdate));
        if (twinUpdate.getTwinEntity().getTwinClassId() == null && twinUpdate.getDbTwinEntity() != null) {
            twinUpdate.getTwinEntity()
                    .setTwinClassId(twinUpdate.getDbTwinEntity().getTwinClassId())
                    .setTwinClass(twinUpdate.getDbTwinEntity().getTwinClass());
        }
        tryToFinalizeSketch(twinUpdate);
        runFactoryOnUpdate(twinUpdate, twinChangesCollector);
        checkNameUniqueness(twinUpdate.getTwinEntity());
        updateTwinBasics(twinChangesRecorder);
        if (twinChangesRecorder.hasChanges())
            twinChangesCollector.add((Identifiable) twinChangesRecorder.getRecorder());
        if (MapUtils.isNotEmpty(twinUpdate.getFields())) {
            loadFieldEditability(twinUpdate.getDbTwinEntity());
            validateFieldsOnUpdate(twinUpdate);
            updateTwinFields(twinChangesRecorder.getDbEntity(), twinUpdate.getFields().values().stream().toList(), twinChangesCollector);
        }
        attachmentService.cudAttachments(twinUpdate.getDbTwinEntity(), twinUpdate.getAttachmentCUD(), twinChangesCollector);
        twinLinkService.cudTwinLinks(twinUpdate.getDbTwinEntity(), twinUpdate.getTwinLinkCUD(), twinChangesCollector);
        twinMarkerService.addMarkers(twinUpdate.getDbTwinEntity(), twinUpdate.getMarkersAdd(), twinChangesCollector);
        twinMarkerService.deleteMarkers(twinUpdate.getDbTwinEntity(), twinUpdate.getMarkersDelete(), twinChangesCollector);
        twinTagService.updateTwinTags(twinUpdate.getDbTwinEntity(), twinUpdate.getTagsDelete(), twinUpdate.getTagsAddNew(), twinUpdate.getTagsAddExisted(), twinChangesCollector);
        twinFieldAttributeService.cudAttributes(twinUpdate.getDbTwinEntity(), twinUpdate.getTwinFieldAttributeCUD(), twinChangesCollector);
        if (twinUpdate.getAfterTwinId() != null) {
            if (sortOrderMoves != null)
                sortOrderMoves.add(twinUpdate);
            else
                twinSortOrderService.reorderTwins(Kit.singleton(twinUpdate, TwinSortOrderService.TWIN_UPDATE_KEY));
        }
        runFactoryAfterUpdate(twinUpdate, twinChangesCollector);
    }

    private void tryToFinalizeSketch(TwinUpdate twinUpdate) throws ServiceException {
        if (!twinUpdate.getMode().equals(TwinUpdate.Mode.sketchUpdate)) {
            return;
        }
        UUID twinUpdateStatus = twinUpdate.getTwinEntity().getTwinStatusId();
        //perhaps we can finalize the sketch
        if (isAllRequiredFieldsFilled(twinUpdate)) {
            log.info("All required fields for sketch {} is filled", twinUpdate.getDbTwinEntity().logNormal());
            if (twinUpdateStatus == null || twinStatusService.isSketch(twinUpdateStatus)) //perhaps we need to check only if this is initSketchStatus
                setInitStatus(twinUpdate.getTwinEntity());
            twinUpdate.setMode(TwinUpdate.Mode.sketchFinalize);
        } else if (twinUpdate.getTwinEntity().getTwinStatusId() != null
                && !twinStatusService.isSketch(twinUpdateStatus)
                && !twinUpdate.getDbTwinEntity().getTwinStatusId().equals(twinUpdate.getTwinEntity().getTwinStatusId())) {
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_REQUIRED, "{} can not change status to {}, because not all of required fields are filled", twinUpdate.getDbTwinEntity().logDetailed(), twinUpdate.getTwinEntity().getTwinStatusId());
        }
    }

    private boolean isAllRequiredFieldsFilled(TwinUpdate twinUpdate) throws ServiceException {
        var mergedTwinEntity = twinUpdate.getDbTwinEntity();
        if (mergedTwinEntity.getFieldRulesApplyResult() != null && mergedTwinEntity.getFieldRulesApplyResult().getAllRequiredFieldsFilled() != null) {
            return mergedTwinEntity.getFieldRulesApplyResult().getAllRequiredFieldsFilled();
        }
        loadFieldsValues(twinUpdate.getDbTwinEntity());
        var mergedValuesKit = new Kit<>(FieldValue::getTwinClassFieldId, DuplicateKeyMode.REPLACE);
        if (KitUtils.isNotEmpty(mergedTwinEntity.getFieldValuesKit())) {
            mergedValuesKit.addAll(mergedTwinEntity.getFieldValuesKit().getCollection());
        }
        // let's override with updates
        if (MapUtils.isNotEmpty(twinUpdate.getFields())) {
            mergedValuesKit.addAll(twinUpdate.getFields().values());
        }
        return twinFieldRuleExecutionService.checkAllRequired(mergedValuesKit, mergedTwinEntity);
    }

    private boolean isAllRequiredFieldsFilled(TwinCreate twinCreate) throws ServiceException {
        var mergedTwinEntity = twinCreate.getTwinEntity();
        if (mergedTwinEntity.getFieldRulesApplyResult() != null && mergedTwinEntity.getFieldRulesApplyResult().getAllRequiredFieldsFilled() != null) {
            return mergedTwinEntity.getFieldRulesApplyResult().getAllRequiredFieldsFilled();
        }
        return twinFieldRuleExecutionService.checkAllRequired(twinCreate.getFields(), mergedTwinEntity);
    }

    public boolean isAllRequiredFieldsFilled(TwinEntity twinEntity) throws ServiceException {
        if (twinEntity.getFieldRulesApplyResult() != null && twinEntity.getFieldRulesApplyResult().getAllRequiredFieldsFilled() != null) {
            return twinEntity.getFieldRulesApplyResult().getAllRequiredFieldsFilled();
        }
        loadFieldsValues(twinEntity);
        return twinFieldRuleExecutionService.checkAllRequired(twinEntity.getFieldValuesKit(), twinEntity);
    }

    private void runFactoryOnCreate(TwinCreate twinCreate, TwinChangesCollector twinChangesCollector) throws ServiceException {
        if (isReachedCascadeDepth(twinCreate))
            return;
        FactoryLauncher factoryLauncher = twinCreate.getSketchMode() ? FactoryLauncher.onSketchCreate : FactoryLauncher.onTwinCreate;
        twinflowFactoryService.runFactoryOn(twinCreate, factoryLauncher, twinChangesCollector);
    }

    private void runFactoryAfterCreate(TwinCreate twinCreate, TwinChangesCollector twinChangesCollector) throws ServiceException {
        if (twinCreate.getLauncher() != TwinOperation.Launcher.direct) {
            return;
        }
        FactoryLauncher factoryLauncher = twinCreate.getSketchMode() ? FactoryLauncher.afterSketchCreate : FactoryLauncher.afterTwinCreate;
        twinflowFactoryService.runFactoryAfter(twinCreate, twinChangesCollector, factoryLauncher);
    }

    private void runFactoryOnUpdate(TwinUpdate twinUpdate, TwinChangesCollector twinChangesCollector) throws ServiceException {
        if (isReachedCascadeDepth(twinUpdate))
            return;
        FactoryLauncher factoryLauncher = switch (twinUpdate.getMode()) {
            case twinUpdate -> FactoryLauncher.onTwinUpdate;
            case sketchUpdate -> FactoryLauncher.onSketchUpdate;
            case sketchFinalize -> FactoryLauncher.onSketchFinalize;
            default -> null;
        };
        if (factoryLauncher == null)
            return;
        twinflowFactoryService.runFactoryOn(twinUpdate, factoryLauncher, twinChangesCollector);
        if (factoryLauncher.equals(FactoryLauncher.onSketchFinalize)
                && twinUpdate.getTwinEntity().isSketch()) {
            twinUpdate.setMode(TwinUpdate.Mode.sketchFinalizeRestricted);
        }
    }

    private static boolean isReachedCascadeDepth(TwinSave twinSave) {
        // factory fires for direct operations (the cascade origin) and for cascade
        // extras that still have a budget (cascadeDepth > 0). Non-direct operations without a budget
        // are skipped, which stops the cascade.
        if (twinSave.getLauncher() == TwinOperation.Launcher.direct)
            return false;
        if (twinSave.getCascadeDepth() == null)
            return false;
        else if (twinSave.getCascadeDepth() <= 0) {
            log.warn("Factory not fired for on create/update {} because of reached cascade depth limit", twinSave.getTwinEntity().logNormal());
            return true;
        }
        return false;
    }

    private void runFactoryAfterUpdate(TwinUpdate twinUpdate, TwinChangesCollector twinChangesCollector) throws ServiceException {
        if (twinUpdate.getLauncher() != TwinOperation.Launcher.direct) {
            return;
        }
        FactoryLauncher factoryLauncher = switch (twinUpdate.getMode()) {
            case twinUpdate -> FactoryLauncher.afterTwinUpdate;
            case sketchUpdate -> FactoryLauncher.afterSketchUpdate;
            case sketchFinalize -> FactoryLauncher.afterSketchFinalize;
            case sketchFinalizeRestricted -> FactoryLauncher.afterSketchFinalizeRestricted;
        };
        twinflowFactoryService.runFactoryAfter(twinUpdate, twinChangesCollector, factoryLauncher);
    }


    public void updateTwinBasics(ChangesRecorder<TwinEntity, ?> changesRecorder) throws ServiceException {
        updateTwinHead(changesRecorder);
        updateTwinName(changesRecorder);
        updateTwinDescription(changesRecorder);
        updateTwinExternalId(changesRecorder);
        updateTwinAssignee(changesRecorder);
        updateTwinStatus(changesRecorder);
    }

    public void updateTwinAssignee(ChangesRecorder<TwinEntity, ?> changesRecorder) throws ServiceException {
        if (changesRecorder.isChanged("assignerUser", changesRecorder.getDbEntity().getAssignerUserId(), changesRecorder.getUpdateEntity().getAssignerUserId())) {
            UserEntity newAssignee = null;
            if (!UuidUtils.isNullifyMarker(changesRecorder.getUpdateEntity().getAssignerUserId())) {
                newAssignee = changesRecorder.getUpdateEntity().getAssignerUser();
            }
            checkAssignee(changesRecorder.getDbEntity(), newAssignee != null ? newAssignee.getId() : null);
            if (changesRecorder.isHistoryCollectorEnabled()) {
                loadUser(changesRecorder.getDbEntity()); // assignerUser is transient now: history events need the previous assignee
                if (newAssignee != null) {
                    if (changesRecorder.getDbEntity().getAssignerUserId() == null) {
                        changesRecorder.getHistoryCollector().add(historyService.assigneeAssigned(newAssignee));
                    } else {
                        changesRecorder.getHistoryCollector().add(historyService.assigneeChanged(changesRecorder.getDbEntity().getAssignerUser(), newAssignee));
                    }
                } else {
                    changesRecorder.getHistoryCollector().add(historyService.assigneeUnassigned(changesRecorder.getDbEntity().getAssignerUser()));
                }
            }
            if (changesRecorder.getRecorder() instanceof DraftTwinPersistEntity draftTwinPersistEntity)
                draftTwinPersistEntity
                        .setAssignerUserId(changesRecorder.getUpdateEntity().getAssignerUserId()); // we should not nullify value here, because NULLIFY_MARKER will indicate it in draft table
            if (changesRecorder.getRecorder() instanceof TwinEntity twinEntity)
                twinEntity
                        .setAssignerUserId(UuidUtils.nullifyIfNecessary(changesRecorder.getUpdateEntity().getAssignerUserId()))
                        .setAssignerUser(newAssignee);
        }
    }

    public void updateTwinHead(ChangesRecorder<TwinEntity, ?> changesRecorder) throws ServiceException {
        if (changesRecorder.isChanged("headTwinId", changesRecorder.getDbEntity().getHeadTwinId(), changesRecorder.getUpdateEntity().getHeadTwinId())) {
            if (changesRecorder.isHistoryCollectorEnabled())
                changesRecorder.getHistoryCollector().add(historyService.headChanged(changesRecorder.getDbEntity().getHeadTwin(), changesRecorder.getUpdateEntity().getHeadTwin()));
            TwinEntity headTwin = twinHeadService.checkValidHeadForClass(changesRecorder.getUpdateEntity().getHeadTwinId(), changesRecorder.getDbEntity().getTwinClass());
            if (changesRecorder.getRecorder() instanceof DraftTwinPersistEntity draftTwinPersistEntity)
                draftTwinPersistEntity
                        .setHeadTwinId(headTwin.getId()); //todo check permissionSchemaSpace is updated on db level
            if (changesRecorder.getRecorder() instanceof TwinEntity twinEntity) {
                TwinHeadService.setHead(twinEntity, headTwin);
            }
        }
    }

    public void updateTwinDescription(ChangesRecorder<TwinEntity, ?> changesRecorder) {
        if (changesRecorder.isChanged("description", changesRecorder.getDbEntity().getDescription(), changesRecorder.getUpdateEntity().getDescription())) {
            if (changesRecorder.isHistoryCollectorEnabled())
                changesRecorder.getHistoryCollector().add(historyService.descriptionChanged(changesRecorder.getDbEntity().getDescription(), changesRecorder.getUpdateEntity().getDescription()));
            if (changesRecorder.getRecorder() instanceof DraftTwinPersistEntity draftTwinPersistEntity)
                draftTwinPersistEntity
                        .setDescription(changesRecorder.getUpdateEntity().getDescription());
            if (changesRecorder.getRecorder() instanceof TwinEntity twinEntity)
                twinEntity
                        .setDescription(changesRecorder.getUpdateEntity().getDescription());
        }
    }

    public void updateTwinExternalId(ChangesRecorder<TwinEntity, ?> changesRecorder) {
        if (changesRecorder.isChanged(TwinEntity.Fields.externalId, changesRecorder.getDbEntity().getExternalId(), changesRecorder.getUpdateEntity().getExternalId())) {
            if (changesRecorder.isHistoryCollectorEnabled())
                changesRecorder.getHistoryCollector().add(historyService.externalIdChanged(changesRecorder.getDbEntity().getExternalId(), changesRecorder.getUpdateEntity().getExternalId()));
            if (changesRecorder.getRecorder() instanceof DraftTwinPersistEntity draftTwinPersistEntity)
                draftTwinPersistEntity
                        .setExternalId(changesRecorder.getUpdateEntity().getExternalId());
            if (changesRecorder.getRecorder() instanceof TwinEntity twinEntity)
                twinEntity
                        .setExternalId(changesRecorder.getUpdateEntity().getExternalId());
        }
    }

    public void updateTwinName(ChangesRecorder<TwinEntity, ?> changesRecorder) {
        if (changesRecorder.isChanged("name", changesRecorder.getDbEntity().getName(), changesRecorder.getUpdateEntity().getName())) {
            if (changesRecorder.isHistoryCollectorEnabled())
                changesRecorder.getHistoryCollector().add(historyService.nameChanged(changesRecorder.getDbEntity().getName(), changesRecorder.getUpdateEntity().getName()));
            if (changesRecorder.getRecorder() instanceof DraftTwinPersistEntity draftTwinPersistEntity)
                draftTwinPersistEntity
                        .setName(changesRecorder.getUpdateEntity().getName());
            if (changesRecorder.getRecorder() instanceof TwinEntity twinEntity)
                twinEntity
                        .setName(changesRecorder.getUpdateEntity().getName());
        }
    }

    public void updateTwinStatus(ChangesRecorder<TwinEntity, ?> changesRecorder) {
        if (changesRecorder.isChanged("status", changesRecorder.getDbEntity().getTwinStatusId(), changesRecorder.getUpdateEntity().getTwinStatusId())) {
            if (changesRecorder.isHistoryCollectorEnabled())
                changesRecorder.getHistoryCollector().add(historyService.statusChanged(changesRecorder.getDbEntity().getTwinStatus(), changesRecorder.getUpdateEntity().getTwinStatus()));
            if (changesRecorder.getRecorder() instanceof DraftTwinPersistEntity draftTwinPersistEntity)
                draftTwinPersistEntity
                        .setTwinStatusId(changesRecorder.getUpdateEntity().getTwinStatusId())
                        .setTwinStatus(changesRecorder.getUpdateEntity().getTwinStatus());
            if (changesRecorder.getRecorder() instanceof TwinEntity twinEntity)
                twinEntity
                        .setTwinStatusId(changesRecorder.getUpdateEntity().getTwinStatusId())
                        .setTwinStatus(changesRecorder.getUpdateEntity().getTwinStatus());
        }
    }

    @Transactional
    public void changeStatus(Collection<TwinEntity> twinEntityList, TwinStatusEntity newStatus) throws ServiceException {
        TwinChangesCollector twinChangesCollector = new TwinChangesCollector();
        for (TwinEntity twinEntity : twinEntityList) {
            if (twinChangesCollector.collectIfChanged(twinEntity, "status", twinEntity.getTwinStatusId(), newStatus.getId())) {
                twinChangesCollector.getHistoryCollector(twinEntity).add(historyService.statusChanged(twinEntity.getTwinStatus(), newStatus));
                twinEntity
                        .setTwinStatusId(newStatus.getId())
                        .setTwinStatus(newStatus);
            }
        }
        twinChangesService.applyChanges(twinChangesCollector);
    }

//    @Transactional
//    public void updateTwinFields(TwinEntity twinEntity, List<FieldValue> values) throws ServiceException {
//        List<TwinFieldEntity> twinFieldEntityList = new ArrayList<>();
//        TwinFieldEntity twinFieldEntity;
//        ChangesHelper twinChangesHelper = new ChangesHelper();
//        EntitiesChangesHelper entitiesChangesHelper = new EntitiesChangesHelper();
//        for (FieldValue fieldValue : values) {
//            ChangesHelper fieldChangesHelper = new ChangesHelper();
//            twinFieldEntity = findTwinFieldIncludeMissing(twinEntity.getId(), fieldValue.getTwinClassField());
//            var fieldTyper = featurerService.getFeaturer(twinFieldEntity.getTwinClassField().getFieldTyperFeaturerId(), FieldTyper.class);
//            fieldTyper.serializeValue(twinFieldEntity, fieldValue, fieldChangesHelper);
//            if (fieldChangesHelper.hasChanges()) {
//                twinFieldEntityList.add(twinFieldEntity);
//                twinChangesHelper.addAll(fieldChangesHelper);
//            }
//        }
//        saveTwinFields(twinFieldEntityList, twinChangesHelper);
//    }

    public TwinEntity loadSpaceForTwin(TwinEntity twinEntity) throws ServiceException {
        if (twinEntity.getSpaceTwin() != null)
            return twinEntity.getSpaceTwin();
        loadHead(twinEntity);
        if (twinEntity.getHeadTwin() == null)
            return null;
        twinEntity.setSpaceTwin(findSpaceForTwin(twinEntity, twinEntity.getHeadTwin(), 10));
        return twinEntity.getSpaceTwin();
    }

    public TwinEntity loadHead(TwinEntity twinEntity) throws ServiceException {
        loadHead(Collections.singletonList(twinEntity));
        return twinEntity.getHeadTwin();
    }

    public void loadHead(Collection<TwinEntity> srcCollection) throws ServiceException {
        load(srcCollection,
                TwinEntity::getHeadTwinId,
                TwinEntity::getHeadTwin,
                TwinEntity::setHeadTwin);
    }

    public void loadPermissionSchema(TwinEntity src) throws ServiceException {
        if (src == null || src.getPermissionSchema() != null)
            return;
        loadPermissionSchema(Collections.singletonList(src));
    }

    public void loadPermissionSchema(Collection<TwinEntity> srcCollection) throws ServiceException {
        permissionSchemaService.load(srcCollection,
                TwinEntity::getPermissionSchemaId,
                TwinEntity::getPermissionSchema,
                TwinEntity::setPermissionSchema);
    }

    //todo think over concat logic with load method
    public Collection<TwinEntity> getHead(Collection<TwinEntity> srcCollection) throws ServiceException {
        return srcCollection.stream().map(TwinEntity::getHeadTwin).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    public void loadSegments(TwinEntity twinEntity) {
        loadSegments(Collections.singletonList(twinEntity));
    }

    public void loadSegments(Collection<TwinEntity> srcCollection) {
        Kit<TwinEntity, UUID> needLoad = new Kit<>(TwinEntity::getId);
        for (var twin : srcCollection) {
            if (twin.getSegments() != null) {
                continue;
            } else if (Boolean.FALSE.equals(twin.getTwinClass().getHasSegment())) {
                twin.setSegments(Kit.EMPTY);
            }
            needLoad.add(twin);
        }
        if (KitUtils.isEmpty(needLoad))
            return;
        KitGrouped<TwinEntity, UUID, UUID> segments = new KitGrouped<>(
                twinRepository.findSegments(needLoad.getIdSet()), TwinEntity::getId, TwinEntity::getHeadTwinId);
        for (var twin : needLoad) {
            if (segments.containsGroupedKey(twin.getId())) {
                twin.setSegments(new Kit<>(segments.getGrouped(twin.getId()), TwinEntity::getId));
            } else {
                twin.setSegments(Kit.EMPTY);
            }
        }
    }

    protected TwinEntity findSpaceForTwin(TwinEntity twinEntity, TwinEntity headTwin, int recursionDepth) throws ServiceException {
        if (headTwin == null)
            return null;
        else if (headTwin.getTwinClass().isSpace())
            return headTwin;
        else if (recursionDepth == 0) {
            log.warn("Can not detect space for " + twinEntity.logShort());
            return null;
        } else {
            loadHead(headTwin);
            return findSpaceForTwin(twinEntity, headTwin.getHeadTwin(), recursionDepth - 1);
        }
    }

    public void updateField(TwinField twinField, FieldValue fieldValue) throws ServiceException {
        TwinChangesCollector twinChangesCollector = new TwinChangesCollector();
        serializeFieldValue(twinField.getTwin(), fieldValue, twinChangesCollector);
        twinChangesService.applyChanges(twinChangesCollector);
    }

    public void cloneTwinFieldListAndSave(TwinEntity srcTwin, TwinEntity dstTwinEntity) throws ServiceException {
        TwinChangesCollector twinChangesCollector = new TwinChangesCollector();
        cloneTwinFields(srcTwin, dstTwinEntity, twinChangesCollector);
        twinChangesService.applyChanges(twinChangesCollector);
        //todo do we need to clone links and attachments?
    }

    public void cloneTwinFields(TwinEntity srcTwin, TwinEntity dstTwinEntity, TwinChangesCollector twinChangesCollector) throws ServiceException {
        loadTwinFields(srcTwin);
        if (KitUtils.isNotEmpty(srcTwin.getTwinFieldSimpleKit())) {
            for (TwinFieldSimpleEntity twinFieldEntity : srcTwin.getTwinFieldSimpleKit().getCollection()) {
                TwinFieldSimpleEntity duplicateTwinFieldBasicEntity = twinFieldEntity.cloneFor(dstTwinEntity);
                twinChangesCollector.add(duplicateTwinFieldBasicEntity);
            }
        }
        if (KitUtils.isNotEmpty(srcTwin.getTwinFieldSimpleNonIndexedKit())) {
            for (TwinFieldSimpleNonIndexedEntity twinFieldSimpleNonIndexedEntity : srcTwin.getTwinFieldSimpleNonIndexedKit().getCollection()) {
                TwinFieldSimpleNonIndexedEntity duplicateTwinFieldNonIndexedEntity = twinFieldSimpleNonIndexedEntity.cloneFor(dstTwinEntity);
                twinChangesCollector.add(duplicateTwinFieldNonIndexedEntity);
            }
        }
        if (KitUtils.isNotEmpty(srcTwin.getTwinFieldUserKit())) {
            for (TwinFieldUserEntity twinFieldUserEntity : srcTwin.getTwinFieldUserKit().getCollection()) {
                TwinFieldUserEntity duplicateTwinFieldUserEntity = twinFieldUserEntity.cloneFor(dstTwinEntity);
                twinChangesCollector.add(duplicateTwinFieldUserEntity);
            }
        }
        if (KitUtils.isNotEmpty(srcTwin.getTwinFieldDatalistKit())) {
            for (TwinFieldDataListEntity twinFieldDatalistEntity : srcTwin.getTwinFieldDatalistKit().getCollection()) {
                TwinFieldDataListEntity duplicateTwinFieldUserEntity = twinFieldDatalistEntity.cloneFor(dstTwinEntity);
                twinChangesCollector.add(duplicateTwinFieldUserEntity);
            }
        }
        if (KitUtils.isNotEmpty(srcTwin.getTwinFieldI18nKit())) {
            for (TwinFieldI18nEntity twinFieldEntity : srcTwin.getTwinFieldI18nKit().getCollection()) {
                TwinFieldI18nEntity duplicateTwinFieldI18nEntity = twinFieldEntity.cloneFor(dstTwinEntity);
                twinChangesCollector.add(duplicateTwinFieldI18nEntity);
            }
        }
        if (KitUtils.isNotEmpty(srcTwin.getTwinFieldBooleanKit())) {
            for (TwinFieldBooleanEntity twinFieldBooleanEntity : srcTwin.getTwinFieldBooleanKit().getCollection()) {
                TwinFieldBooleanEntity duplicateTwinFieldBooleanEntity = twinFieldBooleanEntity.cloneFor(dstTwinEntity);
                twinChangesCollector.add(duplicateTwinFieldBooleanEntity);
            }
        }
        if (KitUtils.isNotEmpty(srcTwin.getTwinFieldTimestampKit())) {
            for (TwinFieldTimestampEntity twinFieldTimestampEntity : srcTwin.getTwinFieldTimestampKit().getCollection()) {
                TwinFieldTimestampEntity duplicateTwinFieldTimestampEntity = twinFieldTimestampEntity.cloneFor(dstTwinEntity);
                twinChangesCollector.add(duplicateTwinFieldTimestampEntity);
            }
        }
        if (KitUtils.isNotEmpty(srcTwin.getTwinFieldTwinClassKit())) {
            for (TwinFieldTwinClassEntity twinFieldTwinClassEntity : srcTwin.getTwinFieldTwinClassKit().getCollection()) {
                TwinFieldTwinClassEntity duplicateTwinFieldTwinClassEntity = twinFieldTwinClassEntity.cloneFor(dstTwinEntity);
                twinChangesCollector.add(duplicateTwinFieldTwinClassEntity);
            }
        }
    }

    public TwinEntity duplicateTwin(UUID srcTwinId, UUID newTwinId) throws ServiceException {
        return duplicateTwin(
                findEntity(srcTwinId, EntitySmartService.FindMode.ifEmptyThrows, EntitySmartService.ReadPermissionCheckMode.none),
                newTwinId);
    }

    public TwinEntity duplicateTwin(TwinEntity srcTwin, UUID newTwinId) throws ServiceException {
        if (newTwinId == null)
            newTwinId = UuidUtils.generate();
        TwinEntity duplicateEntity = fillDuplicate(srcTwin, newTwinId);
        duplicateEntity = createTwin(duplicateEntity);
        cloneTwinFieldListAndSave(srcTwin, duplicateEntity);
        twinStatusTriggerService.runTwinStatusTriggers(duplicateEntity, null, duplicateEntity.getTwinStatus());
        return duplicateEntity;
    }

    public TwinDuplicate createDuplicateTwin(UUID srcTwinId, UUID newTwinId) throws ServiceException {
        return createDuplicateTwin(
                findEntity(srcTwinId, EntitySmartService.FindMode.ifEmptyThrows, EntitySmartService.ReadPermissionCheckMode.none),
                newTwinId);
    }

    public TwinDuplicate createDuplicateTwin(TwinEntity srcTwin, UUID newTwinId) throws ServiceException {
        TwinDuplicate twinDuplicate = new TwinDuplicate();
        TwinChangesCollector twinChangesCollector = new TwinChangesCollector();
        TwinEntity duplicateEntity = fillDuplicate(srcTwin, newTwinId);
        validateAndCollect(duplicateEntity, twinChangesCollector);
        cloneTwinFields(srcTwin, duplicateEntity, twinChangesCollector);
        twinDuplicate.setDuplicate(duplicateEntity);
        twinDuplicate.setChangesCollector(twinChangesCollector);
        return twinDuplicate;
    }

    @NotNull
    private TwinEntity fillDuplicate(TwinEntity srcTwin, UUID newTwinId) throws ServiceException {
        TwinEntity duplicateEntity = srcTwin.clone();
        fillOwner(duplicateEntity);
        duplicateEntity
                .setId(newTwinId)
                .setCreatedByUserId(authService.getApiUser().getUserId())
                .setCreatedAt(null) // no sense to use created at from original twin
                .setSortOrder(null); // duplicate is not manually ordered: copied key would clash with the source twin in the same head level
        if (duplicateEntity.getAssignerUserId() == null && Boolean.TRUE.equals(duplicateEntity.getTwinClass().getAssigneeRequired())) {
            duplicateEntity
                    .setAssignerUserId(authService.getApiUser().getUserId())
                    .setAssignerUser(authService.getApiUser().getUser());
        }
        return duplicateEntity;
    }

    @Transactional
    public void saveDuplicateTwin(TwinDuplicate twinDuplicate) throws ServiceException {
        twinStatusTriggerService.runTwinStatusTriggers(twinDuplicate.getDuplicate(), null, twinDuplicate.getDuplicate().getTwinStatus(), twinDuplicate.getChangesCollector());
        twinChangesService.applyChanges(twinDuplicate.getChangesCollector());
    }

    public void loadFieldsValues(TwinEntity src) throws ServiceException {
        if (src.getFieldValuesKit() != null)
            return;
        loadTwinFields(src);
        src.setFieldValuesKit(new Kit<>(FieldValue::getTwinClassFieldId));
        twinClassFieldService.loadTwinClassFields(src.getTwinClass());
        if (src.getTwinClass().getTwinClassFieldKit().isEmpty())
            return; // just empty kit
        FieldValue fieldValue;
        for (TwinClassFieldEntity twinClassFieldEntity : src.getTwinClass().getTwinClassFieldKit().getCollection()) {
            fieldValue = deserializeValue(wrapField(src, twinClassFieldEntity));
            src.getFieldValuesKit().add(fieldValue);
        }
    }

    public void loadFieldsValues(Collection<TwinEntity> twinEntityList) throws ServiceException {
        Map<UUID, TwinEntity> needLoad = new HashMap<>();
        for (TwinEntity twinEntity : twinEntityList)
            if (twinEntity.getFieldValuesKit() == null)
                needLoad.put(twinEntity.getId(), twinEntity);
        if (needLoad.isEmpty())
            return;
        loadTwinFields(needLoad.values());
        for (Map.Entry<UUID, TwinEntity> entry : needLoad.entrySet())
            loadFieldsValues(entry.getValue());
    }

    public FieldValue createFieldValue(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        FieldTyper fieldTyper = featurerService.getFeaturer(twinClassFieldEntity.getFieldTyperFeaturerId(), FieldTyper.class);
        FieldValue fieldValue = null;
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueText.class)
            fieldValue = new FieldValueText(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueColorHEX.class)
            fieldValue = new FieldValueColorHEX(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueDate.class)
            fieldValue = new FieldValueDate(twinClassFieldEntity, twinClassFieldService.getDateFieldPattern(twinClassFieldEntity));
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueSelect.class)
            fieldValue = new FieldValueSelect(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueUser.class)
            fieldValue = new FieldValueUser(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueLink.class)
            fieldValue = new FieldValueLink(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueInvisible.class)
            fieldValue = new FieldValueInvisible(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueAttachment.class)
            fieldValue = new FieldValueAttachment(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueBase64.class)
            fieldValue = new FieldValueBase64(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueI18n.class)
            fieldValue = new FieldValueI18n(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueBoolean.class)
            fieldValue = new FieldValueBoolean(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueTwinClassList.class)
            fieldValue = new FieldValueTwinClassList(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueLinkSingle.class)
            fieldValue = new FieldValueLinkSingle(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueSelectSingle.class)
            fieldValue = new FieldValueSelectSingle(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueUserSingle.class)
            fieldValue = new FieldValueUserSingle(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueStatus.class)
            fieldValue = new FieldValueStatus(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueTwinClassSingle.class)
            fieldValue = new FieldValueTwinClassSingle(twinClassFieldEntity);
        if (fieldTyper.getValueType(twinClassFieldEntity) == FieldValueId.class)
            fieldValue = new FieldValueId(twinClassFieldEntity);
        if (fieldValue == null)
            throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION, "unknown fieldValue[" + fieldTyper.getValueType(twinClassFieldEntity) + "]");
        return fieldValue.undefine();
    }

    // value types whose string form is a list of entity ids — parsed into FieldValueReference, never into id-only stub entities
    private static final Set<Class<? extends FieldValue>> REFERENCE_VALUE_TYPES = Set.of(
            FieldValueLink.class, FieldValueUser.class, FieldValueTwinClassList.class);

    public FieldValue createFieldValue(UUID twinClassFieldEntityId, String value) throws ServiceException {
        return createFieldValue(twinClassFieldService.findEntitySafe(twinClassFieldEntityId), value);
    }

    public FieldValue createFieldValue(TwinClassFieldEntity twinClassFieldEntity, String value) throws ServiceException {
        // Single-value resolve by design: a one-off call for one field (filler params, service code) costs one
        // query per referenced type — N = 1, not an N+1 loop. Batch callers (REST reverse mapping) must use
        // parseFieldValue + materializeFieldValues to keep the whole batch at one query per entity type.
        return materializeFieldValue(parseFieldValue(twinClassFieldEntity, value));
    }

    /**
     * Parses a string field value WITHOUT loading the referenced entities: reference types (link, user, twin
     * class list) with ids come back as {@link FieldValueReference} — a pure id carrier with no entity accessors.
     * A null or empty reference is born already cleared: there are no ids to load, and a carrier left in place
     * survives materialize and fails the serialize cast. Simple types are returned fully parsed. Callers
     * iterating a batch must finish with {@link #materializeFieldValues} over the whole batch before using the values.
     */
    public FieldValue parseFieldValue(TwinClassFieldEntity twinClassFieldEntity, String value) throws ServiceException {
        Class<? extends FieldValue> valueType = twinClassFieldService.fieldValueType(twinClassFieldEntity);
        if (REFERENCE_VALUE_TYPES.contains(valueType)) {
            List<UUID> ids = parseReferenceUuidList(twinClassFieldEntity, value);
            if (ids.isEmpty())
                return createFieldValue(twinClassFieldEntity).clear();
            return new FieldValueReference(twinClassFieldEntity, valueType, ids);
        }
        var fieldValue = createFieldValue(twinClassFieldEntity);
        setFieldValue(fieldValue, value);
        return fieldValue;
    }

    private List<UUID> parseReferenceUuidList(TwinClassFieldEntity twinClassFieldEntity, String value) throws ServiceException {
        if (value == null)
            return new ArrayList<>(); // null input clears the value, mirroring the old setFieldValue(null) -> clear()
        List<UUID> ids = new ArrayList<>();
        for (String id : value.split(LIST_SPLITTER)) {
            if (StringUtils.isEmpty(id))
                continue;
            UUID uuid;
            try {
                uuid = UUID.fromString(id);
            } catch (Exception e) {
                throw new ServiceException(ErrorCodeTwins.UUID_UNKNOWN, twinClassFieldEntity.logShort() + " incorrect reference UUID[" + id + "]");
            }
            if (UuidUtils.isNullifyMarker(uuid))
                return new ArrayList<>(); // nullify marker clears the whole value, mirroring FieldValueCollection.add
            ids.add(uuid);
        }
        return ids;
    }

    public FieldValue materializeFieldValue(FieldValue fieldValue) throws ServiceException {
        return materializeFieldValues(new ArrayList<>(List.of(fieldValue))).getFirst();
    }

    /**
     * Bulk-replaces {@link FieldValueReference} entries with concrete values carrying LOADED entities — the
     * second, batch-level phase of the parse/materialize split. One query per entity type for the whole batch
     * (no N+1); a missing referenced id fails fast here instead of surfacing later in serialize.
     * <p>
     * Mutates the given list IN PLACE (references are swapped for concrete values — a FieldValueReference
     * cannot become a FieldValueLink, the entry itself is replaced) and returns the same list, so the call
     * composes. The list must be mutable.
     */
    public List<FieldValue> materializeFieldValues(List<FieldValue> values) throws ServiceException {
        if (values == null || values.isEmpty())
            return values;
        LoadedReferences loaded = loadReferences(values);
        if (loaded == EMPTY_REFERENCES)
            return values;
        for (int i = 0; i < values.size(); i++) {
            if (values.get(i) instanceof FieldValueReference reference)
                values.set(i, buildReferencedValue(reference, loaded));
        }
        return values;
    }

    /**
     * Grouped variant for batch flows (e.g. every TwinCreate of a mapped batch, each with its own fields kit):
     * the SAME single bulk load shared across all groups — one query per entity type for the whole batch,
     * with the in-place replacement applied per group.
     */
    public void materializeFieldValues(Collection<Map<UUID, FieldValue>> fieldGroups) throws ServiceException {
        List<FieldValue> allValues = new ArrayList<>();
        for (Map<UUID, FieldValue> group : fieldGroups)
            if (MapUtils.isNotEmpty(group))
                allValues.addAll(group.values());
        if (allValues.isEmpty())
            return;
        LoadedReferences loaded = loadReferences(allValues);
        if (loaded == EMPTY_REFERENCES)
            return;
        for (Map<UUID, FieldValue> group : fieldGroups) {
            if (MapUtils.isEmpty(group))
                continue;
            for (Map.Entry<UUID, FieldValue> entry : group.entrySet()) {
                if (entry.getValue() instanceof FieldValueReference reference)
                    //materialization swaps the instance - carry the payload origin over to the built value
                    group.put(entry.getKey(), buildReferencedValue(reference, loaded).setUserProvided(reference.isUserProvided()));
            }
        }
    }

    private record LoadedReferences(Map<UUID, TwinEntity> twins, Map<UUID, UserEntity> users,
                                    Map<UUID, TwinClassEntity> twinClasses) {
    }

    private static final LoadedReferences EMPTY_REFERENCES = new LoadedReferences(Map.of(), Map.of(), Map.of());

    /**
     * Batch-aware resolution of twin references, shared by {@link #loadReferences} (REST field values) and
     * featurer lookupers (output links): ids generated for the not-yet-persisted twins of the current create
     * batch ({@link TemporalIdContext}) resolve to the batch entities themselves — no DB hit, no permission
     * check (the entity does not exist yet), creation order is handled by extractDependencies; everything
     * else loads strictly ({@code findEntitiesSafe}: ifMissedThrows + read permission check).
     */
    public Map<UUID, TwinEntity> resolveTwinReferences(Collection<UUID> ids) throws ServiceException {
        Map<UUID, TwinEntity> batchTwins = currentBatchTwins();
        Map<UUID, TwinEntity> result = new HashMap<>();
        Set<UUID> toLoad = new LinkedHashSet<>();
        for (UUID id : ids) {
            if (id == null)
                continue;
            TwinEntity batchTwin = batchTwins.get(id);
            if (batchTwin != null)
                result.put(id, batchTwin);
            else
                toLoad.add(id);
        }
        if (!toLoad.isEmpty())
            result.putAll(findEntitiesSafe(toLoad).getMap());
        return result;
    }

    // no active web-request scope (e.g. a background flow) — no create batch, nothing batch-internal to resolve
    private Map<UUID, TwinEntity> currentBatchTwins() {
        try {
            return temporalIdContext.getBatchTwinsById();
        } catch (ScopeNotActiveException e) {
            return Map.of();
        }
    }

    private LoadedReferences loadReferences(Collection<FieldValue> values) throws ServiceException {
        Set<UUID> twinIds = new LinkedHashSet<>();
        Set<UUID> userIds = new LinkedHashSet<>();
        Set<UUID> twinClassIds = new LinkedHashSet<>();
        for (FieldValue value : values) {
            if (!(value instanceof FieldValueReference reference) || reference.getIds() == null)
                continue;
            Class<? extends FieldValue> valueType = reference.getValueType();
            if (valueType == FieldValueLink.class)
                twinIds.addAll(reference.getIds());
            else if (valueType == FieldValueUser.class)
                userIds.addAll(reference.getIds());
            else if (valueType == FieldValueTwinClassList.class)
                twinClassIds.addAll(reference.getIds());
            else
                throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION, valueType + " is not a reference value type");
        }
        if (twinIds.isEmpty() && userIds.isEmpty() && twinClassIds.isEmpty())
            return EMPTY_REFERENCES;
        return new LoadedReferences(
                twinIds.isEmpty() ? Map.of() : resolveTwinReferences(twinIds),
                userIds.isEmpty() ? Map.of() : userService.findEntitiesSafe(userIds).getMap(),
                twinClassIds.isEmpty() ? Map.of() : twinClassService.findEntitiesSafe(twinClassIds).getMap());
    }

    private FieldValue buildReferencedValue(FieldValueReference reference, LoadedReferences loaded) throws ServiceException {
        Class<? extends FieldValue> valueType = reference.getValueType();
        List<UUID> ids = reference.getIds();
        if (valueType == FieldValueLink.class)
            return fill(new FieldValueLink(reference.getTwinClassField()), ids, loaded.twins(), FieldValueLink::add);
        if (valueType == FieldValueUser.class)
            return fill(new FieldValueUser(reference.getTwinClassField()), ids, loaded.users(), FieldValueUser::add);
        if (valueType == FieldValueTwinClassList.class)
            return fill(new FieldValueTwinClassList(reference.getTwinClassField()), ids, loaded.twinClasses(), FieldValueTwinClassList::add);
        throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION, valueType + " is not a reference value type");
    }

    // null ids = UNDEFINED, empty ids = CLEARED, otherwise each loaded entity is added by id.
    // FieldValueCollection and FieldValueCollectionImmutable share the add/clear shape but not the hierarchy — hence the adder.
    private <V extends FieldValue, T> V fill(V value, List<UUID> ids, Map<UUID, T> loaded, BiConsumer<V, T> adder) {
        if (ids == null)
            return value;
        if (ids.isEmpty()) {
            value.clear();
            return value;
        }
        for (UUID id : ids)
            adder.accept(value, loaded.get(id));
        return value;
    }

    public FieldValue createFieldValue(UUID twinClassFieldEntityId, TwinEntity value) throws ServiceException {
        return createFieldValue(twinClassFieldService.findEntitySafe(twinClassFieldEntityId), value);
    }

    public FieldValue createFieldValue(TwinClassFieldEntity twinClassFieldEntity, TwinEntity value) throws ServiceException {
        var fieldValue = createFieldValue(twinClassFieldEntity);
        if (fieldValue instanceof FieldValueLink fieldValueLink)
            fieldValueLink.add(value);
        else if (fieldValue instanceof FieldValueLinkSingle fieldValueLinkSingle)
            fieldValueLinkSingle.setValue(value);
        else
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_TYPE_INCORRECT, twinClassFieldEntity.logShort() + " is not of type link");
        return fieldValue;
    }

    public void setFieldValue(FieldValue fieldValue, String value) throws ServiceException {
        if (value == null) {
            fieldValue.clear();
            return;
        }
        if (fieldValue instanceof FieldValueText fieldValueText)
            fieldValueText.setValue(value);
        if (fieldValue instanceof FieldValueColorHEX fieldValueColorHEX)
            fieldValueColorHEX.setValue(value);
        if (fieldValue instanceof FieldValueDate fieldValueDate)
            fieldValueDate.setDate(value);
        if (fieldValue instanceof FieldValueBoolean fieldValueBoolean)
            fieldValueBoolean.setValue(Boolean.parseBoolean(value));
        if (fieldValue instanceof FieldValueBase64 fieldValueBase64) {
            // Parse the value as JSON to extract name and base64Content
            // For simplicity, we'll assume the value is in the format "name:base64Content"
            if (value != null && value.contains(":")) {
                String[] parts = value.split(":", 2);
                fieldValueBase64.setName(parts[0]);
                fieldValueBase64.setBase64Content(value);
            } else {
                fieldValueBase64.setName("data");
                fieldValueBase64.setBase64Content(value);
            }
        }
        // reference types (link, user, twin class list) are parsed by parseFieldValue into FieldValueReference
        // and materialized by materializeFieldValues — never as id-only stub entities here;
        // select stays on this legacy path: its resolution needs featurer params (dataListId, supportCustomValue)
        if (fieldValue instanceof FieldValueSelect fieldValueSelect) {
            for (String dataListOption : value.split(LIST_SPLITTER)) {
                if (StringUtils.isEmpty(dataListOption)) continue;
                DataListOptionEntity dataListOptionEntity = new DataListOptionEntity();
                if (UuidUtils.isUUID(dataListOption)) {
                    dataListOptionEntity.setId(UUID.fromString(dataListOption));
                } else if (dataListOption.startsWith(FieldTyperList.EXTERNAL_ID_PREFIX)) {
                    dataListOptionEntity.setExternalId(StringUtils.substringAfter(dataListOption, FieldTyperList.EXTERNAL_ID_PREFIX));
                } else {
                    dataListOptionEntity.setOption(dataListOption);
                }
                fieldValueSelect.add(dataListOptionEntity);
            }
        }
        if (fieldValue instanceof FieldValueI18n fieldValueI18n) {
            Map<Locale, String> translations = JsonUtils.jsonToTranslationsMap(value);
            if (translations == null) {
                throw new ServiceException(
                        ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT,
                        fieldValueI18n.getTwinClassField().logShort() + " can't deserialize i18n");
            }
            fieldValueI18n.setTranslations(translations);
        }
    }

    public FieldValue copyToField(FieldValue src, UUID dstTwinClassFieldId) throws ServiceException {
        TwinClassFieldEntity dstTwinClassField = twinClassFieldService.findEntitySafe(dstTwinClassFieldId);
        if (!isCopyable(src.getTwinClassField(), dstTwinClassField))
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT, src.getTwinClassField().logShort()
                    + " value can not be copied to " + dstTwinClassField.logShort());
        return src.clone(dstTwinClassField);
    }

    public void copyToField(FieldValue src, FieldValue dst) throws ServiceException {
        if (!isCopyable(src.getTwinClassField(), dst.getTwinClassField()))
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT, src.getTwinClassField().logShort()
                    + " value can not be copied to " + dst.getTwinClassField().logShort());
        src.copyValueTo(dst);
    }

    //TODO ft params equals(data list scope)
    public boolean isCopyable(TwinClassFieldEntity src, TwinClassFieldEntity dst) throws ServiceException {
        FieldTyper srcFieldTyper = featurerService.getFeaturer(src.getFieldTyperFeaturerId(), FieldTyper.class);
        FieldTyper dstFieldTyper = featurerService.getFeaturer(dst.getFieldTyperFeaturerId(), FieldTyper.class);
        return srcFieldTyper.getValueType(src).equals(dstFieldTyper.getValueType(dst));
    }

    public TwinField getTwinFieldOrNull(TwinEntity twinEntity, UUID twinClassFieldId) throws ServiceException {
        TwinClassFieldEntity twinClassFieldEntity = twinClassFieldService.getTwinClassFieldOrNull(twinEntity.getTwinClass(), twinClassFieldId);
        if (twinClassFieldEntity == null)
            return null;
        return wrapField(twinEntity, twinClassFieldEntity);
    }

    public static boolean isFilled(FieldValue fieldValue) {
        return fieldValue != null && fieldValue.isNotEmpty();
    }

    public KitGrouped<TwinClassFieldEntity, UUID, UUID> findInheritedTwinClassFields(TwinClassEntity twinClassEntity, TwinClassEntity skipFromTwinClass, boolean showUsedOnly) throws ServiceException {
        KitGrouped<TwinClassFieldEntity, UUID, UUID> result = new KitGrouped<>(TwinClassFieldEntity::getId, TwinClassFieldEntity::getTwinClassId);

        if (twinClassEntity.getExtendsTwinClassId() == null) {
            return result;
        }

        twinClassService.loadExtendsTwinClass(twinClassEntity);
        TwinClassEntity extendsTwinClassEntity = twinClassEntity.getExtendsTwinClass();
        twinClassFieldService.loadTwinClassFields(extendsTwinClassEntity);

        if (extendsTwinClassEntity.getTwinClassFieldKit().isEmpty()) {
            return result;
        }
        if (skipFromTwinClass != null) {
            twinClassFieldService.loadTwinClassFields(skipFromTwinClass);
        }
        if (!showUsedOnly) {
            for (TwinClassFieldEntity inheritedTwinClassFieldEntity : extendsTwinClassEntity.getTwinClassFieldKit().getCollection()) {
                if (skipFromTwinClass != null && skipFromTwinClass.getTwinClassFieldKit().containsKey(inheritedTwinClassFieldEntity.getId()))
                    continue;
                result.add(inheritedTwinClassFieldEntity);
            }
        }

        Set<UUID> inheritedTwinClassFieldIds = new HashSet<>();
        Map<TwinFieldStorage, Set<UUID>> inheritedTwinClassFieldIdsByStorage = new HashMap<>();

        for (TwinClassFieldEntity inheritedTwinClassFieldEntity : extendsTwinClassEntity.getTwinClassFieldKit().getCollection()) {
            if (skipFromTwinClass != null && skipFromTwinClass.getTwinClassFieldKit().containsKey(inheritedTwinClassFieldEntity.getId()))
                continue;
            if (Boolean.FALSE.equals(inheritedTwinClassFieldEntity.getInheritable()))
                continue;
            var fieldTyper = featurerService.getFeaturer(inheritedTwinClassFieldEntity.getFieldTyperFeaturerId(), FieldTyper.class);
            TwinFieldStorage twinFieldStorage = fieldTyper.getStorage(inheritedTwinClassFieldEntity);
            inheritedTwinClassFieldIdsByStorage
                    .computeIfAbsent(twinFieldStorage, k -> new HashSet<>())
                    .add(inheritedTwinClassFieldEntity.getId());
        }

        if (inheritedTwinClassFieldIdsByStorage.isEmpty()) {
            return result;
        }

        for (var entry : inheritedTwinClassFieldIdsByStorage.entrySet()) {
            inheritedTwinClassFieldIds.addAll(entry.getKey().findUsedFields(twinClassEntity.getId(), entry.getValue()));
        }
        for (TwinClassFieldEntity twinClassField : extendsTwinClassEntity.getTwinClassFieldKit().getCollection()) {
            if (inheritedTwinClassFieldIds.contains(twinClassField.getId())) {
                result.add(twinClassField);
            }
        }
        return result;
    }

    public void deleteTwinFieldsOfClass(Collection<TwinClassFieldEntity> twinClassFieldsForDeletion, UUID twinClassId) {
        if (CollectionUtils.isEmpty(twinClassFieldsForDeletion))
            return;
        // we should not care about FieldStorage, cause such deletion will do extra cleaning
        List<UUID> twinClassFieldIds = twinClassFieldsForDeletion.stream().map(TwinClassFieldEntity::getId).toList();
        twinFieldSimpleRepository.deleteByTwinSpecOnly_TwinClassIdAndTwinClassFieldIdIn(twinClassId, twinClassFieldIds);
        twinFieldSimpleNonIndexedRepository.deleteByTwinSpecOnly_TwinClassIdAndTwinClassFieldIdIn(twinClassId, twinClassFieldIds);
        twinFieldUserRepository.deleteByTwinSpecOnly_TwinClassIdAndTwinClassFieldIdIn(twinClassId, twinClassFieldIds);
        twinFieldDataListRepository.deleteByTwinSpecOnly_TwinClassIdAndTwinClassFieldIdIn(twinClassId, twinClassFieldIds);
        twinFieldI18nRepository.deleteByTwinSpecOnly_TwinClassIdAndTwinClassFieldIdIn(twinClassId, twinClassFieldIds);
        twinFieldBooleanRepository.deleteByTwinSpecOnly_TwinClassIdAndTwinClassFieldIdIn(twinClassId, twinClassFieldIds);
        twinFieldTwinClassListRepository.deleteByTwinSpecOnly_TwinClassIdAndTwinClassFieldIdIn(twinClassId, twinClassFieldIds);
        twinFieldTimestampRepository.deleteByTwinSpecOnly_TwinClassIdAndTwinClassFieldIdIn(twinClassId, twinClassFieldIds);
        twinFieldDecimalRepository.deleteByTwinSpecOnly_TwinClassIdAndTwinClassFieldIdIn(twinClassId, twinClassFieldIds);

        log.info("Twin class fields [" + StringUtils.join(twinClassFieldIds, ",") + "] perhaps were deleted from all twins of class[" + twinClassId + "]");
    }

    public void convertFieldsForTwinsOfClass(TwinClassEntity twinClassEntity, TwinClassFieldEntity twinClassFieldForReplace, TwinClassFieldEntity twinClassFieldReplacement) throws ServiceException {
        if (!twinClassFieldService.isConvertable(twinClassFieldForReplace, twinClassFieldReplacement)) {
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_INCORRECT_TYPE, twinClassFieldForReplace.logNormal() + " can not be converted to " + twinClassFieldReplacement.logNormal());
        }

        var fieldTyper = featurerService.getFeaturer(twinClassFieldForReplace.getFieldTyperFeaturerId(), FieldTyper.class);
        fieldTyper.getStorage(twinClassFieldForReplace).replaceTwinClassFieldForTwinsOfClass(twinClassEntity.getId(), twinClassFieldForReplace.getId(), twinClassFieldReplacement.getId());
        if (fieldTyper.getStorageType() == TwinFieldStorageSimple.class) {
            twinFieldSimpleRepository.replaceTwinClassFieldForTwinsOfClass(twinClassEntity.getId(), twinClassFieldForReplace.getId(), twinClassFieldReplacement.getId());
        } else if (fieldTyper.getStorageType() == TwinFieldStorageSimpleNonIndex.class) {
            twinFieldSimpleNonIndexedRepository.replaceTwinClassFieldForTwinsOfClass(twinClassEntity.getId(), twinClassFieldForReplace.getId(), twinClassFieldReplacement.getId());
        } else if (fieldTyper.getStorageType() == TwinFieldStorageUser.class) {
            twinFieldUserRepository.replaceTwinClassFieldForTwinsOfClass(twinClassEntity.getId(), twinClassFieldForReplace.getId(), twinClassFieldReplacement.getId());
        } else if (fieldTyper.getStorageType() == TwinFieldStorageDatalist.class) {
            twinFieldDataListRepository.replaceTwinClassFieldForTwinsOfClass(twinClassEntity.getId(), twinClassFieldForReplace.getId(), twinClassFieldReplacement.getId());
        } else if (fieldTyper.getStorageType() == TwinFieldStorageI18n.class) {
            twinFieldI18nRepository.replaceTwinClassFieldForTwinsOfClass(twinClassEntity.getId(), twinClassFieldForReplace.getId(), twinClassFieldReplacement.getId());
        } else if (fieldTyper.getStorageType() == TwinFieldStorageBoolean.class) {
            twinFieldBooleanRepository.replaceTwinClassFieldForTwinsOfClass(twinClassEntity.getId(), twinClassFieldForReplace.getId(), twinClassFieldReplacement.getId());
        } else if (fieldTyper.getStorageType() == TwinFieldStorageTwinClassList.class) {
            twinFieldTwinClassListRepository.replaceTwinClassFieldForTwinsOfClass(twinClassEntity.getId(), twinClassFieldForReplace.getId(), twinClassFieldReplacement.getId());
        } else if (fieldTyper.getStorageType() == TwinFieldStorageTimestamp.class) {
            twinFieldTimestampRepository.replaceTwinClassFieldForTwinsOfClass(twinClassEntity.getId(), twinClassFieldForReplace.getId(), twinClassFieldReplacement.getId());
        } else if (fieldTyper.getStorageType() == TwinFieldStorageDecimal.class) {
            twinFieldDecimalRepository.replaceTwinClassFieldForTwinsOfClass(twinClassEntity.getId(), twinClassFieldForReplace.getId(), twinClassFieldReplacement.getId());
        }
    }

    public String getValueFromTwinClassField(TwinEntity twin, TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        String res = null;

        if (twin == null || twinClassFieldEntity == null) {
            return res;
        }

        var fieldValue = getTwinFieldValue(twin, twinClassFieldEntity.getId());

        if (fieldValue.isEmpty()) {
            res = "";
        } else if (fieldValue instanceof FieldValueText text) {
            res = text.getValue();
        } else if (fieldValue instanceof FieldValueUser user) {
            res = user.getItems().stream()
                    .map(UserEntity::getName)
                    .collect(Collectors.joining(", "));
        } else if (fieldValue instanceof FieldValueSelect select) {
            res = select.getItems().stream()
                    .map(DataListOptionEntity::getOption)
                    .collect(Collectors.joining(", "));
        } else if (fieldValue instanceof FieldValueI18n i18n) {
            res = i18n.getTranslations().get(Locale.getDefault());
        } else if (fieldValue instanceof FieldValueBoolean bool) {
            res = bool.toString();
        } else if (fieldValue instanceof FieldValueTwinClassList classList) {
            res = classList.getItems().stream()
                    .map(entity -> i18nService.translateToLocale(entity.getNameI18NId()))
                    .collect(Collectors.joining(", "));
        }

        return res;
    }

    public TwinStatusEntity getStatusOrFreeze(TwinEntity src) throws ServiceException {
        if (src.getTwinClass().getTwinClassFreezeId() != null) {
            twinClassService.loadFreeze(src.getTwinClass());
            twinClassFreezeService.loadTwinStatus(src.getTwinClass().getTwinClassFreeze());
            return src.getTwinClass().getTwinClassFreeze().getTwinStatus();
        }
        return src.getTwinStatus();
    }

    public boolean checkIsFreezeStatus(TwinEntity src) {
        return src.getTwinClass().getTwinClassFreezeId() != null;
    }

    public void loadEditableFlag(TwinField src) throws ServiceException {
        loadEditableFlag(Collections.singletonList(src));
    }

    public void loadEditableFlag(Collection<TwinField> collection) throws ServiceException {
        // Split into create/update buckets so each is validated against its own action's rules.
        // A TwinField without a twin (e.g. calc-children fields) keeps the legacy EDIT behaviour.
        List<TwinField> create = new ArrayList<>();
        List<TwinField> edit = new ArrayList<>();
        for (TwinField twinField : collection) {
            TwinEntity twin = twinField.getTwin();
            (twin != null && twin.isCreateElseUpdate() ? create : edit).add(twinField);
        }
        loadEditableFlag(create, TwinClassFieldAction.CREATE);
        loadEditableFlag(edit, TwinClassFieldAction.EDIT);
    }

    private void loadEditableFlag(Collection<TwinField> collection, TwinClassFieldAction action) throws ServiceException {
        loadFieldPermissionFlag(
                collection,
                TwinField::getEditable,
                TwinField::setEditable,
                this::resolvedEditPermissionId,
                action,
                TwinEntity::getTwinFieldEditability);
    }

    public void loadViewableFlag(TwinField src) throws ServiceException {
        loadViewableFlag(Collections.singletonList(src));
    }

    public void loadViewableFlag(Collection<TwinField> collection) throws ServiceException {
        loadFieldPermissionFlag(
                collection,
                TwinField::getViewable,
                TwinField::setViewable,
                this::resolvedViewPermissionId,
                TwinClassFieldAction.VIEW,
                TwinEntity::getTwinFieldViewability);
    }

    /**
     * TWINS-992: the edit permission for the field in the context of the given class — from the
     * class-scoped {@code twin_class_field_permission} kit (nearest class with a row wins; a row with a
     * NULL editPermissionId is an explicit "no gate"). No row anywhere in the chain → no permission
     * requirement (the pre-TWINS-992 null-column behaviour). Replaces the former
     * {@code twin_class_field.edit_permission_id} column read.
     */
    private UUID resolvedEditPermissionId(TwinClassEntity twinClass, TwinClassFieldEntity field) {
        var kit = twinClass == null ? null : twinClass.getFieldEditPermissionKit();
        if (kit == null) {
            log.warn("field edit permissions are not loaded for {}", twinClass == null ? "null class" : twinClass.easyLog(EasyLoggable.Level.SHORT));
            return null;
        }
        var row = kit.get(field.getId());
        return row == null ? null : row.getEditPermissionId();
    }

    /**
     * Shared logic for {@link #loadEditableFlag(Collection)} and {@link #loadViewableFlag(Collection)}.
     * Per TwinField:
     * 1. Shortcut — if the twin's accessibility map is already populated (from a prior
     * {@code loadFieldEditability}/{@code loadFieldViewability} call in the same request),
     * take the value from there. No DB hits, no rule evaluation.
     * 2. Otherwise check permission + validation rules for THIS specific field only
     * (not the whole class — that's what the twin-level loaders are for).
     * TWINS-992: rules and edit permissions are class-scoped, so every field resolves against a class
     * context — the twin's class when the TwinField carries a twin, otherwise the field's OWN class
     * (legacy path, e.g. calc-children fields without a twin; own-class rows only, no chain overrides).
     * Rule evaluation is batched per (class, field) — all twins sharing both go into one
     * {@code isValid} call, mirroring {@link #loadFieldAccessibility}.
     */
    private void loadFieldPermissionFlag(Collection<TwinField> collection,
                                        Function<TwinField, Boolean> flagGetter,
                                        BiConsumer<TwinField, Boolean> flagSetter,
                                        BiFunction<TwinClassEntity, TwinClassFieldEntity, UUID> permissionIdGetter,
                                        TwinClassFieldAction action,
                                        Function<TwinEntity, Map<UUID, Boolean>> twinMapGetter) throws ServiceException {
        // Resolve the class context per unique field + load the class-scoped kits once — one DB hit each
        // instead of N. Both loaders are idempotent via null-guards on the class kits.
        Map<UUID, TwinClassFieldEntity> fieldsById = new HashMap<>();
        Map<UUID, TwinClassEntity> classByFieldId = new HashMap<>();
        Map<UUID, TwinClassEntity> classById = new LinkedHashMap<>();
        Map<UUID, Set<UUID>> ownClassFieldIds = new HashMap<>(); // own-class legacy fields, key - classId → fieldIds
        for (var twinField : collection) {
            TwinClassFieldEntity field = twinField.getTwinClassField();
            if (field == null || fieldsById.containsKey(field.getId()))
                continue;
            fieldsById.put(field.getId(), field);
            TwinEntity twin = twinField.getTwin();
            TwinClassEntity contextClass = twin != null ? twin.getTwinClass() : null;
            if (contextClass == null) {
                ownClassFieldIds.computeIfAbsent(field.getTwinClassId(), k -> new HashSet<>()).add(field.getId());
            } else {
                classByFieldId.put(field.getId(), contextClass);
                classById.putIfAbsent(contextClass.getId(), contextClass);
            }
        }
        if (!ownClassFieldIds.isEmpty()) {
            for (var ownClass : twinClassService.findEntitiesSafe(ownClassFieldIds.keySet()).getCollection()) {
                classById.putIfAbsent(ownClass.getId(), ownClass);
                for (UUID fieldId : ownClassFieldIds.get(ownClass.getId()))
                    classByFieldId.put(fieldId, ownClass);
            }
        }
        if (!classById.isEmpty()) {
            twinClassFieldPermissionService.loadClassFieldEditPermissions(classById.values());
            twinClassFieldService.loadFieldActionValidationRules(classById.values());
        }

        // First pass: per-TwinField shortcut and permission check.
        // TwinFields that survive both go into a per-(class, field) bucket for batched rule evaluation.
        Map<UUID, Map<UUID, List<TwinField>>> twinFieldsByClassByField = new HashMap<>();
        for (var twinField : collection) {
            if (flagGetter.apply(twinField) != null) {
                continue;
            }
            TwinEntity twin = twinField.getTwin();
            TwinClassFieldEntity twinClassField = twinField.getTwinClassField();
            UUID fieldId = twinClassField.getId();

            // Shortcut: twin already has a fully-computed accessibility map → just look it up.
            Map<UUID, Boolean> twinMap = twinMapGetter.apply(twin);
            if (twinMap != null) {
                Boolean cached = twinMap.get(fieldId);
                if (cached != null) {
                    flagSetter.accept(twinField, cached);
                    continue;
                }
            }

            // Permission check. hasPermission(twin, perm) short-circuits to true when the user
            // has the global permission, so no separate currentUserHasPermission call needed.
            TwinClassEntity contextClass = classByFieldId.get(fieldId);
            UUID permissionId = permissionIdGetter.apply(contextClass, twinClassField);
            if (permissionId != null && !permissionService.hasPermission(twin, permissionId)) {
                flagSetter.accept(twinField, false);
                continue;
            }

            if (contextClass != null)
                twinFieldsByClassByField
                        .computeIfAbsent(contextClass.getId(), k -> new HashMap<>())
                        .computeIfAbsent(fieldId, k -> new ArrayList<>())
                        .add(twinField);
            else
                flagSetter.accept(twinField, true); // no class context at all — nothing to evaluate
        }

        // Second pass: batch rule evaluation per (class, field).
        for (var classEntry : twinFieldsByClassByField.entrySet()) {
            TwinClassEntity contextClass = classById.get(classEntry.getKey());
            for (var fieldEntry : classEntry.getValue().entrySet()) {
                TwinClassFieldEntity field = fieldsById.get(fieldEntry.getKey());
                List<TwinField> bucket = fieldEntry.getValue();

                List<TwinClassFieldActionValidatorRuleEntity> activeRules = activeRulesFor(contextClass, field, action);
                if (activeRules.isEmpty()) {
                    for (var tf : bucket) {
                        flagSetter.accept(tf, true);
                    }
                    continue;
                }

                Collection<TwinEntity> twins = bucket.stream().map(TwinField::getTwin).toList();
                Map<UUID, ValidationResult> results = twinValidatorSetService.isValid(twins, activeRules);
                for (var tf : bucket) {
                    flagSetter.accept(tf, results.get(tf.getTwin().getId()).isValid());
                }
            }
        }
    }

    public void loadFieldEditability(TwinEntity src) throws ServiceException {
        loadFieldEditability(Collections.singletonList(src));
    }

    public void loadFieldEditability(Collection<TwinEntity> collection) throws ServiceException {
        // Split into create/update buckets so each is validated against its own action's rules.
        List<TwinEntity> create = new ArrayList<>();
        List<TwinEntity> edit = new ArrayList<>();
        for (TwinEntity twin : collection) {
            (twin.isCreateElseUpdate() ? create : edit).add(twin);
        }
        loadFieldEditability(create, TwinClassFieldAction.CREATE);
        loadFieldEditability(edit, TwinClassFieldAction.EDIT);
    }

    /**
     * TWINS-992: derives the public {@link TwinAction#EDIT} flag from the per-field editability maps —
     * present iff at least one field (base or regular) is editable for the user. The class-level EDIT gate
     * (see {@link TwinActionService#loadActions}) is NOT recomputed here: its denial is already reflected
     * in the maps (the blanket in {@link #loadFieldEditability(Collection, TwinClassFieldAction)} marks
     * every field non-editable), so a derived false covers both cases. The cut is silent — no
     * action_restriction_reason row (same as deny-by-default actions).
     * Call after {@link #loadFieldEditability(Collection)}; create-mode twins are skipped (EDIT is an
     * update action).
     */
    public void deriveEditActions(TwinEntity twinEntity) {
        deriveEditActions(Collections.singletonList(twinEntity));
    }

    public void deriveEditActions(Collection<TwinEntity> collection) {
        for (var twin : collection) {
            if (twin.getActions() == null || twin.getTwinFieldEditability() == null || twin.isCreateElseUpdate())
                continue;
            if (!twin.getTwinFieldEditability().containsValue(true))
                twin.getActions().remove(TwinAction.EDIT);
        }
    }

    private void loadFieldEditability(Collection<TwinEntity> collection, TwinClassFieldAction action) throws ServiceException {
        // TWINS-992 blanket: the class-level EDIT gate (twin_action_permission / twin_action_validator_rule,
        // allow-by-default) stays the common gate — when it denies the twin, EVERY field (base and regular)
        // is marked non-editable and nothing is computed per field. loadActions is idempotent (null-guard on
        // twin.actions), so it is safe to ensure it here regardless of the mapper modes.
        if (action == TwinClassFieldAction.EDIT) {
            List<TwinEntity> needActions = collection.stream().filter(t -> t.getActions() == null).toList();
            if (!needActions.isEmpty())
                twinActionService.loadActions(needActions);
            List<TwinEntity> denied = new ArrayList<>();
            List<TwinEntity> allowed = new ArrayList<>();
            for (var twin : collection)
                (twin.getActions().contains(TwinAction.EDIT) ? allowed : denied).add(twin);
            if (!denied.isEmpty()) {
                Map<UUID, TwinClassEntity> deniedClasses = new LinkedHashMap<>();
                for (var twin : denied)
                    deniedClasses.putIfAbsent(twin.getTwinClassId(), twin.getTwinClass());
                twinClassFieldService.loadTwinClassFields(deniedClasses.values());
                List<TwinClassFieldEntity> baseFieldsInScope = twinClassFieldService.getBaseFieldsInEditScope();
                for (var twin : denied) {
                    Map<UUID, Boolean> fieldMap = new HashMap<>();
                    for (var field : twin.getTwinClass().getTwinClassFieldKit())
                        fieldMap.put(field.getId(), false);
                    for (var baseField : baseFieldsInScope)
                        fieldMap.put(baseField.getId(), false);
                    twin.setTwinFieldEditability(fieldMap);
                }
            }
            if (allowed.isEmpty())
                return;
            collection = allowed;
        }
        loadFieldAccessibility(
                collection,
                TwinEntity::getTwinFieldEditability,
                TwinEntity::setTwinFieldEditability,
                this::resolvedEditPermissionId,
                action,
                true,   // checkImmutable — immutable fields cannot be edited
                false); // skipBaseFields — base fields go through normal logic
    }

    public void loadFieldViewability(TwinEntity src) throws ServiceException {
        loadFieldViewability(Collections.singletonList(src));
    }

    public void loadFieldViewability(Collection<TwinEntity> collection) throws ServiceException {
        loadFieldAccessibility(
                collection,
                TwinEntity::getTwinFieldViewability,
                TwinEntity::setTwinFieldViewability,
                this::resolvedViewPermissionId,
                TwinClassFieldAction.VIEW,
                false, // checkImmutable — view is about permission/visibility, not editability
                true); // skipBaseFields — "never filter base" rule
    }

    /**
     * The view permission for the field — still a {@code twin_class_field} column (the TWINS-992 migration
     * moved only the EDIT side into the class-scoped {@code twin_class_field_permission}). Kept as the
     * symmetric counterpart of {@link #resolvedEditPermissionId} so the planned view-side unification is a
     * one-method change: swap this column read for the class-kit lookup.
     */
    private UUID resolvedViewPermissionId(TwinClassEntity twinClass, TwinClassFieldEntity field) {
        return field.getViewPermissionId();
    }

    /**
     * Shared logic for {@link #loadFieldEditability(Collection)} and {@link #loadFieldViewability(Collection)}.
     * For every twin in the collection populates the supplied map (key = fieldId, value = accessible?)
     * with the following rules:
     * - if {@code skipBaseFields}: base fields are always accessible (true)
     * - if {@code checkImmutable}: immutable fields are never accessible (false)
     * - fields without a permission requirement: subject to validation rules only
     * - fields with a permission requirement: user must have it (globally or for the twin),
     * otherwise marked false without rule check
     * - surviving fields are checked against the {@code action} validation rules; failing twins
     * are marked false
     * <p>
     * TWINS-992: the permission id comes from the class context (the edit permission lives in the
     * class-scoped {@code twin_class_field_permission}, the view permission stays a field column), the
     * validation rules are class-scoped too, so the rule-evaluation buckets are keyed by (class, field).
     * The editability path ({@code skipBaseFields == false}) additionally runs the base fields of the
     * owner-approved scope ({@link SystemIds.TwinClassField.Base#EDITABLE_FIELDS_SET}) through the same
     * pipeline — they are global GLOBAL_ANCESTOR rows, absent from the class kit.
     * <p>
     * Per-(twin, permissionId) results are de-duplicated by the request-scoped
     * {@code permissionCheckRequestCache} inside {@link PermissionService#hasPermission}.
     */
    private void loadFieldAccessibility(Collection<TwinEntity> collection,
                                        Function<TwinEntity, Map<UUID, Boolean>> mapGetter,
                                        BiConsumer<TwinEntity, Map<UUID, Boolean>> mapSetter,
                                        BiFunction<TwinClassEntity, TwinClassFieldEntity, UUID> permissionIdGetter,
                                        TwinClassFieldAction action,
                                        boolean checkImmutable,
                                        boolean skipBaseFields) throws ServiceException {
        var needLoad = new KitGroupedObj<>(TwinEntity::getId, TwinEntity::getTwinClassId, TwinEntity::getTwinClass);
        for (var twin : collection) {
            if (mapGetter.apply(twin) == null) {
                needLoad.add(twin);
            }
        }
        if (needLoad.isEmpty())
            return;
        Collection<TwinClassEntity> twinClasses = needLoad.getGroupingObjectMap().values();
        twinClassFieldService.loadTwinClassFields(twinClasses);
        // TWINS-992: class-scoped edit permissions + action validation rules, resolved along the class chains
        twinClassFieldPermissionService.loadClassFieldEditPermissions(twinClasses);
        twinClassFieldService.loadFieldActionValidationRules(twinClasses);

        Map<UUID, TwinClassFieldEntity> fieldsById = new HashMap<>();
        // TWINS-992: the rules are class-scoped, so the validation buckets are keyed by class → field
        Map<UUID, Map<UUID, Set<TwinEntity>>> fieldsForValidationByClass = new HashMap<>();
        List<TwinClassFieldEntity> baseFieldsInScope = skipBaseFields ? null : twinClassFieldService.getBaseFieldsInEditScope();

        for (var twin : needLoad) {
            mapSetter.accept(twin, new HashMap<>());
            TwinClassEntity twinClass = twin.getTwinClass();
            Map<UUID, Boolean> fieldMap = mapGetter.apply(twin);
            Map<UUID, Set<TwinEntity>> classValidationBuckets =
                    fieldsForValidationByClass.computeIfAbsent(twinClass.getId(), k -> new HashMap<>());

            for (var field : twinClass.getTwinClassFieldKit()) {
                if (skipBaseFields && field.isBaseField()) {
                    fieldMap.put(field.getId(), true);
                    continue;
                }
                if (checkImmutable && twinClassFieldService.isImmutable(field)) {
                    fieldMap.put(field.getId(), false);
                    continue;
                }

                UUID permissionId = permissionIdGetter.apply(twinClass, field);
                // hasPermission(twin, perm) already short-circuits to true when the user has the global
                // permission, so we don't need a separate currentUserHasPermission check here.
                if (permissionId != null && !permissionService.hasPermission(twin, permissionId)) {
                    fieldMap.put(field.getId(), false);
                    continue;
                }

                fieldsById.put(field.getId(), field);
                classValidationBuckets.computeIfAbsent(field.getId(), k -> new HashSet<>()).add(twin);
                fieldMap.put(field.getId(), true); // dirty value, can be set to false by rule validation
            }

            // TWINS-992: base fields go through the same pipeline (editability path only — view keeps the
            // "never filter base" rule, see skipBaseFields)
            if (baseFieldsInScope != null) {
                for (var baseField : baseFieldsInScope) {
                    if (checkImmutable && twinClassFieldService.isImmutable(baseField)) {
                        fieldMap.put(baseField.getId(), false);
                        continue;
                    }
                    UUID permissionId = permissionIdGetter.apply(twinClass, baseField);
                    if (permissionId != null && !permissionService.hasPermission(twin, permissionId)) {
                        fieldMap.put(baseField.getId(), false);
                        continue;
                    }
                    fieldsById.put(baseField.getId(), baseField);
                    classValidationBuckets.computeIfAbsent(baseField.getId(), k -> new HashSet<>()).add(twin);
                    fieldMap.put(baseField.getId(), true); // dirty value, can be set to false by rule validation
                }
            }
        }

        if (fieldsForValidationByClass.isEmpty()) {
            return;
        }

        for (var classEntry : fieldsForValidationByClass.entrySet()) {
            TwinClassEntity twinClass = needLoad.getGroupingObject(classEntry.getKey());
            for (var fieldEntry : classEntry.getValue().entrySet()) {
                var field = fieldsById.get(fieldEntry.getKey());
                var twins = fieldEntry.getValue();

                List<TwinClassFieldActionValidatorRuleEntity> activeRules = activeRulesFor(twinClass, field, action);
                if (activeRules.isEmpty()) {
                    for (var twin : twins) {
                        mapGetter.apply(twin).put(field.getId(), true);
                    }
                    continue;
                }

                Map<UUID, ValidationResult> batchResults = twinValidatorSetService.isValid(twins, activeRules);
                for (var twin : twins) {
                    mapGetter.apply(twin).put(field.getId(), batchResults.get(twin.getId()).isValid());
                }
            }
        }
    }

    /**
     * TWINS-992: the active rules for (class, field, action) — from the class-scoped kit resolved by
     * {@link TwinClassFieldService#loadFieldActionValidationRules(Collection)} (nearest class with rules
     * wins, GLOBAL_ANCESTOR = global default). An empty list means "nothing configured" — the field is
     * subject to the permission gate only.
     */
    private List<TwinClassFieldActionValidatorRuleEntity> activeRulesFor(TwinClassEntity twinClass, TwinClassFieldEntity field, TwinClassFieldAction action) {
        var rulesByField = twinClass == null ? null : twinClass.getFieldActionValidatorRules();
        if (rulesByField == null) {
            return List.of();
        }
        var rules = rulesByField.get(field.getId());
        if (rules == null) {
            return List.of();
        }
        var actionRules = rules.getGrouped(action);
        if (CollectionUtils.isEmpty(actionRules)) {
            return List.of();
        }
        return actionRules.stream()
                .filter(TwinClassFieldActionValidatorRuleEntity::isActive)
                .toList();
    }

    public void checkFieldEditable(TwinEntity twin, TwinClassFieldEntity twinClassField) throws ServiceException {
        if (isFieldImmutable(twin, twinClassField)) {
            throw new ServiceException(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE, "{} can not be edited", twinClassField.logNormal());
        }
    }

    public boolean isFieldMutable(TwinEntity twin, TwinClassFieldEntity twinClassField) throws ServiceException {
        return !isFieldImmutable(twin, twinClassField);
    }

    /**
     * TWINS-992: base fields resolve from the editability map exactly like regular fields — the former
     * short-circuit to typer immutability is gone (base fields are in the map since the editability loader
     * walks the owner-approved base-field scope). The undetected fallback stays: a field missing from the
     * map is treated as immutable, loudly.
     */
    public boolean isFieldImmutable(TwinEntity twin, TwinClassFieldEntity twinClassField) throws ServiceException {
        loadFieldEditability(twin);
        if (twin.getTwinFieldEditability().get(twinClassField.getId()) == null) {
            log.warn("undetected editability for field {}", twinClassField.logNormal());
            return true;
        } else if (Boolean.FALSE.equals(twin.getTwinFieldEditability().get(twinClassField.getId()))) {
            return true;
        }
        return false;
    }

    public long countPermissionSchemaMismatches() {
        return twinRepository.countPermissionSchemaMismatches();
    }

    public List<EntryCount> getTwinsCount(Set<UUID> businessAccounts) throws ServiceException {
        return twinRepository.countTwinsInBusinessAccounts(businessAccounts, authService.getApiUser().getDomainId());
    }

    public boolean isRequired(TwinEntity twin, TwinClassFieldEntity twinClassField) {
        return twinFieldRuleExecutionService.isRequired(twin, twinClassField);
    }

    public void loadStatus(TwinEntity entity) throws ServiceException {
        loadStatus(Collections.singletonList(entity));
    }

    public void loadStatus(Collection<TwinEntity> entities) throws ServiceException {
        twinStatusService.load(entities,
                TwinEntity::getTwinStatusId,
                TwinEntity::getTwinStatus,
                TwinEntity::setTwinStatus);
    }

    public void loadUser(TwinEntity entity) throws ServiceException {
        loadUser(Collections.singletonList(entity));
    }

    public void loadUser(Collection<TwinEntity> entities) throws ServiceException {
        userService.load(entities,
                new LoadedField<>(
                        TwinEntity::getOwnerUserId,
                        TwinEntity::getOwnerUser,
                        TwinEntity::setOwnerUser),
                new LoadedField<>(
                        TwinEntity::getAssignerUserId,
                        TwinEntity::getAssignerUser,
                        TwinEntity::setAssignerUser),
                new LoadedField<>(
                        TwinEntity::getCreatedByUserId,
                        TwinEntity::getCreatedByUser,
                        TwinEntity::setCreatedByUser
                ));
    }

    public void loadFlavorDataListOption(TwinEntity entity) throws ServiceException {
        loadFlavorDataListOption(Collections.singletonList(entity));
    }

    public void loadFlavorDataListOption(Collection<TwinEntity> entities) throws ServiceException {
        dataListOptionService.load(entities,
                TwinEntity::getFlavorDataListOptionId,
                TwinEntity::getFlavorDataListOption,
                TwinEntity::setFlavorDataListOption);
    }

    public void loadIconResource(TwinEntity entity) throws ServiceException {
        loadIconResource(Collections.singletonList(entity));
    }

    /**
     * Loads the resolved display icon into the transient field: the twin's own resource, or the twin class
     * fallback (light first, then dark) when the twin has no own icon — the same resolution the twin DTO
     * exposes as iconResourceId (see {@link #resolveIconResourceId(TwinEntity)}).
     */
    public void loadIconResource(Collection<TwinEntity> entities) throws ServiceException {
        resourceService.load(entities,
                this::resolveIconResourceId,
                TwinEntity::getIconResource,
                TwinEntity::setIconResource);
    }

    /**
     * Icon resource id resolved for display: the twin's own icon, or the twin class fallback
     * (icon_light_resource_id first, then icon_dark_resource_id) when the twin has none.
     */
    public UUID resolveIconResourceId(TwinEntity twin) {
        if (twin.getIconResourceId() != null)
            return twin.getIconResourceId();
        TwinClassEntity twinClass = twin.getTwinClass();
        if (twinClass == null)
            return null;
        return twinClass.getIconLightResourceId() != null
                ? twinClass.getIconLightResourceId()
                : twinClass.getIconDarkResourceId();
    }

    public void loadFields(Collection<TwinEntity> twins, Set<TwinClassFieldEntity> twinClassFieldIds) throws ServiceException {
        if (twins == null || twins.isEmpty() || twinClassFieldIds == null || twinClassFieldIds.isEmpty()) {
            return;
        }
        Set<TwinFieldStorage> storages = new LinkedHashSet<>();
        for (TwinClassFieldEntity field : twinClassFieldIds) {
            FieldTyper fieldTyper = featurerService.getFeaturer(field.getFieldTyperFeaturerId(), FieldTyper.class);
            storages.add(fieldTyper.getStorage(field));
        }
        if (storages.isEmpty()) {
            return;
        }
        Kit<TwinEntity, UUID> twinsKit = new Kit<>(twins, TwinEntity::getId);
        for (TwinFieldStorage storage : storages) {
            storage.load(twinsKit);
        }
    }

    @Data
    @Accessors(chain = true)
    public static class TwinCreateResult {
        private TwinEntity createdTwin;
        private List<TwinAliasEntity> twinAliasEntityList;
    }

    @Data
    public static class TwinBatchCreateResult {
        private List<TwinCreateResult> twinCreateResultList = new ArrayList<>();
    }

    @Data
    @Accessors(chain = true)
    public static class TwinUpdateResult {
        private TwinEntity updatedTwin;
    }

    @Data
    public static class CloneFieldsResult {
        List<TwinFieldSimpleEntity> fieldEntityList;
        List<TwinFieldSimpleNonIndexedEntity> fieldNonIndexedEntityList;
        List<TwinFieldDataListEntity> fieldDataListEntityList;
        List<TwinFieldUserEntity> fieldUserEntityList;
        List<TwinFieldI18nEntity> fieldI18nEntityList;
        List<TwinFieldBooleanEntity> fieldBooleanEntityList;
        List<TwinFieldTwinClassEntity> fieldTwinClassListEntityList;

        public CloneFieldsResult add(TwinFieldSimpleEntity cloneTwinFieldEntity) {
            fieldEntityList = CollectionUtils.safeAdd(fieldEntityList, cloneTwinFieldEntity);
            return this;
        }

        public CloneFieldsResult add(TwinFieldSimpleNonIndexedEntity cloneTwinFieldNonIndexedEntity) {
            fieldNonIndexedEntityList = CollectionUtils.safeAdd(fieldNonIndexedEntityList, cloneTwinFieldNonIndexedEntity);
            return this;
        }

        public CloneFieldsResult add(TwinFieldDataListEntity cloneTwinFieldDataListEntity) {
            fieldDataListEntityList = CollectionUtils.safeAdd(fieldDataListEntityList, cloneTwinFieldDataListEntity);
            return this;
        }

        public CloneFieldsResult add(TwinFieldUserEntity cloneTwinFieldUserEntity) {
            fieldUserEntityList = CollectionUtils.safeAdd(fieldUserEntityList, cloneTwinFieldUserEntity);
            return this;
        }

        public CloneFieldsResult add(TwinFieldI18nEntity cloneTwinFieldI18nEntity) {
            fieldI18nEntityList = CollectionUtils.safeAdd(fieldI18nEntityList, cloneTwinFieldI18nEntity);
            return this;
        }

        public CloneFieldsResult add(TwinFieldBooleanEntity cloneTwinFieldBooleanEntity) {
            fieldBooleanEntityList = CollectionUtils.safeAdd(fieldBooleanEntityList, cloneTwinFieldBooleanEntity);
            return this;
        }

        public CloneFieldsResult add(TwinFieldTwinClassEntity twinFieldTwinClassEntity) {
            fieldTwinClassListEntityList = CollectionUtils.safeAdd(fieldTwinClassListEntityList, twinFieldTwinClassEntity);
            return this;
        }
    }

    public static boolean isAssignee(TwinEntity twinEntity, ApiUser apiUser) throws ServiceException {
        return apiUser.getUserId().equals(twinEntity.getAssignerUserId());
    }

    public static boolean isCreator(TwinEntity twinEntity, ApiUser apiUser) throws ServiceException {
        return apiUser.getUserId().equals(twinEntity.getCreatedByUserId());
    }

    public void forceDeleteTwins(UUID businessAccountId) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        UUID domainId = apiUser.getDomainId();

        int deletedCount = twinRepository.deleteAllByBusinessAccountIdAndDomainId(businessAccountId, domainId);
        log.info("{} number of twins were deleted", deletedCount);
    }

    public void validateFieldsOnCreate(TwinCreate twinCreate) throws ServiceException {
        TwinEntity twinEntity = twinCreate.getTwinEntity();
        Map<UUID, FieldValue> fields = twinCreate.getFields();
        loadClass(twinEntity);
        twinClassFieldService.loadTwinClassFields(twinEntity.getTwinClass());
        twinClassFieldService.loadFieldValidators(twinEntity.getTwinClass().getTwinClassFieldKit().getCollection());
        twinFieldRuleExecutionService.applyRules(twinCreate.getFields().values(), twinEntity);
        Map<UUID, String> invalidFieldIds = new HashMap<>();
        List<FieldValidateItem> fieldValidatorItems = new ArrayList<>();
        for (TwinClassFieldEntity twinClassFieldEntity : twinEntity.getTwinClass().getTwinClassFieldKit().getCollection()) {
            var fieldValue = getFieldValueSafe(fields, twinClassFieldEntity);
            boolean isMissed = fieldValue == null || fieldValue.isEmpty();
            if (twinFieldRuleExecutionService.isRequired(twinEntity, twinClassFieldEntity) && isMissed) {
                switch (twinCreate.getCreateStrategy()) {
                    case SKETCH:
                        break; // no need to check required fields
                    case STRICT:
                        log.error("{} is required for {}", twinClassFieldEntity.logNormal(), twinEntity.logShort());
                        invalidFieldIds.put(twinClassFieldEntity.getId(), getErrorMessage(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_REQUIRED, twinClassFieldEntity));
                        break;
                    case AUTO:
                        log.info("{} is required, but missed on create. {} will be created as sketch", twinClassFieldEntity.logNormal(), twinEntity.logShort());
                        twinCreate.setSketchMode(true);
                        break;
                }
            } else if (fieldValue != null && fieldValue.isDefined()) {
                FieldTyper fieldTyper = featurerService.getFeaturer(twinClassFieldEntity.getFieldTyperFeaturerId(), FieldTyper.class);
                var validationResult = fieldTyper.validate(twinEntity, fieldValue);
                if (!validationResult.isValid()) {
                    invalidFieldIds.put(twinClassFieldEntity.getId(), validationResult.getMessage());
                } else {
                    fieldValidatorItems.addAll(twinClassFieldValidatorService.collectItems(twinEntity, fieldValue, fields));
                }
            }
        }
        collectFieldValidatorFailures(fieldValidatorItems, invalidFieldIds);
        if (!invalidFieldIds.isEmpty()) {
            throw new TwinFieldValidationException(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT, twinEntity.getId(), invalidFieldIds);
        }
    }

    /**
     * Drops fields whose incoming value equals storage. Field permission and validation
     * then see only real edits. Full-form clients resend every field.
     * Stored values come batch-preloaded by loadFieldsValues (fieldValuesKit).
     */
    private void dropUnchangedFields(TwinUpdate twinUpdate) throws ServiceException {
        Map<UUID, FieldValue> fields = twinUpdate.getFields();
        if (MapUtils.isEmpty(fields))
            return;
        TwinEntity twin = twinUpdate.getDbTwinEntity();
        if (twin == null || twin.isCreateElseUpdate())
            return;
        var iterator = fields.entrySet().iterator();
        loadFieldsValues(twin);
        while (iterator.hasNext()) {
            FieldValue newValue = iterator.next().getValue();
            if (newValue == null || newValue.isUndefined() || newValue.isCleared() || newValue.isSystemInitialized())
                continue;
            var oldValue = twin.getFieldValuesKit().get(newValue.getTwinClassFieldId());
            FieldTyper fieldTyper = featurerService.getFeaturer(newValue.getTwinClassField().getFieldTyperFeaturerId(), FieldTyper.class);
            if (!fieldTyper.isChanged(twin, oldValue, newValue)) {
                log.debug("{} is unchanged, field permission check will be skipped", newValue.getTwinClassField().logNormal());
                iterator.remove();
            }
        }
    }

    public void validateFieldsOnUpdate(TwinUpdate twinUpdate) throws ServiceException {
        dropUnchangedFields(twinUpdate);
        TwinEntity twinEntity = twinUpdate.getDbTwinEntity();
        Map<UUID, FieldValue> fields = twinUpdate.getFields();
        loadClass(twinEntity);
        twinClassFieldService.loadTwinClassFields(twinEntity.getTwinClass());
        twinClassFieldService.loadFieldValidators(twinEntity.getTwinClass().getTwinClassFieldKit().getCollection());
        Map<UUID, String> invalidFieldIds = new HashMap<>();
        List<FieldValidateItem> fieldValidatorItems = new ArrayList<>();
        for (var entry : fields.entrySet()) {
            var twinClassFieldEntity = twinEntity.getTwinClass().getTwinClassFieldKit().get(entry.getKey());
            if (twinClassFieldEntity == null) {
                invalidFieldIds.put(entry.getKey(), "field with id[" + entry.getKey() + "] is unknown for twinClass[" + twinEntity.getTwinClass().getId() + "]");
                continue;
            }
            var fieldValue = entry.getValue();
            if (fieldValue.isUndefined())
                log.error("{} value is undefined during on update validation", twinClassFieldEntity.logNormal());
            // the required flag will be checked in the fieldTyper
            FieldTyper fieldTyper = featurerService.getFeaturer(twinClassFieldEntity.getFieldTyperFeaturerId(), FieldTyper.class);
            var validationResult = fieldTyper.validate(twinEntity, fieldValue);
            if (!validationResult.isValid()) {
                invalidFieldIds.put(twinClassFieldEntity.getId(), validationResult.getMessage());
            } else {
                fieldValidatorItems.addAll(twinClassFieldValidatorService.collectItems(twinEntity, fieldValue, fields));
            }
        }
        collectFieldValidatorFailures(fieldValidatorItems, invalidFieldIds);
        if (!invalidFieldIds.isEmpty()) {
            throw new TwinFieldValidationException(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT, twinEntity.getId(), invalidFieldIds);
        }
    }

    private void collectFieldValidatorFailures(List<FieldValidateItem> fieldValidatorItems, Map<UUID, String> invalidFieldIds) throws ServiceException {
        if (fieldValidatorItems.isEmpty())
            return;
        twinClassFieldValidatorService.validateFieldValues(fieldValidatorItems);
        for (FieldValidateItem item : fieldValidatorItems) {
            var result = item.getResult();
            if (result == null || result.isValid())
                continue;
            UUID fieldId = item.getValue().getTwinClassField().getId();
            invalidFieldIds.putIfAbsent(fieldId, result.getMessage());
            log.error("{} value failed {}", item.getValue().getTwinClassField().logNormal(), item.getValidatorEntity().logShort());
        }
    }

    private FieldValue getFieldValueSafe(Map<UUID, FieldValue> fields, TwinClassFieldEntity twinClassFieldEntity) {
        if (MapUtils.isEmpty(fields))
            return null;
        return fields.get(twinClassFieldEntity.getId());
    }

    public void loadClass(TwinEntity src) throws ServiceException {
        loadClass(Collections.singletonList(src));
    }

    public void loadClass(Collection<TwinEntity> collection) throws ServiceException {
        twinClassService.load(collection,
                TwinEntity::getTwinClassId,
                TwinEntity::getTwinClass,
                TwinEntity::setTwinClass);
    }

    public String getErrorMessage(ErrorCode errorCode, TwinClassFieldEntity twinClassField) throws ServiceException {
        Hashtable<String, String> context = new Hashtable<>();
        context.put("field.name", i18nService.translateToLocale(twinClassField.getNameI18nId())); //todo think over batch load
        //todo change to errorService call also think over errorCode to twinClassField mapping
        ErrorEntity errorEntity = errorRepository.findByErrorCodeLocal(errorCode.getCode());
        if (errorEntity != null)
            return i18nService.translateToLocale(errorEntity.getClientMsgI18nId(), context);
        else
            return errorCode.getMessage();
    }

    public List<TwinCreateStage> splitOnStages(Collection<TwinCreate> srcCollection) throws ServiceException {
        // Keys here are TwinCreate objects, which are mutable (Lombok @Data on TwinOperation -> TwinEntity,
        // and TwinCreateStage.add() assigns twinEntity.id mid-method). A plain HashMap keys on the
        // Lombok-generated hashCode, so mutating id (or any @Transient Kit on TwinEntity) between put and
        // get moves the key to another bucket and get returns null -> NPE. IdentityHashMap keys on
        // object identity (== / System.identityHashCode) and is unaffected. See TWINS-254 note in TwinSave.
        // newTwinsWithIds stays a plain HashMap: its keys are immutable UUIDs.
        Map<UUID, TwinCreate> newTwinsWithIds = new HashMap<>();

        Map<TwinCreate, Set<TwinCreate>> reverseGraph = new IdentityHashMap<>();
        Map<TwinCreate, Integer> inDegree = new IdentityHashMap<>();

        for (TwinCreate t : srcCollection) {
            reverseGraph.put(t, new HashSet<>());
            inDegree.put(t, 0);
            if (t.getTwinId() != null) {
                newTwinsWithIds.put(t.getTwinId(), t); // collect all new twins with ids
            }
        }

        // --- Build dependencies ---
        for (TwinCreate t : srcCollection) {
            Set<TwinCreate> deps = extractDependencies(t, newTwinsWithIds);

            for (TwinCreate dep : deps) {
                reverseGraph.get(dep).add(t);
                inDegree.put(t, inDegree.get(t) + 1);
            }
        }

        // --- First layer (inDegree = 0) ---
        Queue<TwinCreate> queue = new ArrayDeque<>();

        for (TwinCreate t : srcCollection) {
            if (inDegree.get(t) == 0) {
                queue.add(t);
            }
        }

        List<TwinCreateStage> stages = new ArrayList<>();
        int processedCount = 0;

        // --- Kahn by layers ---
        while (!queue.isEmpty()) {

            int levelSize = queue.size();
            TwinCreateStage stage = new TwinCreateStage(levelSize);

            for (int i = 0; i < levelSize; i++) {
                TwinCreate current = queue.poll();
                stage.add(current);
                processedCount++;

                for (TwinCreate dependent : reverseGraph.get(current)) {
                    int newDegree = inDegree.get(dependent) - 1;
                    inDegree.put(dependent, newDegree);

                    if (newDegree == 0) {
                        queue.add(dependent);
                    }
                }
            }

            stages.add(stage);
        }

        // --- Cycle check ---
        if (processedCount != srcCollection.size()) {
            throw new ServiceException(
                    ErrorCodeTwins.CYCLIC_DEPENDENCY,
                    "Cyclic dependency detected in twin creation batch"
            );
        }

        return stages;
    }

    private Set<TwinCreate> extractDependencies(TwinCreate t, Map<UUID, TwinCreate> newTwinsWithIds) {
        Set<TwinCreate> result = new HashSet<>();
        TwinEntity entity = t.getTwinEntity();

        // --- headTwinId ---
        addIfRefOnNew(entity.getHeadTwinId(), newTwinsWithIds, result);

        // --- links ---
        if (t.getLinksEntityList() != null) {
            for (TwinLinkEntity link : t.getLinksEntityList()) {
                addIfRefOnNew(link.getDstTwinId(), newTwinsWithIds, result);
            }
        }

        // --- fields ---
        if (t.getFields() != null) {
            for (FieldValue value : t.getFields().values()) {
                if (value instanceof FieldValueLink fieldValueLink) {
                    for (var toTwin : fieldValueLink.getItems()) { // items carry the far twins
                        addIfRefOnNew(toTwin.getId(), newTwinsWithIds, result);
                    }
                }
            }
        }

        return result;
    }

    private void addIfRefOnNew(UUID id, Map<UUID, TwinCreate> newTwinsWithIds, Set<TwinCreate> acc) {
        if (id == null) return;
        TwinCreate dep = newTwinsWithIds.get(id);
        if (dep != null) {
            acc.add(dep);
        }
    }

    /**
     * Sorts twin entities in-place by hierarchyTree depth ascending (head/root first), so that within
     * a single save batch a head is always persisted before the twins referencing it via head_twin_id.
     * This keeps the non-deferrable twin_head_twin_id_fk satisfied without a DEFERRABLE constraint.
     * A null/empty hierarchyTree is treated as depth 0 (sorted first). Used by TwinChangesService before
     * saveAllAndFlush.
     */
    public static void sortByHierarchyDepth(List<TwinEntity> twins) {
        if (twins == null || twins.size() <= 1) {
            return;
        }
        twins.sort(Comparator.comparingInt(TwinService::hierarchyTreeDepth));
    }

    private static final Pattern HIERARCHY_TREE_SEPARATOR = Pattern.compile("\\.");

    private static int hierarchyTreeDepth(TwinEntity twin) {
        String hierarchyTree = twin.getHierarchyTree();
        if (hierarchyTree == null || hierarchyTree.isEmpty()) {
            return 0;
        }
        return HIERARCHY_TREE_SEPARATOR.split(hierarchyTree).length;
    }

    public void loadAttachments(TwinEntity src) {
        attachmentService.loadAttachments(src);
    }

    public void loadAttachments(Collection<TwinEntity> srcCollection) {
        attachmentService.loadAttachments(srcCollection);
    }

    public void loadAttachmentsCount(TwinEntity src) {
        attachmentService.loadAttachmentsCount(Collections.singletonList(src));
    }

    public void loadAttachmentsCount(Collection<TwinEntity> srcCollection) {
        attachmentService.loadAttachmentsCount(srcCollection);
    }

    public void loadTwinLinks(TwinEntity src) throws ServiceException {
        twinLinkService.loadTwinLinks(src);
    }

    public void loadTwinLinks(Collection<TwinEntity> srcCollection) throws ServiceException {
        twinLinkService.loadTwinLinks(srcCollection);
    }

    public void loadValidTransitions(TwinEntity src) throws ServiceException {
        twinflowTransitionService.loadValidTransitions(src);
    }

    public void loadValidTransitions(Collection<TwinEntity> srcCollection) throws ServiceException {
        twinflowTransitionService.loadValidTransitions(srcCollection);
    }

    public void loadFaces(TwinEntity src) throws ServiceException {
        faceService.loadFaces(src);
    }

    public void loadFaces(Collection<TwinEntity> srcCollection) throws ServiceException {
        faceService.loadFaces(srcCollection);
    }
}
