package org.twins.core.service.attachment;

import io.github.breninsul.springHttpMessageConverter.inputStream.InputStreamResponse;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.twins.core.featurer.storager.AddedFileKey;
import org.twins.core.featurer.storager.Storager;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Stream-ownership semantics of the service-level cross-storager copy.
 * Moved here from StoragerStreamOwnershipTest together with the copy orchestration itself:
 * storagers are storage primitives, the transfer use case lives in AttachmentService.
 */
class AttachmentServiceCopyFileTest {
    private final AttachmentService attachmentService = mock(AttachmentService.class, CALLS_REAL_METHODS);
    private final Storager source = mock(Storager.class);
    private final Storager destination = mock(Storager.class);
    private final InputStream stream = mock(InputStream.class);
    private final HashMap<String, String> sourceParams = new HashMap<>();
    private final HashMap<String, String> targetParams = new HashMap<>();
    private final UUID targetId = UUID.randomUUID();

    @BeforeEach
    void openSourceStream() throws ServiceException {
        var response = mock(InputStreamResponse.class);
        when(source.getFileAsStream("source-key", sourceParams)).thenReturn(response);
        when(response.getContentStream()).thenReturn(stream);
    }

    @Test
    void keepsUploadErrorWhenCloseAlsoFails() throws Exception {
        var uploadFailure = new ServiceException(ErrorCodeCommon.ENTITY_INVALID);
        var closeFailure = new IOException("Cannot close stream");
        doThrow(uploadFailure).when(destination).addFile(targetId, stream, targetParams);
        doThrow(closeFailure).when(stream).close();

        var thrown = assertThrows(ServiceException.class,
                () -> attachmentService.copyFile(source, "source-key", sourceParams, destination, targetId, targetParams));

        assertSame(uploadFailure, thrown);
        assertArrayEquals(new Throwable[]{closeFailure}, thrown.getSuppressed());
        verify(stream).close();
    }

    @Test
    void keepsSuccessfulUploadWhenCloseFails() throws Exception {
        var added = new AddedFileKey("target-key", 10, List.of());
        when(destination.addFile(targetId, stream, targetParams)).thenReturn(added);
        doThrow(new IOException("Cannot close stream")).when(stream).close();

        assertSame(added, attachmentService.copyFile(source, "source-key", sourceParams, destination, targetId, targetParams));
        verify(stream).close();
    }

    @Test
    void forwardsAlreadyMappedUploadError() throws Exception {
        // an IOException raised inside addFile is mapped by the storager itself - the copy must
        // forward it as is (this is what StoragerAbstractChecked.checkAndAddFileInternal does)
        var mappedFailure = new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION, "Cannot read stream");
        doThrow(mappedFailure).when(destination).addFile(targetId, stream, targetParams);

        var thrown = assertThrows(ServiceException.class,
                () -> attachmentService.copyFile(source, "source-key", sourceParams, destination, targetId, targetParams));

        assertEquals(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION.getCode(), thrown.getErrorCode());
        assertEquals("Cannot read stream", thrown.getMessage());
        verify(stream).close();
    }

    @Test
    void wrapsUntranslatedIOExceptionBeforeUploadCompletes() throws Exception {
        var readFailure = new IOException("Cannot read stream");
        doAnswer(invocation -> {
            throw readFailure;
        }).when(destination).addFile(targetId, stream, targetParams);

        var thrown = assertThrows(ServiceException.class,
                () -> attachmentService.copyFile(source, "source-key", sourceParams, destination, targetId, targetParams));

        assertEquals(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION.getCode(), thrown.getErrorCode());
        assertSame(readFailure, thrown.getCause());
        verify(stream).close();
    }
}
