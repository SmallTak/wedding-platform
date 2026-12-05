package com.wedding.platform.operations.site.application;

import com.wedding.platform.operations.site.web.HomepageDtos;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.function.Supplier;

/** 首页缓存，缓存首页相关内容。 */
@Component
public class HomepageCache {

    private volatile CacheEntry<HomepageDtos.PublicHomepage> publicHomepage;

    /**
     * 查询公开首页。
     *
     * @param loader 加载器
     * @return 缓存Entry
     */
    public CacheEntry<HomepageDtos.PublicHomepage> publicHomepage(
            Supplier<HomepageDtos.PublicHomepage> loader
    ) {
        CacheEntry<HomepageDtos.PublicHomepage> cached = publicHomepage;
        if (cached != null) {
            return cached;
        }
        synchronized (this) {
            cached = publicHomepage;
            if (cached == null) {
                HomepageDtos.PublicHomepage body = loader.get();
                cached = new CacheEntry<>(body, eTag(body));
                publicHomepage = cached;
            }
            return cached;
        }
    }

    /** invalidate之后提交。 */
    public void invalidateAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                /** 之后提交。 */
                @Override
                public void afterCommit() {
                    invalidate();
                }
            });
            return;
        }
        invalidate();
    }

    /** 首页相关操作。 */
    public void invalidate() {
        synchronized (this) {
            publicHomepage = null;
        }
    }

    private String eTag(HomepageDtos.PublicHomepage body) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] json = body.toString().getBytes(StandardCharsets.UTF_8);
            return "\"public-homepage-" + HexFormat.of().formatHex(digest.digest(json)) + "\"";
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Unable to create homepage cache ETag", exception);
        }
    }

    /**
     * 缓存Entry记录。
     *
     * @param body 请求体
     * @param eTag e标签
     */
    public record CacheEntry<T>(T body, String eTag) {

        /**
         * 缓存Entry相关操作。
         *
         * @param ifNoneMatch if无Match
         * @return 是否成功
         */
        public boolean matches(String ifNoneMatch) {
            if (ifNoneMatch == null || ifNoneMatch.isBlank()) {
                return false;
            }
            return Arrays.stream(ifNoneMatch.split(","))
                    .map(String::trim)
                    .anyMatch(candidate -> "*".equals(candidate) || eTag.equals(candidate));
        }
    }
}
