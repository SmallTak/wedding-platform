package com.wedding.platform.platform.file;

import com.qcloud.cos.exception.CosServiceException;
import com.qcloud.cos.model.ObjectMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CosMediaMigrationTests {
    @TempDir Path root;

    @Test
    void migrationSkipsMatchingObjectsButRefusesConflictsAndMissingVerificationObjects() throws Exception {
        Path file = Files.writeString(root.resolve("photo.jpg"), "abc");
        MediaStorage storage = mock(MediaStorage.class);
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(3);
        metadata.setHeader("ETag", "900150983cd24fb0d6963f7d28e17f72");
        when(storage.metadata("originals/photo.jpg")).thenReturn(metadata);
        assertFalse(CosMediaMigrationTool.migrateFile(storage, file, "originals/photo.jpg", false));
        assertFalse(CosMediaMigrationTool.migrateFile(storage, file, "originals/photo.jpg", true));
        metadata.setContentLength(5);
        assertThrows(IllegalStateException.class,
                () -> CosMediaMigrationTool.migrateFile(storage, file, "originals/photo.jpg", false));
        verify(storage, never()).put(anyString(), any(), anyString(), anyString());
        CosServiceException missing = new CosServiceException("not found"); missing.setStatusCode(404);
        when(storage.metadata("originals/photo.jpg")).thenThrow(missing);
        assertThrows(IllegalStateException.class,
                () -> CosMediaMigrationTool.migrateFile(storage, file, "originals/photo.jpg", true));
        verify(storage, never()).put(anyString(), any(), anyString(), anyString());
        assertEquals("abc", Files.readString(file));
    }

    @Test
    void multipartObjectsAreVerifiedByFullObjectCrcRatherThanMultipartEtag() throws Exception {
        byte[] content = "multipart bytes".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Path file = Files.write(root.resolve("photo.jpg"), content);
        MediaStorage storage = mock(MediaStorage.class);
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(content.length);
        metadata.setETag("multipart-etag-2");
        var crc = new com.qcloud.cos.utils.CRC64(); crc.update(content, 0, content.length);
        metadata.setHeader("x-cos-hash-crc64ecma", Long.toUnsignedString(crc.getValue()));
        when(storage.metadata("originals/photo.jpg")).thenReturn(metadata);
        assertFalse(CosMediaMigrationTool.migrateFile(storage, file, "originals/photo.jpg", true));
        metadata.setHeader("x-cos-hash-crc64ecma", "0");
        assertThrows(IllegalStateException.class,
                () -> CosMediaMigrationTool.migrateFile(storage, file, "originals/photo.jpg", true));
        verify(storage, never()).put(anyString(), any(), anyString(), anyString());
    }
}
