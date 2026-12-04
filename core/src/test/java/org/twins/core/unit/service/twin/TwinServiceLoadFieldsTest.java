package org.twins.core.unit.service.twin;

import org.cambium.common.kit.Kit;
import org.cambium.featurer.FeaturerService;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.featurer.fieldtyper.FieldTyper;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorage;
import org.twins.core.service.twin.TwinService;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/**
 * Unit contract of TwinService.loadFields — the demand-driven bulk load behind twin grouping.
 * Only the requested fields drive the queries, each through its own field storage: base kit-backed
 * fields fill their twin kits, base reference fields fill the lazy relations, dynamic fields fill
 * their own storage slice (TwinFieldStorageMater) — base and dynamic alike. Storages of one class
 * merge into a single load (TwinFieldStorage.canBeMerged) and empty input is a no-op.
 */
class TwinServiceLoadFieldsTest extends BaseUnitTest {

    @Mock
    private FeaturerService featurerService;

    @InjectMocks
    private TwinService twinService;

    @Test
    void baseFieldsLoadThroughTheirOwnStorages() throws Exception {
        TwinEntity first = new TwinEntity().setId(UUID.randomUUID());
        TwinEntity second = new TwinEntity().setId(UUID.randomUUID());
        TwinFieldStorage userStorage = mock(TwinFieldStorage.class);
        TwinFieldStorage statusStorage = mock(TwinFieldStorage.class);
        TwinFieldStorage tagStorage = mock(TwinFieldStorage.class);
        TwinClassFieldEntity assignee = field(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID, 1322, userStorage);
        TwinClassFieldEntity status = field(SystemIds.TwinClassField.Base.STATUS_ID, 1324, statusStorage);
        TwinClassFieldEntity tags = field(SystemIds.TwinClassField.Base.TAGS, 1330, tagStorage);

        twinService.loadFields(List.of(first, second), Set.of(assignee, status, tags));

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

        twinService.loadFields(List.of(twin), Set.of(assignee, owner, creator));

        verify(userStorage, times(1)).load(any());
    }

    @Test
    void dynamicFieldsLoadThroughTheirOwnStorages() throws Exception {
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID());
        TwinFieldStorage simpleStorage = mock(TwinFieldStorage.class);
        TwinFieldStorage linkStorage = mock(TwinFieldStorage.class);
        TwinClassFieldEntity simple = field(UUID.randomUUID(), 1310, simpleStorage);
        TwinClassFieldEntity link = field(UUID.randomUUID(), 1311, linkStorage);

        twinService.loadFields(List.of(twin), Set.of(simple, link));

        // no base-field filtering: a dynamic field loads through its own storage, like a base one
        verify(simpleStorage).load(any());
        verify(linkStorage).load(any());
    }

    @Test
    void emptyInputsAreANoOp() throws Exception {
        TwinClassFieldEntity assignee = new TwinClassFieldEntity().setId(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID);
        twinService.loadFields(List.of(), Set.of(assignee));
        twinService.loadFields(List.of(new TwinEntity().setId(UUID.randomUUID())), Set.of());

        verifyNoInteractions(featurerService);
    }

    /** A field row wired to a typer mock returning the given storage. */
    private TwinClassFieldEntity field(UUID fieldId, int typerId, TwinFieldStorage storage) throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(fieldId).setFieldTyperFeaturerId(typerId);
        FieldTyper typer = mock(FieldTyper.class);
        when(typer.getStorage(field)).thenReturn(storage);
        when(featurerService.getFeaturer(typerId, FieldTyper.class)).thenReturn(typer);
        return field;
    }
}
