package com.wedding.platform.operations.web;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.*;

class ServiceCatalogMigrationTests {
    @Test
    void migrationPreservesContentAndResolvesExistingCategoriesOnlyOnce() throws Exception {
        String url = "jdbc:h2:mem:service-catalog-migration;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url, "sa", "").target("16").load().migrate();
        try (var connection = DriverManager.getConnection(url, "sa", ""); var sql = connection.createStatement()) {
            sql.executeUpdate("INSERT INTO sys_user (id, mobile, password_hash, account_type) VALUES (991, '13800000991', 'unused-test-hash', 'ADMIN')");
            sql.executeUpdate("""
                    INSERT INTO content_category (id, name, sort_order, status, created_by, updated_by) VALUES
                    (101, '开业庆典', 0, 'ACTIVE', 991, 991),
                    (102, '人生仪典｜订婚求婚', 0, 'ACTIVE', 991, 991),
                    (103, '新娘主纱', 0, 'ACTIVE', 991, 991),
                    (104, '舞台框架', 0, 'ACTIVE', 991, 991),
                    (105, '不相关分类', 0, 'ACTIVE', 991, 991)
                    """);
            sql.executeUpdate("INSERT INTO consultation_lead (reference_code, name, contact, service_needs) VALUES ('SERVICE_LEGACY', '旧咨询', 'legacy-contact', '原有需求')");
            Flyway.configure().dataSource(url, "sa", "").load().migrate();
            String content;
            try (var row = sql.executeQuery("SELECT content_json, version FROM homepage_service_catalog WHERE id = 1")) {
                assertTrue(row.next()); content = row.getString(1); assertEquals(0, row.getLong(2));
            }
            var groups = new ObjectMapper().readTree(content);
            assertEquals(4, groups.size());
            assertEquals(101, groups.get(0).get("categoryIds").get(0).asLong());
            assertEquals(2, groups.get(1).get("categoryIds").size());
            assertEquals(0, groups.get(2).get("categoryIds").size());
            assertEquals(104, groups.get(3).get("categoryIds").get(0).asLong());
            assertFalse(content.contains("105"));
            try (var row = sql.executeQuery("SELECT service_label, service_needs FROM consultation_lead WHERE reference_code = 'SERVICE_LEGACY'")) {
                assertTrue(row.next()); assertNull(row.getString(1)); assertEquals("原有需求", row.getString(2));
            }
            sql.executeUpdate("UPDATE content_category SET name = '已经改名' WHERE id = 101");
            Flyway.configure().dataSource(url, "sa", "").load().migrate();
            try (var row = sql.executeQuery("SELECT content_json FROM homepage_service_catalog WHERE id = 1")) {
                assertTrue(row.next()); assertEquals(content, row.getString(1));
            }
        }
    }
}
