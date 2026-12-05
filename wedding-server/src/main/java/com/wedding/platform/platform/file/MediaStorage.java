package com.wedding.platform.platform.file;

import com.qcloud.cos.COSClient;
import com.qcloud.cos.ClientConfig;
import com.qcloud.cos.auth.BasicCOSCredentials;
import com.qcloud.cos.auth.BasicSessionCredentials;
import com.qcloud.cos.exception.CosClientException;
import com.qcloud.cos.http.HttpMethodName;
import com.qcloud.cos.http.HttpProtocol;
import com.qcloud.cos.model.*;
import com.qcloud.cos.region.Region;
import com.wedding.platform.platform.web.ApiException;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.List;
import java.util.Base64;
import java.util.HexFormat;
import java.security.MessageDigest;

/** Database paths stay relative and stable; production bytes live exclusively in COS. */
@Service
public class MediaStorage implements AutoCloseable {
    private static final long PART_BYTES = 1024 * 1024;
    private final Path root;
    private final COSClient client;
    private final String bucket;
    private final String prefix;
    private final int signedUrlSeconds;

    /**
     * 构造媒体存储。
     *
     * @param root 根
     * @param backend 字符串
     * @param secretId 密钥ID
     * @param secretKey 密钥
     * @param sessionToken 会话令牌
     * @param region 地区
     * @param bucket 存储桶
     * @param prefix 字符串
     * @param signedUrlSeconds 已签名链接Seconds
     */
    @Autowired
    public MediaStorage(
            @Value("${app.storage.root}") String root,
            @Value("${app.storage.backend:local}") String backend,
            @Value("${app.storage.cos.secret-id:}") String secretId,
            @Value("${app.storage.cos.secret-key:}") String secretKey,
            @Value("${app.storage.cos.session-token:}") String sessionToken,
            @Value("${app.storage.cos.region:}") String region,
            @Value("${app.storage.cos.bucket:}") String bucket,
            @Value("${app.storage.cos.prefix:wedding-platform}") String prefix,
            @Value("${app.storage.cos.signed-url-seconds:300}") int signedUrlSeconds
    ) {
        this(Path.of(root), createClient(backend, secretId, secretKey, sessionToken, region, bucket),
                bucket, prefix, signedUrlSeconds);
    }

    MediaStorage(Path root, COSClient client, String bucket, String prefix, int signedUrlSeconds) {
        this.root = root.toAbsolutePath().normalize();
        this.client = client;
        this.bucket = bucket;
        this.prefix = key(prefix);
        if (signedUrlSeconds < 60 || signedUrlSeconds > 3600) {
            throw new IllegalArgumentException("COS signed URL lifetime must be between 60 and 3600 seconds");
        }
        this.signedUrlSeconds = signedUrlSeconds;
    }

    /**
     * 查询本地。
     *
     * @param root 根
     * @return 媒体存储
     */
    public static MediaStorage local(String root) {
        return new MediaStorage(Path.of(root), null, "", "wedding-platform", 300);
    }

    static COSClient createClient(String backend, String secretId, String secretKey,
                                         String token, String region, String bucket) {
        if ("local".equals(backend)) return null;
        if (!"cos".equals(backend)) throw new IllegalArgumentException("STORAGE_BACKEND must be local or cos");
        if (secretId.isBlank() || secretKey.isBlank() || region.isBlank()
                || !bucket.matches("[a-z0-9-]+-\\d+")) {
            throw new IllegalArgumentException("COS credentials, region and full bucket name are required");
        }
        ClientConfig config = new ClientConfig(new Region(region));
        config.setHttpProtocol(HttpProtocol.https);
        config.setConnectionTimeout(15_000);
        config.setSocketTimeout(120_000);
        String proxyHost = System.getProperty("https.proxyHost", "");
        if (!proxyHost.isBlank()) {
            config.setHttpProxyIp(proxyHost);
            config.setHttpProxyPort(Integer.parseInt(System.getProperty("https.proxyPort", "80")));
        }
        COSClient client = new COSClient(token.isBlank() ? new BasicCOSCredentials(secretId, secretKey)
                : new BasicSessionCredentials(secretId, secretKey, token), config);
        try {
            requirePrivateBucket(client.getBucketAcl(bucket));
            return client;
        } catch (RuntimeException exception) {
            client.shutdown();
            throw new IllegalStateException("COS bucket must be private and its ACL must be readable");
        }
    }

    static void requirePrivateBucket(AccessControlList acl) {
        if (acl == null || acl.getCannedAccessControl() != CannedAccessControlList.Private) {
            throw new IllegalStateException("COS bucket must be private");
        }
    }

    static String key(String value) {
        if (value == null || value.isBlank() || value.startsWith("/") || value.contains("\\")
                || !value.matches("[a-zA-Z0-9_./-]+")) {
            throw new IllegalArgumentException("Invalid media storage key");
        }
        for (String part : value.split("/", -1)) {
            if (part.isBlank() || part.equals(".") || part.equals("..")) {
                throw new IllegalArgumentException("Invalid media storage key");
            }
        }
        return value;
    }

    /**
     * 判断是否COS。
     *
     * @return 判断结果
     */
    public boolean isCos() { return client != null; }

    /** Only a single private staging object may be written; all headers are signed. */
    public URI uploadUrl(String path, long size, String contentType, String md5, Instant expiresAt) {
        if (!isCos()) throw new ApiException(HttpStatus.CONFLICT, "DIRECT_UPLOAD_UNAVAILABLE", "Direct upload requires COS");
        String relative = key(path);
        if (!relative.startsWith("uploads/")) throw new IllegalArgumentException("Only staging uploads can be signed");
        var request = new GeneratePresignedUrlRequest(bucket, remoteKey(relative), HttpMethodName.PUT);
        request.setExpiration(Date.from(expiresAt));
        request.putCustomRequestHeader("Content-Length", Long.toString(size));
        request.putCustomRequestHeader("Content-Type", contentType);
        request.putCustomRequestHeader("Content-MD5", md5);
        try {
            return URI.create(client.generatePresignedUrl(request).toString());
        } catch (CosClientException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "MEDIA_UNAVAILABLE", "Image storage is unavailable");
        }
    }

    /**
     * 验证上传。
     *
     * @param path 路径
     * @param size 每页条数
     * @param md5 字符串
     */
    public void verifyUpload(String path, long size, String md5) {
        try {
            ObjectMetadata metadata = metadata(path);
            String expected = HexFormat.of().formatHex(Base64.getDecoder().decode(md5));
            if (metadata.getContentLength() != size || !expected.equalsIgnoreCase(metadata.getETag())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "UPLOAD_CONTENT_MISMATCH", "Uploaded file does not match the selected image");
            }
        } catch (com.qcloud.cos.exception.CosServiceException exception) {
            if (exception.getStatusCode() == 404) {
                throw new ApiException(HttpStatus.CONFLICT, "UPLOAD_NOT_RECEIVED", "The image has not finished uploading");
            }
            throw new ApiException(HttpStatus.BAD_GATEWAY, "MEDIA_UNAVAILABLE", "Image storage is unavailable");
        } catch (CosClientException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "MEDIA_UNAVAILABLE", "Image storage is unavailable");
        }
    }

    /**
     * 下载上传。
     *
     * @param path 路径
     * @param target 目标
     * @param size 每页条数
     * @param md5 字符串
     */
    public void downloadUpload(String path, Path target, long size, String md5) throws IOException {
        verifyUpload(path, size, md5);
        String etag = HexFormat.of().formatHex(Base64.getDecoder().decode(md5));
        var request = new GetObjectRequest(bucket, remoteKey(key(path))).withMatchingETagConstraint(etag);
        try (var object = client.getObject(request);
             var input = object.getObjectContent();
             var output = Files.newOutputStream(target)) {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] bytes = new byte[16 * 1024];
            long received = 0;
            int count;
            while ((count = input.read(bytes)) != -1) {
                received += count;
                if (received > size) throw new IOException("Uploaded image exceeds expected size");
                digest.update(bytes, 0, count);
                output.write(bytes, 0, count);
            }
            if (received != size || !MessageDigest.isEqual(digest.digest(), Base64.getDecoder().decode(md5))) {
                throw new IOException("Uploaded image checksum mismatch");
            }
        } catch (CosClientException | java.security.NoSuchAlgorithmException exception) {
            throw new IOException("Uploaded image could not be downloaded");
        }
    }

    /**
     * 复制上传。
     *
     * @param source 来源
     * @param destination 目的地
     * @param md5 字符串
     * @param contentType 内容类型
     */
    public void copyUpload(String source, String destination, String md5, String contentType) throws IOException {
        var request = new CopyObjectRequest(bucket, remoteKey(key(source)), bucket, remoteKey(key(destination)));
        request.setMatchingETagConstraints(List.of(HexFormat.of().formatHex(Base64.getDecoder().decode(md5))));
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType(contentType);
        metadata.setCacheControl("private, max-age=300");
        request.setNewObjectMetadata(metadata);
        try {
            client.copyObject(request);
        } catch (CosClientException exception) {
            throw new IOException("Uploaded original could not be saved");
        }
    }

    /**
     * 放入媒体存储。
     *
     * @param path 路径
     * @param file 文件
     * @param contentType 内容类型
     */
    public void put(String path, Path file, String contentType) throws IOException {
        put(path, file, contentType, null);
    }

    void put(String path, Path file, String contentType, String sha256) throws IOException {
        String relative = key(path);
        if (!isCos()) {
            Path target = root.resolve(relative);
            Files.createDirectories(target.getParent());
            Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            return;
        }
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentType(contentType);
        metadata.setContentLength(Files.size(file));
        metadata.setCacheControl("private, max-age=300");
        if (sha256 != null) metadata.addUserMetadata("sha256", sha256);
        PutObjectRequest request = new PutObjectRequest(bucket, remoteKey(relative), file.toFile());
        request.setMetadata(metadata);
        // Inherit the verified private bucket ACL; per-object ACLs have an account-wide quota.
        try {
            if (metadata.getContentLength() > PART_BYTES) {
                multipart(relative, file, metadata);
            } else {
                client.putObject(request);
            }
        } catch (com.qcloud.cos.exception.CosServiceException exception) {
            throw new IOException("COS image upload failed (HTTP " + exception.getStatusCode() + ")");
        } catch (CosClientException exception) {
            // Do not return SDK messages or request URLs, which can contain credentials/signatures.
            throw new IOException("COS image upload failed");
        }
    }

    private void multipart(String relative, Path file, ObjectMetadata metadata) {
        String objectKey = remoteKey(relative);
        String uploadId = client.initiateMultipartUpload(
                new InitiateMultipartUploadRequest(bucket, objectKey, metadata)).getUploadId();
        boolean completed = false;
        try {
            var tags = new java.util.ArrayList<PartETag>();
            long size = metadata.getContentLength();
            for (long offset = 0; offset < size; offset += PART_BYTES) {
                UploadPartRequest part = new UploadPartRequest()
                        .withBucketName(bucket).withKey(objectKey).withUploadId(uploadId)
                        .withPartNumber(tags.size() + 1).withFile(file.toFile()).withFileOffset(offset)
                        .withPartSize(Math.min(PART_BYTES, size - offset))
                        .withLastPart(offset + PART_BYTES >= size);
                tags.add(client.uploadPart(part).getPartETag());
            }
            client.completeMultipartUpload(new CompleteMultipartUploadRequest(bucket, objectKey, uploadId, tags));
            completed = true;
        } finally {
            if (!completed) {
                try {
                    client.abortMultipartUpload(new AbortMultipartUploadRequest(bucket, objectKey, uploadId));
                } catch (RuntimeException ignored) {
                    org.slf4j.LoggerFactory.getLogger(getClass()).warn("COS incomplete upload cleanup failed for {}", relative);
                }
            }
        }
    }

    /**
     * 删除媒体存储。
     *
     * @param path 路径
     */
    public void delete(String path) throws IOException {
        String relative = key(path);
        if (!isCos()) {
            Files.deleteIfExists(root.resolve(relative));
            return;
        }
        try {
            client.deleteObject(bucket, remoteKey(relative));
        } catch (CosClientException exception) {
            throw new IOException("COS uncommitted image cleanup failed");
        }
    }

    /**
     * 查询已签名链接。
     *
     * @param path 路径
     * @return URI（可能为空）
     */
    public Optional<URI> signedUrl(String path) {
        String relative = key(path);
        if (!isCos()) return Optional.empty();
        try {
            GeneratePresignedUrlRequest request = new GeneratePresignedUrlRequest(
                    bucket, remoteKey(relative), HttpMethodName.GET);
            request.setExpiration(Date.from(Instant.now().plusSeconds(signedUrlSeconds)));
            return Optional.of(URI.create(client.generatePresignedUrl(request).toString()));
        } catch (CosClientException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "MEDIA_UNAVAILABLE", "Image storage is unavailable");
        }
    }

    /**
     * 查询本地资源。
     *
     * @param path 路径
     * @return 资源
     */
    public Resource localResource(String path) {
        if (isCos()) throw new IllegalStateException("COS does not read local image files");
        try {
            Resource resource = new UrlResource(root.resolve(key(path)).toUri());
            if (resource.exists() && resource.isReadable()) return resource;
        } catch (IOException | IllegalArgumentException ignored) {
            // Map invalid or absent local paths to the same response.
        }
        throw new ApiException(HttpStatus.NOT_FOUND, "MEDIA_NOT_FOUND", "Image was not found");
    }

    ObjectMetadata metadata(String path) {
        return client.getObjectMetadata(bucket, remoteKey(key(path)));
    }

    private String remoteKey(String path) { return prefix + "/" + path; }

    /** 关闭媒体存储。 */
    @Override
    @PreDestroy
    public void close() {
        if (client != null) client.shutdown();
    }
}
