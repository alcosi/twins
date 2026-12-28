package org.twins.core.unit.service.twin;

import org.cambium.common.pagination.PaginationResult;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.common.util.UuidUtils;
import org.cambium.featurer.FeaturerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.twins.core.dao.link.LinkEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinLinkEntity;
import org.twins.core.dao.twin.TwinLinkRepository;
import org.twins.core.dao.twin.TwinRepository;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.domain.TwinFieldClause;
import org.twins.core.domain.TwinFieldFilter;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.domain.search.TwinFieldValueSearchId;
import org.twins.core.domain.search.TwinGroupField;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.FieldTyperLink;
import org.twins.core.service.link.LinkService;
import org.twins.core.service.twin.TwinLinkEmptyGroupService;
import org.twins.core.service.twin.TwinSearchService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TwinLinkEmptyGroupServiceTest {
    private static final UUID HEAD_ID = UUID.fromString("01a29f93-9ec7-7715-b9f8-762e9ded5d5e");
    private static final UUID TASK_CLASS_ID = UUID.fromString("7c027b60-0f6c-445c-9889-8ee3855d2c59");
    private static final UUID SUB_OBJECT_CLASS_ID = UUID.fromString("a6fd2a8a-0699-3fd3-b46e-dd64026f5ec4");
    private static final UUID WORK_TYPE_CLASS_ID = UUID.fromString("c574b16a-ab99-3f1c-8fbe-3791903ba73a");
    private static final UUID SUB_OBJECT_FIELD_ID = UUID.fromString("c0a1e001-0056-4000-8000-000000000001");
    private static final UUID WORK_TYPE_FIELD_ID = UUID.fromString("01a2a1b3-3fe3-72be-bafa-bbc6c0b76390");
    private static final UUID WORK_TYPE_SUB_OBJECT_FIELD_ID = UUID.fromString("01a2a1b3-3fe3-72be-bafd-000000000002");
    private static final UUID SUB_OBJECT_LINK_ID = UUID.fromString("8ffd842b-3895-4473-bb4e-958da84dfb11");
    private static final UUID WORK_TYPE_LINK_ID = UUID.fromString("7d4e2a91-6f3b-4c8e-a1d5-9b0c4e7f2a36");
    private static final UUID WORK_TYPE_SUB_OBJECT_LINK_ID = UUID.fromString("10bef6e2-f26a-4ca8-95bc-0b2a284f5a9f");
    private static final UUID SUB_OBJECT_ID = UUID.fromString("01a2a701-13ce-7902-87b2-95c31890f308");
    private static final UUID WORK_TYPE_A = UUID.fromString("01a2a6f1-c023-78f8-85b0-f746fc4b629d");
    private static final UUID WORK_TYPE_B = UUID.fromString("01a2a701-c1e1-76e2-a153-7beaa6afe7aa");

    @Mock private TwinSearchService twinSearchService;
    @Mock private TwinClassFieldService twinClassFieldService;
    @Mock private TwinClassService twinClassService;
    @Mock private LinkService linkService;
    @Mock private TwinLinkRepository twinLinkRepository;
    @Mock private TwinRepository twinRepository;
    @Mock private FeaturerService featurerService;
    @Mock private FieldTyperLink fieldTyperLink;

    private TwinLinkEmptyGroupService service;
    private final Map<UUID, LinkEntity> links = new HashMap<>();
    private boolean linkResolutionStubbed;

    @BeforeEach
    void setUp() {
        service = new TwinLinkEmptyGroupService(
                twinSearchService, twinClassFieldService, twinClassService, linkService,
                twinLinkRepository, twinRepository, featurerService);
    }

    @Test
    void appliesToHeadScopedLinkGrouping() throws Exception {
        TwinGroupField field = linkGroupField(SUB_OBJECT_FIELD_ID, TASK_CLASS_ID, "subObject", SUB_OBJECT_LINK_ID);
        stubFieldLoad(field);
        assertTrue(service.applies(taskSearch(), Set.of(field)));
        assertFalse(service.applies(new BasicSearch(), Set.of(field)));

        TwinGroupField datalist = TwinGroupField.of(UUID.randomUUID());
        datalist.setTwinClassField(new TwinClassFieldEntity().setId(datalist.getTwinClassFieldId()).setFieldTyperFeaturerId(1305));
        doAnswer(invocation -> null).when(twinSearchService).loadTwinClassFields(anyCollection());
        assertFalse(service.applies(taskSearch(), Set.of(datalist)));
    }

    @Test
    void addsHeadTwinsThatHaveNoMatchingRows() throws Exception {
        TwinGroupField field = linkGroupField(SUB_OBJECT_FIELD_ID, TASK_CLASS_ID, "subObject", SUB_OBJECT_LINK_ID);
        UUID linkedSubObject = UUID.fromString("01a29fb2-9f21-7592-9913-03370c40a83b");
        stubLink(field.getTwinClassField(), SUB_OBJECT_LINK_ID, TASK_CLASS_ID, SUB_OBJECT_CLASS_ID);
        when(twinSearchService.groupByFields(any(BasicSearch.class), anySet()))
                .thenReturn(new ArrayList<>(List.of(taskGroup(field, linkedSubObject, 1L))));
        when(twinSearchService.newSearch()).thenReturn(new BasicSearch());
        when(twinSearchService.search(any(BasicSearch.class))).thenReturn(List.of(
                twin(linkedSubObject, "Second sub object"),
                twin(SUB_OBJECT_ID, "Some new subobejct")));
        stubGroupedValueMapping();

        PaginationResult<GroupResult<TwinEntity, TwinGroupField>> result = service.group(
                taskSearch(), Set.of(field), GroupSort.COUNT, SortDirection.DESC, page());

        assertEquals(2, result.getTotal());
        assertEquals(1L, result.getList().get(0).getCount());
        assertEquals(linkedSubObject, groupId(result.getList().get(0), field));
        assertEquals(0L, result.getList().get(1).getCount());
        assertEquals(SUB_OBJECT_ID, groupId(result.getList().get(1), field));
    }

    @Test
    void nestedGroupsFollowTheOpenedLinkValue() throws Exception {
        TwinGroupField field = linkGroupField(WORK_TYPE_FIELD_ID, TASK_CLASS_ID, "workTypeTwin", WORK_TYPE_LINK_ID);
        TwinClassFieldEntity taskSubObject = linkField(SUB_OBJECT_FIELD_ID, TASK_CLASS_ID, "subObject", SUB_OBJECT_LINK_ID);
        TwinClassFieldEntity workTypeSubObject = linkField(WORK_TYPE_SUB_OBJECT_FIELD_ID, WORK_TYPE_CLASS_ID, "subObject", WORK_TYPE_SUB_OBJECT_LINK_ID);
        stubLink(field.getTwinClassField(), WORK_TYPE_LINK_ID, TASK_CLASS_ID, WORK_TYPE_CLASS_ID);
        stubLink(taskSubObject, SUB_OBJECT_LINK_ID, TASK_CLASS_ID, SUB_OBJECT_CLASS_ID);
        stubLink(workTypeSubObject, WORK_TYPE_SUB_OBJECT_LINK_ID, WORK_TYPE_CLASS_ID, SUB_OBJECT_CLASS_ID);
        when(twinClassService.findEntitySafe(WORK_TYPE_CLASS_ID)).thenReturn(new org.twins.core.dao.twinclass.TwinClassEntity().setId(WORK_TYPE_CLASS_ID));
        when(twinClassFieldService.findByTwinClassIdIn(anySet())).thenReturn(List.of(workTypeSubObject));
        when(twinSearchService.groupByFields(any(BasicSearch.class), anySet())).thenAnswer(invocation -> new ArrayList<>());
        when(twinSearchService.newSearch()).thenReturn(new BasicSearch());
        when(twinSearchService.search(any(BasicSearch.class))).thenReturn(List.of(
                twin(WORK_TYPE_A, "Linked work type"),
                twin(WORK_TYPE_B, "Other work type")));
        when(twinLinkRepository.findBySrcTwinIdInAndLinkId(anyCollection(), eq(WORK_TYPE_SUB_OBJECT_LINK_ID)))
                .thenReturn(List.of(new TwinLinkEntity().setSrcTwinId(WORK_TYPE_A).setDstTwinId(SUB_OBJECT_ID)));
        stubGroupedValueMapping();

        BasicSearch underSubObject = taskSearch();
        underSubObject.setFieldsFilter(idFilter(taskSubObject, SUB_OBJECT_ID));
        PaginationResult<GroupResult<TwinEntity, TwinGroupField>> linked = service.group(
                underSubObject, Set.of(field), GroupSort.VALUE, SortDirection.ASC, page());
        assertEquals(1, linked.getTotal());
        assertEquals(WORK_TYPE_A, groupId(linked.getList().get(0), field));

        BasicSearch unsetSubObject = taskSearch();
        unsetSubObject.setFieldsFilter(idFilter(taskSubObject, UuidUtils.NULLIFY_MARKER));
        PaginationResult<GroupResult<TwinEntity, TwinGroupField>> unset = service.group(
                unsetSubObject, Set.of(field), GroupSort.VALUE, SortDirection.ASC, page());
        assertEquals(1, unset.getTotal());
        assertEquals(WORK_TYPE_B, groupId(unset.getList().get(0), field));
    }

    private void stubFieldLoad(TwinGroupField field) throws Exception {
        doAnswer(invocation -> {
            Collection<TwinGroupField> fields = invocation.getArgument(0);
            for (TwinGroupField item : fields) {
                if (item.getTwinClassField() == null)
                    item.setTwinClassField(field.getTwinClassField());
            }
            return null;
        }).when(twinSearchService).loadTwinClassFields(anyCollection());
    }

    private void stubLink(TwinClassFieldEntity field, UUID linkId, UUID srcClassId, UUID dstClassId) throws Exception {
        if (!linkResolutionStubbed) {
            when(featurerService.getFeaturer(FeaturerTwins.ID_1310, FieldTyperLink.class)).thenReturn(fieldTyperLink);
            when(featurerService.extractProperties(eq(fieldTyperLink), any())).thenAnswer(invocation -> {
                HashMap<String, String> params = invocation.getArgument(1);
                Properties properties = new Properties();
                properties.putAll(params);
                properties.putIfAbsent("isForward", "true");
                return properties;
            });
            when(fieldTyperLink.getLinkId(any(Properties.class))).thenAnswer(invocation -> {
                Properties properties = invocation.getArgument(0);
                return UUID.fromString(properties.getProperty("linkUUID"));
            });
            when(linkService.findEntitySafe(any(UUID.class))).thenAnswer(invocation -> links.get(invocation.getArgument(0)));
            linkResolutionStubbed = true;
        }
        links.put(linkId, new LinkEntity()
                .setId(linkId)
                .setSrcTwinClassId(srcClassId)
                .setDstTwinClassId(dstClassId)
                .setDstTwinClassInheritable(true));
    }

    private void stubGroupedValueMapping() throws Exception {
        doAnswer(invocation -> {
            TwinEntity entity = invocation.getArgument(0);
            TwinGroupField field = invocation.getArgument(1);
            Object value = invocation.getArgument(2);
            entity.setGroupedFieldValues(new HashMap<>(Map.of(field.getTwinClassFieldId(), value)));
            return null;
        }).when(twinSearchService).mapGroupedField(any(), any(), any());
    }

    private static TwinGroupField linkGroupField(UUID fieldId, UUID classId, String key, UUID linkId) {
        TwinGroupField field = TwinGroupField.of(fieldId);
        field.setTwinClassField(linkField(fieldId, classId, key, linkId));
        return field;
    }

    private static TwinClassFieldEntity linkField(UUID fieldId, UUID classId, String key, UUID linkId) {
        HashMap<String, String> params = new HashMap<>();
        params.put("linkUUID", linkId.toString());
        return new TwinClassFieldEntity()
                .setId(fieldId)
                .setTwinClassId(classId)
                .setKey(key)
                .setFieldTyperFeaturerId(FeaturerTwins.ID_1310)
                .setFieldTyperParams(params);
    }

    private static BasicSearch taskSearch() {
        BasicSearch search = new BasicSearch();
        search.addHeadTwinId(HEAD_ID);
        search.addTwinClassId(TASK_CLASS_ID, false);
        return search;
    }

    private static SimplePagination page() {
        return new SimplePagination().setOffset(0).setLimit(20);
    }

    private static TwinEntity twin(UUID id, String name) {
        return new TwinEntity().setId(id).setName(name);
    }

    private static GroupResult<TwinEntity, TwinGroupField> taskGroup(TwinGroupField field, UUID value, long count) {
        TwinEntity entity = new TwinEntity();
        Map<UUID, Object> values = new HashMap<>();
        values.put(field.getTwinClassFieldId(), value);
        entity.setGroupedFieldValues(values);
        return new GroupResult<TwinEntity, TwinGroupField>()
                .setEntity(entity)
                .setCount(count)
                .setGroupFields(Set.of(field));
    }

    private static UUID groupId(GroupResult<TwinEntity, TwinGroupField> group, TwinGroupField field) {
        Object value = group.getEntity().getGroupedFieldValues().get(field.getTwinClassFieldId());
        return value instanceof UUID id ? id : null;
    }

    private static TwinFieldFilter idFilter(TwinClassFieldEntity field, UUID value) {
        TwinFieldValueSearchId search = new TwinFieldValueSearchId().setIdList(Set.of(value));
        search.setTwinClassFieldEntity(field);
        return new TwinFieldFilter().addClause(new TwinFieldClause().addCondition(search));
    }
}
