package org.twins.core.unit.service.attachment;

import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.attachment.TwinAttachmentEntity;
import org.twins.core.dao.attachment.TwinAttachmentModificationRepository;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.TwinChangesCollector;
import org.twins.core.enums.attachment.TwinAttachmentAction;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.attachment.AttachmentActionService;
import org.twins.core.service.attachment.AttachmentService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.storage.StorageService;
import org.twins.core.service.twin.TwinActionService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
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
    private AttachmentActionService attachmentActionService;
    @Mock
    private TwinAttachmentModificationRepository twinAttachmentModificationRepository;
    @Mock
    private ApiUser apiUser;

    @InjectMocks
    private AttachmentService attachmentService;

    private TwinEntity twin;

    @BeforeEach
    void setUp() throws Exception {
        twin = new TwinEntity().setId(UUID.randomUUID());
        // lenient: addAttachments-flow stubs, gate/delete tests do not reach them
        lenient().when(authService.getApiUser()).thenReturn(apiUser);
        lenient().when(apiUser.getDomainId()).thenReturn(UUID.randomUUID());
        lenient().when(apiUser.getBusinessAccountId()).thenReturn(UUID.randomUUID());
        lenient().when(apiUser.getUserId()).thenReturn(UUID.randomUUID());
        lenient().when(apiUser.getUser()).thenReturn(new UserEntity().setId(UUID.randomUUID()));
        lenient().doNothing().when(twinActionService).checkAllowed(anyCollection(), any());
        lenient().doAnswer(invocation -> null).when(storageService).detectStorage(anyCollection());
        doAnswer(invocation -> null).when(twinClassFieldService).load(anyCollection(), any(), any(), any());
        doAnswer(invocation -> null).when(twinService).load(anyCollection(), any(), any(), any());
        // lenient: skipped entirely for non-field-scoped attachments
        lenient().doNothing().when(twinService).loadFieldEditability(anyCollection());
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

        // ServiceException from the gate is rethrown as-is, not masked as ATTACHMENTS_NOT_VALID
        assertEquals(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE.getCode(), ex.getErrorCode());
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

    @Test
    void systemInitializedFieldAttachment_skipsGate() throws Exception {
        // Intended: factory filler output is a system write - the field editability gate
        // must skip it (the transition/factory was already permission-checked as a whole)
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        TwinAttachmentEntity attachment = new TwinAttachmentEntity()
                .setTwinId(twin.getId())
                .setTwin(twin)
                .setTwinClassFieldId(field.getId())
                .setTwinClassField(field)
                .setSystemInitialized(true);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> attachmentService.addAttachments(List.of(attachment), new TwinChangesCollector()));

        assertEquals(ErrorCodeTwins.ATTACHMENTS_NOT_VALID.getCode(), ex.getErrorCode());
        verify(twinService, never()).loadFieldEditability(anyCollection());
        verify(twinService, never()).checkFieldEditable(any(), any());
    }

    @Test
    void deleteFieldAttachment_deniedByFieldEditability_fails() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        TwinAttachmentEntity attachment = new TwinAttachmentEntity()
                .setId(UUID.randomUUID())
                .setTwinId(twin.getId())
                .setTwin(twin)
                .setTwinClassFieldId(field.getId())
                .setTwinClassField(field);

        doThrow(new ServiceException(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE, "immutable"))
                .when(twinService).checkFieldEditable(eq(twin), eq(field));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> attachmentService.deleteAttachments(List.of(attachment), new TwinChangesCollector(false)));

        assertEquals(ErrorCodeTwins.TWIN_FIELD_IMMUTABLE.getCode(), ex.getErrorCode());
    }

    @Test
    void deleteFieldAttachment_unresolvableTwin_failsClosed() throws Exception {
        // field-scoped attachment without twinId/twin can not be resolved -> the gate must fail
        // closed instead of silently skipping the editability check
        TwinAttachmentEntity attachment = new TwinAttachmentEntity()
                .setId(UUID.randomUUID())
                .setTwinClassFieldId(UUID.randomUUID());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> attachmentService.deleteAttachments(List.of(attachment), new TwinChangesCollector(false)));

        assertEquals(ErrorCodeTwins.ATTACHMENTS_NOT_VALID.getCode(), ex.getErrorCode());
        verify(twinService, never()).checkFieldEditable(any(), any());
    }

    @Test
    void deleteFieldAttachment_editable_deleted() throws Exception {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID());
        TwinAttachmentEntity attachment = new TwinAttachmentEntity()
                .setId(UUID.randomUUID())
                .setTwinId(twin.getId())
                .setTwin(twin)
                .setTwinClassFieldId(field.getId())
                .setTwinClassField(field);
        when(attachmentActionService.isAllowed(attachment, TwinAttachmentAction.DELETE)).thenReturn(true);
        when(twinAttachmentModificationRepository.findAllByTwinAttachmentIdIn(anyCollection())).thenReturn(List.of());

        TwinChangesCollector collector = new TwinChangesCollector(false);
        attachmentService.deleteAttachments(List.of(attachment), collector);

        verify(twinService).checkFieldEditable(eq(twin), eq(field));
        assertTrue(collector.hasChanges());
    }
}
