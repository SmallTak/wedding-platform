package com.wedding.platform.operations.inquiry;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

import java.sql.DriverManager;

import static org.junit.jupiter.api.Assertions.*;

class InquiryMigrationTests {

    @Test
    void v22PreservesV21LeadsAndLegacyInsertCompatibility() throws Exception {
        String url = "jdbc:h2:mem:inquiry-source-migration;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url, "sa", "").target("21").load().migrate();
        try (var connection = DriverManager.getConnection(url, "sa", "");
             var sql = connection.createStatement()) {
            sql.executeUpdate("INSERT INTO consultation_lead (reference_code,name,contact,service_needs,service_label) "
                    + "VALUES ('BEFORE_V22','Legacy','legacy-contact','Flowers','Existing service')");
            Flyway.configure().dataSource(url, "sa", "").load().migrate();
            try (var row = sql.executeQuery("SELECT * FROM consultation_lead WHERE reference_code='BEFORE_V22'")) {
                assertTrue(row.next());
                assertEquals("Existing service", row.getString("service_label"));
                assertNull(row.getObject("source_collection_id"));
                assertNull(row.getString("source_collection_title"));
                assertNull(row.getString("source_category_name"));
            }
            assertEquals(1, sql.executeUpdate("INSERT INTO consultation_lead (reference_code,name,contact,service_needs) "
                    + "VALUES ('AFTER_V22','Legacy','legacy-contact','Flowers')"));
        }
    }

    @Test
    void v16PreservesLegacyInquiriesAndAllowsLegacyInserts() throws Exception {
        String url = "jdbc:h2:mem:inquiry-migration;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url, "sa", "").target("15").load().migrate();
        try (var connection = DriverManager.getConnection(url, "sa", "");
             var sql = connection.createStatement()) {
            sql.executeUpdate("""
                    INSERT INTO consultation_lead (reference_code, name, contact, wedding_date, service_needs)
                    VALUES ('LEGACY', '历史客户', 'legacy-contact', '2026-10-18', '婚礼摄影')
                    """);
            Flyway.configure().dataSource(url, "sa", "").load().migrate();
            try (var row = sql.executeQuery("SELECT * FROM consultation_lead WHERE reference_code = 'LEGACY'")) {
                assertTrue(row.next());
                assertEquals("2026-10-18", row.getString("wedding_date"));
                assertEquals("婚礼摄影", row.getString("service_needs"));
                assertEquals("NOT_REQUESTED", row.getString("site_visit_status"));
                assertNull(row.getObject("activity_type"));
                assertNull(row.getObject("guest_count"));
                assertNull(row.getObject("site_visit_required"));
            }
            assertEquals(1, sql.executeUpdate("""
                    INSERT INTO consultation_lead (reference_code, name, contact, service_needs)
                    VALUES ('LEGACY_AFTER', '旧客户端', 'old-client', '婚礼摄影')
                    """));
        }
    }
}
