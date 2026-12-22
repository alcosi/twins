package org.twins.core.featurer.fieldinitializer;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.FeaturerType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptor;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.service.twin.TwinService;

import java.lang.reflect.Type;
import java.util.*;


@FeaturerType(id = FeaturerTwins.TYPE_53,
        name = "FieldInitializer",
        description = "")
@Slf4j
public abstract class FieldInitializer<D extends FieldDescriptor, T extends FieldValue> extends FeaturerTwins {
    private Class<T> valueType = null;
    private Class<D> descriptorType = null;

    @Lazy
    @Autowired
    TwinService twinService;

    public FieldInitializer() {
        List<Type> collected = collectParameterizedTypes(getClass(), new ArrayList<>());
        for (Type ptType : collected) {
            if (!(ptType instanceof Class<?> cl))
                continue;
            if (FieldDescriptor.class.isAssignableFrom(cl) && descriptorType == null)
                descriptorType = (Class<D>) cl;
            if (FieldValue.class.isAssignableFrom(cl) && valueType == null)
                valueType = (Class<T>) cl;
        }
        if (descriptorType == null || valueType == null)
            throw new RuntimeException("Can not initialize ");
    }

    public T tryToInitializeValue(TwinEntity twin, TwinClassFieldEntity twinClassField) throws ServiceException {
        return tryToInitializeValue(twin, null, twinClassField, twinClassField.getFieldInitializerParams());
    }

    /**
     * Same as {@link #tryToInitializeValue(TwinEntity, TwinClassFieldEntity)}, but the initializer params are
     * supplied by the caller instead of the class field — for configs that define their own preset for a class
     * field (e.g. WT001 create form fields).
     */
    public T tryToInitializeValue(TwinEntity twin, TwinClassFieldEntity twinClassField, Map<String, String> initializerParams) throws ServiceException {
        return tryToInitializeValue(twin, null, twinClassField, initializerParams);
    }

    /**
     * Same as {@link #tryToInitializeValue(TwinEntity, TwinClassFieldEntity, Map)}, but also supplies the
     * root twin of the flow — the context twin the preset is resolved against (a WT001 create form field row
     * resolves it from its root twin pointer). Null in flows without such a context (the plain twin create
     * flow of {@code TwinService} passes null).
     */
    public T tryToInitializeValue(TwinEntity twin, TwinEntity rootTwinEntity, TwinClassFieldEntity twinClassField, Map<String, String> initializerParams) throws ServiceException {
        Properties properties = featurerService.extractProperties(this, initializerParams == null ? null : new HashMap<>(initializerParams));
        var value = createFieldValue(properties, twin, twinClassField);
        if (value != null) {
            checkValueType(twinClassField, value);
            initValue(properties, twin, rootTwinEntity, value);
            value.setSystemInitialized(true);
        }
        return value;
    }

    protected T createFieldValue(Properties properties, TwinEntity twin, TwinClassFieldEntity twinClassField) throws ServiceException {
        return (T) twinService.createFieldValue(twinClassField);
    }

    public void tryToOverrideValue(TwinEntity twin, T value) throws ServiceException {
        checkValueType(value.getTwinClassField(), value);
        if (value.isSystemInitialized())
            return;
        if (overrideSupported() || value.isUndefined()) {
            Properties properties = featurerService.extractProperties(this, value.getTwinClassField().getFieldInitializerParams());
            initValue(properties, twin, value);
            value.setSystemInitialized(true);
        }
    }

    /**
     * The value is created by the field typer of the class field: an initializer of another value type is a
     * configuration error, detected here instead of a {@link ClassCastException} in the caller's bridge cast.
     */
    private void checkValueType(TwinClassFieldEntity twinClassField, FieldValue value) throws ServiceException {
        if (!valueType.isInstance(value)) {
            throw new ServiceException(ErrorCodeTwins.CONFIGURATION_IS_INVALID, "{} incompatible field initiator value type", twinClassField.logNormal());
        }
    }

    protected abstract void initValue(Properties properties, TwinEntity twin, T value) throws ServiceException;

    /**
     * Variant of {@link #initValue(Properties, TwinEntity, FieldValue)} with the root twin of the flow
     * ({@link #tryToInitializeValue(TwinEntity, TwinEntity, TwinClassFieldEntity, Map)}). Initializers that
     * need the root twin (e.g. {@code FieldInitializerRootTwin}) override this one; the default ignores it.
     */
    protected void initValue(Properties properties, TwinEntity twin, TwinEntity rootTwinEntity, T value) throws ServiceException {
        initValue(properties, twin, value);
    }

    /**
     * override this if you need to add some data to the descriptor
     */
    public void appendDescriptor(Properties properties, D descriptor) throws ServiceException {
    }

    /**
     * override this if force init is needed
     */
    protected boolean overrideSupported() {
        return false;
    }
}
