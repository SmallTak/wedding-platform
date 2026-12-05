package com.wedding.platform.content.media.application;

import com.wedding.platform.content.media.web.PhotoUploadDtos;
import com.wedding.platform.platform.file.CollectionImageStorageService;
import com.wedding.platform.platform.file.MediaStorage;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.repository.PermissionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.Duration;
import java.util.*;

/** 照片上传业务服务，处理照片上传相关业务逻辑。 */
@Service
public class PhotoUploadService {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final CollectionPhotoService photos;
    private final PermissionRepository permissions;
    private final MediaStorage storage;

    /**
     * 构造照片上传服务。
     *
     * @param jdbc Jdbc模板
     * @param transactions 平台事务管理器
     * @param photos 照片
     * @param permissions 权限
     * @param storage 存储
     */
    public PhotoUploadService(JdbcTemplate jdbc, PlatformTransactionManager transactions,
                              CollectionPhotoService photos, PermissionRepository permissions, MediaStorage storage) {
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(transactions);
        this.photos = photos;
        this.permissions = permissions;
        this.storage = storage;
    }

    /**
     * 岗位记录。
     *
     * @param id ID
     * @param requestId 请求ID
     * @param collectionId 作品集ID
     * @param operatorId operatorID
     * @param originalName 原图名称
     * @param fileSize 文件大小
     * @param contentType 内容类型
     * @param contentMd5 内容Md5
     * @param stagingPath staging路径
     * @param status 状态
     * @param photoId 照片ID
     * @param failureMessage 失败消息
     * @param createdAt 创建时间
     * @param expiresAt 过期时间
     * @param workerToken 工作线程令牌
     * @param attempts 整型数值
     * @param ipAddress IP地址
     */
    public record Job(String id, String requestId, Long collectionId, Long operatorId, String originalName, long fileSize,
                      String contentType, String contentMd5, String stagingPath, String status, Long photoId,
                      String failureMessage, Instant createdAt, Instant expiresAt, String workerToken,
                      int attempts, String ipAddress) {
        /**
         * 查询响应。
         *
         * @return 岗位响应
         */
        public PhotoUploadDtos.JobResponse response() {
            return new PhotoUploadDtos.JobResponse(id, requestId, originalName, fileSize, status, photoId,
                    failureMessage, createdAt, expiresAt);
        }
    }

    private static final RowMapper<Job> MAPPER = (rs, n) -> new Job(rs.getString("id"), rs.getString("request_id"), rs.getLong("collection_id"),
            rs.getLong("operator_id"), rs.getString("original_name"), rs.getLong("file_size"),
            rs.getString("content_type"), rs.getString("content_md5"), rs.getString("staging_path"),
            rs.getString("status"), rs.getObject("photo_id", Long.class), rs.getString("failure_message"),
            rs.getTimestamp("created_at").toInstant(), rs.getTimestamp("expires_at").toInstant(),
            rs.getString("worker_token"), rs.getInt("attempts"), rs.getString("ip_address"));

    private static Timestamp ts(Instant time) { return Timestamp.from(time); }

    /**
     * 校验并获取访问。
     *
     * @param operator 长整型数值
     * @param collection 长整型数值
     * @param editable 布尔值
     */
    public void requireAccess(Long operator, Long collection, boolean editable) {
        photos.requireUploadAccess(operator, collection, editable);
        if (!permissions.findResourcesByUserId(operator).contains("/content/collections")) {
            throw new ApiException(HttpStatus.FORBIDDEN, "COLLECTION_ACCESS_DENIED", "Collection permission is required");
        }
    }

    /**
     * 创建照片上传。
     *
     * @param operator 长整型数值
     * @param collection 长整型数值
     * @param request 创建请求参数
     * @param ip IP地址
     * @return 上传发放
     */
    public PhotoUploadDtos.UploadGrant create(Long operator, Long collection, PhotoUploadDtos.CreateRequest request, String ip) {
        if (!storage.isCos()) throw new ApiException(HttpStatus.CONFLICT, "DIRECT_UPLOAD_UNAVAILABLE", "Direct upload requires COS");
        return transaction.execute(tx -> {
            requireAccess(operator, collection, true);
            // Serialize quota and idempotency checks for this uploader, without a network operation in the transaction.
            jdbc.queryForObject("SELECT id FROM sys_user WHERE id=? FOR UPDATE", Long.class, operator);
            var existing = jdbc.query("SELECT * FROM photo_upload_job WHERE operator_id=? AND request_id=?", MAPPER,
                    operator, request.requestId());
            Job job;
            if (!existing.isEmpty()) {
                job = existing.get(0);
                if (!job.collectionId().equals(collection) || job.fileSize() != request.fileSize()
                        || !job.originalName().equals(request.originalName()) || !job.contentType().equals(request.contentType())
                        || !job.contentMd5().equals(request.contentMd5())) {
                    throw new ApiException(HttpStatus.CONFLICT, "UPLOAD_REQUEST_CONFLICT", "Upload request does not match the original selection");
                }
            } else {
                int pending = jdbc.queryForObject("""
                        SELECT COUNT(*) FROM photo_upload_job WHERE operator_id=?
                        AND status IN ('UPLOADING','QUEUED','PROCESSING','FAILED') AND expires_at>?
                        """, Integer.class, operator, ts(Instant.now()));
                if (pending >= 50) throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "UPLOAD_QUEUE_FULL", "Finish or remove existing uploads before adding more");
                String id = UUID.randomUUID().toString();
                Instant now = Instant.now();
                jdbc.update("""
                        INSERT INTO photo_upload_job
                        (id,request_id,collection_id,operator_id,original_name,file_size,content_type,content_md5,
                         staging_path,status,created_at,updated_at,expires_at,ip_address)
                        VALUES (?,?,?,?,?,?,?,?,?,'UPLOADING',?,?,?,?)
                        """, id, request.requestId(), collection, operator, request.originalName(), request.fileSize(),
                        request.contentType(), request.contentMd5(), "uploads/" + id, ts(now), ts(now),
                        ts(now.plus(Duration.ofHours(24))), ip == null ? null : ip.substring(0, Math.min(64, ip.length())));
                job = find(id);
            }
            return grant(job);
        });
    }

    /**
     * 续期照片上传。
     *
     * @param operator 长整型数值
     * @param collection 长整型数值
     * @param id ID
     * @return 上传发放
     */
    public PhotoUploadDtos.UploadGrant renew(Long operator, Long collection, String id) {
        requireAccess(operator, collection, true);
        return grant(owned(operator, collection, id));
    }

    private PhotoUploadDtos.UploadGrant grant(Job job) {
        if (!"UPLOADING".equals(job.status())) return new PhotoUploadDtos.UploadGrant(job.response(), null, Map.of(), null);
        requireUnexpired(job);
        Instant expiry = Instant.now().plusSeconds(900);
        if (expiry.isAfter(job.expiresAt())) expiry = job.expiresAt();
        var url = storage.uploadUrl(job.stagingPath(), job.fileSize(), job.contentType(), job.contentMd5(), expiry);
        return new PhotoUploadDtos.UploadGrant(job.response(), url.toString(),
                Map.of("Content-Type", job.contentType(), "Content-MD5", job.contentMd5()), expiry);
    }

    /**
     * 分页查询照片上传列表。
     *
     * @param operator 长整型数值
     * @param collection 长整型数值
     * @return 岗位响应列表
     */
    public List<PhotoUploadDtos.JobResponse> list(Long operator, Long collection) {
        requireAccess(operator, collection, false);
        return jdbc.query("""
                SELECT * FROM photo_upload_job WHERE operator_id=? AND collection_id=?
                AND status NOT IN ('CANCELLED','EXPIRED') AND expires_at>?
                ORDER BY CASE WHEN status='SUCCESS' THEN 1 ELSE 0 END, created_at DESC, id DESC LIMIT 100
                """, MAPPER, operator, collection, ts(Instant.now())).stream().map(Job::response).toList();
    }

    /**
     * 获取照片上传。
     *
     * @param operator 长整型数值
     * @param collection 长整型数值
     * @param id ID
     * @return 岗位响应
     */
    public PhotoUploadDtos.JobResponse get(Long operator, Long collection, String id) {
        requireAccess(operator, collection, false);
        return owned(operator, collection, id).response();
    }

    /**
     * 完成照片上传。
     *
     * @param operator 长整型数值
     * @param collection 长整型数值
     * @param id ID
     * @return 岗位响应
     */
    public PhotoUploadDtos.JobResponse complete(Long operator, Long collection, String id) {
        requireAccess(operator, collection, true);
        Job job = owned(operator, collection, id);
        if (Set.of("QUEUED", "PROCESSING", "SUCCESS").contains(job.status())) return job.response();
        requireUnexpired(job);
        if (!"UPLOADING".equals(job.status())) throw conflict();
        storage.verifyUpload(job.stagingPath(), job.fileSize(), job.contentMd5());
        jdbc.update("""
                UPDATE photo_upload_job SET status='QUEUED',updated_at=?,failure_message=NULL
                WHERE id=? AND status='UPLOADING' AND expires_at>?
                """, ts(Instant.now()), id, ts(Instant.now()));
        return find(id).response();
    }

    /**
     * 重试照片上传。
     *
     * @param operator 长整型数值
     * @param collection 长整型数值
     * @param id ID
     * @return 岗位响应
     */
    public PhotoUploadDtos.JobResponse retry(Long operator, Long collection, String id) {
        requireAccess(operator, collection, true);
        Job job = owned(operator, collection, id);
        requireUnexpired(job);
        if (Set.of("QUEUED", "PROCESSING", "SUCCESS").contains(job.status())) return job.response();
        if (!"FAILED".equals(job.status()) || job.attempts() >= 5) throw conflict();
        storage.verifyUpload(job.stagingPath(), job.fileSize(), job.contentMd5());
        jdbc.update("""
                UPDATE photo_upload_job SET status='QUEUED',updated_at=?,failure_message=NULL,worker_token=NULL,lease_until=NULL
                WHERE id=? AND status='FAILED' AND attempts<5
                """, ts(Instant.now()), id);
        return find(id).response();
    }

    /**
     * 取消照片上传。
     *
     * @param operator 长整型数值
     * @param collection 长整型数值
     * @param id ID
     */
    public void cancel(Long operator, Long collection, String id) {
        requireAccess(operator, collection, false);
        owned(operator, collection, id);
        // A completed photo must be removed through the existing audited logical-delete endpoint.
        jdbc.update("""
                UPDATE photo_upload_job SET status='CANCELLED',updated_at=?
                WHERE id=? AND status IN ('UPLOADING','FAILED','QUEUED')
                """, ts(Instant.now()), id);
    }

    /**
     * 领取照片上传。
     *
     * @param token 令牌
     * @return 岗位
     */
    public Job claim(String token) {
        return transaction.execute(tx -> {
            Instant now = Instant.now();
            jdbc.update("""
                    UPDATE photo_upload_job SET status='FAILED',failure_message='处理多次中断，请重新选择图片',updated_at=?
                    WHERE status='PROCESSING' AND lease_until<? AND attempts>=5
                    """, ts(now), ts(now));
            var candidates = jdbc.query("""
                    SELECT * FROM photo_upload_job WHERE status='QUEUED'
                    OR (status='PROCESSING' AND lease_until<?)
                    ORDER BY created_at,id LIMIT 1
                    """, MAPPER, ts(now));
            if (candidates.isEmpty()) return null;
            Job job = candidates.get(0);
            int changed = jdbc.update("""
                    UPDATE photo_upload_job SET status='PROCESSING',worker_token=?,lease_until=?,updated_at=?,attempts=attempts+1
                    WHERE id=? AND (status='QUEUED' OR (status='PROCESSING' AND lease_until<?))
                    """, token, ts(now.plusSeconds(300)), ts(now), job.id(), ts(now));
            return changed == 1 ? find(job.id()) : null;
        });
    }

    /**
     * 照片上传相关操作。
     *
     * @param id ID
     * @param token 令牌
     */
    public void heartbeat(String id, String token) {
        jdbc.update("UPDATE photo_upload_job SET lease_until=? WHERE id=? AND worker_token=? AND status='PROCESSING'",
                ts(Instant.now().plusSeconds(300)), id, token);
    }

    /**
     * 照片上传相关操作。
     *
     * @param job 岗位
     * @param image 图片
     * @return 是否成功
     */
    public boolean finish(Job job, CollectionImageStorageService.StoredImage image) {
        return Boolean.TRUE.equals(transaction.execute(tx -> {
            var locked = jdbc.query("SELECT * FROM photo_upload_job WHERE id=? FOR UPDATE", MAPPER, job.id()).get(0);
            if (!"PROCESSING".equals(locked.status()) || !job.workerToken().equals(locked.workerToken())) return false;
            requireAccess(job.operatorId(), job.collectionId(), true);
            Long photoId = photos.attachProcessedUpload(job.operatorId(), job.collectionId(), image, job.ipAddress());
            jdbc.update("""
                    UPDATE photo_upload_job SET status='SUCCESS',photo_id=?,failure_message=NULL,updated_at=?,lease_until=NULL
                    WHERE id=?
                    """, photoId, ts(Instant.now()), job.id());
            return true;
        }));
    }

    /**
     * 照片上传相关操作。
     *
     * @param job 岗位
     * @param message 消息
     */
    public void fail(Job job, String message) {
        jdbc.update("""
                UPDATE photo_upload_job SET status='FAILED',failure_message=?,updated_at=?,lease_until=NULL
                WHERE id=? AND worker_token=? AND status='PROCESSING'
                """, message, ts(Instant.now()), job.id(), job.workerToken());
    }

    /** Keep staging until all issued PUT grants have expired, including interrupted browser transfers. */
    public void cleanupExpired() {
        Instant now = Instant.now();
        jdbc.update("""
                UPDATE photo_upload_job SET status='EXPIRED',updated_at=? WHERE status IN ('UPLOADING','FAILED') AND expires_at<?
                """, ts(now), ts(now));
        var jobs = jdbc.query("""
                SELECT * FROM photo_upload_job WHERE staging_cleaned=FALSE AND expires_at<?
                AND status IN ('SUCCESS','CANCELLED','EXPIRED') ORDER BY expires_at LIMIT 20
                """, MAPPER, ts(now.minusSeconds(3600)));
        for (Job job : jobs) {
            try {
                storage.delete(job.stagingPath());
                jdbc.update("UPDATE photo_upload_job SET staging_cleaned=TRUE WHERE id=?", job.id());
            } catch (Exception ignored) {
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("Staging cleanup will retry for job {}", job.id());
            }
        }
    }

    private Job owned(Long operator, Long collection, String id) {
        Job job = find(id);
        if (!job.operatorId().equals(operator) || !job.collectionId().equals(collection)) throw missing();
        return job;
    }

    private Job find(String id) {
        var jobs = jdbc.query("SELECT * FROM photo_upload_job WHERE id=?", MAPPER, id);
        if (jobs.isEmpty()) throw missing();
        return jobs.get(0);
    }

    private void requireUnexpired(Job job) {
        if (!job.expiresAt().isAfter(Instant.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "UPLOAD_EXPIRED", "Upload expired; select the image again");
        }
    }
    private ApiException missing() { return new ApiException(HttpStatus.NOT_FOUND, "UPLOAD_NOT_FOUND", "Upload was not found"); }
    private ApiException conflict() { return new ApiException(HttpStatus.CONFLICT, "UPLOAD_STATE_CONFLICT", "This upload cannot be retried; select the image again"); }
}
