package com.wedding.platform.operations.web;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.*;

class CarouselMigrationTests {
    @Test
    void copiesActiveSlidesOnceWithOriginalFraming() throws Exception {
        String url = "jdbc:h2:mem:carousel-migration;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url, "sa", "").target("47").load().migrate();
        try (var connection = DriverManager.getConnection(url, "sa", ""); var sql = connection.createStatement()) {
            sql.executeUpdate("""
                    INSERT INTO sys_user (id, mobile, password_hash, account_type)
                    VALUES (991, '13800000991', 'test', 'ADMIN')
                    """);
            sql.executeUpdate("""
                    INSERT INTO content_category (id, name, sort_order, status, created_by, updated_by)
                    VALUES (991, '迁移测试', 0, 'ACTIVE', 991, 991)
                    """);
            sql.executeUpdate("""
                    INSERT INTO work_collection (id, title, category_id, created_by, updated_by)
                    VALUES (991, '轮播', 991, 991, 991)
                    """);
            for (int id : new int[]{991, 992}) {
                sql.executeUpdate("""
                        INSERT INTO media_asset (id, original_name, storage_name, mime_type, file_size,
                            width, height, original_path, preview_path, thumbnail_path, checksum, created_by, updated_by)
                        VALUES (%1$d, 'test', '%1$d.jpg', 'image/jpeg', 100, 640, 480, 'o', 'p', 't', '%1$d', 991, 991)
                        """.formatted(id));
                sql.executeUpdate("""
                        INSERT INTO collection_photo (id, collection_id, asset_id, created_by, updated_by)
                        VALUES (%1$d, 991, %1$d, 991, 991)
                        """.formatted(id));
            }
            sql.executeUpdate("""
                    INSERT INTO homepage_carousel_item
                        (photo_id, sort_order, focal_x, focal_y, status, is_deleted, created_by, updated_by)
                    VALUES (991, 20, 32.5, 70, 'ACTIVE', FALSE, 991, 991),
                           (992, 30, 50, 50, 'INACTIVE', TRUE, 991, 991)
                    """);
            Flyway flyway = Flyway.configure().dataSource(url, "sa", "").target("48").load();
            flyway.migrate();
            flyway.migrate();
            try (var rows = sql.executeQuery("""
                    SELECT channel, photo_id, sort_order, focal_x, focal_y
                    FROM homepage_carousel_item WHERE is_deleted = FALSE ORDER BY channel
                    """)) {
                for (String channel : new String[]{"MINIAPP", "WEB"}) {
                    assertTrue(rows.next());
                    assertEquals(channel, rows.getString(1));
                    assertEquals(991, rows.getLong(2));
                    assertEquals(20, rows.getInt(3));
                    assertEquals(32.5, rows.getDouble(4));
                    assertEquals(70, rows.getInt(5));
                }
                assertFalse(rows.next());
            }
        }
    }
}
