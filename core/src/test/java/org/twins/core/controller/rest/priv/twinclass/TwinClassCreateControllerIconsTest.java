package org.twins.core.controller.rest.priv.twinclass;

import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.domain.twinclass.TwinClassCreate;
import org.twins.core.dto.rest.Response;
import org.twins.core.dto.rest.twinclass.TwinClassCreateDTOv1;
import org.twins.core.dto.rest.twinclass.TwinClassCreateRqDTOv2;
import org.twins.core.mappers.rest.related.RelatedObjectsRestDTOConverter;
import org.twins.core.mappers.rest.twinclass.TwinClassCreateRestDTOReverseMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassCreateRestDTOReverseMapperV2;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.service.twinclass.TwinClassService;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;

/**
 * TWINS-962: guards the "independent FileData per batch item" contract of the multipart create endpoint.
 * Two items referencing the same multipart part must receive independent FileData instances
 * (a fresh stream per resolution) — a single shared InputStream would be consumed and closed
 * by the storager on the first item, breaking the rest of the batch.
 */
public class TwinClassCreateControllerIconsTest extends BaseUnitTest {

    @Mock
    private TwinClassService twinClassService;
    @Mock
    private TwinClassRestDTOMapper twinClassRestDTOMapper;
    @Mock
    private TwinClassCreateRestDTOReverseMapper twinClassCreateRestDTOReverseMapper;
    @Mock
    private TwinClassCreateRestDTOReverseMapperV2 twinClassCreateRestDTOReverseMapperV2;
    @Mock
    private RelatedObjectsRestDTOConverter relatedObjectsRestDTOMapper;

    @InjectMocks
    private TwinClassCreateController controller;

    @Test
    public void twoItemsReferencingSamePartGetIndependentIconStreams() throws Exception {
        TwinClassCreateDTOv1 firstDto = new TwinClassCreateDTOv1().setIconLightLink("multipart://icon1");
        TwinClassCreateDTOv1 secondDto = new TwinClassCreateDTOv1().setIconLightLink("multipart://icon1");
        TwinClassCreateRqDTOv2 request = new TwinClassCreateRqDTOv2()
                .setTwinClassCreates(List.of(firstDto, secondDto));

        MultipartFile iconPart = Mockito.mock(MultipartFile.class);
        Mockito.when(iconPart.getInputStream()).thenAnswer(invocation -> new ByteArrayInputStream(new byte[]{1, 2, 3}));
        Mockito.when(iconPart.getOriginalFilename()).thenReturn("icon.png");
        Mockito.when(iconPart.getSize()).thenReturn(3L);

        TwinClassCreate first = new TwinClassCreate();
        TwinClassCreate second = new TwinClassCreate();
        Mockito.when(twinClassCreateRestDTOReverseMapperV2.convertCollection(request.getTwinClassCreates()))
                .thenReturn(List.of(first, second));
        Mockito.when(twinClassService.createInDomainClass(anyList()))
                .thenReturn(List.of(new TwinClassEntity(), new TwinClassEntity()));

        ResponseEntity<? extends Response> rs = controller.processBatch(request, null, Map.of("icon1", iconPart));

        assertEquals(HttpStatus.OK, rs.getStatusCode());
        assertNotNull(first.getIconLight(), "first item must receive the icon");
        assertNotNull(second.getIconLight(), "second item must receive the icon");
        assertNotSame(first.getIconLight(), second.getIconLight(),
                "each item must receive its own FileData instance — a shared InputStream is consumed by the first storager call");
        assertNull(first.getIconDark(), "no dark icon link must mean no dark icon");
    }

    @Test
    public void itemWithoutIconLinkGetsNoIcon() throws Exception {
        TwinClassCreateDTOv1 dto = new TwinClassCreateDTOv1(); // no icon links at all
        TwinClassCreateRqDTOv2 request = new TwinClassCreateRqDTOv2()
                .setTwinClassCreates(List.of(dto));

        TwinClassCreate create = new TwinClassCreate();
        Mockito.when(twinClassCreateRestDTOReverseMapperV2.convertCollection(request.getTwinClassCreates()))
                .thenReturn(List.of(create));
        Mockito.when(twinClassService.createInDomainClass(anyList()))
                .thenReturn(List.of(new TwinClassEntity()));

        ResponseEntity<? extends Response> rs = controller.processBatch(request, null, Map.of());

        assertEquals(HttpStatus.OK, rs.getStatusCode());
        assertNull(create.getIconLight(), "no link must resolve to no icon");
        assertNull(create.getIconDark(), "no link must resolve to no icon");
    }
}
