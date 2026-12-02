package com.wedding.platform.operations.inquiry;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.*;

class CustomerInquiryMigrationTests {
    @Test void v23PreservesLegacyV22DataAndAllowsOldInsertsWithoutCustomerFields() throws Exception {
        String url="jdbc:h2:mem:inquiry-v23-upgrade;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url,"sa","").target("22").load().migrate();
        try(var c=DriverManager.getConnection(url,"sa","");var sql=c.createStatement()) {
            sql.executeUpdate("INSERT INTO consultation_lead(reference_code,name,contact,service_needs,follow_note,assigned_admin_id,source_collection_id,source_collection_title) VALUES ('LEGACY23','Old customer','old-contact','Flowers','Internal historical note',NULL,12,'Snapshot')");
            Flyway.configure().dataSource(url,"sa","").load().migrate();
            try(var row=sql.executeQuery("SELECT * FROM consultation_lead WHERE reference_code='LEGACY23'")) {
                assertTrue(row.next());assertEquals("Flowers",row.getString("service_needs"));
                assertEquals("Internal historical note",row.getString("follow_note"));assertEquals("Snapshot",row.getString("source_collection_title"));
                assertNull(row.getObject("customer_id"));assertNull(row.getObject("client_request_id"));
                assertNull(row.getObject("next_follow_up_at"));assertNull(row.getObject("customer_message"));
            }
            assertEquals(1,sql.executeUpdate("INSERT INTO consultation_lead(reference_code,name,contact,service_needs) VALUES ('LEGACY24','Old client','old-contact','Flowers')"));
            try(var row=sql.executeQuery("SELECT COUNT(*) FROM inquiry_customer_event")){assertTrue(row.next());assertEquals(0,row.getInt(1));}
            // New uniqueness is scoped to customer; nullable legacy keys continue to coexist.
            sql.executeUpdate("UPDATE consultation_lead SET customer_id=41,client_request_id='same-client-request' WHERE reference_code='LEGACY23'");
            assertThrows(java.sql.SQLException.class,()->sql.executeUpdate("UPDATE consultation_lead SET customer_id=41,client_request_id='same-client-request' WHERE reference_code='LEGACY24'"));
            assertEquals(1,sql.executeUpdate("UPDATE consultation_lead SET customer_id=42,client_request_id='same-client-request' WHERE reference_code='LEGACY24'"));
        }
    }
}
