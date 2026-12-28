package org.twins.core.unit.featurer.fieldinitializer;

import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.FeaturerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.featurer.fieldinitializer.FieldInitializerRootTwin;
import org.twins.core.featurer.fieldtyper.value.FieldValueLink;
import org.twins.core.featurer.fieldtyper.value.FieldValueLinkSingle;
import org.twins.core.featurer.fieldtyper.value.FieldValueText;
import org.twins.core.service.twin.TwinService;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class FieldInitializerRootTwinTest extends BaseUnitTest {

    @Mock
    private FeaturerService featurerService;

    @Mock
    private TwinService twinService;

    private FieldInitializerRootTwin initializer;

    @BeforeEach
    void setUp() throws Exception {
        initializer = new FieldInitializerRootTwin();
        setField(initializer, "featurerService", featurerService);
        setField(initializer, "twinService", twinService);
        when(featurerService.extractProperties(eq(initializer), any(HashMap.class))).thenReturn(new Properties());
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        var field = findField(target.getClass(), fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private Field findField(Class<?> clazz, String fieldName) {
        while (clazz != null) {
            try {
                return clazz.getDeclaredField(fieldName);
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            }
        }
        throw new RuntimeException("Field not found: " + fieldName);
    }

    private TwinClassFieldEntity buildField() {
        var field = new TwinClassFieldEntity();
        field.setId(UUID.randomUUID());
        field.setKey("customer");
        field.setFieldInitializerParams(new HashMap<>());
        return field;
    }

    private TwinEntity buildTwin() {
        var twin = new TwinEntity();
        twin.setId(UUID.randomUUID());
        return twin;
    }

    @Test
    void initializesSingleLinkFieldFromRootTwin() throws ServiceException {
        var field = buildField();
        var rootTwin = buildTwin();
        when(twinService.createFieldValue(field)).thenReturn(new FieldValueLinkSingle(field));

        var result = initializer.tryToInitializeValue(buildTwin(), rootTwin, field, field.getFieldInitializerParams());

        assertEquals(rootTwin, ((FieldValueLinkSingle) result).getValue());
    }

    @Test
    void initializesLinkFieldFromRootTwin() throws ServiceException {
        var field = buildField();
        var rootTwin = buildTwin();
        when(twinService.createFieldValue(field)).thenReturn(new FieldValueLink(field));

        var result = initializer.tryToInitializeValue(buildTwin(), rootTwin, field, field.getFieldInitializerParams());

        assertEquals(1, ((FieldValueLink) result).getItems().size());
        assertEquals(rootTwin, ((FieldValueLink) result).getItems().getFirst());
    }

    @Test
    void rejectsNonLinkField() throws ServiceException {
        var field = buildField();
        when(twinService.createFieldValue(field)).thenReturn(new FieldValueText(field));

        assertThrows(ServiceException.class,
                () -> initializer.tryToInitializeValue(buildTwin(), buildTwin(), field, field.getFieldInitializerParams()));
    }
}
