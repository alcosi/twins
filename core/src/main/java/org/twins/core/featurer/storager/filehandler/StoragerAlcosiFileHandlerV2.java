package org.twins.core.featurer.storager.filehandler;

import io.github.breninsul.springHttpMessageConverter.inputStream.ContentDispositionType;
import io.github.breninsul.springHttpMessageConverter.inputStream.InputStreamResponse;
import io.github.breninsul.springHttpMessageConverter.inputStream.InputStreamResponseExtensionKt;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.io.TikaInputStream;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.exception.ErrorCodeFeaturer;
import org.cambium.featurer.params.FeaturerParamInt;
import org.cambium.featurer.params.FeaturerParamMap;
import org.cambium.featurer.params.FeaturerParamString;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.twins.core.dto.rest.featurer.storager.filehandler.AttachmentModification;
import org.twins.core.dto.rest.featurer.storager.filehandler.FHSyncProcessRsDTO;
import org.twins.core.dto.rest.featurer.storager.filehandler.FileHandlerDeleteRqDTO;
import org.twins.core.enums.featurer.storager.StorageType;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.storager.AddedFileKey;
import org.twins.core.featurer.storager.StoragerAbstractChecked;

import javax.naming.LimitExceededException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.cambium.common.util.UrlUtils.toURI;

@Component
@RequiredArgsConstructor
@Featurer(id = FeaturerTwins.ID_2907,
        name = "StoragerAlcosiFileHandlerV2",
        description = "Service to save or delete files via file-handler service (api with multipart)"
)
@Slf4j
public class StoragerAlcosiFileHandlerV2 extends StoragerAbstractChecked {

    @FeaturerParam(
            name = "fileHandlerUri", description = "URI of file handler",
            optional = true,
            defaultValue = "http://192.168.7.212:8011",
            exampleValues = {"http://192.168.7.212:8011", "http://file-handler:8011"}
    )
    public static final FeaturerParamString fileHandlerUri = new FeaturerParamString("fileHandlerUri");

    @FeaturerParam(
            name = "fileHandlerUploadPath", description = "Upload endpoint",
            optional = true,
            defaultValue = "/api/process/sync",
            exampleValues = {"/api/process/sync", "/api/resize/async/save/synced"}
    )
    public static final FeaturerParamString fileHandlerUploadPath = new FeaturerParamString("fileHandlerUploadPath");


    @FeaturerParam(name = "downloadExternalFileConnectionTimeout",
            description = "If the File is added as external URI, it should be downloaded first.\nSo this params sets timout time in milliseconds for such download request.\n",
            optional = true,
            defaultValue = "60000",
            exampleValues = {"60000", "1000"}
    )
    public static final FeaturerParamInt downloadExternalFileConnectionTimeout = new FeaturerParamInt("downloadExternalFileConnectionTimeout");

    @FeaturerParam(
            name = "basePathReplaceMap",
            description = "Param to replace base path part in storage file key",
            optional = false
    )
    public static final FeaturerParamMap basePathReplaceMap = new FeaturerParamMap("basePathReplaceMap");

    // NOTE: all deployments use the DEFAULT value "/{businessAccountId}/{fileId}". The parsers in this
    // class (generateFileKey, addFileInternal, extractDirsToDelete) rely on that exact template shape
    @FeaturerParam(
            name = "relativePath",
            description = "Prefix for file keys.\nPlaceholders {domainId}, {businessAccountId} and {fileId} can be used to make domain/account relevant path.",
            optional = true,
            defaultValue = "/{businessAccountId}/{fileId}",
            exampleValues = {"/twins-resources/{domainId}/{businessAccountId}", "/{domainId}/{businessAccountId}", "/files"}
    )
    public static final FeaturerParamString relativePath = new FeaturerParamString("relativePath");

    @FeaturerParam(
            name = "imagePipeline",
            description = "Tasks for image pipeline (save orig + save resized)",
            optional = false
    )
    public static final FeaturerParamString imagePipeline = new FeaturerParamString("imagePipeline");

    @FeaturerParam(
            name = "defaultPipeline",
            description = "Tasks for default pipeline (save the original file)",
            optional = false
    )
    public static final FeaturerParamString defaultPipeline = new FeaturerParamString("defaultPipeline");

    private static final Set<String> IMAGE_FORMATS = Set.of("jpg", "jpeg", "png", "webp", "tiff", "tif", "gif", "jp2");
    private final RestClient fileHandlerRestClient;

    @Override
    protected Duration getDownloadExternalFileConnectionTimeout(HashMap<String, String> params) throws ServiceException {
        var properties = extractProperties(params, false);
        var extracted = downloadExternalFileConnectionTimeout.extract(properties);
        return Duration.ofMillis(extracted == null || extracted < 1 ? 60000 : extracted.longValue());
    }

    @Override
    public URI getFileUri(UUID fileId, String fileKey, HashMap<String, String> params) {
        return toURI(fileKey);
    }

    @Override
    public String getFileControllerUri(HashMap<String, String> params) {
        return "";
    }

    @Override
    public InputStreamResponse getFileAsStream(String fileKey, HashMap<String, String> params) throws ServiceException {
        try {
            var storageUri = resolveStorageFileUri(fileKey, extractProperties(params, false));
            var path = storageUri.getPath();
            var fileName = path.substring(path.lastIndexOf('/') + 1);
            var stream = getInputStreamHttpResponse(storageUri, params).body().byteStream();
            return wrapFileStream(stream,
                    () -> InputStreamResponseExtensionKt.toInputStreamResponse(
                            stream, fileName, null, true, ContentDispositionType.INLINE, true, null
                    )
            );
        } catch (IOException | IllegalArgumentException e) {
            throw new ServiceException(ErrorCodeCommon.ENTITY_INVALID, "Unable to get file from storage");
        }
    }

    private URI resolveStorageFileUri(String fileKey, Properties properties) throws ServiceException {
        var entries = basePathReplaceMap.extract(properties).entrySet().iterator();
        if (entries.hasNext()) {
            var entry = entries.next();
            var publicBase = entry.getValue();
            var storageBase = entry.getKey();
            if (publicBase != null && !publicBase.isBlank() && !storageBase.isBlank()) {
                var publicPrefix = addSlashAtTheEndIfNeeded(publicBase);
                if (fileKey.startsWith(publicPrefix)) {
                    return URI.create(addSlashAtTheEndIfNeeded(storageBase) + fileKey.substring(publicPrefix.length()));
                }
            }
        }

        throw new ServiceException(ErrorCodeFeaturer.INCORRECT_CONFIGURATION, "No matching first entry in basePathReplaceMap");
    }

    @Override
    public void deleteFile(String fileKey, HashMap<String, String> params) throws ServiceException {
        try {
            var properties = extractProperties(params, false);
            var url = STR."\{fileHandlerUri.extract(properties)}/api/storage/delete";
            var dirs = extractDirsToDelete(fileKey);
            var request = new FileHandlerDeleteRqDTO(List.of(dirs), StorageType.S3);
            var resp = exchangeWithRetry(
                    "Delete " + dirs,
                    () -> fileHandlerRestClient
                            .post()
                            .uri(url)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(request)
                            .retrieve()
                            .toBodilessEntity()
            );

            if (!resp.getStatusCode().is2xxSuccessful()) {
                throw new ServiceException(ErrorCodeCommon.ENTITY_INVALID);
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.info("Unable to delete files in file-handler service: {}", e.getMessage(), e);
            throw new ServiceException(ErrorCodeCommon.ENTITY_INVALID, "Unable to delete files in file-handler service");
        }
    }

    @Override
    public String generateFileKey(UUID fileId, HashMap<String, String> params) throws ServiceException {
        // default template renders fileKey as "{businessAccountId}/{fileId}/{fileId}":
        // storageDir "{businessAccountId}/{fileId}" + bare fileId UUID as the file name
        var properties = extractProperties(params, false);
        var businessAccount = getBusinessAccountId().map(UUID::toString).orElse("defaultBusinessAccount");
        var relativePathString = addSlashAtTheEndIfNeeded(relativePath.extract(properties));
        var key = relativePathString
                .replace("{businessAccountId}", businessAccount)
                .replace("{fileId}", fileId.toString()) + fileId;
        var removedDoubleSlashes = removeDoubleSlashes(key);

        if (removedDoubleSlashes.startsWith("/")) {
            return removedDoubleSlashes.substring(1);
        } else {
            return removedDoubleSlashes;
        }
    }

    @Override
    protected AddedFileKey addFileInternal(String fileKey, InputStream fileStream, String mimeType, HashMap<String, String> params) throws ServiceException {
        try {
            Integer fileSizeLimit = getFileSizeLimit(params);
            TikaInputStream tikaStream = TikaInputStream.get(fileStream);

            try (tikaStream) {
                var properties = extractProperties(params, false);
                // fileKey shape from generateFileKey: "{businessAccountId}/{fileId}/{fileId}" —
                // the file name is a bare fileId UUID, no extension or label
                var fileKeyElems = Arrays.stream(fileKey.split("/")).collect(Collectors.toList());
                var fileName = fileKeyElems.removeLast();
                var fileId = Arrays.stream(fileName.split("\\.")).toList().getFirst();
                var storageDir = String.join("/", fileKeyElems);
                var fileSize = getFileSize(tikaStream, fileSizeLimit);

                var detectedMime = tika.detect(tikaStream);
                var pipelineJson = preparePipelineJson(properties, fileId, storageDir, detectedMime);

                var resp = sendWithRetry(fileHandlerUri.extract(properties) + fileHandlerUploadPath.extract(properties), pipelineJson, tikaStream, fileName, FHSyncProcessRsDTO.class);

                if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
                    log.error("RS STATUS CODE: {}\nRS BODY:{}", resp.getStatusCode(), resp.getBody());
                    throw new ServiceException(ErrorCodeCommon.ENTITY_INVALID);
                }

                var body = resp.getBody();
                String originalUrl = null;
                var modifications = new ArrayList<AttachmentModification>();

                if (body.outputs() != null) {
                    for (var output : body.outputs()) {
                        if ("save".equals(output.taskType())) {
                            originalUrl = prepareObjectLink(output.url(), properties);
                        } else {
                            modifications.add(new AttachmentModification(
                                    body.fileId(),
                                    output.as(),
                                    prepareObjectLink(output.url(), properties)
                            ));
                        }
                    }
                }

                if (originalUrl == null) {
                    log.error("No 'save' output found in pipeline response for file: {}", fileName);
                    throw new ServiceException(ErrorCodeCommon.ENTITY_INVALID);
                }

                return new AddedFileKey(originalUrl, fileSize, modifications);
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.info("Unable to save file in file-handler service: {}", e.getMessage(), e);
            throw new ServiceException(ErrorCodeCommon.ENTITY_INVALID, "Unable to save file in file-handler service");
        }
    }

    private String preparePipelineJson(Properties properties, String fileId, String storageDir, String detectedMime) throws ServiceException {
        var pipelineJson = IMAGE_FORMATS.contains(getMimeSubType(detectedMime))
                ? imagePipeline.extract(properties)
                : defaultPipeline.extract(properties);
        return pipelineJson
                .replace("{fileId}", fileId)
                .replace("{storageDir}", storageDir);
    }

    private String getMimeSubType(String mimeType) {
        return mimeType.split("/")[1].toLowerCase();
    }

    private String prepareObjectLink(String objectLink, Properties properties) throws ServiceException {
        if (objectLink == null) {
            log.info("File wasn't saved on file-handler service, objectLink is null");
            throw new ServiceException(ErrorCodeCommon.ENTITY_INVALID);
        }

        var replaceMap = basePathReplaceMap.extract(properties);
        var result = objectLink;

        for (var entry : replaceMap.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
        }

        return result;
    }

    private String extractDirsToDelete(String fileKey) {
        // fileKey is the URL stored on save; with the default relativePath it looks like
        // ".../{businessAccountId}/{fileId}/{fileId}-{as}.{ext}" — the handler renames the file
        // ("{fileId}-original.jpg" etc.) but keeps our dirs. Dir to delete = last two segments
        // before the file name: "{businessAccountId}/{fileId}" — label/extension noise goes away
        // together with the file name itself.
        var segments = List.of(fileKey.split("/"));

        return String.join("/", segments.subList(segments.size() - 3, segments.size() - 1));
    }

    private MultiValueMap<String, Object> prepareMultipartBody(Object rqData, Resource fileResource) {
        var fileHeaders = new HttpHeaders();
        fileHeaders.setContentType(MediaType.APPLICATION_OCTET_STREAM);

        var body = new LinkedMultiValueMap<String, Object>();

        body.add("data", prepareDataPart(rqData));
        body.add("file", new HttpEntity<>(fileResource, fileHeaders));

        return body;
    }

    private HttpEntity<?> prepareDataPart(Object rqData) {
        var dataHeaders = new HttpHeaders();
        dataHeaders.setContentType(MediaType.APPLICATION_JSON);

        return new HttpEntity<>(rqData, dataHeaders);
    }

    @SneakyThrows
    private long getFileSize(InputStream inputStream, Integer fileSizeLimit) {
        inputStream.mark(Integer.MAX_VALUE);
        long size = inputStream.transferTo(OutputStream.nullOutputStream());
        inputStream.reset();

        if (size > fileSizeLimit && fileSizeLimit != -1) {
            throw new LimitExceededException(STR."File size [\{size}] is exceeding the size limit [\{fileSizeLimit}]");
        }

        return size;
    }

    @SneakyThrows
    private <T> ResponseEntity<T> sendWithRetry(String url, Object rqData, InputStream tikaStream, String fileName, Class<T> clazz) {
        // the HTTP client closes the part stream after the first write, so the file is spooled to a temp
        // file and re-opened by FileSystemResource on every attempt — an InputStreamResource would be
        // dead after attempt one
        var tempFile = Files.createTempFile("file-handler-upload", null);
        Files.copy(tikaStream, tempFile, StandardCopyOption.REPLACE_EXISTING);

        try {
            var fileResource = new FileSystemResource(tempFile) {
                @Override
                public String getFilename() {
                    return fileName;
                }
            };

            return exchangeWithRetry(
                    "Upload " + fileName,
                    () -> fileHandlerRestClient
                            .post()
                            .uri(url)
                            .contentType(MediaType.MULTIPART_FORM_DATA)
                            .body(prepareMultipartBody(rqData, fileResource))
                            .retrieve()
                            .toEntity(clazz)
            );
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }

    private <T> ResponseEntity<T> exchangeWithRetry(String what, Supplier<ResponseEntity<T>> exchangeCall) {
        var maxAttempts = 4;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return exchangeCall.get();
            } catch (RestClientException e) {
                if (!isRetryable(e)) {
                    throw e;
                }

                log.warn("{}: attempt {}/{} failed: {}", what, attempt, maxAttempts, e.getMessage());

                if (attempt == maxAttempts) {
                    throw e;
                }

                try {
                    Thread.sleep(retryDelayMs(e, attempt));
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }

        return null;
    }

    // FH retries S3 itself, so only a rate limit or a request that never reached FH is need to be repeated
    private boolean isRetryable(RestClientException e) {
        if (e instanceof HttpClientErrorException.TooManyRequests) {
            return true;
        }

        if (!(e instanceof ResourceAccessException)) {
            return false;
        }

        for (var cause = e.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof ConnectException
                    || cause instanceof HttpConnectTimeoutException
                    || cause instanceof UnknownHostException) {
                return true;
            }
        }

        return false;
    }

    private long retryDelayMs(Exception e, int attempt) {
        if (e instanceof HttpClientErrorException.TooManyRequests) {
            return 2000L * attempt; // cumulative 12s outlasts the 10s FH rate window
        }

        return 500L * attempt; // connect failure: 0.5s, 1s, 1.5s
    }
}
