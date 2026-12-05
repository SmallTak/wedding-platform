package com.wedding.platform.content.media.application;

import com.wedding.platform.platform.file.CollectionImageStorageService;
import com.wedding.platform.platform.file.MediaStorage;
import com.wedding.platform.platform.web.ApiException;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.LoggerFactory;

import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** 照片上传工作线程，执行照片上传相关任务。 */
@Component
public class PhotoUploadWorker {
    private final PhotoUploadService jobs;
    private final CollectionImageStorageService images;
    private final MediaStorage storage;
    private final boolean enabled;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "photo-upload-worker");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicBoolean busy = new AtomicBoolean();
    private volatile PhotoUploadService.Job active;
    private int cleanupCounter;

    /**
     * 构造照片上传工作线程。
     *
     * @param jobs 照片上传服务
     * @param images 图片
     * @param storage 存储
     * @param enabled 是否启用
     */
    public PhotoUploadWorker(PhotoUploadService jobs, CollectionImageStorageService images, MediaStorage storage,
                             @Value("${app.storage.direct-upload.worker-enabled:true}") boolean enabled) {
        this.jobs = jobs; this.images = images; this.storage = storage; this.enabled = enabled;
    }

    /** 照片上传相关操作。 */
    @Scheduled(fixedDelayString = "${app.storage.direct-upload.poll-ms:2000}", initialDelay = 5000)
    public void poll() {
        if (!enabled || !storage.isCos()) return;
        var running = active;
        if (running != null) jobs.heartbeat(running.id(), running.workerToken());
        if (!busy.compareAndSet(false, true)) return;
        executor.execute(() -> {
            try {
                PhotoUploadService.Job job = jobs.claim(UUID.randomUUID().toString());
                if (job != null) {
                    active = job;
                    process(job);
                }
                if (++cleanupCounter >= 30) { cleanupCounter = 0; jobs.cleanupExpired(); }
            } catch (Exception ignored) {
                LoggerFactory.getLogger(getClass()).warn("Photo upload queue will retry on next scan");
            } finally {
                active = null;
                busy.set(false);
            }
        });
    }

    /**
     * 处理照片上传。
     *
     * @param job 岗位
     */
    public void process(PhotoUploadService.Job job) {
        CollectionImageStorageService.StoredImage result = null;
        boolean attached = false;
        long started = System.nanoTime();
        try {
            jobs.requireAccess(job.operatorId(), job.collectionId(), true);
            result = images.storeDirect(job.stagingPath(), job.originalName(), job.fileSize(), job.contentMd5());
            attached = jobs.finish(job, result);
            LoggerFactory.getLogger(getClass()).info("Photo job {} finished: attached={}, bytes={}, elapsedMs={}",
                    job.id(), attached, job.fileSize(), (System.nanoTime() - started) / 1_000_000);
        } catch (Exception exception) {
            String message = "图片处理失败，请重试；仍失败时请重新选择图片";
            if (exception instanceof ApiException api) {
                message = switch (api.getCode()) {
                    case "COLLECTION_PUBLISHED_LOCKED" -> "作品集已发布，无法加入图片，请先下架";
                    case "COLLECTION_ACCESS_DENIED", "ACCOUNT_NOT_FOUND", "COLLECTION_NOT_FOUND" -> "作品集已删除或上传权限已变更";
                    case "IMAGE_FORMAT_UNSUPPORTED", "IMAGE_INVALID", "IMAGE_DIMENSIONS_INVALID", "IMAGE_TOO_LARGE" -> "图片格式或尺寸不符合要求，请选择有效的 JPEG / PNG";
                    default -> message;
                };
            }
            jobs.fail(job, message);
            LoggerFactory.getLogger(getClass()).warn("Photo job {} failed after {}ms ({})", job.id(),
                    (System.nanoTime() - started) / 1_000_000, exception.getClass().getSimpleName());
        } finally {
            if (result != null && !attached) images.cleanup(result);
        }
    }

    /** 关闭照片上传。 */
    @PreDestroy
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(20, TimeUnit.SECONDS)) executor.shutdownNow();
        } catch (InterruptedException exception) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
