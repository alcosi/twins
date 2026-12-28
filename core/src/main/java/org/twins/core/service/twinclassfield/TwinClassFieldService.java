package org.twins.core.service.twinclassfield;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.MultiValuedMap;
import org.apache.commons.collections4.multimap.HashSetValuedHashMap;
import org.cambium.common.CacheEvictCollector;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.common.util.*;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.permission.PermissionRepository;
import org.twins.core.dao.recompute.TwinRecomputeOnFieldEntity;
import org.twins.core.dao.recompute.TwinRecomputeOnFieldRepository;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.*;
import org.twins.core.dao.validator.TwinClassFieldActionValidatorRuleEntity;
import org.twins.core.dao.validator.TwinClassFieldValidatorEntity;
import org.twins.core.dao.validator.TwinClassFieldValidatorRepository;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.twinclass.TwinClassFieldSave;
import org.twins.core.enums.action.TwinClassFieldAction;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.i18n.I18nType;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldinitializer.FieldInitializer;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.FieldTyperDateTime;
import org.twins.core.featurer.fieldtyper.FieldTyperLink;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorage;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.twin.sorter.TwinSorter;
import org.twins.core.service.SystemIdLookup;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.twinvalidator.TwinValidatorSetService;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;


@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Lazy
@RequiredArgsConstructor
public class TwinClassFieldService extends EntitySecureFindServiceImpl<TwinClassFieldEntity> {
    private final TwinClassFieldRepository twinClassFieldRepository;
    private final I18nService i18nService;
    private final EntitySmartService entitySmartService;
    private final PermissionRepository permissionRepository;
    @Lazy
    private final TwinService twinService;
    @Lazy
    private final TwinClassService twinClassService;
    @Lazy
    private final FeaturerService featurerService;
    @Lazy
    private final AuthService authService;
    @Lazy
    private final TwinClassFieldActionValidatorRuleService twinClassFieldActionValidatorRuleService;
    @Lazy
    private final TwinValidatorSetService twinValidatorSetService;
    @Lazy
    private final PermissionService permissionService;
    @Lazy
    private final TwinRecomputeOnFieldRepository twinRecomputeOnFieldRepository;
    @Lazy
    private final TwinClassFieldValidatorRepository twinClassFieldValidatorRepository;

    @Autowired
    private CacheManager cacheManager;
    @Autowired
    private TwinClassRepository twinClassRepository;
    @Autowired
    private TwinClassFieldRuleMapService twinClassFieldRuleMapService;

    @Override
    public CrudRepository<TwinClassFieldEntity, UUID> entityRepository() {
        return twinClassFieldRepository;
    }

    @Override
    public Function<TwinClassFieldEntity, UUID> entityGetIdFunction() {
        return TwinClassFieldEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinClassFieldEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        loadTwinClass(entity);
        if (twinClassService.isOwnerSystemType(entity.getTwinClass()))
            return false;
        if (!entity.getTwinClass().getDomainId().equals(apiUser.getDomain().getId())) {
            EntitySmartService.entityReadDenied(readPermissionCheckMode, entity.easyLog(EasyLoggable.Level.NORMAL) + " is not allowed in domain[" + apiUser.getDomain().easyLog(EasyLoggable.Level.NORMAL));
            return true;
        }
        //todo check permission schema
        return false;
    }


    @Override
    public boolean validateEntity(TwinClassFieldEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (null == entity.getTwinClassId())
            return logErrorAndReturnFalse(ErrorCodeTwins.TWIN_CLASS_FIELD_TWIN_CLASS_NOT_SPECIFIED.getMessage());
        if (null == entity.getFieldTyperFeaturerId())
            return logErrorAndReturnFalse(ErrorCodeTwins.TWIN_CLASS_FIELD_FEATURER_NOT_SPECIFIED.getMessage());
        switch (entityValidateMode) {
            case beforeSave:
                if (entity.getTwinClass() == null || !entity.getTwinClass().getId().equals(entity.getTwinClassId())) {
                    entity.setTwinClass(twinClassService.findEntitySafe(entity.getTwinClassId()));
                }

                featurerService.prepareForStore(entity.getFieldTyperFeaturerId(), entity.getFieldTyperParams());
            default:
        }
        return true;
    }

    @Override
    public CacheSupportType getCacheSupportType() {
        return CacheSupportType.REQUEST;
    }

    // only direct fields
    public List<TwinClassFieldEntity> findTwinClassFields(UUID twinClassId) {
        return twinClassFieldRepository.findByTwinClassId(twinClassId).stream().filter(twinClassFieldEntity -> !isEntityReadDenied(twinClassFieldEntity)).toList();
    }

    public void loadTwinClassFields(TwinClassEntity twinClassEntity) {
        loadTwinClassFields(Collections.singleton(twinClassEntity));
    }

    public void loadTwinClassFields(Collection<TwinClassEntity> twinClassEntities) {
        Kit<TwinClassEntity, UUID> needLoad = null;
        Set<UUID> extendsClassesSet = null;
        for (TwinClassEntity twinClassEntity : twinClassEntities) {
            if (twinClassEntity.getTwinClassFieldKit() != null)
                continue;
            needLoad = Kit.safeAdd(needLoad, TwinClassEntity::getId, twinClassEntity);
            twinClassEntity.setTwinClassFieldKit(new Kit<>(TwinClassFieldEntity::getId));
            if (twinClassEntity.getExtendedClassIdSet().size() > 1) {
                extendsClassesSet = CollectionUtils.safeAdd(extendsClassesSet, twinClassEntity.getExtendedClassIdSetExcludeCurrent());
            }
        }
        if (KitUtils.isEmpty(needLoad))
            return;
        if (extendsClassesSet == null)
            extendsClassesSet = Collections.emptySet();
        else
            extendsClassesSet.remove(SystemIds.TwinClass.GLOBAL_ANCESTOR);

        List<TwinClassFieldEntity> loaded = twinClassFieldRepository.findByTwinClassIdIn(needLoad.getIdSet(), extendsClassesSet);
        if (CollectionUtils.isEmpty(loaded))
            return;

        KitGrouped<TwinClassFieldEntity, UUID, UUID> fields = new KitGrouped<>(loaded, TwinClassFieldEntity::getId, TwinClassFieldEntity::getTwinClassId);
        for (TwinClassEntity twinClassEntity : needLoad) {
            for (UUID extendsTwinClassId : twinClassEntity.getExtendedClassIdSet()) {
                var currentClassFields = fields.getGrouped(extendsTwinClassId);
                if (currentClassFields == null)
                    continue;
                if (extendsTwinClassId.equals(twinClassEntity.getId())) {
                    twinClassEntity.getTwinClassFieldKit().addAll(currentClassFields);
                    continue;
                }
                for (var fieldInherited : currentClassFields) {
                    if (Boolean.TRUE.equals(fieldInherited.getInheritable()))
                        twinClassEntity.getTwinClassFieldKit().add(fieldInherited);
                }
            }
        }
    }

    public void loadRecomputeOnField(Collection<TwinClassFieldEntity> fields) {
        loadKit(
                fields,
                TwinClassFieldEntity::getId,
                TwinClassFieldEntity::getRecomputeOnField,
                TwinClassFieldEntity::setRecomputeOnField,
                twinRecomputeOnFieldRepository::findByPublisherTwinClassFieldIdIn,
                TwinRecomputeOnFieldEntity::getId,
                TwinRecomputeOnFieldEntity::getPublisherTwinClassFieldId,
                TwinRecomputeOnFieldEntity::setPublisherTwinClassField
        );
    }

    public void loadFieldValidators(TwinClassFieldEntity field) {
        loadFieldValidators(Collections.singleton(field));
    }

    public void loadFieldValidators(Collection<TwinClassFieldEntity> fields) {
        loadKit(
                fields,
                TwinClassFieldEntity::getId,
                TwinClassFieldEntity::getFieldValidatorKit,
                TwinClassFieldEntity::setFieldValidatorKit,
                twinClassFieldValidatorRepository::findByTwinClassFieldIdIn,
                TwinClassFieldValidatorEntity::getId,
                TwinClassFieldValidatorEntity::getTwinClassFieldId,
                TwinClassFieldValidatorEntity::setTwinClassField
        );
    }

    public void loadFieldStorages(TwinClassEntity twinClassEntity) throws ServiceException {
        if (twinClassEntity.getFieldStorageSet() != null) {
            return;
        }
        twinClassEntity.setFieldStorageSet(new HashSet<>());
        for (TwinClassFieldEntity twinClassField : twinClassEntity.getTwinClassFieldKit().getCollection()) {
            FieldTyper fieldTyper = featurerService.getFeaturer(twinClassField.getFieldTyperFeaturerId(), FieldTyper.class);
            //storage hashCode is important here, this will help to do bulk load
            TwinFieldStorage storage = fieldTyper.getStorage(twinClassField);
            twinClassEntity.getFieldStorageSet().add(storage);
        }
    }

    /**
     * The value type produced by the field's typer, e.g. FieldValueDate for FieldTyperTimestamp.
     */
    public Class<? extends FieldValue> fieldValueType(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        return fieldTyper(twinClassFieldEntity).getValueType(twinClassFieldEntity);
    }

    /**
     * Entity class the field's count-group values refer to — see {@link TwinFieldStorage#getReferencedEntityType()}.
     * The referenced entity class for reference storages (data list option / user / linked twin),
     * {@code null} when group values do not identify any entity.
     */
    public Class<?> fieldReferencedEntityType(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        return fieldTyper(twinClassFieldEntity).getStorage(twinClassFieldEntity).getReferencedEntityType();
    }

    /**
     * Resolves the field's typer and asserts its value type matches the expected one.
     *
     * @return the resolved typer, so the caller does not resolve it twice
     */
    public FieldTyper checkValueType(TwinClassFieldEntity twinClassFieldEntity, Class<? extends FieldValue> expectedValueType) throws ServiceException {
        FieldTyper fieldTyper = fieldTyper(twinClassFieldEntity);
        Class<? extends FieldValue> actualValueType = fieldTyper.getValueType(twinClassFieldEntity);
        if (!expectedValueType.equals(actualValueType))
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_TYPE_INCORRECT,
                    "field[" + twinClassFieldEntity.easyLog(EasyLoggable.Level.SHORT) + "] typer value type [" + actualValueType.getSimpleName()
                            + "] is not [" + expectedValueType.getSimpleName() + "]");
        return fieldTyper;
    }

    private FieldTyper fieldTyper(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        return featurerService.getFeaturer(twinClassFieldEntity.getFieldTyperFeaturerId(), FieldTyper.class);
    }

    public void loadRuleFields(TwinClassFieldRuleEntity ruleEntity) throws ServiceException {
        loadRuleFields(Collections.singleton(ruleEntity));
    }

    public void loadRuleFields(Collection<TwinClassFieldRuleEntity> ruleEntities) throws ServiceException {
        Kit<TwinClassFieldRuleEntity, UUID> needLoad = new Kit<>(TwinClassFieldRuleEntity::getId);
        ruleEntities.stream()
                .filter(rule -> rule.getFieldKit() == null)
                .forEach(needLoad::add);

        if (needLoad.isEmpty()) return;

        KitGrouped<TwinClassFieldRuleMapEntity, UUID, UUID> ruleMaps = new KitGrouped<>(
                twinClassFieldRuleMapService.findByTwinClassFieldRuleIdIn(needLoad.getIdSet()),
                TwinClassFieldRuleMapEntity::getId,
                TwinClassFieldRuleMapEntity::getTwinClassFieldRuleId
        );
        twinClassFieldRuleMapService.loadTwinClassField(ruleMaps.getCollection());

        if (ruleMaps.isEmpty()) {
            needLoad.forEach(rule -> rule.setFieldKit(Kit.EMPTY));
            return;
        }

        for (TwinClassFieldRuleEntity ruleEntity : needLoad) {
            if (ruleMaps.containsGroupedKey(ruleEntity.getId())) {
                List<TwinClassFieldEntity> fields = ruleMaps.getGrouped(ruleEntity.getId()).stream()
                        .map(TwinClassFieldRuleMapEntity::getTwinClassField)
                        .toList();
                ruleEntity.setFieldKit(new Kit<>(fields, TwinClassFieldEntity::getId));
            } else {
                ruleEntity.setFieldKit(Kit.EMPTY);
            }
        }
    }

    public TwinClassFieldEntity findByTwinClassIdAndKey(UUID twinClassId, String key) {
        return twinClassFieldRepository.findByTwinClassIdAndKey(twinClassId, key);
    }

    public List<TwinClassFieldEntity> findByTwinClassIdIn(Set<UUID> twinClassIds) {
        return twinClassFieldRepository.findByTwinClassIdIn(twinClassIds);
    }

    public TwinClassFieldEntity findByTwinClassKeyAndKey(String twinClassKey, String fieldKey) throws ServiceException {
        TwinClassFieldEntity twinClassFieldEntity = twinClassFieldRepository.findByTwinClass_KeyAndKey(twinClassKey, fieldKey);
        return checkEntityReadAllow(twinClassFieldEntity);
    }

    public TwinClassFieldEntity findByTwinClassIdAndKeyIncludeParents(UUID twinClassId, String key) {
        TwinClassEntity twinClass = twinClassRepository.findById(twinClassId).orElse(null);
        return findByTwinClassIdAndKeyIncludeParents(twinClass, key);
    }

    public TwinClassFieldEntity findByTwinClassIdAndKeyIncludeParents(TwinClassEntity twinClass, String key) {
        TwinClassFieldEntity twinClassFieldEntity = null;
        if (twinClass != null) {
            Set<UUID> extendedClassIds = twinClass.getExtendedClassIdSet();
            twinClassFieldEntity = twinClassFieldRepository.findByKeyAndTwinClassIdIn(key, extendedClassIds);
        }
        return twinClassFieldEntity;
    }

    public List<TwinClassFieldEntity> findByTwinClassIdAndKeysIncludeParents(UUID twinClassId, Set<String> setKeys) {
        TwinClassEntity twinClass = twinClassRepository.findById(twinClassId).orElse(null);
        return findByTwinClassIdAndKeysIncludeParents(twinClass, setKeys);
    }

    public List<TwinClassFieldEntity> findByTwinClassIdAndKeysIncludeParents(TwinClassEntity twinClass, Set<String> setKeys) {
        List<TwinClassFieldEntity> twinClassFieldList = null;
        if (twinClass != null) {
            Set<UUID> extendedClassIds = twinClass.getExtendedClassIdSet();
            twinClassFieldList = twinClassFieldRepository.findByKeyInAndTwinClassIdIn(setKeys, extendedClassIds);
        }
        return twinClassFieldList;
    }

    public List<TwinClassFieldEntity> findByTwinClassIdAndIdsIncludeParents(UUID twinClassId, Set<UUID> setIds) {
        TwinClassEntity twinClass = twinClassRepository.findById(twinClassId).orElse(null);
        return findByTwinClassIdAndIdsIncludeParents(twinClass, setIds);
    }

    public List<TwinClassFieldEntity> findByTwinClassIdAndIdsIncludeParents(TwinClassEntity twinClass, Set<UUID> setIds) {
        List<TwinClassFieldEntity> twinClassFieldList = null;
        if (twinClass != null) {
            Set<UUID> extendedClassIds = twinClass.getExtendedClassIdSet();
            twinClassFieldList = twinClassFieldRepository.findByIdInAndTwinClassIdIn(setIds, extendedClassIds);
        }
        return twinClassFieldList;
    }

    public static final String CACHE_TWIN_CLASS_FIELD_FOR_LINK = "TwinClassFieldService.getFieldIdConfiguredForLink";

    @Cacheable(value = CACHE_TWIN_CLASS_FIELD_FOR_LINK, key = "#twinClassId + '' + #linkId")
    public TwinClassFieldEntity getFieldIdConfiguredForLink(UUID twinClassId, UUID linkId) {
        return twinClassFieldRepository.findByTwinClassIdAndFieldTyperIdInAndFieldTyperParamsLike(twinClassId, Set.of(FieldTyperLink.ID), "%" + linkId + "%");
    }

    public Kit<TwinClassFieldEntity, UUID> getBaseFieldsKit() {
        return new Kit<>(
                twinClassFieldRepository.findBaseFields(SystemIds.TwinClass.GLOBAL_ANCESTOR),
                TwinClassFieldEntity::getId
        );
    }

    public TwinClassFieldEntity getBaseField(UUID twinClassFieldId) {
        for (var baseField : twinClassFieldRepository.findBaseFields(SystemIds.TwinClass.GLOBAL_ANCESTOR)) {
            if (baseField.getId().equals(twinClassFieldId)) {
                return baseField;
            }
        }
        return null;
    }

    public TwinClassFieldEntity getTwinClassFieldOrNull(TwinClassEntity twinClass, UUID twinClassFieldId) {
        if (SystemIdLookup.isSystemField(twinClassFieldId))
            return getBaseField(twinClassFieldId);
        loadTwinClassFields(twinClass);
        return twinClass.getTwinClassFieldKit().get(twinClassFieldId);
    }


    public static final HashMap<String, String> SIMPLE_FIELD_PARAMS = new HashMap<>() {{
        put("regexp", ".*");
    }};

    @Transactional(rollbackFor = Throwable.class)
    public TwinClassFieldEntity createFields(TwinClassFieldSave twinClassFieldSave) throws ServiceException {
        return createFields(List.of(twinClassFieldSave)).getFirst();
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassFieldEntity> createFields(List<TwinClassFieldSave> twinClassFieldSaves) throws ServiceException {
        if (CollectionUtils.isEmpty(twinClassFieldSaves)) {
            return Collections.emptyList();
        }

        final ApiUser apiUser = authService.getApiUser();
        final List<TwinClassFieldEntity> fieldsToCreate = new ArrayList<>(twinClassFieldSaves.size());
        final CacheEvictCollector cacheEvictCollector = new CacheEvictCollector();

        MultiValuedMap<UUID, String> duplicateKeyCheck = new HashSetValuedHashMap<>();
        for (TwinClassFieldSave save : twinClassFieldSaves) {
            TwinClassFieldEntity field = save.getField();

            if (field.getTwinClassId() == null) {
                throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_ID_UNKNOWN);
            }

            String fieldKey = KeyUtils.lowerCaseNullSafe(field.getKey(), ErrorCodeTwins.TWIN_CLASS_FIELD_KEY_INCORRECT);
            field.setKey(fieldKey);

            if (twinClassFieldRepository.existsByKeyAndTwinClassId(fieldKey, field.getTwinClassId())) {
                throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_KEY_ALREADY_IN_USE,
                        "Field key already exists: [" + fieldKey + "] for twin class [" + field.getTwinClassId() + "]");
            }
            if (duplicateKeyCheck.containsMapping(field.getTwinClassId(), fieldKey)) {
                throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_KEY_ALREADY_IN_USE,
                        "Duplicate key: [" + fieldKey + "] for twin class [" + field.getTwinClassId() + "] in create request");
            } else {
                duplicateKeyCheck.put(field.getTwinClassId(), fieldKey);
            }

            if (field.getViewPermissionId() != null &&
                    !permissionRepository.existsByIdAndPermissionGroupSpecOnly_DomainIdOrDomainIdIsNull(field.getViewPermissionId(), apiUser.getDomainId())) {
                throw new ServiceException(ErrorCodeTwins.PERMISSION_ID_UNKNOWN, "unknown view permission id");
            }
            // TWINS-992: the edit permission is no longer a field column — nothing to validate here

            if (field.getFieldTyperFeaturerId() != null) {
                validateAndPrepareFeaturer(field.getFieldTyperFeaturerId(), field.getFieldTyperParams(), FieldTyper.class);
            } else {
                field
                        .setFieldTyperFeaturerId(1301)
                        .setFieldTyperParams(SIMPLE_FIELD_PARAMS);
            }

            if (field.getTwinSorterFeaturerId() != null) {
                validateAndPrepareFeaturer(field.getTwinSorterFeaturerId(), field.getTwinSorterParams(), TwinSorter.class);
            } else {
                field
                        .setTwinSorterFeaturerId(FeaturerTwins.ID_4101)
                        .setTwinSorterParams(null);
            }

            if (field.getFieldInitializerFeaturerId() != null) {
                validateAndPrepareFeaturer(field.getFieldInitializerFeaturerId(), field.getFieldInitializerParams(), FieldInitializer.class);
            } else {
                field
                        .setFieldInitializerFeaturerId(FeaturerTwins.ID_5301)
                        .setFieldInitializerParams(null);
            }

            if (field.getSystem() == null) {
                field.setSystem(false);
            }
            if (field.getRequired() == null) {
                field.setRequired(false);
            }
            if (field.getInheritable() == null) {
                field.setInheritable(true);
            }
            field
                    .setDependentField(false)
                    .setHasDependentFields(false)
                    .setProjectionField(false)
                    .setHasProjectedFields(false)
                    .setNameI18nId(i18nService.createI18nAndTranslations(I18nType.TWIN_CLASS_FIELD_NAME, save.getNameI18n()).getId())
                    .setDescriptionI18nId(i18nService.createI18nAndTranslations(I18nType.TWIN_CLASS_FIELD_DESCRIPTION, save.getDescriptionI18n()).getId())
                    .setFeValidationErrorI18nId(i18nService.createI18nAndTranslations(I18nType.TWIN_CLASS_FIELD_FE_VALIDATION_ERROR, save.getFeValidationErrorI18n()).getId())
                    .setBeValidationErrorI18nId(i18nService.createI18nAndTranslations(I18nType.TWIN_CLASS_FIELD_BE_VALIDATION_ERROR, save.getBeValidationErrorI18n()).getId());

            validateEntityAndThrow(field, EntitySmartService.EntityValidateMode.beforeSave);
            fieldsToCreate.add(field);

            cacheEvictCollector
                    .add(field.getTwinClassId(),
                            TwinClassRepository.CACHE_TWIN_CLASS_BY_ID,
                            TwinClassEntity.class.getSimpleName())
                    .add(TwinClassFieldRepository.CACHE_TWIN_CLASS_FIELD_BY_TWIN_CLASS_ID_IN);
        }

        Iterable<TwinClassFieldEntity> savedEntities = entitySmartService.saveAllAndLog(
                fieldsToCreate,
                twinClassFieldRepository
        );

        List<TwinClassFieldEntity> result = new ArrayList<>();
        for (var savedEntity : savedEntities) {
            if (savedEntity.getTwinClass() != null)
                savedEntity.getTwinClass().setTwinClassFieldKit(null); //invalidating kit cache
            result.add(savedEntity);
        }
        CacheUtils.evictCache(cacheManager, cacheEvictCollector);

        return result;
    }

    public KitGrouped<TwinClassFieldEntity, UUID, UUID> findTwinClassFields(Collection<UUID> ids) {
        KitGrouped<TwinClassFieldEntity, UUID, UUID> result = new KitGrouped<>(TwinClassFieldEntity::getId, TwinClassFieldEntity::getTwinClassId);
        if (CollectionUtils.isEmpty(ids))
            return result;
        result.addAll(twinClassFieldRepository.findByIdIn(ids));
        return result;
    }

    public boolean isConvertable(TwinClassFieldEntity fromTwinClassField, TwinClassFieldEntity toTwinClassField) {
        //todo move logic to FieldTyper and make it more smart (not all FieldTyperParams are important)
        return fromTwinClassField.getFieldTyperFeaturerId() == toTwinClassField.getFieldTyperFeaturerId()
                && MapUtils.areEqual(fromTwinClassField.getFieldTyperParams(), toTwinClassField.getFieldTyperParams());
    }

    @Transactional(rollbackFor = Throwable.class)
    public TwinClassFieldEntity updateFields(TwinClassFieldSave twinClassFieldSave) throws ServiceException {
        return updateFields(List.of(twinClassFieldSave)).getFirst();
    }

    @Transactional(rollbackFor = Throwable.class)
    public List<TwinClassFieldEntity> updateFields(List<TwinClassFieldSave> twinClassFieldSaves) throws ServiceException {
        if (CollectionUtils.isEmpty(twinClassFieldSaves)) {
            return Collections.emptyList();
        }

        Kit<TwinClassFieldEntity, UUID> dbFieldsKit = findEntitiesSafe(
                twinClassFieldSaves.stream()
                        .map(s -> s.getField().getId())
                        .collect(Collectors.toList())
        );

        ChangesHelperMulti<TwinClassFieldEntity> changes = new ChangesHelperMulti<>();
        CacheEvictCollector cacheEvictCollector = new CacheEvictCollector();

        List<TwinClassFieldEntity> allEntities = dbFieldsKit.getList();

        for (TwinClassFieldSave save : twinClassFieldSaves) {
            TwinClassFieldEntity dbField = dbFieldsKit.get(save.getField().getId());
            if (dbField == null) {
                throw new ServiceException(ErrorCodeCommon.UUID_UNKNOWN,
                        "TwinClassField with id: [" + save.getField().getId() + "] not found");
            }

            ChangesHelper changesHelper = new ChangesHelper();

            updateTwinClassFieldTwinClass(dbField, save.getField().getTwinClassId(), changesHelper);
            updateTwinClassField_FieldTyperFeaturerId(dbField, save.getField().getFieldTyperFeaturerId(), save.getField().getFieldTyperParams(), changesHelper);
            updateTwinClassField_TwinSorterFeaturerId(dbField, save.getField().getTwinSorterFeaturerId(), save.getField().getTwinSorterParams(), changesHelper);
            updateTwinClassField_FieldInitializerFeaturerId(dbField, save.getField().getFieldInitializerFeaturerId(), save.getField().getFieldInitializerParams(), changesHelper);
            i18nService.updateI18nFieldForEntity(save.getNameI18n(), I18nType.TWIN_CLASS_FIELD_NAME, dbField, TwinClassFieldEntity::getNameI18nId, TwinClassFieldEntity::setNameI18nId, TwinClassFieldEntity.Fields.nameI18nId, changesHelper);
            i18nService.updateI18nFieldForEntity(save.getDescriptionI18n(), I18nType.TWIN_CLASS_FIELD_DESCRIPTION, dbField, TwinClassFieldEntity::getDescriptionI18nId, TwinClassFieldEntity::setDescriptionI18nId, TwinClassFieldEntity.Fields.descriptionI18nId, changesHelper);
            i18nService.updateI18nFieldForEntity(save.getFeValidationErrorI18n(), I18nType.TWIN_CLASS_FIELD_FE_VALIDATION_ERROR, dbField, TwinClassFieldEntity::getFeValidationErrorI18nId, TwinClassFieldEntity::setFeValidationErrorI18nId, TwinClassFieldEntity.Fields.feValidationErrorI18nId, changesHelper);
            i18nService.updateI18nFieldForEntity(save.getBeValidationErrorI18n(), I18nType.TWIN_CLASS_FIELD_BE_VALIDATION_ERROR, dbField, TwinClassFieldEntity::getBeValidationErrorI18nId, TwinClassFieldEntity::setBeValidationErrorI18nId, TwinClassFieldEntity.Fields.beValidationErrorI18nId, changesHelper);
            updateTwinClassFieldViewPermission(dbField, save.getField().getViewPermissionId(), changesHelper);
            updateTwinClassFieldRequiredFlag(dbField, save.getField().getRequired(), changesHelper);
            updateEntityFieldByEntity(save.getField(), dbField, TwinClassFieldEntity::getSystem, TwinClassFieldEntity::setSystem, TwinClassFieldEntity.Fields.system, changesHelper);
            updateEntityFieldByEntity(save.getField(), dbField, TwinClassFieldEntity::getInheritable, TwinClassFieldEntity::setInheritable, TwinClassFieldEntity.Fields.inheritable, changesHelper);
            updateEntityFieldByEntity(save.getField(), dbField, TwinClassFieldEntity::getExternalId, TwinClassFieldEntity::setExternalId, TwinClassFieldEntity.Fields.externalId, changesHelper);
            updateEntityFieldByEntity(save.getField(), dbField, TwinClassFieldEntity::getExternalProperties, TwinClassFieldEntity::setExternalProperties, TwinClassFieldEntity.Fields.externalProperties, changesHelper);
            updateEntityFieldByEntity(save.getField(), dbField, TwinClassFieldEntity::getOrder, TwinClassFieldEntity::setOrder, TwinClassFieldEntity.Fields.order, changesHelper);

            if (changesHelper.hasChanges()) {
                changes.add(dbField, changesHelper);
                cacheEvictCollector.add(dbField.getTwinClassId(),
                        TwinClassRepository.CACHE_TWIN_CLASS_BY_ID,
                        TwinClassEntity.class.getSimpleName());
            }
        }


        if (!changes.entrySet().isEmpty()) {
            updateSafe(changes);

            cacheEvictCollector.add(
                    TwinClassFieldRepository.CACHE_TWIN_CLASS_FIELD_BY_ID_IN,
                    TwinClassFieldRepository.CACHE_TWIN_CLASS_FIELD_BY_TWIN_CLASS_ID_IN,
                    TwinClassFieldRepository.CACHE_TWIN_CLASS_FIELD_BY_KEY_AND_TWIN_CLASS_ID_IN,
                    CACHE_TWIN_CLASS_FIELD_FOR_LINK,
                    TwinClassFieldRepository.CACHE_TWIN_CLASS_FIELD_BY_TWIN_CLASS_AND_KEY,
                    TwinClassFieldRepository.CACHE_TWIN_CLASS_FIELD_BY_TWIN_CLASS_AND_PARENT_KEY);

            CacheUtils.evictCache(cacheManager, cacheEvictCollector);
        }

        return allEntities;
    }

    public void updateTwinClassFieldTwinClass(TwinClassFieldEntity dbTwinClassFieldEntity, UUID newTwinClassId, ChangesHelper changesHelper) throws ServiceException {
        if (!changesHelper.isChanged(TwinClassFieldEntity.Fields.twinClassId, dbTwinClassFieldEntity.getTwinClassId(), newTwinClassId))
            return;
        loadTwinClass(dbTwinClassFieldEntity);
        if (twinService.areFieldsOfTwinClassFieldExists(dbTwinClassFieldEntity) &&
                !twinClassService.isInstanceOf(dbTwinClassFieldEntity.getTwinClass(), newTwinClassId))
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_UPDATE_RESTRICTED, "twin-class of twin-class-field can not be updated, because some twins with fields of given class are already exist, " +
                    "and you can only change the class to the parent class from which the current class inherits.");
        dbTwinClassFieldEntity
                .setTwinClassId(newTwinClassId);
    }


    public void updateTwinClassField_FieldTyperFeaturerId(TwinClassFieldEntity dbTwinClassFieldEntity, Integer newFeaturerId, HashMap<String, String> newFeaturerParams, ChangesHelper changesHelper) throws ServiceException {
        // Pre-check: can't change field typer if twins with this field already exist
        if (newFeaturerId != null && newFeaturerId != 0
                && !newFeaturerId.equals(dbTwinClassFieldEntity.getFieldTyperFeaturerId())
                && twinService.areFieldsOfTwinClassFieldExists(dbTwinClassFieldEntity))
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_UPDATE_RESTRICTED, "class field can not change fieldtyper featurer, because some twins with fields of given class are already exist");
        updateEntityFeaturerField(dbTwinClassFieldEntity, newFeaturerId, newFeaturerParams,
                TwinClassFieldEntity::getFieldTyperFeaturerId, TwinClassFieldEntity::setFieldTyperFeaturerId,
                TwinClassFieldEntity::getFieldTyperParams, TwinClassFieldEntity::setFieldTyperParams,
                TwinClassFieldEntity.Fields.fieldTyperFeaturerId, TwinClassFieldEntity.Fields.fieldTyperParams,
                FieldTyper.class, changesHelper);
    }

    public void updateTwinClassField_TwinSorterFeaturerId(TwinClassFieldEntity dbTwinClassFieldEntity, Integer newFeaturerId, HashMap<String, String> newFeaturerParams, ChangesHelper changesHelper) throws ServiceException {
        updateEntityFeaturerField(dbTwinClassFieldEntity, newFeaturerId, newFeaturerParams,
                TwinClassFieldEntity::getTwinSorterFeaturerId, TwinClassFieldEntity::setTwinSorterFeaturerId,
                TwinClassFieldEntity::getTwinSorterParams, TwinClassFieldEntity::setTwinSorterParams,
                TwinClassFieldEntity.Fields.twinSorterFeaturerId, TwinClassFieldEntity.Fields.twinSorterParams,
                TwinSorter.class, changesHelper);
    }

    public void updateTwinClassField_FieldInitializerFeaturerId(TwinClassFieldEntity dbTwinClassFieldEntity, Integer newFeaturerId, HashMap<String, String> newFeaturerParams, ChangesHelper changesHelper) throws ServiceException {
        updateEntityFeaturerField(dbTwinClassFieldEntity, newFeaturerId, newFeaturerParams,
                TwinClassFieldEntity::getFieldInitializerFeaturerId, TwinClassFieldEntity::setFieldInitializerFeaturerId,
                TwinClassFieldEntity::getFieldInitializerParams, TwinClassFieldEntity::setFieldInitializerParams,
                TwinClassFieldEntity.Fields.fieldInitializerFeaturerId, TwinClassFieldEntity.Fields.fieldInitializerParams,
                FieldInitializer.class, changesHelper);
    }

    public void updateTwinClassFieldViewPermission(TwinClassFieldEntity dbTwinClassFieldEntity, UUID newViewPermissionId, ChangesHelper changesHelper) {
        if (!changesHelper.isChanged(TwinClassFieldEntity.Fields.viewPermissionId, dbTwinClassFieldEntity.getViewPermissionId(), newViewPermissionId))
            return;
        dbTwinClassFieldEntity.setViewPermissionId(UuidUtils.nullifyIfNecessary(newViewPermissionId));
    }

    public void updateTwinClassFieldRequiredFlag(TwinClassFieldEntity dbTwinClassFieldEntity, Boolean newRequiredFlag, ChangesHelper changesHelper) throws ServiceException {
        if (newRequiredFlag == null || !changesHelper.isChanged(TwinClassFieldEntity.Fields.required, dbTwinClassFieldEntity.getRequired(), newRequiredFlag))
            return;
        dbTwinClassFieldEntity.setRequired(newRequiredFlag);
    }


    public BigDecimal getDecimalValue(TwinEntity twin, UUID fieldId, BigDecimal defaultValue) throws ServiceException {
        BigDecimal storedValue = null;
        if (twin.getTwinFieldDecimalKit() != null && twin.getTwinFieldDecimalKit().containsKey(fieldId)) {
            storedValue = twin.getTwinFieldDecimalKit().get(fieldId).getValue();
        }
        BigDecimal calculatedValue = null;
        if (twin.getTwinFieldCalculated() != null && twin.getTwinFieldCalculated().containsKey(fieldId)) {
            calculatedValue = twin.getTwinFieldCalculated().get(fieldId);
        }
        // Single source of truth: a field must not carry a value both as stored (twin_field_decimal)
        // and as calculated (twinFieldCalculated). This typically signals a stale row left after a field
        // was switched from a materializing typer to an in-memory calculated one — fail loud instead of
        // silently shadowing one value with the other.
        if (storedValue != null && calculatedValue != null) {
            throw new ServiceException(ErrorCodeTwins.TWIN_FIELD_CALCULATED_VALUE_CONFLICT,
                    "Field[" + fieldId + "] has a value both in twinFieldDecimalKit and twinFieldCalculated");
        }
        BigDecimal ret = storedValue != null ? storedValue : calculatedValue;
        return ret != null ? ret : defaultValue;
    }

    public Timestamp getTimestampValue(TwinEntity twin, UUID fieldId, Timestamp defaultValue) {
        if (twin.getTwinFieldTimestampKit() != null && twin.getTwinFieldTimestampKit().containsKey(fieldId)) {
            Timestamp value = twin.getTwinFieldTimestampKit().get(fieldId).getValue();
            return value != null ? value : defaultValue;
        }
        return defaultValue;
    }

    public boolean isDecimalFieldEmpty(TwinEntity twin, UUID fieldId) {
        if (twin.getTwinFieldDecimalKit() != null && twin.getTwinFieldDecimalKit().containsKey(fieldId)) {
            return twin.getTwinFieldDecimalKit().get(fieldId).getValue() == null;
        }
        if (twin.getTwinFieldCalculated() != null && twin.getTwinFieldCalculated().containsKey(fieldId)) {
            return twin.getTwinFieldCalculated().get(fieldId) == null;
        }
        return true;
    }

    public UUID getConfiguredLink(UUID twinClassFieldId) throws ServiceException {
        return getConfiguredLink(findEntitySafe(twinClassFieldId));
    }

    public UUID getConfiguredLinkSafe(UUID twinClassFieldId) throws ServiceException {
        var linkId = getConfiguredLink(findEntitySafe(twinClassFieldId));
        if (linkId == null) {
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_INCORRECT_TYPE, "twinClassField[{}] is not link");
        }
        return linkId;
    }

    public UUID getConfiguredLink(TwinClassFieldEntity twinClassField) throws ServiceException {
        FieldTyper fieldTyper = featurerService.getFeaturer(twinClassField.getFieldTyperFeaturerId(), FieldTyper.class);
        if (!(fieldTyper instanceof FieldTyperLink fieldTyperLink))
            return null;
        return fieldTyperLink.getLinkId(twinClassField.getFieldTyperParams());
    }

    public boolean notSerializable(TwinClassFieldEntity twinClassField) throws ServiceException {
        var fieldTyper = featurerService.getFeaturer(twinClassField.getFieldTyperFeaturerId(), FieldTyper.class);
        return !fieldTyper.canSerialize(twinClassField);
    }

    /**
     * Read-only fields are immutable through any api. Unlike {@link #notSerializable}, this is
     * about editability, not serialization: a non-serializable field may still be editable
     * through a side channel (e.g. invisible attachment fields via the attachment api).
     */
    public boolean isImmutable(TwinClassFieldEntity twinClassField) throws ServiceException {
        var fieldTyper = featurerService.getFeaturer(twinClassField.getFieldTyperFeaturerId(), FieldTyper.class);
        return fieldTyper.isImmutable(twinClassField);
    }

    public String getDateFieldPattern(TwinClassFieldEntity twinClassField) throws ServiceException {
        FieldTyper fieldTyper = featurerService.getFeaturer(twinClassField.getFieldTyperFeaturerId(), FieldTyper.class);
        if (!(fieldTyper instanceof FieldTyperDateTime fieldTyperDateTime))
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_INCORRECT_TYPE, twinClassField.logNormal() + " is not datetime");
        Properties properties = featurerService.extractProperties(fieldTyper, twinClassField.getFieldTyperParams());
        return fieldTyperDateTime.getPattern(properties);
    }

    public boolean isInvalidForClass(TwinClassEntity twinClass, TwinClassFieldEntity twinClassField) throws ServiceException {
        return !isValidForClass(twinClass, twinClassField);
    }

    public boolean isValidForClass(TwinClassEntity twinClass, TwinClassFieldEntity twinClassField) throws ServiceException {
        return twinClassService.isInheritedFromClass(twinClass, twinClassField.getTwinClassId(), twinClassField.getInheritable());
    }

    /**
     * TWINS-992: resolves the class-scoped {@code twin_class_field_action_validation_rule} rules onto each
     * twin class. A rule row carries the class it is configured on (backfilled with the field's own class;
     * a GLOBAL_ANCESTOR row is the global default), so for every field the nearest class in the extends
     * chain having rules wins and ALL of its rules are taken — replacement semantics, mirroring
     * {@code TwinActionService.loadClassProtectedActions}. Inherited fields get per-class overrides for
     * the first time; backfilled rows resolve exactly like the pre-TWINS-992 field-attached rules.
     * <p>
     * Result: {@link TwinClassEntity#getFieldActionValidatorRules()} keyed by fieldId → rules grouped by
     * action; empty map = loaded, nothing configured anywhere in the chain. The rules are stored on the
     * class (not on the cache-shared field entities — a base field row is shared by every class and an
     * inherited field row by the whole subtree).
     */
    public void loadFieldActionValidationRules(Collection<TwinClassEntity> twinClasses) throws ServiceException {
        List<TwinClassEntity> needLoad = new ArrayList<>();
        Set<UUID> allClassIds = new HashSet<>();
        for (TwinClassEntity twinClass : twinClasses) {
            if (twinClass.getFieldActionValidatorRules() != null)
                continue;
            needLoad.add(twinClass);
            allClassIds.addAll(twinClass.getExtendedClassIdSet()); // rules are inherited
        }
        if (needLoad.isEmpty())
            return;
        List<TwinClassFieldActionValidatorRuleEntity> rules = twinClassFieldActionValidatorRuleService.findByTwinClassIdInOrderByOrder(allClassIds);
        twinValidatorSetService.loadTwinValidatorSet(rules);
        Map<UUID, Map<UUID, List<TwinClassFieldActionValidatorRuleEntity>>> rulesByClassByField = new HashMap<>();
        for (TwinClassFieldActionValidatorRuleEntity rule : rules) {
            rulesByClassByField
                    .computeIfAbsent(rule.getTwinClassId(), k -> new HashMap<>())
                    .computeIfAbsent(rule.getTwinClassFieldId(), k -> new ArrayList<>())
                    .add(rule);
        }
        for (TwinClassEntity twinClass : needLoad) {
            Map<UUID, List<TwinClassFieldActionValidatorRuleEntity>> resolvedByField = new HashMap<>(); // key - twinClassFieldId
            for (UUID classId : twinClass.getExtendedClassIdSet()) { // set order is important: nearest first
                Map<UUID, List<TwinClassFieldActionValidatorRuleEntity>> classRules = rulesByClassByField.get(classId);
                if (classRules == null)
                    continue;
                for (Map.Entry<UUID, List<TwinClassFieldActionValidatorRuleEntity>> entry : classRules.entrySet())
                    resolvedByField.putIfAbsent(entry.getKey(), entry.getValue()); // nearest class wins, take all of its rules
            }
            Map<UUID, KitGrouped<TwinClassFieldActionValidatorRuleEntity, UUID, TwinClassFieldAction>> kitByField = new HashMap<>();
            for (Map.Entry<UUID, List<TwinClassFieldActionValidatorRuleEntity>> entry : resolvedByField.entrySet()) {
                kitByField.put(entry.getKey(), new KitGrouped<>(
                        entry.getValue(),
                        TwinClassFieldActionValidatorRuleEntity::getId,
                        TwinClassFieldActionValidatorRuleEntity::getTwinClassFieldAction
                ));
            }
            twinClass.setFieldActionValidatorRules(kitByField);
        }
    }

    /**
     * Legacy no-class-context lookup: rules configured on the field's OWN class only (the pre-TWINS-992
     * semantics). Used for {@link org.twins.core.domain.twin.TwinField}s without a twin (e.g. calc-children
     * fields) where no class chain can be walked; descendant-class overrides need a class context and are
     * resolved by {@link #loadFieldActionValidationRules(Collection)} instead. Returns fieldId → rules
     * grouped by action; nothing is stored on the (cache-shared) field entities.
     */
    public Map<UUID, KitGrouped<TwinClassFieldActionValidatorRuleEntity, UUID, TwinClassFieldAction>> findOwnClassActionValidationRules(Collection<TwinClassFieldEntity> fields) throws ServiceException {
        Kit<TwinClassFieldEntity, UUID> fieldKit = new Kit<>(TwinClassFieldEntity::getId);
        fields.forEach(fieldKit::add);
        Map<UUID, List<TwinClassFieldActionValidatorRuleEntity>> rulesByField = new HashMap<>();
        if (fieldKit.isEmpty())
            return new HashMap<>();
        List<TwinClassFieldActionValidatorRuleEntity> rules = twinClassFieldActionValidatorRuleService.findByTwinClassFieldIdInOrderByOrder(fieldKit.getIdSet());
        twinValidatorSetService.loadTwinValidatorSet(rules);
        for (TwinClassFieldActionValidatorRuleEntity rule : rules) {
            TwinClassFieldEntity field = fieldKit.get(rule.getTwinClassFieldId());
            if (field == null || !rule.getTwinClassId().equals(field.getTwinClassId()))
                continue; // own-class rows only
            rulesByField.computeIfAbsent(rule.getTwinClassFieldId(), k -> new ArrayList<>()).add(rule);
        }
        Map<UUID, KitGrouped<TwinClassFieldActionValidatorRuleEntity, UUID, TwinClassFieldAction>> result = new HashMap<>();
        for (Map.Entry<UUID, List<TwinClassFieldActionValidatorRuleEntity>> entry : rulesByField.entrySet()) {
            result.put(entry.getKey(), new KitGrouped<>(
                    entry.getValue(),
                    TwinClassFieldActionValidatorRuleEntity::getId,
                    TwinClassFieldActionValidatorRuleEntity::getTwinClassFieldAction
            ));
        }
        return result;
    }

    /**
     * TWINS-992: the base fields under the per-field EDIT machinery (the owner-approved scope), from the
     * GLOBAL_ANCESTOR rows — see {@link SystemIds.TwinClassField.Base#EDITABLE_FIELDS_SET}.
     */
    public List<TwinClassFieldEntity> getBaseFieldsInEditScope() {
        return getBaseFieldsKit().getCollection().stream()
                .filter(f -> SystemIds.TwinClassField.Base.EDITABLE_FIELDS_SET.contains(f.getId()))
                .toList();
    }

    public void loadTwinClass(TwinClassFieldEntity entity) throws ServiceException {
        loadTwinClass(Collections.singletonList(entity));
    }

    public void loadTwinClass(Collection<TwinClassFieldEntity> entities) throws ServiceException {
        twinClassService.load(
                entities,
                TwinClassFieldEntity::getTwinClassId,
                TwinClassFieldEntity::getTwinClass,
                TwinClassFieldEntity::setTwinClass
        );
    }

    public void loadPermissions(TwinClassFieldEntity src) throws ServiceException {
        loadPermissions(Collections.singletonList(src));
    }

    public void loadPermissions(Collection<TwinClassFieldEntity> srcCollection) throws ServiceException {
        // TWINS-992: the edit permission is no longer a column on the field (it moved to the class-scoped
        // twin_class_field_permission) — only the view permission is loaded here.
        permissionService.load(
                srcCollection,
                new LoadedField<>(
                        TwinClassFieldEntity::getViewPermissionId,
                        TwinClassFieldEntity::getViewPermission,
                        TwinClassFieldEntity::setViewPermission
                ));
    }
}
