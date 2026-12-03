package com.wedding.platform.shop.web;

import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemRoleRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:shop-flow;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ShopFlowTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired SystemUserRepository users;
    @Autowired SystemRoleRepository roles;
    @Autowired PasswordEncoder passwords;
    String adminToken;
    String customerToken;
    long customerId;

    @BeforeEach void login() throws Exception {
        adminToken = account("13800000881", "ADMIN");
        var customer = accountNode("13900000881", "CUSTOMER");
        customerToken = "Bearer " + customer.path("accessToken").asText();
        customerId = customer.path("user").path("id").asLong();
    }

    @Test void redeemConsumesPointsAndStockUntilPickupOrCancel() throws Exception {
        var product = createProduct("花卡", 10, 2);
        assertEquals(25, adjust(25, "开业赠送").path("balance").asInt());
        var first = redeem(product.path("id").asLong());
        var second = redeem(product.path("id").asLong());
        assertTrue(first.path("orderNo").asText().startsWith("ZX"));
        assertEquals(8, first.path("pickupCode").asText().length());
        assertEquals("PENDING_PICKUP", first.path("status").asText());
        assertEquals(5, points().path("balance").asInt());
        mvc.perform(post("/api/customer/shop/redemptions").header("Authorization", customerToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("productId", product.path("id").asLong()))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OUT_OF_STOCK"));
        assertEquals(5, points().path("balance").asInt());

        var cancelled = mvc.perform(post("/api/customer/shop/redemptions/" + first.path("id").asLong() + "/cancel")
                .header("Authorization", customerToken)).andExpect(status().isOk()).andReturn();
        assertEquals("CANCELLED", mapper.readTree(cancelled.getResponse().getContentAsString()).path("status").asText());
        assertEquals(15, points().path("balance").asInt());
        assertEquals(1, findProduct(product.path("id").asLong()).path("stock").asInt());

        mvc.perform(post("/api/admin/shop/redemptions/" + second.path("id").asLong() + "/redeem").header("Authorization", adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REDEEMED"));
        mvc.perform(post("/api/admin/shop/redemptions/" + second.path("id").asLong() + "/cancel").header("Authorization", adminToken))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REDEMPTION_CLOSED"));
        assertEquals(15, points().path("balance").asInt());

        mvc.perform(post("/api/admin/customers/" + customerId + "/points").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("delta", -100, "reason", "减过头"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("POINT_BALANCE_INVALID"));
        assertEquals(15, points().path("balance").asInt());

        var ledger = mapper.readTree(mvc.perform(get("/api/customer/points/ledger").header("Authorization", customerToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(4, ledger.size());
        assertEquals(10, ledger.get(0).path("delta").asInt());
        assertEquals(15, ledger.get(0).path("balanceAfter").asInt());
        assertEquals("取消兑换 花卡", ledger.get(0).path("reason").asText());
        assertFalse(ledger.get(0).has("operatorId"));
        assertEquals(-10, ledger.get(1).path("delta").asInt());
        assertEquals(5, ledger.get(1).path("balanceAfter").asInt());
        assertEquals("兑换 花卡", ledger.get(1).path("reason").asText());
        assertEquals("开业赠送", ledger.get(3).path("reason").asText());
        assertEquals(25, ledger.get(3).path("delta").asInt());
        assertEquals(25, ledger.get(3).path("balanceAfter").asInt());
        mvc.perform(get("/api/customer/points/ledger").header("Authorization", adminToken)).andExpect(status().isForbidden());

        var adminLedger = mapper.readTree(mvc.perform(get("/api/admin/shop/ledger").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode grant = null;
        for (var row : adminLedger) {
            assertFalse(row.has("operatorId"));
            if (row.path("userId").asLong() == customerId && "开业赠送".equals(row.path("reason").asText())) grant = row;
        }
        assertNotNull(grant);
        assertEquals(25, grant.path("delta").asInt());
        assertEquals(25, grant.path("balanceAfter").asInt());
        assertEquals("13900000881", grant.path("mobile").asText());
        assertEquals("CUSTOMER", grant.path("customerName").asText());
        assertTrue(grant.path("avatarPath").isNull());
        mvc.perform(get("/api/admin/shop/ledger").header("Authorization", customerToken)).andExpect(status().isForbidden());
    }

    @Test void disabledProductsStayOutOfThePublicListAndCustomersCannotManageThem() throws Exception {
        var product = createProduct("下架花卡", 3, 1);
        var disabled = mapper.readTree(mvc.perform(put("/api/admin/shop/products/" + product.path("id").asLong())
                .header("Authorization", adminToken).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("name", "下架花卡", "pointsPrice", 3, "stock", 1, "sortOrder", 1,
                        "status", "DISABLED", "version", product.path("version").asLong()))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals("DISABLED", disabled.path("status").asText());
        assertNull(findOrNull(mapper.readTree(mvc.perform(get("/api/public/shop/products")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()), product.path("id").asLong()));
        mvc.perform(post("/api/customer/shop/redemptions").header("Authorization", customerToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("productId", product.path("id").asLong()))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_UNAVAILABLE"));
        mvc.perform(get("/api/admin/shop/products").header("Authorization", customerToken)).andExpect(status().isForbidden());
    }

    @Test void productDetailShowsGalleryAndTextUntilItIsDisabled() throws Exception {
        String cover = image("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        String second = image("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
        var body = new LinkedHashMap<String, Object>();
        body.put("name", "柔雾唇釉");
        body.put("subtitle", "一抹豆沙");
        body.put("summary", "薄涂就有颜色。");
        body.put("description", "适合日常。");
        body.put("specification", "3.5 g");
        body.put("usageNote", "点在唇中。");
        body.put("imagePaths", List.of(cover, second));
        body.put("pointsPrice", 880);
        body.put("stock", 4);
        body.put("sortOrder", 2);
        body.put("status", "ACTIVE");
        var created = mapper.readTree(mvc.perform(post("/api/admin/shop/products").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        assertEquals(cover, created.path("imagePath").asText());
        assertEquals(2, created.path("imagePaths").size());
        assertEquals(second, created.path("imagePaths").get(1).asText());

        var detail = mapper.readTree(mvc.perform(get("/api/public/shop/products/" + created.path("id").asLong()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals("一抹豆沙", detail.path("subtitle").asText());
        assertEquals("薄涂就有颜色。", detail.path("summary").asText());
        assertEquals("适合日常。", detail.path("description").asText());
        assertEquals("3.5 g", detail.path("specification").asText());
        assertEquals("点在唇中。", detail.path("usageNote").asText());

        var kept = mapper.readTree(mvc.perform(put("/api/admin/shop/products/" + created.path("id").asLong())
                .header("Authorization", adminToken).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("name", "柔雾唇釉", "pointsPrice", 880, "stock", 4,
                        "sortOrder", 2, "status", "ACTIVE", "version", created.path("version").asLong()))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(2, kept.path("imagePaths").size());
        assertEquals("一抹豆沙", kept.path("subtitle").asText());

        mvc.perform(put("/api/admin/shop/products/" + created.path("id").asLong())
                .header("Authorization", adminToken).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("name", "柔雾唇釉", "pointsPrice", 880, "stock", 4,
                        "sortOrder", 2, "status", "DISABLED", "version", kept.path("version").asLong()))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/public/shop/products/" + created.path("id").asLong()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"));

        var tooMany = new LinkedHashMap<String, Object>(body);
        tooMany.put("imagePaths", List.of(cover, second, image("cccccccc-cccc-cccc-cccc-cccccccccccc"),
                image("dddddddd-dddd-dddd-dddd-dddddddddddd"), image("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee"),
                image("ffffffff-ffff-ffff-ffff-ffffffffffff"), image("11111111-1111-1111-1111-111111111111"),
                image("22222222-2222-2222-2222-222222222222"), image("33333333-3333-3333-3333-333333333333")));
        mvc.perform(post("/api/admin/shop/products").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(tooMany)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_IMAGE_INVALID"));

        var foreign = new LinkedHashMap<String, Object>(body);
        foreign.put("imagePaths", List.of("https://example.com/a.jpg"));
        mvc.perform(post("/api/admin/shop/products").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(foreign)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_IMAGE_INVALID"));
    }

    private String image(String id) {
        return "/api/public/media/assets/2026/12/" + id + ".jpg";
    }

    private JsonNode createProduct(String name, int price, int stock) throws Exception {
        return mapper.readTree(mvc.perform(post("/api/admin/shop/products").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("name", name, "pointsPrice", price, "stock", stock, "sortOrder", 1, "status", "ACTIVE"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode adjust(int delta, String reason) throws Exception {
        return mapper.readTree(mvc.perform(post("/api/admin/customers/" + customerId + "/points").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("delta", delta, "reason", reason, "voucherPath", "/api/public/media/assets/2026/10/123e4567-e89b-12d3-a456-426614174000.jpg"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode redeem(long productId) throws Exception {
        return mapper.readTree(mvc.perform(post("/api/customer/shop/redemptions").header("Authorization", customerToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("productId", productId))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode points() throws Exception {
        return mapper.readTree(mvc.perform(get("/api/customer/points").header("Authorization", customerToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode findProduct(long id) throws Exception {
        var list = mapper.readTree(mvc.perform(get("/api/admin/shop/products").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        return findOrNull(list, id);
    }

    private JsonNode findOrNull(JsonNode list, long id) {
        for (var node : list) if (node.path("id").asLong() == id) return node;
        return null;
    }

    private String account(String mobile, String role) throws Exception {
        return "Bearer " + accountNode(mobile, role).path("accessToken").asText();
    }

    private JsonNode accountNode(String mobile, String role) throws Exception {
        if (users.findByMobileAndDeletedFalse(mobile).isEmpty()) {
            var user = new SystemUser();
            user.setMobile(mobile);
            user.setPasswordHash(passwords.encode("Shop@Test123"));
            user.setAccountType(role);
            user.setDisplayName(role);
            user.setAccountStatus("ACTIVE");
            user.setMustChangePassword(false);
            user.setProfileCompleted(true);
            user.setRoles(new HashSet<>(Set.of(roles.findByCodeAndStatus(role, "ACTIVE").orElseThrow())));
            users.saveAndFlush(user);
        }
        return mapper.readTree(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("mobile", mobile, "password", "Shop@Test123"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }
}
