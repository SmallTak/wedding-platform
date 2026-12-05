package com.wedding.platform.platform.file;

import com.qcloud.cos.COSClient;
import com.qcloud.cos.exception.CosServiceException;
import com.qcloud.cos.model.BucketCrossOriginConfiguration;
import com.qcloud.cos.model.CORSRule;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.*;
import java.util.*;

/** Explicit deployment step; retain all unrelated bucket rules and back up the original configuration. */
public final class CosUploadCorsTool {
    /**
     * 应用入口，启动 Spring Boot 应用。
     *
     * @param args 字符串
     */
    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !Set.of("--apply", "--restore").contains(args[0])) {
            throw new IllegalArgumentException("Usage: CosUploadCorsTool --apply|--restore <cors-backup.json>");
        }
        var mapper = JsonMapper.builder().build();
        String bucket = env("COS_BUCKET");
        COSClient client = MediaStorage.createClient("cos", env("COS_SECRET_ID"), env("COS_SECRET_KEY"),
                env("COS_SESSION_TOKEN"), env("COS_REGION"), bucket);
        try {
            Path backup = Path.of(args[1]);
            if ("--restore".equals(args[0])) {
                var configuration = mapper.readValue(Files.readString(backup), BucketCrossOriginConfiguration.class);
                if (configuration.getRules() == null || configuration.getRules().isEmpty()) client.deleteBucketCrossOriginConfiguration(bucket);
                else client.setBucketCrossOriginConfiguration(bucket, configuration);
                System.out.println("Original COS CORS rules restored");
                return;
            }
            BucketCrossOriginConfiguration before;
            try { before = client.getBucketCrossOriginConfiguration(bucket); }
            catch (CosServiceException e) {
                if (e.getStatusCode() != 404) throw e;
                before = new BucketCrossOriginConfiguration(new ArrayList<>());
            }
            if (before == null) before = new BucketCrossOriginConfiguration(new ArrayList<>());
            Files.writeString(backup, mapper.writeValueAsString(before), StandardOpenOption.CREATE_NEW);
            var rules = new ArrayList<>(Optional.ofNullable(before.getRules()).orElse(List.of()));
            rules.removeIf(rule -> "wedding-console-direct-upload".equals(rule.getId()));
            var rule = new CORSRule().withId("wedding-console-direct-upload")
                    .withAllowedOrigins(List.of("https://vlinkbox.cn"))
                    .withAllowedMethods(List.of(CORSRule.AllowedMethods.PUT))
                    .withAllowedHeaders(List.of("content-type", "content-md5", "content-length"))
                    .withExposedHeaders(List.of("ETag")).withMaxAgeSeconds(600);
            rules.add(rule);
            client.setBucketCrossOriginConfiguration(bucket, new BucketCrossOriginConfiguration(rules));
            var after = client.getBucketCrossOriginConfiguration(bucket);
            if (after.getRules().size() != rules.size()) throw new IllegalStateException("COS CORS verification failed");
            System.out.println("COS upload CORS configured; previous rules preserved; rule count=" + rules.size());
        } catch (com.qcloud.cos.exception.CosClientException exception) {
            throw new IllegalStateException("COS CORS operation failed; signed requests omitted");
        } finally { client.shutdown(); }
    }
    private static String env(String key) { return System.getenv().getOrDefault(key, ""); }
}
