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

@Component
public class HomepageCache {

    private volatile CacheEntry<HomepageDtos.PublicHomepage> publicHomepage;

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

    public void invalidateAfterCommit() {
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    invalidate();
                }
            });
            return;
        }
        invalidate();
    }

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

    public record CacheEntry<T>(T body, String eTag) {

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
