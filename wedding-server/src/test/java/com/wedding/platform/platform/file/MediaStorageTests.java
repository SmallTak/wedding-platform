package com.wedding.platform.platform.file;

import com.qcloud.cos.COSClient;
import com.qcloud.cos.exception.CosClientException;
import com.qcloud.cos.model.CannedAccessControlList;
import com.qcloud.cos.model.AccessControlList;
import com.qcloud.cos.model.InitiateMultipartUploadRequest;
import com.qcloud.cos.model.InitiateMultipartUploadResult;
import com.qcloud.cos.model.UploadPartRequest;
import com.qcloud.cos.model.UploadPartResult;
import com.qcloud.cos.model.CompleteMultipartUploadRequest;
import com.qcloud.cos.model.AbortMultipartUploadRequest;
import com.qcloud.cos.model.GeneratePresignedUrlRequest;
import com.qcloud.cos.model.PutObjectRequest;
import com.wedding.platform.platform.web.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MediaStorageTests {
    @TempDir Path root;
    private final COSClient client = mock(COSClient.class);

    private MediaStorage storage() { return new MediaStorage(root, client, "test-123", "wedding-platform", 300); }

    @Test
    void directUploadSignatureBindsSizeChecksumTypeHostAndOnlyOneStagingObject() throws Exception {
        var config = new com.qcloud.cos.ClientConfig(new com.qcloud.cos.region.Region("ap-beijing"));
        config.setHttpProtocol(com.qcloud.cos.http.HttpProtocol.https);
        var sdk = new COSClient(new com.qcloud.cos.auth.BasicCOSCredentials("test-id", "test-key"), config);
        try (var storage = new MediaStorage(root, sdk, "test-123", "wedding-platform", 300)) {
            var url = storage.uploadUrl("uploads/one-job", 123L, "image/png", "AAAAAAAAAAAAAAAAAAAAAA==", java.time.Instant.now().plusSeconds(900));
            String query = java.net.URLDecoder.decode(url.getRawQuery(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(query.contains("q-header-list=content-length;content-md5;content-type;host"), "All upload constraints must be signed");
            assertEquals("https", url.getScheme());
            assertEquals("/wedding-platform/uploads/one-job", url.getPath());
            assertThrows(IllegalArgumentException.class, () -> storage.uploadUrl("originals/existing.png",123L,"image/png","AAAAAAAAAAAAAAAAAAAAAA==",java.time.Instant.now()));
        }
    }

    @Test
    void directUploadMetadataAndDownloadRejectChangedBytesAndOversizeObjects() throws Exception {
        byte[] data = new byte[]{1,2,3};
        String md5 = java.util.Base64.getEncoder().encodeToString(java.security.MessageDigest.getInstance("MD5").digest(data));
        var metadata = new com.qcloud.cos.model.ObjectMetadata();
        metadata.setContentLength(4);
        metadata.setHeader("ETag", java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("MD5").digest(data)));
        when(client.getObjectMetadata(anyString(), anyString())).thenReturn(metadata);
        assertThrows(ApiException.class, () -> storage().verifyUpload("uploads/test",3,md5));
        metadata.setContentLength(3);
        assertDoesNotThrow(() -> storage().verifyUpload("uploads/test",3,md5));
        var object = new com.qcloud.cos.model.COSObject();
        object.setObjectContent(new java.io.ByteArrayInputStream(new byte[]{4,5,6}));
        when(client.getObject(any(com.qcloud.cos.model.GetObjectRequest.class))).thenReturn(object);
        assertThrows(java.io.IOException.class, () -> storage().downloadUpload("uploads/test",root.resolve("download"),3,md5));
        var request = ArgumentCaptor.forClass(com.qcloud.cos.model.GetObjectRequest.class);
        verify(client).getObject(request.capture());
        assertEquals(java.util.List.of(metadata.getETag()), request.getValue().getMatchingETagConstraints());
    }

    private CollectionImageStorageService images(MediaStorage storage) {
        return new CollectionImageStorageService(root.toString(), "originals", "previews", "thumbnails",
                1920, 480, 2560, "", new BrandedImagePathResolver("originals", "branded"), storage);
    }

    private MockMultipartFile image() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(20, 30, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return new MockMultipartFile("files", "photo.png", "image/png", bytes.toByteArray());
    }

    @Test
    void uploadsFourPrivateObjectsAndRemovesTemporaryFilesWithoutLocalDurableCopies() throws Exception {
        MediaStorage storage = storage();
        var result = images(storage).store(image());
        var requests = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(client, times(4)).putObject(requests.capture());
        assertEquals("originals/", result.originalPath().substring(0, 10));
        for (PutObjectRequest request : requests.getAllValues()) {
            assertTrue(request.getKey().startsWith("wedding-platform/"));
            assertEquals("test-123", request.getBucketName());
            assertNull(request.getCannedAcl(), "inherit the private bucket without consuming object ACL quota");
            assertFalse(request.getFile().exists(), "processing temporary files must be deleted");
        }
        try (var paths = Files.walk(root)) { assertEquals(0, paths.filter(Files::isRegularFile).count()); }
        images(storage).cleanup(result);
        verify(client, times(4)).deleteObject(eq("test-123"), startsWith("wedding-platform/"));
    }

    @Test
    void partialUploadFailureCleansUpAttemptedObjectsAndTemporaryFiles() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        when(client.putObject(any(PutObjectRequest.class))).thenAnswer(invocation -> {
            if (calls.incrementAndGet() == 3) throw new CosClientException("simulated secret request details");
            return null;
        });
        ApiException exception = assertThrows(ApiException.class, () -> images(storage()).store(image()));
        assertEquals("IMAGE_PROCESS_FAILED", exception.getCode());
        assertFalse(exception.getMessage().contains("secret"));
        verify(client, times(3)).deleteObject(eq("test-123"), startsWith("wedding-platform/"));
        var requests = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(client, times(3)).putObject(requests.capture());
        requests.getAllValues().forEach(request -> assertFalse(request.getFile().exists()));
    }

    @Test
    void signedUrlIsScopedToWeddingPrefixAndExpiresInFiveMinutes() throws Exception {
        when(client.generatePresignedUrl(any(GeneratePresignedUrlRequest.class)))
                .thenReturn(URI.create("https://test-123.cos.ap-beijing.myqcloud.com/image?q-signature=test").toURL());
        long before = System.currentTimeMillis();
        assertTrue(storage().signedUrl("previews/2026/10/image.jpg").isPresent());
        var request = ArgumentCaptor.forClass(GeneratePresignedUrlRequest.class);
        verify(client).generatePresignedUrl(request.capture());
        assertEquals("wedding-platform/previews/2026/10/image.jpg", request.getValue().getKey());
        assertTrue(request.getValue().getExpiration().getTime() >= before + 300_000);
        assertTrue(request.getValue().getExpiration().getTime() <= System.currentTimeMillis() + 300_000);
        assertThrows(IllegalStateException.class, () -> storage().localResource("previews/test.jpg"));
    }

    @Test
    void rejectsUnsafeKeysAndInvalidProductionConfiguration() {
        for (String key : new String[]{"../other", "/etc/passwd", "originals/../secret", "foo\\bar", "a//b", "a/./b"}) {
            assertThrows(IllegalArgumentException.class, () -> storage().signedUrl(key));
        }
        verifyNoInteractions(client);
        assertThrows(IllegalArgumentException.class, () -> new MediaStorage(root.toString(), "cos",
                "", "", "", "ap-beijing", "test-123", "wedding-platform", 300));
        assertThrows(IllegalArgumentException.class, () -> new MediaStorage(root.toString(), "typo",
                "", "", "", "", "", "wedding-platform", 300));
    }

    @Test
    void avatarsUseCosAndKeepTheExistingStableUrl() throws Exception {
        AvatarStorageService avatars = new AvatarStorageService(storage(), "avatars");
        String url = avatars.store(12L, image());
        assertTrue(url.startsWith("/api/public/avatars/12/"));
        var request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(client).putObject(request.capture());
        assertTrue(request.getValue().getKey().startsWith("wedding-platform/avatars/12/"));
        assertFalse(request.getValue().getFile().exists());
        assertThrows(ApiException.class, () -> avatars.path(12L, "../secret.jpg"));
    }

    @Test
    void publicBucketsAreRejectedBeforeAnyMediaCanBeWritten() {
        AccessControlList acl = mock(AccessControlList.class);
        when(acl.getCannedAccessControl()).thenReturn(CannedAccessControlList.PublicRead);
        assertThrows(IllegalStateException.class, () -> MediaStorage.requirePrivateBucket(acl));
        when(acl.getCannedAccessControl()).thenReturn(CannedAccessControlList.Private);
        assertDoesNotThrow(() -> MediaStorage.requirePrivateBucket(acl));
    }

    @Test
    void sdkTransportErrorsCannotDumpAuthorizationHeadersToLogs() {
        assertFalse(org.slf4j.LoggerFactory.getLogger("com.qcloud.cos.http.DefaultCosHttpClient").isErrorEnabled());
        assertFalse(org.slf4j.LoggerFactory.getLogger("org.apache.http.headers").isDebugEnabled());
        assertFalse(org.slf4j.LoggerFactory.getLogger("org.apache.http.wire").isDebugEnabled());
    }

    @Test
    void largeFilesAreSplitAndCompletedWithoutAWholeFilePut() throws Exception {
        Path file = Files.write(root.resolve("large.png"), new byte[2 * 1024 * 1024 + 17]);
        var start = new InitiateMultipartUploadResult(); start.setUploadId("upload-id");
        when(client.initiateMultipartUpload(any(InitiateMultipartUploadRequest.class))).thenReturn(start);
        when(client.uploadPart(any(UploadPartRequest.class))).thenAnswer(invocation -> {
            UploadPartRequest part = invocation.getArgument(0);
            UploadPartResult result = new UploadPartResult();
            result.setPartNumber(part.getPartNumber()); result.setETag("part-" + part.getPartNumber());
            return result;
        });
        storage().put("originals/large.png", file, "image/png");
        var parts = ArgumentCaptor.forClass(UploadPartRequest.class);
        verify(client, times(3)).uploadPart(parts.capture());
        assertEquals(Files.size(file), parts.getAllValues().stream().mapToLong(UploadPartRequest::getPartSize).sum());
        assertEquals(2 * 1024 * 1024, parts.getAllValues().get(2).getFileOffset());
        assertTrue(parts.getAllValues().get(2).isLastPart());
        verify(client).completeMultipartUpload(any(CompleteMultipartUploadRequest.class));
        verify(client, never()).abortMultipartUpload(any());
        verify(client, never()).putObject(any(PutObjectRequest.class));
    }

    @Test
    void failedPartAbortsIncompleteUploadWithoutCompletingAnObject() throws Exception {
        Path file = Files.write(root.resolve("large.png"), new byte[1024 * 1024 + 1]);
        var start = new InitiateMultipartUploadResult(); start.setUploadId("failed-upload");
        when(client.initiateMultipartUpload(any(InitiateMultipartUploadRequest.class))).thenReturn(start);
        when(client.uploadPart(any())).thenThrow(new CosClientException("sensitive SDK request details"));
        var exception = assertThrows(java.io.IOException.class,
                () -> storage().put("originals/large.png", file, "image/png"));
        assertFalse(exception.getMessage().contains("sensitive"));
        var aborted = ArgumentCaptor.forClass(AbortMultipartUploadRequest.class);
        verify(client).abortMultipartUpload(aborted.capture());
        assertEquals("failed-upload", aborted.getValue().getUploadId());
        assertEquals("wedding-platform/originals/large.png", aborted.getValue().getKey());
        verify(client, never()).completeMultipartUpload(any());
    }
}
