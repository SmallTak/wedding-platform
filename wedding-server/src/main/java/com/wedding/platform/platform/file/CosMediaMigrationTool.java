package com.wedding.platform.platform.file;

import com.qcloud.cos.exception.CosServiceException;
import com.qcloud.cos.model.ObjectMetadata;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/** Offline, resumable migration. Never changes database paths or removes source files. */
public final class CosMediaMigrationTool {
    private static final Set<String> DIRECTORIES = Set.of("originals", "branded", "previews", "thumbnails", "avatars");

    /**
     * 应用入口，启动 Spring Boot 应用。
     *
     * @param args 字符串
     */
    public static void main(String[] args) throws Exception {
        boolean brandAssets = args.length == 2 && "--brand-assets".equals(args[0]);
        if (!brandAssets && (args.length < 1 || args.length > 2 || (args.length == 2 && !"--verify".equals(args[1])))) {
            throw new IllegalArgumentException("Usage: CosMediaMigrationTool <storage-root> [--verify] or --brand-assets <repository-root>");
        }
        Path root = Path.of(args[brandAssets ? 1 : 0]).toRealPath();
        boolean verifyOnly = !brandAssets && args.length == 2;
        try (MediaStorage storage = new MediaStorage(root.toString(), "cos", env("COS_SECRET_ID"),
                env("COS_SECRET_KEY"), env("COS_SESSION_TOKEN"), env("COS_REGION"), env("COS_BUCKET"),
                System.getenv().getOrDefault("COS_PREFIX", "wedding-platform"), 300)) {
            if (brandAssets) {
                for (String extension : List.of("png", "jpg")) {
                    Path source = root.resolve("wedding-web/src/assets/wedding-hero." + extension);
                    String hash = digest(source, "SHA-256").substring(0, 32);
                    String id = hash.substring(0, 8) + "-" + hash.substring(8, 12) + "-"
                            + hash.substring(12, 16) + "-" + hash.substring(16, 20) + "-" + hash.substring(20);
                    String key = "assets/2026/10/" + id + "." + extension;
                    migrateFile(storage, source, key, false);
                    System.out.println("COS brand asset verified: /api/public/media/" + key);
                }
                return;
            }
            List<Path> files;
            try (var paths = Files.walk(root)) {
                files = paths.filter(Files::isRegularFile)
                        .filter(path -> DIRECTORIES.contains(root.relativize(path).getName(0).toString()))
                        .sorted(java.util.Comparator.<Path>comparingInt(path ->
                                List.of("thumbnails", "previews", "avatars", "branded", "originals")
                                        .indexOf(root.relativize(path).getName(0).toString()))
                                .thenComparing(java.util.Comparator.naturalOrder())).toList();
            }
            var uploaded = new java.util.concurrent.atomic.AtomicInteger();
            var verified = new java.util.concurrent.atomic.AtomicInteger();
            int servingFiles = (int) files.stream().filter(path ->
                    !root.relativize(path).getName(0).toString().equals("originals")).count();
            var servingRemaining = new java.util.concurrent.atomic.AtomicInteger(servingFiles);
            var bytes = new java.util.concurrent.atomic.AtomicLong();
            var executor = java.util.concurrent.Executors.newFixedThreadPool(4);
            var completion = new java.util.concurrent.ExecutorCompletionService<Void>(executor);
            try {
                for (Path path : files) {
                    completion.submit(() -> {
                        if (Files.isSymbolicLink(path) || !path.toRealPath().startsWith(root)) {
                            throw new IllegalStateException("Migration source must stay inside storage root");
                        }
                        String key = root.relativize(path).toString().replace('\\', '/');
                        try {
                            if (migrateFile(storage, path, key, verifyOnly)) uploaded.incrementAndGet();
                        } catch (Exception exception) {
                            String reason = exception instanceof IllegalStateException || exception instanceof java.io.IOException
                                    ? exception.getMessage() : exception.getClass().getSimpleName();
                            throw new IllegalStateException("COS migration failed for " + key + ": " + reason);
                        }
                        bytes.addAndGet(Files.size(path));
                        int count = verified.incrementAndGet();
                        if (!key.startsWith("originals/") && servingRemaining.decrementAndGet() == 0) {
                            System.out.printf("COS serving derivatives verified: files=%d%n", servingFiles);
                        }
                        if (count % 5 == 0) System.out.printf("COS migration: verified=%d/%d uploaded=%d%n", count, files.size(), uploaded.get());
                        return null;
                    });
                }
                for (int i = 0; i < files.size(); i++) completion.take().get();
            } catch (java.util.concurrent.ExecutionException exception) {
                // Do not emit SDK causes or signed request details.
                if (exception.getCause() instanceof IllegalStateException failure) throw failure;
                throw new IllegalStateException("COS migration failed; inspect source files, credentials and connectivity");
            } finally {
                executor.shutdownNow();
            }
            System.out.printf("COS migration complete: uploaded=%d verified=%d bytes=%d verifyOnly=%s%n",
                    uploaded.get(), verified.get(), bytes.get(), verifyOnly);
        } catch (com.qcloud.cos.exception.CosClientException exception) {
            throw new IllegalStateException("COS migration request failed; credentials and signed requests are omitted");
        }
    }

    static boolean migrateFile(MediaStorage storage, Path path, String key, boolean verifyOnly) throws Exception {
        String sha256 = digest(path, "SHA-256");
        ObjectMetadata existing = null;
        try {
            existing = storage.metadata(key);
        } catch (CosServiceException exception) {
            if (exception.getStatusCode() != 404) {
                throw new IllegalStateException("COS metadata check failed, status=" + exception.getStatusCode());
            }
        }
        boolean uploaded = existing == null;
        if (uploaded) {
            if (verifyOnly) throw new IllegalStateException("Missing COS object: " + key);
            storage.put(key, path, contentType(key), sha256);
            existing = storage.metadata(key);
        }
        boolean checksumMatches = existing.getCrc64Ecma() != null
                ? crc64(path).equals(existing.getCrc64Ecma())
                : digest(path, "MD5").equalsIgnoreCase(existing.getETag().replace("\"", ""));
        if (existing.getContentLength() != Files.size(path) || !checksumMatches) {
            throw new IllegalStateException("COS checksum/size mismatch; refusing overwrite: " + key);
        }
        return uploaded;
    }

    private static String env(String name) { return System.getenv().getOrDefault(name, ""); }

    private static String crc64(Path path) throws Exception {
        var crc = new com.qcloud.cos.utils.CRC64();
        try (InputStream input = Files.newInputStream(path)) {
            byte[] buffer = new byte[65536];
            int read;
            while ((read = input.read(buffer)) != -1) crc.update(buffer, 0, read);
        }
        return Long.toUnsignedString(crc.getValue());
    }

    private static String digest(Path path, String algorithm) throws Exception {
        MessageDigest digest = MessageDigest.getInstance(algorithm);
        try (InputStream input = Files.newInputStream(path)) {
            byte[] buffer = new byte[65536];
            int read;
            while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static String contentType(String path) {
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".webp")) return "image/webp";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
        throw new IllegalArgumentException("Unsupported migration file: " + path);
    }
}
