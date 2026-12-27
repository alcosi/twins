package org.twins.face.service.widget;

import org.cambium.common.kit.Kit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.util.ReflectionUtils;
import org.twins.core.dao.face.FaceEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.service.context.ContextService;
import org.twins.core.service.face.*;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.face.dao.widget.wt001.*;
import org.twins.face.domain.widget.wt001.FaceWT001Config;
import org.twins.face.domain.widget.wt001.FaceWT001CreateFormConfig;
import org.twins.face.domain.widget.wt001.FaceWT001FilterFormConfig;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Isolated unit tests for the WT001 widget config assembled for the request ({@link FaceWT001Service#getConfig}):
 * the mapper gets the config ready — the pointed config row together with its search params, its columns (valid
 * for the twin, sorted by order), its groupings, its filter forms and its create forms. The column level runs
 * through the real column service (sorting and the variant rule), the other levels are stubbed.
 */
@ExtendWith(MockitoExtension.class)
class FaceWT001ServiceTest {

    private static final UUID FACE_ID = UUID.fromString("00000000-0000-0000-0031-000000000000");
    private static final UUID TWIN_ID = UUID.fromString("00000000-0000-0000-0031-000000000001");
    private static final UUID WIDGET_ID = UUID.fromString("00000000-0000-0000-0031-000000000002");
    private static final UUID CONTEXT_ID = UUID.fromString("00000000-0000-0000-0031-000000000003");
    private static final UUID RULE_HIDDEN = UUID.fromString("00000000-0000-0000-0031-000000000004");

    @Mock private FaceWT001Repository faceWT001Repository;
    @Mock private FaceWT001ColumnRepository faceWT001ColumnRepository;
    @Mock private TwinClassFieldService twinClassFieldService;
    @Mock private FaceService faceService;
    @Mock private ContextService contextService;
    @Mock private FaceWT001GroupingService faceWT001GroupingService;
    @Mock private FaceWT001FilterFormService faceWT001FilterFormService;
    @Mock private FaceWT001CreateFormService faceWT001CreateFormService;
    @Mock private FaceTwinPointerValidatorRuleService faceTwinPointerValidatorRuleService;
    @Mock private RequestTwinPointers requestTwinPointers;

    private FaceWT001Service service;
    private FaceWT001Entity widget;
    private TwinEntity currentTwin;

    @BeforeEach
    void setUp() {
        FaceWT001ColumnService columnService = new FaceWT001ColumnService(faceWT001ColumnRepository, twinClassFieldService);
        inject(columnService, FaceVariantsService.class, "faceService", faceService);
        inject(columnService, FaceVariantsService.class, "faceTwinPointerValidatorRuleService", faceTwinPointerValidatorRuleService);
        service = new FaceWT001Service(faceWT001Repository, faceService, new FaceSearchContextService(contextService, faceService),
                columnService, faceWT001GroupingService, faceWT001FilterFormService, faceWT001CreateFormService);
        // the variant and the pointed resolution of the base classes use services of their own (field-injected there)
        inject(service, FaceVariantsService.class, "faceService", faceService);
        inject(service, FacePointedService.class, "faceService", faceService);
        inject(service, FaceVariantsService.class, "faceTwinPointerValidatorRuleService", faceTwinPointerValidatorRuleService);
        widget = new FaceWT001Entity().setId(WIDGET_ID).setFaceId(FACE_ID).setSearchContextId(CONTEXT_ID);
        currentTwin = new TwinEntity().setId(TWIN_ID);
    }

    private static void inject(Object target, Class<?> declaringClass, String fieldName, Object value) {
        Field field = ReflectionUtils.findField(declaringClass, fieldName, value.getClass());
        ReflectionUtils.makeAccessible(field);
        ReflectionUtils.setField(field, target, value);
    }

    private static FaceWT001ColumnEntity column(String idSuffix, Integer order) {
        return new FaceWT001ColumnEntity()
                .setId(UUID.fromString("00000000-0000-0000-0031-0000000000" + idSuffix))
                .setFaceWT001Id(WIDGET_ID)
                .setOrder(order);
    }

    @Test
    void getConfig_assemblesTheWidgetWithEverythingValidForTheTwin() throws Exception {
        // the repository order is arbitrary: the config must be sorted by order, the hidden column must be absent
        FaceWT001ColumnEntity columnB = column("11", 2);
        FaceWT001ColumnEntity columnHidden = column("12", 0).setTwinPointerValidatorRuleId(RULE_HIDDEN);
        FaceWT001ColumnEntity columnA = column("13", 1);
        FaceWT001GroupingEntity grouping = new FaceWT001GroupingEntity();
        FaceWT001FilterFormConfig filterForm = new FaceWT001FilterFormConfig();
        FaceWT001CreateFormConfig createForm = new FaceWT001CreateFormConfig();
        when(faceService.findEntitySafe(FACE_ID)).thenReturn(new FaceEntity());
        when(faceService.getRequestFacePointers()).thenReturn(requestTwinPointers);
        when(requestTwinPointers.getCurrentTwin()).thenReturn(currentTwin);
        when(faceWT001Repository.findByFaceId(FACE_ID)).thenReturn(List.of(widget));
        when(contextService.collectContextsForTwin(Set.of(CONTEXT_ID), currentTwin)).thenReturn(Map.of(CONTEXT_ID, Map.of("status", "open")));
        when(faceWT001ColumnRepository.findByFaceWT001IdInAndActiveTrue(anySet())).thenReturn(List.of(columnB, columnHidden, columnA));
        when(faceTwinPointerValidatorRuleService.isValid(RULE_HIDDEN)).thenReturn(false);
        when(faceWT001GroupingService.filterVariantsSorted(ArgumentMatchers.<Kit<FaceWT001GroupingEntity, UUID>>any())).thenReturn(List.of(grouping));
        when(faceWT001FilterFormService.getFilterFormConfigs(widget)).thenReturn(List.of(filterForm));
        when(faceWT001CreateFormService.getCreateFormConfigs(widget)).thenReturn(List.of(createForm));

        FaceWT001Config config = service.getConfig(FACE_ID, TWIN_ID);

        assertSame(widget, config.getConfigEntity());
        // the widget points at the twin of the request
        assertEquals(TWIN_ID, config.getTargetTwinId());
        assertEquals(Map.of("status", "open"), config.getSearchParams());
        assertEquals(List.of(columnA.getId(), columnB.getId()), config.getColumns().stream().map(FaceWT001ColumnEntity::getId).toList());
        assertEquals(List.of(grouping), config.getGroupings());
        assertEquals(List.of(filterForm), config.getFilterForms());
        assertEquals(List.of(createForm), config.getCreateForms());
    }

    @Test
    void getConfig_widgetWithoutContextHasNoSearchParams() throws Exception {
        widget.setSearchContextId(null);
        when(faceService.findEntitySafe(FACE_ID)).thenReturn(new FaceEntity());
        when(faceService.getRequestFacePointers()).thenReturn(requestTwinPointers);
        when(requestTwinPointers.getCurrentTwin()).thenReturn(currentTwin);
        when(faceWT001Repository.findByFaceId(FACE_ID)).thenReturn(List.of(widget));
        when(faceWT001ColumnRepository.findByFaceWT001IdInAndActiveTrue(anySet())).thenReturn(List.of());

        FaceWT001Config config = service.getConfig(FACE_ID, TWIN_ID);

        assertNull(config.getSearchParams());
        assertTrue(config.getColumns().isEmpty());
        verifyNoInteractions(contextService);
    }
}
