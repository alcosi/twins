package org.twins.core.unit.mappers.rest.twin;

import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.featurer.fieldtyper.value.*;
import org.twins.core.mappers.rest.datalist.DataListOptionRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.MapperMode;
import org.twins.core.mappers.rest.mappercontext.modes.DataListOptionMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinClassMode;
import org.twins.core.mappers.rest.twin.TwinBaseRestDTOMapper;
import org.twins.core.mappers.rest.twin.TwinFieldValueRestDTOMapperV2;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusRestDTOMapper;
import org.twins.core.mappers.rest.user.UserRestDTOMapper;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinlink.TwinLinkService;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.*;

/**
 * TwinFieldValueRestDTOMapperV2: the single-valued reference values of the base fields (twin class, data list
 * option) are serialized to the id of their entity, like their collection siblings, and the entity is
 * postponed into relatedObjects under the field value show mode of its type — hidden unless the client
 * asks for it. A value-less single serializes to an empty string and postpones nothing.
 */
public class TwinFieldValueRestDTOMapperV2Test {

    private static final TwinClassFieldEntity FIELD = new TwinClassFieldEntity().setId(UUID.randomUUID());

    private final DataListOptionRestDTOMapper dataListOptionRestDTOMapper = mock(DataListOptionRestDTOMapper.class);
    private final UserRestDTOMapper userRestDTOMapper = mock(UserRestDTOMapper.class);
    private final TwinStatusRestDTOMapper twinStatusRestDTOMapper = mock(TwinStatusRestDTOMapper.class);
    private final TwinClassRestDTOMapper twinClassRestDTOMapper = mock(TwinClassRestDTOMapper.class);
    private final TwinBaseRestDTOMapper twinBaseRestDTOMapper = mock(TwinBaseRestDTOMapper.class);
    private final TwinLinkService twinLinkService = mock(TwinLinkService.class);
    private final TwinService twinService = mock(TwinService.class);

    private final TwinFieldValueRestDTOMapperV2 mapper = new TwinFieldValueRestDTOMapperV2(
            dataListOptionRestDTOMapper,
            userRestDTOMapper,
            twinStatusRestDTOMapper,
            twinClassRestDTOMapper,
            twinBaseRestDTOMapper,
            twinLinkService,
            twinService);

    private static MapperContext relatedContext(MapperMode... modes) {
        return new MapperContext().setLazyRelations(false).setModes(modes);
    }

    private void verifyNothingIsPostponed() {
        verifyNoInteractions(dataListOptionRestDTOMapper, userRestDTOMapper, twinStatusRestDTOMapper, twinClassRestDTOMapper, twinBaseRestDTOMapper);
    }

    @Test
    public void twinClassSingleValueIsSerializedToItsIdAndPostponesNothingByDefault() throws Exception {
        TwinClassEntity twinClass = new TwinClassEntity();
        twinClass.setId(UUID.randomUUID());

        FieldValueText dto = mapper.convert(new FieldValueTwinClassSingle(FIELD).setValue(twinClass), relatedContext());

        assertEquals(twinClass.getId().toString(), dto.getValue());
        verifyNothingIsPostponed();
    }

    @Test
    public void twinClassSingleValueIsPostponedUnderTheRequestedFieldMode() throws Exception {
        TwinClassEntity twinClass = new TwinClassEntity();
        twinClass.setId(UUID.randomUUID());

        mapper.convert(new FieldValueTwinClassSingle(FIELD).setValue(twinClass),
                relatedContext(TwinClassMode.TwinField2TwinClassMode.DETAILED));

        // postponed under a fork carrying the level the client asked for
        ArgumentCaptor<MapperContext> contextCaptor = ArgumentCaptor.forClass(MapperContext.class);
        verify(twinClassRestDTOMapper).postpone(same(twinClass), contextCaptor.capture());
        assertTrue(contextCaptor.getValue().hasMode(TwinClassMode.DETAILED));
        verifyNoInteractions(dataListOptionRestDTOMapper, userRestDTOMapper, twinStatusRestDTOMapper, twinBaseRestDTOMapper);
    }

    @Test
    public void selectSingleValueIsSerializedToItsIdAndPostponesNothingByDefault() throws Exception {
        DataListOptionEntity option = new DataListOptionEntity();
        option.setId(UUID.randomUUID());

        FieldValueText dto = mapper.convert(new FieldValueSelectSingle(FIELD).setValue(option), relatedContext());

        assertEquals(option.getId().toString(), dto.getValue());
        verifyNothingIsPostponed();
    }

    @Test
    public void selectSingleValueIsPostponedUnderTheRequestedFieldMode() throws Exception {
        DataListOptionEntity option = new DataListOptionEntity();
        option.setId(UUID.randomUUID());

        mapper.convert(new FieldValueSelectSingle(FIELD).setValue(option),
                relatedContext(DataListOptionMode.TwinField2DataListOptionMode.SHORT));

        ArgumentCaptor<MapperContext> contextCaptor = ArgumentCaptor.forClass(MapperContext.class);
        verify(dataListOptionRestDTOMapper).postpone(same(option), contextCaptor.capture());
        assertTrue(contextCaptor.getValue().hasMode(DataListOptionMode.SHORT));
        verifyNoInteractions(userRestDTOMapper, twinStatusRestDTOMapper, twinClassRestDTOMapper, twinBaseRestDTOMapper);
    }

    @Test
    public void valuelessSinglesSerializeToEmptyStringEvenWhenTheModeIsOn() throws Exception {
        assertEquals("", mapper.convert(new FieldValueTwinClassSingle(FIELD),
                relatedContext(TwinClassMode.TwinField2TwinClassMode.DETAILED)).getValue());
        assertEquals("", mapper.convert(new FieldValueSelectSingle(FIELD),
                relatedContext(DataListOptionMode.TwinField2DataListOptionMode.SHORT)).getValue());
        verifyNothingIsPostponed();
    }

    @Test
    public void idValueIsSerializedToItsIdWithNoRelatedObject() throws Exception {
        UUID id = UUID.randomUUID();

        String value = mapper.convert(new FieldValueId(FIELD).setValue(id), relatedContext()).getValue();

        assertEquals(id.toString(), value);
        verifyNothingIsPostponed();
    }

    @Test
    public void referenceValueWithoutLoadedEntitiesIsStillRejected() {
        // ids without loaded entities are a transition state, not a value this mapper may serialize
        FieldValueReference reference = new FieldValueReference(FIELD, FieldValueLink.class, List.of(UUID.randomUUID()));

        assertThrows(ServiceException.class, () -> mapper.convert(reference, relatedContext()));
    }
}
