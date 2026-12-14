package org.twins.core.featurer.storager;

import io.github.breninsul.springHttpMessageConverter.inputStream.InputStreamResponse;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StoragerStreamOwnershipTest {
    private final Storager storager = mock(Storager.class, CALLS_REAL_METHODS);

    @Test
    void wrapFileStream_closesOnFailureWithoutMaskingIt() throws IOException {
        var stream = mock(InputStream.class);
        var failure = new IllegalStateException("Cannot create a file response");
        var closeFailure = new IOException("Cannot close stream");
        doThrow(closeFailure).when(stream).close();

        var thrown = assertThrows(IllegalStateException.class, () -> storager.wrapFileStream(stream, () -> {
            throw failure;
        }));

        assertSame(failure, thrown);
        assertArrayEquals(new Throwable[]{closeFailure}, thrown.getSuppressed());
        verify(stream).close();
    }

    @Test
    void wrapFileStream_keepsStreamOpenOnSuccess() throws IOException {
        var stream = mock(InputStream.class);
        var response = mock(InputStreamResponse.class);

        assertSame(response, storager.wrapFileStream(stream, () -> response));

        verify(stream, never()).close();
    }

    @Test
    void addExternalUrlFile_closesResponseWhenUploadFails() throws Exception {
        var uri = URI.create("https://example.invalid/file");
        var params = new HashMap<String, String>();
        var fileId = UUID.randomUUID();
        var response = mock(Response.class);
        var body = mock(ResponseBody.class);
        var stream = mock(InputStream.class);
        var failure = new ServiceException(ErrorCodeCommon.ENTITY_INVALID);
        doReturn(response).when(storager).getInputStreamHttpResponse(uri, params);
        when(response.body()).thenReturn(body);
        doReturn(stream).when(body).byteStream();
        doThrow(failure).when(storager).addFile(fileId, stream, params);

        assertSame(failure, assertThrows(ServiceException.class,
                () -> storager.addExternalUrlFile(fileId, uri.toString(), params)));
        verify(response).close();
    }

    @Nested
    class CopyFileFrom {
        private final Storager source = mock(Storager.class);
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
            doThrow(uploadFailure).when(storager).addFile(targetId, stream, targetParams);
            doThrow(closeFailure).when(stream).close();

            var thrown = assertThrows(ServiceException.class,
                    () -> storager.copyFileFrom(source, "source-key", sourceParams, targetId, targetParams));

            assertSame(uploadFailure, thrown);
            assertArrayEquals(new Throwable[]{closeFailure}, thrown.getSuppressed());
            verify(stream).close();
        }

        @Test
        void keepsSuccessfulUploadWhenCloseFails() throws Exception {
            var added = new AddedFileKey("target-key", 10, List.of());
            when(storager.addFile(targetId, stream, targetParams)).thenReturn(added);
            doThrow(new IOException("Cannot close stream")).when(stream).close();

            assertSame(added, storager.copyFileFrom(source, "source-key", sourceParams, targetId, targetParams));
            verify(stream).close();
        }

        @Test
        void forwardsIOExceptionAlreadyMappedByAddFile() throws Exception {
            var checkedStorager = mock(StoragerAbstractChecked.class, CALLS_REAL_METHODS);
            when(checkedStorager.generateFileKey(targetId, targetParams)).thenReturn("target-key");
            doThrow(new IOException("Cannot read stream")).when(checkedStorager).checkMimeTypeAndCacheStream(stream, targetParams);

            var thrown = assertThrows(ServiceException.class,
                    () -> checkedStorager.copyFileFrom(source, "source-key", sourceParams, targetId, targetParams));

            assertEquals(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION.getCode(), thrown.getErrorCode());
            assertEquals("Cannot read stream", thrown.getMessage());
            verify(stream).close();
        }

        @Test
        void wrapsUntranslatedIOExceptionBeforeUploadCompletes() throws Exception {
            var readFailure = new IOException("Cannot read stream");
            doAnswer(invocation -> {
                throw readFailure;
            }).when(storager).addFile(targetId, stream, targetParams);

            var thrown = assertThrows(ServiceException.class,
                    () -> storager.copyFileFrom(source, "source-key", sourceParams, targetId, targetParams));

            assertEquals(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION.getCode(), thrown.getErrorCode());
            assertSame(readFailure, thrown.getCause());
            verify(stream).close();
        }
    }
}
