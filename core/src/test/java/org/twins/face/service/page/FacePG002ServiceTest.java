package org.twins.face.service.page;

import org.cambium.common.kit.Kit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.util.ReflectionUtils;
import org.twins.core.dao.face.FaceEntity;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceVariantsService;
import org.twins.core.service.face.RequestTwinPointers;
import org.twins.face.dao.page.pg002.FacePG002Entity;
import org.twins.face.dao.page.pg002.FacePG002Repository;
import org.twins.face.dao.page.pg002.FacePG002WidgetEntity;
import org.twins.face.domain.page.pg002.FacePG002Config;
import org.twins.face.domain.page.pg002.FacePG002TabConfig;

import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Isolated unit test for the PG002 page config assembled for the request ({@link FacePG002Service#getConfig}):
 * the mapper gets the config ready — the page row together with its widgets and its tab tree, both resolved
 * for the current twin.
 */
@ExtendWith(MockitoExtension.class)
class FacePG002ServiceTest {

    private static final UUID FACE_ID = UUID.fromString("00000000-0000-0000-0023-000000000000");
    private static final UUID TWIN_ID = UUID.fromString("00000000-0000-0000-0023-000000000001");

    @Mock private FacePG002Repository facePG002Repository;
    @Mock private FaceService faceService;
    @Mock private FacePG002WidgetService facePG002WidgetService;
    @Mock private FacePG002TabService facePG002TabService;
    @Mock private RequestTwinPointers requestTwinPointers;

    private FacePG002Service service;

    @BeforeEach
    void setUp() {
        service = new FacePG002Service(facePG002Repository, faceService, facePG002WidgetService, facePG002TabService);
        // the variant resolution of FaceVariantsService uses a face service of its own (field-injected there)
        Field faceServiceField = ReflectionUtils.findField(FaceVariantsService.class, "faceService");
        ReflectionUtils.makeAccessible(faceServiceField);
        ReflectionUtils.setField(faceServiceField, service, faceService);
    }

    @Test
    void getConfig_assemblesThePageWithItsWidgetsAndTabs() throws Exception {
        FacePG002Entity page = new FacePG002Entity().setId(UUID.randomUUID());
        FacePG002WidgetEntity widget = new FacePG002WidgetEntity().setId(UUID.randomUUID()); // a kit requires non-null keys
        // the widget kit the widget service loads stays as is on the mock
        page.setWidgets(new Kit<>(List.of(widget), FacePG002WidgetEntity::getId));
        FacePG002TabConfig tabConfig = new FacePG002TabConfig();
        when(faceService.findEntitySafe(FACE_ID)).thenReturn(new FaceEntity());
        when(faceService.getRequestFacePointers()).thenReturn(requestTwinPointers);
        when(facePG002Repository.findByFaceId(FACE_ID)).thenReturn(List.of(page));
        when(facePG002WidgetService.filterVariants(page.getWidgets())).thenReturn(List.of(widget));
        when(facePG002TabService.getTabConfigs(page)).thenReturn(List.of(tabConfig));

        FacePG002Config config = service.getConfig(FACE_ID, TWIN_ID);

        assertSame(page, config.getConfigEntity());
        assertEquals(List.of(widget), config.getWidgets());
        assertEquals(List.of(tabConfig), config.getTabs());
        // the widgets are loaded and filtered, the tree is resolved — everything for the twin of the request
        verify(facePG002WidgetService).loadWidgets(page);
        verify(requestTwinPointers).setCurrentTwinId(TWIN_ID);
    }
}
