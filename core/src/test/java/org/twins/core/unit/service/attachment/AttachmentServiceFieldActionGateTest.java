package org.twins.core.unit.service.attachment;

import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.attachment.TwinAttachmentEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.TwinChangesCollector;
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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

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
        // lenient: skipped entirely for non-field-scoped attachments
        org.mockito.Mockito.lenient().doNothing().when(twinService).loadFieldEditability(anyCollection());
    }

    @Test
    void generalAttachment_skipsFieldActionCheck() throws Exception {
        TwinAttachmentEntity attachment = new TwinAttachmentEntity()
                .setTwinId(twin.getId())
                .setTwin(twin);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> attachmentService.addAttachments(List.of(attachment), new TwinChangesCollector()));

        assertEquals(ErrorCodeTwins.ATTACHMENTS_NOT_VALID.getCode(), ex.getErrorCode());
        verify(twinService, never()).loadFieldEditability(anyCollection());
        verify(twinService, never()).checkFieldEditable(any(), any());
    }

    @Test
    void fieldAttachment_deniedByFieldEditability_fails() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        TwinAttachmentEntity attachment = new TwinAttachmentEntity()
                .setTwinId(twin.getId())
                .setTwin(twin)
                .setTwinClassFieldId(field.getId())
                .setTwinClassField(field);

        doThrow(new ServiceException(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE, "immutable"))
                .when(twinService).checkFieldEditable(eq(twin), eq(field));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> attachmentService.addAttachments(List.of(attachment), new TwinChangesCollector()));

        // addAttachments wraps any failure into ATTACHMENTS_NOT_VALID
        assertEquals(ErrorCodeTwins.ATTACHMENTS_NOT_VALID.getCode(), ex.getErrorCode());
        verify(twinService).loadFieldEditability(ArgumentMatchers.<Collection<TwinEntity>>argThat(
                twins -> twins.size() == 1 && twins.contains(twin)));
        verify(twinService).checkFieldEditable(eq(twin), eq(field));
    }

    @Test
    void fieldAttachment_editable_passesGate() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        TwinAttachmentEntity attachment = new TwinAttachmentEntity()
                .setTwinId(twin.getId())
                .setTwin(twin)
                .setTwinClassFieldId(field.getId())
                .setTwinClassField(field);

        // checkFieldEditable does not throw -> the gate passes; save still fails later on storage
        ServiceException ex = assertThrows(ServiceException.class,
                () -> attachmentService.addAttachments(List.of(attachment), new TwinChangesCollector()));

        assertEquals(ErrorCodeTwins.ATTACHMENTS_NOT_VALID.getCode(), ex.getErrorCode());
        verify(twinService).loadFieldEditability(ArgumentMatchers.<Collection<TwinEntity>>argThat(
                twins -> twins.size() == 1 && twins.contains(twin)));
        verify(twinService).checkFieldEditable(eq(twin), eq(field));
    }
}
