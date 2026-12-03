package org.twins.core.unit.service.twin;

import org.cambium.common.kit.Kit;
import org.cambium.featurer.FeaturerService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorage;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit contract of TwinService.loadFields — the demand-driven bulk load behind twin grouping.
 * Only the requested BASE fields drive the queries, each through its own field storage (kit-backed
 * fields fill their twin kits, reference fields fill the lazy relations); storages of one class
 * merge into a single load; dynamic field ids are skipped before the metadata load (partial
 * fieldValuesKit loading is not supported yet) and empty input is a no-op.
 */
class TwinServiceLoadFieldsTest extends BaseUnitTest {

    @Mock
    private FeaturerService featurerService;

    @Mock
    private TwinClassFieldService twinClassFieldService;

    @InjectMocks
    private TwinService twinService;

    @Test
    void baseFieldsLoadThroughTheirOwnStorages() throws Exception {
        TwinEntity first = new TwinEntity().setId(UUID.randomUUID());
        TwinEntity second = new TwinEntity().setId(UUID.randomUUID());
        TwinFieldStorage userStorage = mock(TwinFieldStorage.class);
        TwinFieldStorage statusStorage = mock(TwinFieldStorage.class);
        TwinFieldStorage tagStorage = mock(TwinFieldStorage.class);
        TwinClassFieldEntity assignee = baseField(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID, 1322, userStorage);
        TwinClassFieldEntity status = baseField(SystemIds.TwinClassField.Base.STATUS_ID, 1324, statusStorage);
        TwinClassFieldEntity tags = baseField(SystemIds.TwinClassField.Base.TAGS, 1330, tagStorage);
        when(twinClassFieldService.findEntitiesSafe(anyCollection())).thenReturn(
                new Kit<>(List.of(assignee, status, tags), TwinClassFieldEntity::getId));

        twinService.loadFields(List.of(first, second),
                Set.of(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID, SystemIds.TwinClassField.Base.STATUS_ID, SystemIds.TwinClassField.Base.TAGS));

        // one bulk load per storage, over the whole batch
        verify(userStorage).load(argThat(kit -> kit instanceof Kit && ((Kit<?, ?>) kit).size() == 2));
        verify(statusStorage).load(any());
        verify(tagStorage).load(any());
    }

    @Test
    void fieldsOfOneStorageMergeIntoASingleLoad() throws Exception {
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        TwinFieldStorage userStorage = mock(TwinFieldStorage.class);
        // assignee, owner and creator share the user base-field typer, hence one storage
        FieldTyper userTyper = mock(FieldTyper.class);
        when(featurerService.getFeaturer(1322, FieldTyper.class)).thenReturn(userTyper);
        when(userTyper.getStorage(any(TwinClassFieldEntity.class))).thenReturn(userStorage);
        TwinClassFieldEntity assignee = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID).setFieldTyperFeaturerId(1322);
        TwinClassFieldEntity owner = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.OWNER_USER_ID).setFieldTyperFeaturerId(1322);
        TwinClassFieldEntity creator = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.CREATOR_USER_ID).setFieldTyperFeaturerId(1322);
        when(twinClassFieldService.findEntitiesSafe(anyCollection())).thenReturn(
                new Kit<>(List.of(assignee, owner, creator), TwinClassFieldEntity::getId));

        twinService.loadFields(List.of(twin), Set.of(
                SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID,
                SystemIds.TwinClassField.Base.OWNER_USER_ID,
                SystemIds.TwinClassField.Base.CREATOR_USER_ID));

        verify(userStorage, times(1)).load(any());
    }

    @Test
    void dynamicFieldIdsAreSkippedBeforeTheMetadataLoad() throws Exception {
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        TwinFieldStorage userStorage = mock(TwinFieldStorage.class);
        TwinClassFieldEntity assignee = baseField(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID, 1322, userStorage);
        when(twinClassFieldService.findEntitiesSafe(anyCollection())).thenReturn(
                new Kit<>(List.of(assignee), TwinClassFieldEntity::getId));

        twinService.loadFields(List.of(twin), Set.of(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID, UUID.randomUUID()));

        // the dynamic id never reaches the metadata load, the base field loads through its storage
        ArgumentCaptor<Collection<UUID>> ids = ArgumentCaptor.forClass(Collection.class);
        verify(twinClassFieldService).findEntitiesSafe(ids.capture());
        assertEquals(List.of(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID), new ArrayList<>(ids.getValue()));
        verify(userStorage).load(any());
    }

    @Test
    void onlyDynamicIdsTriggerNothingAtAll() throws Exception {
        twinService.loadFields(List.of(new TwinEntity().setId(UUID.randomUUID())), Set.of(UUID.randomUUID()));

        verifyNoInteractions(twinClassFieldService, featurerService);
    }

    @Test
    void emptyInputsAreANoOp() throws Exception {
        twinService.loadFields(List.of(), Set.of(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID));
        twinService.loadFields(List.of(new TwinEntity().setId(UUID.randomUUID())), Set.of());

        verifyNoInteractions(twinClassFieldService, featurerService);
    }

    /** A base field row wired to a typer mock returning the given storage. */
    private TwinClassFieldEntity baseField(UUID fieldId, int typerId, TwinFieldStorage storage) throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(fieldId).setFieldTyperFeaturerId(typerId);
        FieldTyper typer = mock(FieldTyper.class);
        when(typer.getStorage(field)).thenReturn(storage);
        when(featurerService.getFeaturer(typerId, FieldTyper.class)).thenReturn(typer);
        return field;
    }
}
