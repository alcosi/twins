package org.twins.core.service.twinclass;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.file.FileData;
import org.cambium.common.util.ChangesHelper;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.resource.ResourceEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.service.resource.ResourceService;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * TWINS-962: regression test for the dark-icon copy-paste bug in
 * {@link TwinClassService#updateTwinClassIcons} — the dark branch previously wrote the LIGHT icon
 * fields, so a dark-only update overwrote the light icon and left the dark one unchanged.
 */
public class TwinClassServiceUpdateIconsTest extends BaseUnitTest {

    @Mock
    private ResourceService resourceService;

    @InjectMocks
    private TwinClassService twinClassService;

    @Test
    public void darkOnlyUpdateKeepsLightIconUntouched() throws ServiceException {
        UUID lightResourceId = UUID.randomUUID();
        UUID darkResourceId = UUID.randomUUID();
        TwinClassEntity dbTwinClass = new TwinClassEntity()
                .setIconLightResourceId(lightResourceId);
        FileData darkIcon = new FileData(new ByteArrayInputStream(new byte[]{1}), "dark.png", 1L);
        Mockito.when(resourceService.addResource(Mockito.eq("dark.png"), Mockito.any(InputStream.class)))
                .thenReturn(new ResourceEntity().setId(darkResourceId));

        twinClassService.updateTwinClassIcons(dbTwinClass, null, darkIcon, new ChangesHelper());

        assertEquals(darkResourceId, dbTwinClass.getIconDarkResourceId(), "dark icon must be set on the dark field");
        assertEquals(darkResourceId, dbTwinClass.getIconDarkResource().getId(), "dark resource must be linked on the entity");
        assertEquals(lightResourceId, dbTwinClass.getIconLightResourceId(), "dark-only update must not touch the light icon");
    }

    @Test
    public void lightAndDarkIconsGoToTheirOwnFields() throws ServiceException {
        UUID lightResourceId = UUID.randomUUID();
        UUID darkResourceId = UUID.randomUUID();
        TwinClassEntity dbTwinClass = new TwinClassEntity();
        FileData lightIcon = new FileData(new ByteArrayInputStream(new byte[]{1}), "light.png", 1L);
        FileData darkIcon = new FileData(new ByteArrayInputStream(new byte[]{2}), "dark.png", 1L);
        Mockito.when(resourceService.addResource(Mockito.eq("light.png"), Mockito.any(InputStream.class)))
                .thenReturn(new ResourceEntity().setId(lightResourceId));
        Mockito.when(resourceService.addResource(Mockito.eq("dark.png"), Mockito.any(InputStream.class)))
                .thenReturn(new ResourceEntity().setId(darkResourceId));

        twinClassService.updateTwinClassIcons(dbTwinClass, lightIcon, darkIcon, new ChangesHelper());

        assertEquals(lightResourceId, dbTwinClass.getIconLightResourceId(), "light icon must land on the light field");
        assertEquals(darkResourceId, dbTwinClass.getIconDarkResourceId(), "dark icon must land on the dark field");
    }
}
