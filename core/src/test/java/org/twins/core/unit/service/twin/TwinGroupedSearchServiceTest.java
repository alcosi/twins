package org.twins.core.unit.service.twin;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.domain.twin.*;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.sort.GroupSort;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.value.*;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.twin.TwinFieldService;
import org.twins.core.service.twin.TwinGroupedSearchService;
import org.twins.core.service.twin.TwinSearchService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TwinGroupedSearchServiceTest {
    @Mock
    private TwinSearchService twinSearchService;
    @Mock
    private TwinClassFieldService twinClassFieldService;
    @Mock
    private TwinService twinService;
    @Mock
    private TwinFieldService twinFieldService;
    @Mock
    private AuthService authService;
    @Mock
    private I18nService i18nService;
    @Mock
    private ApiUser apiUser;

    private TwinGroupedSearchService service;

    @BeforeEach
    void setUp() {
        service = new TwinGroupedSearchService(twinSearchService, twinClassFieldService, twinService,
                twinFieldService, authService, i18nService);
    }

    @Test
    void searchIsRequired() {
        ServiceException exception = assertThrows(ServiceException.class, () -> service.search(new TwinGroupedSearch()));
        assertEquals(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT.getCode(), exception.getErrorCode());
    }

    @Test
    void twoClassesAreAccepted() throws Exception {
        stubLevelFieldLoad();
        stubLocale();
        stubTranslations();
        when(twinSearchService.createSortSpecification(any(), any(), any())).thenReturn((root, query, cb) -> null);
        when(twinSearchService.findAllUnpaged(any(), any(), eq((long) TwinGroupedSearchService.MAX_TWINS))).thenReturn(List.of());

        TwinGroupedSearchResult result = service.search(new TwinGroupedSearch()
                .setSearch(classes(UUID.randomUUID(), UUID.randomUUID()))
                .setLevels(List.of(assignee())));

        assertTrue(result.getGroups().isEmpty());
    }

    @Test
    void assigneeGroupsKeepTheEmptyKeyLast() throws Exception {
        stubLevelFieldLoad();
        stubGetFieldValue();
        UUID ann = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
        TwinEntity task = new TwinEntity().setId(UUID.randomUUID()).setAssignerUserId(ann);
        TwinEntity unassigned = new TwinEntity().setId(UUID.randomUUID());
        stubLocale();
        stubTranslations();
        when(twinSearchService.createSortSpecification(any(), any(), any())).thenReturn((root, query, cb) -> null);
        when(twinSearchService.findAllUnpaged(any(), any(), anyLong())).thenReturn(List.of(task, unassigned));

        TwinGroupedSearchResult result = service.search(new TwinGroupedSearch()
                .setSearch(classes(UUID.randomUUID()))
                .setLevels(List.of(assignee())));

        assertEquals(Arrays.asList(ann, null), result.getGroups().stream().map(TwinGroup::getKey).toList());
        assertEquals(List.of(task.getId()), result.getGroups().get(0).getTwins().stream().map(TwinEntity::getId).toList());
        // the bulk-preloaded assignee rides in the key value: no per-group load is needed
        assertEquals("Ann", ((FieldValueUserSingle) result.getGroups().get(0).getKeyValue()).getValue().getName());
        assertNull(result.getGroups().get(1).getKey());
    }

    @Test
    void baseFieldRelationsAreBulkPreloadedForTheRequestedLevelsOnly() throws Exception {
        stubLevelFieldLoad();
        stubGetFieldValue();
        stubLocale();
        stubTranslations();
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID()).setAssignerUserId(UUID.randomUUID());
        when(twinSearchService.createSortSpecification(any(), any(), any())).thenReturn((root, query, cb) -> null);
        when(twinSearchService.findAllUnpaged(any(), any(), anyLong())).thenReturn(List.of(twin));

        service.search(new TwinGroupedSearch()
                .setSearch(classes(UUID.randomUUID()))
                .setLevels(List.of(assignee())));

        // the demand-driven preload gets exactly the level fields (base and dynamic alike); the
        // per-storage dispatch is TwinService.loadFields' contract
        ArgumentCaptor<Set<TwinClassFieldEntity>> levelFields = ArgumentCaptor.forClass(Set.class);
        verify(twinService).loadFields(eq(List.of(twin)), levelFields.capture());
        assertEquals(1, levelFields.getValue().size());
        assertEquals(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID, levelFields.getValue().iterator().next().getId());
    }

    @Test
    void statusGroupsSortByTheLocalizedI18nName() throws Exception {
        stubLevelFieldLoad();
        stubLocale();
        UUID done = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
        UUID pending = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
        UUID doneI18n = UUID.randomUUID();
        UUID pendingI18n = UUID.randomUUID();
        TwinEntity doneTask = new TwinEntity().setId(UUID.randomUUID()).setTwinStatusId(done);
        TwinEntity pendingTask = new TwinEntity().setId(UUID.randomUUID()).setTwinStatusId(pending);
        // the eager twinStatus is attached at once, carrying the business key and the i18n id
        when(twinFieldService.getFieldValue(any(TwinEntity.class), any(TwinClassFieldEntity.class))).thenAnswer(invocation -> {
            TwinEntity twin = invocation.getArgument(0);
            TwinClassFieldEntity field = invocation.getArgument(1);
            return new FieldValueStatus(field).setValue(new TwinStatusEntity()
                    .setId(twin.getTwinStatusId())
                    .setKey(done.equals(twin.getTwinStatusId()) ? "zzz_done" : "aaa_pending")
                    .setNameI18nId(done.equals(twin.getTwinStatusId()) ? doneI18n : pendingI18n));
        });
        when(i18nService.translateToLocale(anySet(), any(Locale.class)))
                .thenReturn(Map.of(doneI18n, "Done", pendingI18n, "Pending"));
        when(twinSearchService.createSortSpecification(any(), any(), any())).thenReturn((root, query, cb) -> null);
        when(twinSearchService.findAllUnpaged(any(), any(), anyLong())).thenReturn(List.of(pendingTask, doneTask));

        TwinGroupedSearchResult result = service.search(new TwinGroupedSearch()
                .setSearch(classes(UUID.randomUUID()))
                .setLevels(List.of(status())));

        // the business keys sort the other way round — only the localized names give this order
        assertEquals(List.of(done, pending), result.getGroups().stream().map(TwinGroup::getKey).toList());
    }

    @Test
    void tagsLevelGroupsByTheBulkLoadedTagKit() throws Exception {
        UUID tagOption1 = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
        UUID tagOption2 = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
        TwinEntity tagged = new TwinEntity().setId(UUID.randomUUID());
        TwinEntity untagged = new TwinEntity().setId(UUID.randomUUID());
        stubLevelFieldLoad();
        // TwinService.loadFields delegates to the tag field's storage (TwinFieldStorageTag.load),
        // which bulk-fills twin.twinTagKit — simulated here at the loadFields seam
        doAnswer(invocation -> {
            tagged.setTwinTagKit(new Kit<>(List.of(
                    new DataListOptionEntity().setId(tagOption1),
                    new DataListOptionEntity().setId(tagOption2)), DataListOptionEntity::getId));
            untagged.setTwinTagKit(new Kit<>(new ArrayList<>(), DataListOptionEntity::getId));
            return null;
        }).when(twinService).loadFields(anyCollection(), anySet());
        when(twinFieldService.getFieldValue(any(TwinEntity.class), any(TwinClassFieldEntity.class))).thenAnswer(invocation -> {
            TwinEntity twin = invocation.getArgument(0);
            TwinClassFieldEntity tagField = invocation.getArgument(1);
            FieldValueSelect select = new FieldValueSelect(tagField);
            if (twin.getTwinTagKit() != null) {
                select.setItems(twin.getTwinTagKit().getList());
            }
            return select;
        });
        stubLocale();
        stubTranslations();
        when(twinSearchService.createSortSpecification(any(), any(), any())).thenReturn((root, query, cb) -> null);
        when(twinSearchService.findAllUnpaged(any(), any(), anyLong())).thenReturn(List.of(tagged, untagged));

        TwinGroupedSearchResult result = service.search(new TwinGroupedSearch()
                .setSearch(classes(UUID.randomUUID()))
                .setLevels(List.of(new TwinGroupLevel().setTwinClassFieldId(SystemIds.TwinClassField.Base.TAGS))));

        // one twin lands in every branch of its options, the untagged one under the empty key
        assertEquals(Arrays.asList(tagOption1, tagOption2, null),
                result.getGroups().stream().map(TwinGroup::getKey).toList());
        ArgumentCaptor<Set<TwinClassFieldEntity>> levelFields = ArgumentCaptor.forClass(Set.class);
        verify(twinService).loadFields(eq(List.of(tagged, untagged)), levelFields.capture());
        assertEquals(1, levelFields.getValue().size());
        assertEquals(SystemIds.TwinClassField.Base.TAGS, levelFields.getValue().iterator().next().getId());
    }

    @Test
    void invalidMemberSortIsRejectedBeforeTheFetch() throws Exception {
        stubLevelFieldLoad();
        stubLocale();

        ServiceException exception = assertThrows(ServiceException.class, () -> service.search(new TwinGroupedSearch()
                .setSearch(classes(UUID.randomUUID()))
                .setLevels(List.of(assignee()))
                .setMemberSorts(List.of(new TwinMemberSort()))));
        assertEquals(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT.getCode(), exception.getErrorCode());
        verify(twinSearchService, never()).findAllUnpaged(any(), any(), anyLong());
    }

    @Test
    void fieldOfAnotherClassGroupsUnderTheEmptyKey() throws Exception {
        stubGetFieldValue();
        UUID fieldId = UUID.randomUUID();
        stubLevelFieldLoad();
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        stubLocale();
        stubTranslations();
        when(twinSearchService.createSortSpecification(any(), any(), any())).thenReturn((root, query, cb) -> null);
        when(twinSearchService.findAllUnpaged(any(), any(), anyLong())).thenReturn(List.of(twin));

        TwinGroupedSearchResult result = service.search(new TwinGroupedSearch()
                .setSearch(classes(UUID.randomUUID(), UUID.randomUUID()))
                .setLevels(List.of(new TwinGroupLevel().setTwinClassFieldId(fieldId))));

        assertEquals(1, result.getGroups().size());
        assertNull(result.getGroups().get(0).getKey());
        assertEquals(List.of(twin.getId()), result.getGroups().get(0).getTwins().stream().map(TwinEntity::getId).toList());
    }

    @Test
    void unsupportedBasicMemberSortIsRejectedBeforeTheFetch() throws Exception {
        stubLevelFieldLoad();
        stubLocale();

        ServiceException exception = assertThrows(ServiceException.class, () -> service.search(new TwinGroupedSearch()
                .setSearch(classes(UUID.randomUUID()))
                .setLevels(List.of(assignee()))
                .setMemberSorts(List.of(new TwinMemberSort()
                        .setFieldId(SystemIds.TwinClassField.Base.HEAD_ID)
                        .setDirection(SortDirection.DESC)))));
        assertEquals(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT.getCode(), exception.getErrorCode());
        verify(twinSearchService, never()).findAllUnpaged(any(), any(), anyLong());
    }

    @Test
    void linkFieldWithoutAValueGroupsUnderTheEmptyKey() throws Exception {
        stubGetFieldValue();
        UUID fieldId = UUID.randomUUID();
        stubLevelFieldLoad();
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        stubLocale();
        stubTranslations();
        when(twinSearchService.createSortSpecification(any(), any(), any())).thenReturn((root, query, cb) -> null);
        when(twinSearchService.findAllUnpaged(any(), any(), anyLong())).thenReturn(List.of(twin));

        TwinGroupedSearchResult result = service.search(new TwinGroupedSearch()
                .setSearch(classes(UUID.randomUUID()))
                .setLevels(List.of(new TwinGroupLevel().setTwinClassFieldId(fieldId))));

        assertEquals(1, result.getGroups().size());
        assertNull(result.getGroups().get(0).getKey());
        assertEquals(List.of(twin.getId()), result.getGroups().get(0).getTwins().stream().map(TwinEntity::getId).toList());
    }

    @Test
    void linkFieldIsGroupedByTheFarTwinIdFromTheFieldValuesKit() throws Exception {
        stubGetFieldValue();
        UUID fieldId = UUID.randomUUID();
        UUID dstId = UUID.randomUUID();
        stubLevelFieldLoad();
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        TwinEntity farTwin = new TwinEntity().setId(dstId);
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(fieldId);
        // the two seams of the dynamic flow, both stubbed here: TwinService.loadFields (its real
        // per-storage dispatch — TwinFieldStorageLink.load fills twin.twinLinks — is
        // TwinServiceLoadFieldsTest's contract) and TwinFieldService.getFieldValue (its real
        // typer-deserialize read is TwinFieldServiceTest's contract); the link value rides the kit
        // the way the stubbed reader hands it out
        doAnswer(invocation -> {
            twin.setFieldValuesKit(new Kit<>(FieldValue::getTwinClassFieldId));
            twin.getFieldValuesKit().add(new FieldValueLink(field).setForwardLink(true).setItems(List.of(farTwin)));
            return null;
        }).when(twinService).loadFields(anyCollection(), anySet());
        stubLocale();
        stubTranslations();
        when(twinSearchService.createSortSpecification(any(), any(), any())).thenReturn((root, query, cb) -> null);
        when(twinSearchService.findAllUnpaged(any(), any(), anyLong())).thenReturn(List.of(twin));

        TwinGroupedSearchResult result = service.search(new TwinGroupedSearch()
                .setSearch(classes(UUID.randomUUID()))
                .setLevels(List.of(new TwinGroupLevel().setTwinClassFieldId(fieldId))));

        assertEquals(1, result.getGroups().size());
        assertEquals(dstId, result.getGroups().get(0).getKey());
        // the far twin rides in the key value: no second findEntitiesSafe load is needed
        assertEquals(farTwin, ((FieldValueLinkSingle) result.getGroups().get(0).getKeyValue()).getValue());
        verify(twinService, never()).findEntitiesSafe(any());
    }

    /**
     * Base and dynamic level fields alike are regular twin_class_field rows; TwinClassFieldService.load
     * is mocked, so the level-to-field fill is simulated here: a bare row per requested id (kit-backed
     * rows carry their typer id, mirroring the real storage dispatch).
     */
    private void stubLevelFieldLoad() throws Exception {
        doAnswer(invocation -> {
            Collection<TwinGroupLevel> levels = invocation.getArgument(0);
            Function<TwinGroupLevel, UUID> idGetter = invocation.getArgument(1);
            BiConsumer<TwinGroupLevel, TwinClassFieldEntity> setter = invocation.getArgument(3);
            for (TwinGroupLevel level : levels) {
                TwinClassFieldEntity field = new TwinClassFieldEntity().setId(idGetter.apply(level));
                if (SystemIds.TwinClassField.Base.TAGS.equals(field.getId())) {
                    field.setFieldTyperFeaturerId(1330);
                } else if (SystemIds.TwinClassField.Base.MARKERS.equals(field.getId())) {
                    field.setFieldTyperFeaturerId(1331);
                }
                setter.accept(level, field);
            }
            return null;
        }).when(twinClassFieldService).load(anyCollection(), any(Function.class), any(Function.class), any(BiConsumer.class));
    }

    /**
     * Stands in for TwinFieldService.getFieldValue: the assignee column becomes the concrete user
     * value with the bulk-preloaded entity attached (or the typed empty value), dynamic fields read
     * the canonical kit, an absent value comes back typed-empty (the empty link shape covers the
     * level-less twins of every dynamic test here — the scalar is null either way).
     */
    private void stubGetFieldValue() throws Exception {
        when(twinFieldService.getFieldValue(any(TwinEntity.class), any(TwinClassFieldEntity.class))).thenAnswer(invocation -> {
            TwinEntity twin = invocation.getArgument(0);
            TwinClassFieldEntity field = invocation.getArgument(1);
            if (TwinEntity.BasicField.convertOrNull(field.getId()) == TwinEntity.BasicField.ASSIGNEE_USER_ID) {
                return twin.getAssignerUserId() == null
                        ? new FieldValueUserSingle(field)
                        : new FieldValueUserSingle(field).setValue(
                        new UserEntity().setId(twin.getAssignerUserId()).setName("Ann"));
            }
            FieldValue kitValue = twin.getFieldValuesKit() == null ? null : twin.getFieldValuesKit().get(field.getId());
            return kitValue != null ? kitValue : new FieldValueLink(field);
        });
    }

    private void stubLocale() throws Exception {
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getLocale()).thenReturn(Locale.ENGLISH);
    }

    /**
     * The bulk translate before the sort: no i18n-backed keys in these tests, so the map is empty
     * (the status test stubs its own names).
     */
    private void stubTranslations() {
        when(i18nService.translateToLocale(anySet(), any(Locale.class))).thenReturn(Map.of());
    }

    private static BasicSearch classes(UUID... classIds) {
        BasicSearch search = new BasicSearch();
        search.setTwinClassIdList(Set.of(classIds));
        return search;
    }

    private static TwinGroupLevel assignee() {
        return new TwinGroupLevel()
                .setTwinClassFieldId(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID)
                .setSort(GroupSort.VALUE)
                .setDirection(SortDirection.ASC);
    }

    private static TwinGroupLevel status() {
        return new TwinGroupLevel()
                .setTwinClassFieldId(SystemIds.TwinClassField.Base.STATUS_ID)
                .setSort(GroupSort.VALUE)
                .setDirection(SortDirection.ASC);
    }
}
