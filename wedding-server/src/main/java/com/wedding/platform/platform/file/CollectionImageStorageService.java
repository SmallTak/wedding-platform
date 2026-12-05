package com.wedding.platform.platform.file;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.wedding.platform.platform.web.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** 作品集图片存储业务服务，处理作品集图片存储相关业务逻辑。 */
@Service
public class CollectionImageStorageService {

    private static final long MAX_IMAGE_BYTES = 50L * 1024 * 1024;
    private static final long MAX_IMAGE_PIXELS = 80_000_000L;
    private static final int MAX_IMAGE_DIMENSION = 20_000;
    private static final int PREVIEW_WATERMARK_MAX_WIDTH = 420;
    private static final int BRANDED_WATERMARK_MAX_WIDTH = 1200;
    private static final Set<String> JPEG_FORMATS = Set.of("jpeg", "jpg");

    private final Path storageRoot;
    private final MediaStorage mediaStorage;
    private final String originalsDirectory;
    private final String previewsDirectory;
    private final String thumbnailsDirectory;
    private final int previewMaxWidth;
    private final int thumbnailMaxWidth;
    private final int brandedMaxWidth;
    private final BufferedImage watermarkImage;
    private final BrandedImagePathResolver brandedImagePathResolver;

    /**
     * 构造作品集图片存储服务。
     *
     * @param storageRoot 存储根
     * @param originalsDirectory originals目录
     * @param previewsDirectory previews目录
     * @param thumbnailsDirectory thumbnails目录
     * @param previewMaxWidth 预览最大宽度
     * @param thumbnailMaxWidth 缩略图最大宽度
     * @param brandedMaxWidth 品牌化最大宽度
     * @param watermarkResource 水印资源
     * @param brandedImagePathResolver 品牌化图片路径解析器
     * @param mediaStorage 媒体存储
     */
    public CollectionImageStorageService(
            @Value("${app.storage.root}") String storageRoot,
            @Value("${app.storage.originals:originals}") String originalsDirectory,
            @Value("${app.storage.previews:previews}") String previewsDirectory,
            @Value("${app.storage.thumbnails:thumbnails}") String thumbnailsDirectory,
            @Value("${app.storage.images.preview-max-width:1920}") int previewMaxWidth,
            @Value("${app.storage.images.thumbnail-max-width:480}") int thumbnailMaxWidth,
            @Value("${app.storage.images.branded-max-width:2560}") int brandedMaxWidth,
            @Value("${app.storage.images.watermark-resource:classpath:/brand/watermark.png}")
            String watermarkResource,
            BrandedImagePathResolver brandedImagePathResolver,
            MediaStorage mediaStorage
    ) {
        this.mediaStorage = mediaStorage;
        this.storageRoot = Path.of(storageRoot).toAbsolutePath().normalize();
        this.originalsDirectory = validateDirectory(originalsDirectory);
        this.previewsDirectory = validateDirectory(previewsDirectory);
        this.thumbnailsDirectory = validateDirectory(thumbnailsDirectory);
        this.previewMaxWidth = requirePositive(previewMaxWidth, "Preview max width");
        this.thumbnailMaxWidth = requirePositive(thumbnailMaxWidth, "Thumbnail max width");
        this.brandedMaxWidth = requirePositive(brandedMaxWidth, "Branded max width");
        this.watermarkImage = loadWatermark(watermarkResource);
        this.brandedImagePathResolver = brandedImagePathResolver;
    }

    /**
     * 存储作品集图片存储。
     *
     * @param file 文件
     * @return 已存储图片
     */
    public StoredImage store(MultipartFile file) {
        return store(file, null, null);
    }

    /** Download for validation/derivatives, then copy the original inside COS without re-uploading it. */
    public StoredImage storeDirect(String stagingPath, String originalName, long size, String md5) {
        Path downloaded = null;
        try {
            downloaded = Files.createTempFile("wedding-direct-", ".upload");
            mediaStorage.downloadUpload(stagingPath, downloaded, size, md5);
            return store(new PathMultipartFile(downloaded, originalName, size), stagingPath, md5);
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "MEDIA_UNAVAILABLE", "Uploaded image could not be read");
        } finally {
            if (downloaded != null) cleanup(downloaded);
        }
    }

    private StoredImage store(MultipartFile file, String stagingPath, String md5) {
        validateUpload(file);
        String originalName = sanitizeOriginalName(file.getOriginalFilename());
        String identifier = UUID.randomUUID().toString();
        Path temporaryDirectory = Path.of(System.getProperty("java.io.tmpdir"), "wedding-image-processing");
        Path uploadTemporary = temporaryDirectory.resolve(identifier + ".upload");
        Path brandedTemporary = temporaryDirectory.resolve(identifier + ".branded.jpg");
        Path previewTemporary = temporaryDirectory.resolve(identifier + ".preview.jpg");
        Path thumbnailTemporary = temporaryDirectory.resolve(identifier + ".thumbnail.jpg");

        java.util.List<String> attemptedPaths = new java.util.ArrayList<>();
        try {
            Files.createDirectories(temporaryDirectory);
            String checksum = copyUpload(file, uploadTemporary);
            DecodedImage decoded = decode(uploadTemporary);

            LocalDate today = LocalDate.now(ZoneOffset.UTC);
            String datePath = DateTimeFormatter.ofPattern("yyyy/MM").format(today);
            String originalExtension = "image/png".equals(decoded.mimeType()) ? ".png" : ".jpg";
            String storageName = identifier + originalExtension;
            String originalPath = originalsDirectory + "/" + datePath + "/" + storageName;
            String brandedPath = brandedImagePathResolver.relativePath(originalPath);
            String previewPath = previewsDirectory + "/" + datePath + "/" + identifier + ".jpg";
            String thumbnailPath = thumbnailsDirectory + "/" + datePath + "/" + identifier + ".jpg";

            BufferedImage preview = resize(decoded.image(), previewMaxWidth);
            applyWatermark(preview, PREVIEW_WATERMARK_MAX_WIDTH);
            writeJpeg(preview, previewTemporary, 0.88f);
            BufferedImage thumbnail = resize(decoded.image(), thumbnailMaxWidth);
            writeJpeg(thumbnail, thumbnailTemporary, 0.82f);
            BufferedImage branded = resize(decoded.image(), brandedMaxWidth);
            applyWatermark(branded, BRANDED_WATERMARK_MAX_WIDTH);
            writeJpeg(branded, brandedTemporary, 0.90f);

            attemptedPaths.add(originalPath);
            if (stagingPath == null) mediaStorage.put(originalPath, uploadTemporary, decoded.mimeType());
            else mediaStorage.copyUpload(stagingPath, originalPath, md5, decoded.mimeType());
            attemptedPaths.add(brandedPath);
            mediaStorage.put(brandedPath, brandedTemporary, "image/jpeg");
            attemptedPaths.add(previewPath);
            mediaStorage.put(previewPath, previewTemporary, "image/jpeg");
            attemptedPaths.add(thumbnailPath);
            mediaStorage.put(thumbnailPath, thumbnailTemporary, "image/jpeg");

            return new StoredImage(
                    originalName,
                    storageName,
                    decoded.mimeType(),
                    file.getSize(),
                    decoded.width(),
                    decoded.height(),
                    originalPath,
                    brandedPath,
                    previewPath,
                    thumbnailPath,
                    checksum
            );
        } catch (RuntimeException | IOException exception) {
            cleanupObjects(attemptedPaths);
            if (exception instanceof ApiException apiException) throw apiException;
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "IMAGE_PROCESS_FAILED",
                    "The image could not be stored or processed");
        } finally {
            cleanup(uploadTemporary, brandedTemporary, previewTemporary, thumbnailTemporary);
        }
    }

    /**
     * 路径Multipart文件记录。
     *
     * @param path 路径
     * @param originalName 原图名称
     * @param size 每页条数
     */
    private record PathMultipartFile(Path path, String originalName, long size) implements MultipartFile {
        /**
         * 获取名称。
         *
         * @return 字符串结果
         */
        public String getName() { return "files"; }
        /**
         * 获取原图Filename。
         *
         * @return 字符串结果
         */
        public String getOriginalFilename() { return originalName; }
        /**
         * 获取内容类型。
         *
         * @return 字符串结果
         */
        public String getContentType() { return "application/octet-stream"; }
        /**
         * 判断是否空。
         *
         * @return 判断结果
         */
        public boolean isEmpty() { return size == 0; }
        /**
         * 获取大小。
         *
         * @return 数值结果
         */
        public long getSize() { return size; }
        /**
         * 获取Bytes。
         *
         * @return byte数组
         */
        public byte[] getBytes() throws IOException { return Files.readAllBytes(path); }
        /**
         * 获取输入流。
         *
         * @return 输入流
         */
        public InputStream getInputStream() throws IOException { return Files.newInputStream(path); }
        /**
         * 转移目标。
         *
         * @param destination 目的地
         */
        public void transferTo(java.io.File destination) throws IOException { Files.copy(path, destination.toPath()); }
    }

    /**
     * 作品集图片存储相关操作。
     *
     * @param image 图片
     */
    public void cleanup(StoredImage image) {
        if (image != null) {
            cleanupObjects(List.of(image.originalPath(), image.brandedPath(), image.previewPath(), image.thumbnailPath()));
        }
    }

    private void cleanupObjects(List<String> paths) {
        for (String path : paths) {
            try {
                mediaStorage.delete(path);
            } catch (IOException | RuntimeException ignored) {
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("Uncommitted image cleanup failed for {}", path);
            }
        }
    }

    /**
     * 回填品牌化图片。
     *
     * @param overwrite 布尔值
     * @return 品牌化回填结果
     */
    public BrandedBackfillResult backfillBrandedImages(boolean overwrite) {
        if (mediaStorage.isCos()) throw new IllegalStateException("Backfill local images before COS migration");
        Path originalsRoot = resolveStoragePath(originalsDirectory);
        if (!Files.exists(originalsRoot)) {
            return new BrandedBackfillResult(0, 0);
        }
        List<Path> sources;
        try (Stream<Path> paths = Files.walk(originalsRoot)) {
            sources = paths.filter(Files::isRegularFile)
                    .filter(this::isSupportedOriginal)
                    .sorted()
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("Original image directory could not be scanned", exception);
        }

        int generated = 0;
        int skipped = 0;
        Path temporaryDirectory = storageRoot.resolve(".tmp").normalize();
        for (Path source : sources) {
            String originalPath = storageRoot.relativize(source).toString().replace('\\', '/');
            Path target = resolveStoragePath(brandedImagePathResolver.relativePath(originalPath));
            if (!overwrite && Files.exists(target)) {
                skipped++;
                continue;
            }

            Path temporary = temporaryDirectory.resolve(UUID.randomUUID() + ".branded-backfill.jpg");
            try {
                Files.createDirectories(temporaryDirectory);
                DecodedImage decoded = decode(source);
                BufferedImage branded = resize(decoded.image(), brandedMaxWidth);
                applyWatermark(branded, BRANDED_WATERMARK_MAX_WIDTH);
                writeJpeg(branded, temporary, 0.90f);
                Files.createDirectories(target.getParent());
                move(temporary, target);
                generated++;
            } catch (RuntimeException | IOException exception) {
                cleanup(temporary);
                throw new IllegalStateException(
                        "Branded image could not be generated for " + originalPath,
                        exception
                );
            }
        }
        return new BrandedBackfillResult(generated, skipped);
    }

    private String copyUpload(MultipartFile file, Path target) throws IOException {
        MessageDigest digest = sha256();
        long copied = 0;
        try (InputStream input = new DigestInputStream(file.getInputStream(), digest);
             OutputStream output = Files.newOutputStream(target)) {
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) {
                copied += read;
                if (copied > MAX_IMAGE_BYTES) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_TOO_LARGE",
                            "Each image must not exceed 50 MB");
                }
                output.write(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private DecodedImage decode(Path source) {
        try (ImageInputStream input = ImageIO.createImageInputStream(source.toFile())) {
            if (input == null) {
                throw invalidFormat();
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw invalidFormat();
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, false, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                String mimeType;
                if (JPEG_FORMATS.contains(format)) {
                    mimeType = "image/jpeg";
                } else if ("png".equals(format)) {
                    mimeType = "image/png";
                } else {
                    throw invalidFormat();
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                validateDimensions(width, height);
                BufferedImage image = reader.read(0);
                if (image == null) {
                    throw invalidFormat();
                }
                BufferedImage normalized = normalizeOrientation(
                        image,
                        readExifOrientation(source, mimeType)
                );
                return new DecodedImage(
                        normalized,
                        mimeType,
                        normalized.getWidth(),
                        normalized.getHeight()
                );
            } finally {
                reader.dispose();
            }
        } catch (ApiException exception) {
            throw exception;
        } catch (IOException exception) {
            throw invalidFormat();
        }
    }

    private int readExifOrientation(Path source, String mimeType) {
        if (!"image/jpeg".equals(mimeType)) {
            return 1;
        }
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(source.toFile());
            ExifIFD0Directory directory = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
            if (directory == null) {
                return 1;
            }
            Integer orientation = directory.getInteger(ExifIFD0Directory.TAG_ORIENTATION);
            return orientation != null && orientation >= 1 && orientation <= 8 ? orientation : 1;
        } catch (ImageProcessingException | IOException exception) {
            return 1;
        }
    }

    private BufferedImage normalizeOrientation(BufferedImage source, int orientation) {
        if (orientation == 1) {
            return toRgb(source);
        }

        int sourceWidth = source.getWidth();
        int sourceHeight = source.getHeight();
        boolean swapsDimensions = orientation >= 5;
        int targetWidth = swapsDimensions ? sourceHeight : sourceWidth;
        int targetHeight = swapsDimensions ? sourceWidth : sourceHeight;
        AffineTransform transform = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, sourceWidth, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, sourceWidth, sourceHeight);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, sourceHeight);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, sourceHeight, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, sourceHeight, sourceWidth);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, sourceWidth);
            default -> new AffineTransform();
        };

        BufferedImage target = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        try {
            graphics.drawImage(source, transform, null);
        } finally {
            graphics.dispose();
        }
        return target;
    }

    private BufferedImage resize(BufferedImage source, int maxSize) {
        int longestEdge = Math.max(source.getWidth(), source.getHeight());
        double scale = Math.min(1d, (double) maxSize / longestEdge);
        int targetWidth = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int targetHeight = Math.max(1, (int) Math.round(source.getHeight() * scale));
        BufferedImage target = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, targetWidth, targetHeight);
            graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
        } finally {
            graphics.dispose();
        }
        return target;
    }

    private BufferedImage toRgb(BufferedImage source) {
        if (source.getType() == BufferedImage.TYPE_INT_RGB) {
            return source;
        }
        BufferedImage rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = rgb.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            graphics.drawImage(source, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        return rgb;
    }

    private void applyWatermark(BufferedImage image, int maxWidth) {
        if (watermarkImage == null) {
            return;
        }
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY);

            int targetWidth = Math.max(1, Math.min(maxWidth, (int) Math.round(image.getWidth() * 0.32d)));
            int targetHeight = Math.max(1, (int) Math.round(
                    (double) watermarkImage.getHeight() * targetWidth / watermarkImage.getWidth()
            ));
            int maxHeight = Math.max(1, (int) Math.round(image.getHeight() * 0.16d));
            if (targetHeight > maxHeight) {
                targetHeight = maxHeight;
                targetWidth = Math.max(1, (int) Math.round(
                        (double) watermarkImage.getWidth() * targetHeight / watermarkImage.getHeight()
                ));
            }

            int margin = Math.max(10, Math.min(image.getWidth(), image.getHeight()) / 36);
            int x = Math.max(0, image.getWidth() - targetWidth - margin);
            int y = Math.max(0, image.getHeight() - targetHeight - margin);
            graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.76f));
            graphics.drawImage(watermarkImage, x, y, targetWidth, targetHeight, null);
        } finally {
            graphics.dispose();
        }
    }

    private BufferedImage loadWatermark(String location) {
        if (location == null || location.isBlank()) {
            return null;
        }
        String normalized = location.trim();
        try (InputStream input = openWatermark(normalized)) {
            if (input == null) {
                throw new IllegalStateException("Watermark resource does not exist: " + normalized);
            }
            BufferedImage image = ImageIO.read(input);
            if (image == null || image.getWidth() < 1 || image.getHeight() < 1) {
                throw new IllegalStateException("Watermark resource is not a valid image: " + normalized);
            }
            if (normalized.equals("classpath:/brand/watermark.png")
                    || normalized.equals("classpath:brand/watermark.png")) {
                // The built-in photo mark uses the same alpha silhouette as the approved wordmark.
                // Tint only the ink so both light/dark versions retain identical handwritten shapes.
                BufferedImage whiteMark = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
                Graphics2D graphics = whiteMark.createGraphics();
                try {
                    graphics.drawImage(image, 0, 0, null);
                    graphics.setComposite(AlphaComposite.SrcIn);
                    graphics.setColor(Color.WHITE);
                    graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
                } finally {
                    graphics.dispose();
                }
                return whiteMark;
            }
            return image;
        } catch (IOException exception) {
            throw new IllegalStateException("Watermark resource could not be loaded: " + normalized, exception);
        }
    }

    private InputStream openWatermark(String location) throws IOException {
        if (location.startsWith("classpath:")) {
            String resourcePath = location.substring("classpath:".length());
            if (!resourcePath.startsWith("/")) {
                resourcePath = "/" + resourcePath;
            }
            return CollectionImageStorageService.class.getResourceAsStream(resourcePath);
        }
        return Files.newInputStream(Path.of(location).toAbsolutePath().normalize());
    }

    private void writeJpeg(BufferedImage image, Path target, float quality) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("JPEG writer is not available");
        }
        ImageWriter writer = writers.next();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(target.toFile())) {
            writer.setOutput(output);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            if (parameters.canWriteCompressed()) {
                parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                parameters.setCompressionQuality(quality);
            }
            writer.write(null, new IIOImage(image, null, null), parameters);
        } finally {
            writer.dispose();
        }
    }

    private void move(Path source, Path target) throws IOException {
        try {
            Files.move(
                    source,
                    target,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
            );
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void validateUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_EMPTY", "Image file is required");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_TOO_LARGE",
                    "Each image must not exceed 50 MB");
        }
    }

    private void validateDimensions(int width, int height) {
        long pixels = (long) width * height;
        if (width < 1 || height < 1
                || width > MAX_IMAGE_DIMENSION
                || height > MAX_IMAGE_DIMENSION
                || pixels > MAX_IMAGE_PIXELS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_DIMENSIONS_INVALID",
                    "Image dimensions exceed the supported limit");
        }
    }

    private String sanitizeOriginalName(String value) {
        String name = "image";
        if (value != null) {
            try {
                name = Path.of(value).getFileName().toString().trim();
            } catch (RuntimeException ignored) {
                name = "image";
            }
        }
        if (name.isBlank()) {
            name = "image";
        }
        return name.length() <= 255 ? name : name.substring(name.length() - 255);
    }

    private Path resolveStoragePath(String relativePath) {
        Path target = storageRoot.resolve(relativePath).normalize();
        if (!target.startsWith(storageRoot)) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "IMAGE_PATH_INVALID",
                    "Image storage path is invalid");
        }
        return target;
    }

    private String validateDirectory(String value) {
        Path path = Path.of(value).normalize();
        if (path.isAbsolute() || path.startsWith("..") || path.toString().isBlank()) {
            throw new IllegalStateException("Image storage directory must be relative to the storage root");
        }
        return path.toString().replace('\\', '/');
    }

    private int requirePositive(int value, String name) {
        if (value < 1) {
            throw new IllegalStateException(name + " must be positive");
        }
        return value;
    }

    private MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private ApiException invalidFormat() {
        return new ApiException(HttpStatus.BAD_REQUEST, "IMAGE_FORMAT_INVALID",
                "Image content must be a valid JPEG or PNG file");
    }

    private void cleanup(Path... paths) {
        for (Path path : paths) {
            if (path == null) {
                continue;
            }
            try {
                Files.deleteIfExists(path);
            } catch (IOException ignored) {
                // Generated files without committed database records are best-effort cleanup only.
            }
        }
    }

    private boolean isSupportedOriginal(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png");
    }

    /**
     * 已解码图片记录。
     *
     * @param image 图片
     * @param mimeType mime类型
     * @param width 整型数值
     * @param height 整型数值
     */
    private record DecodedImage(BufferedImage image, String mimeType, int width, int height) {
    }

    /**
     * 已存储图片记录。
     *
     * @param originalName 原图名称
     * @param storageName 存储名称
     * @param mimeType mime类型
     * @param fileSize 文件大小
     * @param width 整型数值
     * @param height 整型数值
     * @param originalPath 原图路径
     * @param brandedPath 品牌化路径
     * @param previewPath 预览路径
     * @param thumbnailPath 缩略图路径
     * @param checksum 校验和
     */
    public record StoredImage(
            String originalName,
            String storageName,
            String mimeType,
            long fileSize,
            int width,
            int height,
            String originalPath,
            String brandedPath,
            String previewPath,
            String thumbnailPath,
            String checksum
    ) {
    }

    /**
     * 品牌化回填结果记录。
     *
     * @param generated 已生成
     * @param skipped 整型数值
     */
    public record BrandedBackfillResult(int generated, int skipped) {
    }
}
