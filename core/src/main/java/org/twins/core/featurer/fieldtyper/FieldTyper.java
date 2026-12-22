package org.twins.core.featurer.fieldtyper;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.ValidationResult;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.DuplicateKeyMode;
import org.cambium.common.kit.Kit;
import org.cambium.featurer.annotations.FeaturerType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.jpa.domain.Specification;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.TwinChangesCollector;
import org.twins.core.domain.TwinField;
import org.twins.core.domain.search.TwinFieldValueSearch;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldinitializer.FieldInitializer;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptor;
import org.twins.core.featurer.fieldtyper.storage.FieldStorageService;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorage;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.service.history.HistoryService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;


@FeaturerType(id = FeaturerTwins.TYPE_13,
        name = "FieldTyper",
        description = "Customize format of twin class field")
@Slf4j
public abstract class FieldTyper<D extends FieldDescriptor, T extends FieldValue, S extends TwinFieldStorage, A extends TwinFieldValueSearch> extends FeaturerTwins {
    @Lazy
    @Autowired
    HistoryService historyService;

    @Lazy
    @Autowired
    I18nService i18nService;

    @Lazy
    @Autowired
    TwinService twinService;

    @Lazy
    @Autowired
    TwinClassFieldService twinClassFieldService;

    @Lazy
    @Autowired
    FieldStorageService fieldStorageService;

    private Class<T> valueType = null;
    private Class<D> descriptorType = null;
    private Class<S> storageType = null;
    private Class<A> twinFieldSearchType = null;

    public FieldTyper() {
        List<Type> collected = collectParameterizedTypes(getClass(), new ArrayList<>());
        for (Type ptType : collected) {
            if (!(ptType instanceof Class<?> cl))
                continue;
            if (FieldDescriptor.class.isAssignableFrom(cl) && descriptorType == null)
                descriptorType = (Class<D>) cl;
            if (FieldValue.class.isAssignableFrom(cl) && valueType == null)
                valueType = (Class<T>) cl;
            if (TwinFieldStorage.class.isAssignableFrom(cl) && storageType == null)
                storageType = (Class<S>) cl;
            if (TwinFieldValueSearch.class.isAssignableFrom(cl) && twinFieldSearchType == null)
                twinFieldSearchType = (Class<A>) cl;
        }
        if (descriptorType == null || valueType == null || storageType == null || twinFieldSearchType == null)
            throw new RuntimeException("Can not initialize ");
    }

    public Class<T> getValueType(TwinClassFieldEntity twinClassField) throws ServiceException {
        return valueType;
    }

    public Class<D> getFieldDescriptorType(TwinClassFieldEntity twinClassField) throws ServiceException {
        return descriptorType;
    }

    public Class<S> getStorageType() {
        return storageType;
    }

    public Class<A> getTwinFieldSearch() {
        return twinFieldSearchType;
    }

    protected TwinClassFieldService getTwinClassFieldService() {
        return twinClassFieldService;
    }

    public D getFieldDescriptor(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        var fieldTyperProperties = featurerService.extractProperties(this, twinClassFieldEntity.getFieldTyperParams());
        var descriptor = getFieldDescriptor(twinClassFieldEntity, fieldTyperProperties);
        var fieldInitializerProperties = featurerService.extractProperties(twinClassFieldEntity.getFieldInitializerFeaturerId(), twinClassFieldEntity.getFieldInitializerParams());
        var fieldInitializer = featurerService.getFeaturer(twinClassFieldEntity.getFieldInitializerFeaturerId(), FieldInitializer.class);
        fieldInitializer.appendDescriptor(fieldInitializerProperties, descriptor);
        return descriptor;
    }

    protected abstract D getFieldDescriptor(TwinClassFieldEntity twinClassFieldEntity, Properties properties) throws ServiceException;

    public final void serializeValue(TwinEntity twin, T value, TwinChangesCollector twinChangesCollector) throws ServiceException {
        Properties properties = featurerService.extractProperties(this, value.getTwinClassField().getFieldTyperParams());
        if (value.isUndefined()) {
            log.info("{} is undefined, serialization will be skipped", value.getTwinClassField().logNormal());
            return;
        }
        // The same clients resend every field, changed or not; a value equal to storage is not an edit.
        // Validation, permission and serialization then see only real edits.
        if (!twin.isCreateElseUpdate() && !isChanged(twin, value)) {
            log.debug("{} is unchanged, serialization will be skipped", value.getTwinClassField().logNormal());
            return;
        }
        if (!validate(twin, value).isValid()) {
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT, "Can not serialize invalid value for " + value.getTwinClassField().logNormal());
        }
        // Full-form updates send null for keys the user cannot edit. Ignore those clears
        // instead of wiping a protected value.
        if (value.isCleared() && twinService.isFieldImmutable(twin, value.getTwinClassField())) {
            log.info("{} is immutable and cleared, serialization will be skipped", value.getTwinClassField().logNormal());
            return;
        }
        var storage = getStorage(value.getTwinClassField());
        if (!storage.isLoaded(twin)) {
            storage.load(Kit.singleton(twin, TwinEntity::getId));
        }
        serializeValue(properties, twin, value, twinChangesCollector);
    }

    protected abstract void serializeValue(Properties properties, TwinEntity twin, T value, TwinChangesCollector twinChangesCollector) throws ServiceException;

    /**
     * Override this method only if fieldTyper does not support serialization
     */
    public boolean canSerialize(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        return true;
    }

    /**
     * Immutable fields can not be edited through ANY api and are always reported as such
     * (see TwinService.loadFieldEditability / isFieldImmutable). Defaults to {@code !canSerialize}.
     * Override when the value is edited through a dedicated side channel instead of the fields api
     * (e.g. FieldTyperAttachmentInvisible is edited via the attachment api).
     */
    public boolean isImmutable(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        return !canSerialize(twinClassFieldEntity);
    }

    public final T deserializeValue(TwinField twinField) throws ServiceException {
        Properties properties = featurerService.extractProperties(this, twinField.getTwinClassField().getFieldTyperParams());
        var storage = getStorage(twinField.getTwinClassField());
        if (!storage.isLoaded(twinField.getTwin())) {
            storage.load(Kit.singleton(twinField.getTwin(), TwinEntity::getId));
        }
        return deserializeValue(properties, twinField);
    }

    protected abstract T deserializeValue(Properties properties, TwinField twinField) throws ServiceException;

    /**
     * Puts the value on the twin in memory — the write counterpart of {@link #deserializeValue}, called through
     * {@code TwinFieldService.setFieldValue} (no validation, no permissions: the caller applies a value it has
     * evaluated itself, e.g. a create form preset on its draft twin). A dynamic field value goes into the twin's
     * field values kit (created on demand; a later value of the same field replaces the earlier one — the last
     * write wins, as it does with base fields) — the in-memory store the read path serves it from. A base field value
     * never goes into the kit: it lives on the twin itself, so a base field typer that supports the write
     * overrides this method ({@code FieldTyperBaseHeadField}, {@code FieldTyperBaseTextField}, {@code FieldTyperBaseUserField},
     * {@code FieldTyperBaseFlavorField}); the value of any other base field is rejected.
     */
    public void setFieldValue(TwinEntity twin, T value) throws ServiceException {
        if (value.isBaseField())
            throw new ServiceException(ErrorCodeTwins.CONFIGURATION_IS_INVALID,
                    "base field values are not writable this way: " + value.getTwinClassField().logNormal());
        if (twin.getFieldValuesKit() == null)
            twin.setFieldValuesKit(new Kit<>(FieldValue::getTwinClassFieldId, DuplicateKeyMode.REPLACE));
        twin.getFieldValuesKit().add(value);
    }

    public Specification<TwinEntity> searchBy(A twinFieldSearch) throws ServiceException {
        var twinClassField = twinFieldSearch.getTwinClassFieldEntity();
        throw new ServiceException(ErrorCodeTwins.FIELD_TYPER_SEARCH_NOT_IMPLEMENTED,
                (twinClassField != null ? twinClassField.logNormal() + " " : "")
                        + "field typer [" + this.getClass().getSimpleName() + "] does not support twin field search");
    }

    public TwinFieldStorage getStorage(TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        if (twinClassFieldEntity.getFieldStorage() == null) {
            Properties properties = featurerService.extractProperties(this, twinClassFieldEntity.getFieldTyperParams());
            twinClassFieldEntity.setFieldStorage(getStorage(twinClassFieldEntity, properties));
        }
        return twinClassFieldEntity.getFieldStorage();
    }

    /**
     * Override this method only if fieldTyper has some load logic based on params.
     * In this case an individual storage config should be created.
     * Storages with the same hash codes will load data at once,
     * this helps to reduce db query count.
     *
     * @param twinClassFieldEntity
     * @param properties
     * @return
     */
    public TwinFieldStorage getStorage(TwinClassFieldEntity twinClassFieldEntity, Properties properties) throws ServiceException {
        // This will return not null only if storage was configured as spring @component
        // and it was resolved by fieldStorageService. Otherwise, you need to override this method
        TwinFieldStorage twinFieldStorage = fieldStorageService.getConfig(getStorageType());
        if (twinFieldStorage == null) {
            throw new ServiceException(ErrorCodeTwins.FIELD_TYPER_STORAGE_NOT_INIT, "Storage: [" + getStorageType().getSimpleName() + "] is not a Spring @component and can not be resolved automatically. Please override getStorage() method in " + this.getClass().getSimpleName());
        }
        return twinFieldStorage;
    }

    public ValidationResult validate(TwinEntity twin, T value) throws ServiceException {
        if (value.isValidated()) { // already validated, no need to validate again
            return value.getValidationResult();
        }
        if (value.isUndefined()) {
            throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION, "{} is undefined and can not be validate", value.getTwinClassField().logNormal());
        }
        if (updateRestricted(twin, value)) {
            log.error("{} value can not be edited", value.getTwinClassField().logNormal());
            return value.initValidationResult(new ValidationResult(false, twinService.getErrorMessage(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE, value.getTwinClassField())));
        }
        if (!twin.isSketch() // check required for non-sketch twins
                && twinService.isRequired(twin, value.getTwinClassField())
                && value.isEmpty()) {
            log.error("{} is required", value.getTwinClassField().logNormal());
            return value.initValidationResult(new ValidationResult(false, twinService.getErrorMessage(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_REQUIRED, value.getTwinClassField())));
        }
        if (value.isCleared()) {
            log.info("{} is cleared, extra value validation will be skipped", value.getTwinClassField().logNormal());
            return value.initValidationResult(ValidationResult.VALID);
        }
        if (!valueType.isInstance(value)) {
            log.error("{} incorrect value type", value.getTwinClassField().logNormal());
            return value.initValidationResult(new ValidationResult(false, twinService.getErrorMessage(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_TYPE_INCORRECT, value.getTwinClassField())));
        }
        if (twinClassFieldService.isInvalidForClass(twin.getTwinClass(), value.getTwinClassField())) {
            log.error("{} is not suitable for {}", value.getTwinClassField().logNormal(), twin.logNormal());
            return value.initValidationResult(new ValidationResult(false, twinService.getErrorMessage(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT, value.getTwinClassField())));
        }
        var storage = getStorage(value.getTwinClassField());
        if (!storage.isLoaded(twin)) {
            storage.load(Kit.singleton(twin, TwinEntity::getId));
        }
        Properties properties = featurerService.extractProperties(this, value.getTwinClassField().getFieldTyperParams());
        ValidationResult validationResult = validate(properties, twin, value);
        value.setValidationResult(validationResult);
        return validationResult;
    }

    public boolean updateRestricted(TwinEntity twin, T value) throws ServiceException {
        // null/cleared is not "set this value". Clients often send the full field map, including
        // keys the user cannot fill. Skip permission for those. A non-empty value stays gated.
        // On update, mutable fields still clear in serializeValue; immutable clears are skipped there.
        // Echo filtering (a resent value equal to storage) is not done here:
        // TwinService.dropUnchangedFields removes those values before validation.
        if (value.isCleared()) {
            return false;
        }
        // only client-payload values are gated: system writes (built-in transition factory fillers,
        // initializers, draft restore) run on behalf of a transition/operation that was already
        // permission-checked as a whole - e.g. subTaskStartProgress fills actualStart for a performer
        // without SUB_TASK_FIELD_ACTUAL_START_EDIT, and gating it failed the whole transition (10902)
        if (!value.isDefined() || value.isSystemInitialized() || !value.isUserProvided()) {
            return false;
        }
        return twinService.isFieldImmutable(twin, value.getTwinClassField());
    }

    public final boolean isChanged(TwinEntity twin, T newValue) throws ServiceException {
        return isChanged(twin, (T) twinService.getTwinFieldValue(twin, newValue.getTwinClassField()), newValue);
    }

    public final boolean isChanged(TwinEntity twin, T oldValue, T newValue) throws ServiceException {
        Properties properties = featurerService.extractProperties(this, newValue.getTwinClassField().getFieldTyperParams());
        return checkIsChanged(twin, oldValue, newValue, properties);
    }

    /**
     * True when the incoming newValue really changes the field, i.e. it differs from the stored oldValue.
     * Field permission and validation apply only to real edits; a full form resends unchanged fields too.
     * Create has nothing stored yet, so the caller checks twin.isCreateElseUpdate() first.
     * The stored value comes batch-preloaded (TwinService.loadFieldsValues + getTwinFieldValue).
     * A null oldValue or an incomparable pair reads as changed, so an unknown typer stays permission-gated.
     */
    public boolean checkIsChanged(TwinEntity twin, T oldValue, T newValue, Properties properties) throws ServiceException {
        return oldValue == null || !FieldValueChangeHelper.sameContents(oldValue, newValue);
    }

    //If field is already initiated this will be checked later.
    //In some cases, we need to force rewrite value with some defaults. This logic can be done in FieldInitializer
    public void tryToOverrideValue(TwinEntity twin, T value) throws ServiceException {
        var fieldInitializer = featurerService.getFeaturer(value.getTwinClassField().getFieldInitializerFeaturerId(), FieldInitializer.class);
        fieldInitializer.tryToOverrideValue(twin, value);
    }

    public T tryToInitializeValue(TwinEntity twin, TwinClassFieldEntity twinClassField) throws ServiceException {
        var fieldInitializer = featurerService.getFeaturer(twinClassField.getFieldInitializerFeaturerId(), FieldInitializer.class);
        return (T) fieldInitializer.tryToInitializeValue(twin, twinClassField);
    }

    /*
     * Override this method if you want to validate a field value.
     */
    protected ValidationResult validate(Properties properties, TwinEntity twin, T fieldValue) throws ServiceException {
        return ValidationResult.VALID;
    }

}
