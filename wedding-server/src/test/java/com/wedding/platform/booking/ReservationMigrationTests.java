package com.wedding.platform.booking;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.*;
class ReservationMigrationTests {
    @Test @Disabled("预约/咨询/创作者功能已下线，权限已清理") void upgradePreservesExistingAccountsAndKeepsCollectionDisabledByDefault() throws Exception {
        String url="jdbc:h2:mem:reservation-upgrade;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url,"sa","").target("17").load().migrate();
        try(var connection=DriverManager.getConnection(url,"sa","");var sql=connection.createStatement()) {
            sql.executeUpdate("INSERT INTO sys_user(id,mobile,password_hash,display_name,account_type) VALUES (901,'13800000901','old-hash','原有客户','CUSTOMER')");
            Flyway.configure().dataSource(url,"sa","").load().migrate();
            try(var r=sql.executeQuery("SELECT mobile,password_hash,display_name FROM sys_user WHERE id=901")) {
                assertTrue(r.next());assertEquals("13800000901",r.getString(1));assertEquals("old-hash",r.getString(2));assertEquals("原有客户",r.getString(3));
            }
            sql.executeUpdate("INSERT INTO sys_user(id,mobile,password_hash,account_type) VALUES (902,NULL,'wechat-only','CUSTOMER'),(903,NULL,'wechat-only','CUSTOMER')");
            try(var r=sql.executeQuery("SELECT enabled,amount_fen,terms FROM reservation_settings WHERE id=1")) {
                assertTrue(r.next());assertFalse(r.getBoolean(1));assertEquals(0,r.getInt(2));assertEquals("",r.getString(3));
            }
            try(var r=sql.executeQuery("SELECT r.code FROM system_role r JOIN system_role_permission rp ON rp.role_id=r.id JOIN system_permission p ON p.id=rp.permission_id WHERE p.resource='/operations/reservations'")) {
                assertTrue(r.next());assertEquals("ADMIN",r.getString(1));assertFalse(r.next());
            }
        }
    }
}
