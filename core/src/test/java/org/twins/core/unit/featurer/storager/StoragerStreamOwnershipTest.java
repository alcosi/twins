package org.twins.core.featurer.storager;

import io.github.breninsul.springHttpMessageConverter.inputStream.InputStreamResponse;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.HashMap;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class StoragerStreamOwnershipTest {
    private final Storager storager = mock(Storager.class, CALLS_REAL_METHODS);

    @Test
    void wrapFileStream_closesOnFailureAndKeepsWrapError() throws IOException {
        var stream = mock(InputStream.class);
        var failure = new IllegalStateException("Cannot create a file response");

        var thrown = assertThrows(IllegalStateException.class, () -> storager.wrapFileStream(stream, () -> {
            throw failure;
        }));

        assertSame(failure, thrown);
        verify(stream).close();
    }

    @Test
    void wrapFileStream_closeFailureMasksWrapFailure() throws IOException {
        // plain try/finally semantics: when both the wrap and the close fail, the close failure wins
        var stream = mock(InputStream.class);
        var closeFailure = new IOException("Cannot close stream");
        doThrow(closeFailure).when(stream).close();

        var thrown = assertThrows(IOException.class, () -> storager.wrapFileStream(stream, () -> {
            throw new IllegalStateException("Cannot create a file response");
        }));

        assertSame(closeFailure, thrown);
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
}
