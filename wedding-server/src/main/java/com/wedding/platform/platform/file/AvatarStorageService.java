package com.wedding.platform.platform.file;

import com.wedding.platform.platform.web.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;

@Service
public class AvatarStorageService {

    private static final long MAX_AVATAR_BYTES = 5L * 1024 * 1024;
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp"
    );

    private final MediaStorage mediaStorage;
    private final String avatarsDirectory;

    public AvatarStorageService(
            MediaStorage mediaStorage,
            @Value("${app.storage.avatars:avatars}") String avatarsDirectory
    ) {
        this.mediaStorage = mediaStorage;
        this.avatarsDirectory = MediaStorage.key(avatarsDirectory);
    }

    public String store(Long userId, MultipartFile file) {
        String contentType = file.getContentType();
        String extension = EXTENSIONS.get(contentType);
        if (file.isEmpty() || extension == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "AVATAR_TYPE_INVALID", "Avatar must be a JPG, PNG, or WebP image");
        }
        if (file.getSize() > MAX_AVATAR_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "AVATAR_TOO_LARGE", "Avatar must not exceed 5 MB");
        }

        String fileName = UUID.randomUUID() + extension;
        String path = avatarsDirectory + "/" + userId + "/" + fileName;
        Path temporary = null;
        try {
            temporary = Files.createTempFile("wedding-avatar-", extension);
            try (var input = file.getInputStream()) {
                Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING);
            }
            mediaStorage.put(path, temporary, contentType);
            return "/api/public/avatars/" + userId + "/" + fileName;
        } catch (IOException | RuntimeException exception) {
            try { mediaStorage.delete(path); } catch (IOException | RuntimeException ignored) { }
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "AVATAR_STORE_FAILED", "Avatar could not be stored");
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
            }
        }
    }

    public String path(Long userId, String fileName) {
        if (userId == null || userId < 1 || !fileName.matches("^[0-9a-fA-F-]{36}\\.(jpg|png|webp)$")) {
            throw new ApiException(HttpStatus.NOT_FOUND, "AVATAR_NOT_FOUND", "Avatar was not found");
        }
        return avatarsDirectory + "/" + userId + "/" + fileName;
    }
}
