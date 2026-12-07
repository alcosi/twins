package org.twins.core.controller.rest.priv.twinclass;

import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.domain.twinclass.TwinClassUpdate;
import org.twins.core.dto.rest.Response;
import org.twins.core.dto.rest.twinclass.TwinClassUpdateDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassUpdateRqDTOv2;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassUpdateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassUpdateRestDTOReverseMapperV2;
import org.twins.core.service.twinclass.TwinClassService;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TWINS-962: same "independent FileData per batch item" contract as on the create endpoint,
 * here for the multipart update endpoint — two items referencing the same part must not share
 * a single consumable InputStream.
 */
public class TwinClassUpdateControllerIconsTest extends BaseUnitTest {

    @Mock
    private TwinClassService twinClassService;
    @Mock
    private TwinClassRestDTOMapper twinClassRestDTOMapper;
    @Mock
    private RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;
    @Mock
    private TwinClassUpdateRestDTOReverseMapper twinClassUpdateRestDTOReverseMapper;
    @Mock
    private TwinClassUpdateRestDTOReverseMapperV2 twinClassUpdateRestDTOReverseMapperV2;

    @InjectMocks
    private TwinClassUpdateController controller;

    @Test
    public void twoItemsReferencingSamePartGetIndependentIconStreams() throws Exception {
        TwinClassUpdateDTOv1 firstDto = new TwinClassUpdateDTOv1()
                .setTwinClassId(UUID.randomUUID())
                .setIconDarkLink("multipart://icon1");
        TwinClassUpdateDTOv1 secondDto = new TwinClassUpdateDTOv1()
                .setTwinClassId(UUID.randomUUID())
                .setIconDarkLink("multipart://icon1");
        TwinClassUpdateRqDTOv2 request = new TwinClassUpdateRqDTOv2()
                .setTwinClassUpdates(List.of(firstDto, secondDto));

        MultipartFile iconPart = Mockito.mock(MultipartFile.class);
        Mockito.when(iconPart.getInputStream()).thenAnswer(invocation -> new ByteArrayInputStream(new byte[]{1, 2, 3}));
        Mockito.when(iconPart.getOriginalFilename()).thenReturn("icon.png");
        Mockito.when(iconPart.getSize()).thenReturn(3L);

        TwinClassUpdate first = new TwinClassUpdate();
        TwinClassUpdate second = new TwinClassUpdate();
        Mockito.when(twinClassUpdateRestDTOReverseMapperV2.convertCollection(request.getTwinClassUpdates()))
                .thenReturn(List.of(first, second));

        ResponseEntity<? extends Response> rs = controller.processUpdateBatch(request, Map.of("icon1", iconPart));

        assertEquals(HttpStatus.OK, rs.getStatusCode());
        assertNotNull(first.getIconDark(), "first item must receive the icon");
        assertNotNull(second.getIconDark(), "second item must receive the icon");
        assertNotSame(first.getIconDark(), second.getIconDark(),
                "each item must receive its own FileData instance — a shared InputStream is consumed by the first storager call");
        assertNull(first.getIconLight(), "no light icon link must mean no light icon");
    }
}
