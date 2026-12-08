package org.twins.core.unit.service.attachment;

import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.attachment.TwinAttachmentEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.TwinChangesCollector;
import org.twins.core.enums.action.TwinClassFieldAction;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.attachment.AttachmentService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.storage.StorageService;
import org.twins.core.service.twin.TwinActionService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AttachmentServiceFieldActionGateTest extends BaseUnitTest {

    @Mock
    private TwinActionService twinActionService;
    @Mock
    private TwinService twinService;
    @Mock
    private AuthService authService;
    @Mock
    private StorageService storageService;
    @Mock
    private TwinClassFieldService twinClassFieldService;
    @Mock
    private ApiUser apiUser;

    @InjectMocks
    private AttachmentService attachmentService;

    private TwinEntity twin;

    @BeforeEach
    void setUp() throws Exception {
        twin = new TwinEntity().setId(UUID.randomUUID());
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getDomainId()).thenReturn(UUID.randomUUID());
        when(apiUser.getBusinessAccountId()).thenReturn(UUID.randomUUID());
        when(apiUser.getUserId()).thenReturn(UUID.randomUUID());
        when(apiUser.getUser()).thenReturn(new UserEntity().setId(UUID.randomUUID()));
        doNothing().when(twinActionService).checkAllowed(anyCollection(), any());
        doAnswer(invocation -> null).when(storageService).detectStorage(anyCollection());
        doAnswer(invocation -> null).when(twinClassFieldService).load(anyCollection(), any(), any(), any());
        doAnswer(invocation -> null).when(twinService).load(anyCollection(), any(), any(), any());
    }

    @Test
    void generalAttachment_skipsFieldActionCheck() throws Exception {
        TwinAttachmentEntity attachment = new TwinAttachmentEntity()
                .setTwinId(twin.getId())
                .setTwin(twin);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> attachmentService.addAttachments(List.of(attachment), new TwinChangesCollector()));

        assertEquals(ErrorCodeTwins.ATTACHMENTS_NOT_VALID.getCode(), ex.getErrorCode());
        verify(twinService, never()).checkFieldActionAllowed(any(), anyCollection(), any());
    }

    @Test
    void fieldAttachment_deniedByFieldAction_fails() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        TwinAttachmentEntity attachment = new TwinAttachmentEntity()
                .setTwinId(twin.getId())
                .setTwin(twin)
                .setTwinClassFieldId(field.getId())
                .setTwinClassField(field);

        doThrow(new ServiceException(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE, "immutable"))
                .when(twinService).checkFieldActionAllowed(eq(twin), argThat((Collection<TwinClassFieldEntity> fields) ->
                        fields != null && fields.size() == 1 && fields.contains(field)), eq(TwinClassFieldAction.EDIT));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> attachmentService.addAttachments(List.of(attachment), new TwinChangesCollector()));

        assertEquals(ErrorCodeTwins.ATTACHMENTS_NOT_VALID.getCode(), ex.getErrorCode());
        verify(twinService).checkFieldActionAllowed(eq(twin), argThat((Collection<TwinClassFieldEntity> fields) ->
                fields != null && fields.size() == 1 && fields.contains(field)), eq(TwinClassFieldAction.EDIT));
    }

    @Test
    void fieldAttachment_onCreateTwin_usesCreateAction() throws Exception {
        twin.setCreateElseUpdate(true);
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        TwinAttachmentEntity attachment = new TwinAttachmentEntity()
                .setTwinId(twin.getId())
                .setTwin(twin)
                .setTwinClassFieldId(field.getId())
                .setTwinClassField(field);

        doThrow(new ServiceException(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE, "immutable"))
                .when(twinService).checkFieldActionAllowed(eq(twin), argThat((Collection<TwinClassFieldEntity> fields) ->
                        fields != null && fields.size() == 1 && fields.contains(field)), eq(TwinClassFieldAction.CREATE));

        assertThrows(ServiceException.class,
                () -> attachmentService.addAttachments(List.of(attachment), new TwinChangesCollector()));

        verify(twinService).checkFieldActionAllowed(eq(twin), argThat((Collection<TwinClassFieldEntity> fields) ->
                fields != null && fields.size() == 1 && fields.contains(field)), eq(TwinClassFieldAction.CREATE));
        verify(twinService, never()).checkFieldActionAllowed(eq(twin), anyCollection(), eq(TwinClassFieldAction.EDIT));
    }
}
