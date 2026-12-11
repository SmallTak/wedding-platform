package com.wedding.platform.shop.web;

import com.wedding.platform.booking.payment.PaymentGateway;
import com.wedding.platform.shop.application.ShopOrderService;
import com.wedding.platform.shop.persistence.ShopOrderRepository;
import com.wedding.platform.shop.persistence.ShopProduct;
import com.wedding.platform.shop.persistence.ShopProductRepository;
import com.wedding.platform.system.account.persistence.entity.CustomerProfile;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.CustomerProfileRepository;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:shop-flow;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "app.wechat.app-id=wx-test", "app.wechat.merchant-id=merchant-test"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ShopFlowTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired SystemUserRepository users;
    @Autowired CustomerProfileRepository profiles;
    @Autowired SystemRoleRepository roles;
    @Autowired ShopProductRepository shopProducts;
    @Autowired PasswordEncoder passwords;
    @Autowired ShopOrderRepository shopOrders;
    @Autowired ShopOrderService shopOrderService;
    @MockitoBean PaymentGateway gateway;
    String adminToken;
    String customerToken;
    long customerId;

    @BeforeEach void login() throws Exception {
        adminToken = account("13800000881", "ADMIN");
        var customer = accountNode("13900000881", "CUSTOMER");
        customerToken = "Bearer " + customer.path("accessToken").asText();
        customerId = customer.path("user").path("id").asLong();
    }

    @Test void redeemIsOfflineOnlyAndPointsStayUntouched() throws Exception {
        var product = createProduct("花卡", 10, 2);
        assertEquals(25, adjust(25, "开业赠送").path("balance").asInt());
        mvc.perform(post("/api/customer/shop/redemptions").header("Authorization", customerToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("productId", product.path("id").asLong()))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REDEEM_OFFLINE"));
        assertEquals(25, points().path("balance").asInt());
        assertEquals(2, findProduct(product.path("id").asLong()).path("stock").asInt());

        mvc.perform(post("/api/admin/customers/" + customerId + "/points").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("delta", -100, "reason", "减过头"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("POINT_BALANCE_INVALID"));
        assertEquals(25, points().path("balance").asInt());

        var ledger = mapper.readTree(mvc.perform(get("/api/customer/points/ledger").header("Authorization", customerToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(1, ledger.size());
        assertEquals("开业赠送", ledger.get(0).path("reason").asText());
        assertEquals(25, ledger.get(0).path("delta").asInt());
        assertEquals(25, ledger.get(0).path("balanceAfter").asInt());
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
                .content(mapper.writeValueAsString(Map.of("name", "下架花卡", "price", 3, "stock", 1, "sortOrder", 1,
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

    @Test void productRequiresMainImageOnSaveAndPublish() throws Exception {
        // 无主图新建被拦
        mvc.perform(post("/api/admin/shop/products").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("name", "无图商品", "price", 10, "stock", 1, "sortOrder", 1, "status", "ACTIVE"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_IMAGE_REQUIRED"));

        // 有主图可建；编辑时删光主图被拦
        var created = createProduct("有图商品", 10, 1);
        long id = created.path("id").asLong();
        var cleared = new LinkedHashMap<String, Object>();
        cleared.put("name", "有图商品");
        cleared.put("price", 10);
        cleared.put("stock", 1);
        cleared.put("sortOrder", 1);
        cleared.put("status", "ACTIVE");
        cleared.put("imagePaths", List.of());
        cleared.put("version", created.path("version").asLong());
        mvc.perform(put("/api/admin/shop/products/" + id).header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(cleared)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_IMAGE_REQUIRED"));

        // 存量无图商品：编辑保存被拦、上架被拦、下架放行
        var legacy = new ShopProduct();
        legacy.setName("存量无图商品");
        legacy.setPrice(new java.math.BigDecimal("10"));
        legacy.setStock(1);
        legacy.setStatus("DISABLED");
        legacy.setSortOrder(1);
        legacy.setCreatedBy(1L);
        legacy.setUpdatedBy(1L);
        legacy = shopProducts.saveAndFlush(legacy);
        var editLegacy = new LinkedHashMap<String, Object>();
        editLegacy.put("name", "存量无图商品");
        editLegacy.put("price", 10);
        editLegacy.put("stock", 1);
        editLegacy.put("sortOrder", 1);
        editLegacy.put("status", "DISABLED");
        editLegacy.put("version", legacy.getVersion());
        mvc.perform(put("/api/admin/shop/products/" + legacy.getId()).header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(editLegacy)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_IMAGE_REQUIRED"));
        mvc.perform(put("/api/admin/shop/products/" + legacy.getId() + "/status").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("status", "ACTIVE", "version", legacy.getVersion()))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_IMAGE_REQUIRED"));
        mvc.perform(put("/api/admin/shop/products/" + legacy.getId() + "/status").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("status", "DISABLED", "version", legacy.getVersion()))))
                .andExpect(status().isOk());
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
        body.put("price", 880);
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
                .content(mapper.writeValueAsString(Map.of("name", "柔雾唇釉", "price", 880, "stock", 4,
                        "sortOrder", 2, "status", "ACTIVE", "version", created.path("version").asLong()))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(2, kept.path("imagePaths").size());
        assertEquals("一抹豆沙", kept.path("subtitle").asText());

        mvc.perform(put("/api/admin/shop/products/" + created.path("id").asLong())
                .header("Authorization", adminToken).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("name", "柔雾唇釉", "price", 880, "stock", 4,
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

    @Test void categoryVariantsStockAndDeductionFlow() throws Exception {
        String buyerToken = "Bearer " + accountNode("13900000883", "CUSTOMER").path("accessToken").asText();
        var category = mapper.readTree(mvc.perform(post("/api/admin/shop/categories").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("name", "底妆", "sortOrder", 1, "status", "ACTIVE"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long categoryId = category.path("id").asLong();
        assertEquals(0, category.path("productCount").asLong());

        var body = new LinkedHashMap<String, Object>();
        body.put("name", "IORE粉底液");
        body.put("categoryId", categoryId);
        body.put("price", 119);
        body.put("stock", 8);
        body.put("sortOrder", 1);
        body.put("status", "ACTIVE");
        body.put("imagePaths", List.of(image("88888888-8888-8888-8888-888888888888")));
        body.put("variants", List.of(
                Map.of("name", "自然色 N21 35g", "price", 119, "stock", 5, "sortOrder", 0, "status", "ACTIVE", "imagePath", "/api/public/media/assets/test/n21.jpg"),
                Map.of("name", "象牙白 N13 35g", "price", 129, "stock", 3, "sortOrder", 1, "status", "ACTIVE")));
        var created = mapper.readTree(mvc.perform(post("/api/admin/shop/products").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long productId = created.path("id").asLong();
        assertEquals("底妆", created.path("categoryName").asText());
        assertEquals(2, created.path("variants").size());
        assertEquals("/api/public/media/assets/test/n21.jpg", created.path("variants").get(0).path("imagePath").asText());
        assertTrue(created.path("variants").get(1).path("imagePath").isNull());
        assertEquals(119, created.path("price").asInt());
        assertEquals(8, created.path("stock").asInt());
        long variantId = created.path("variants").get(1).path("id").asLong();

        var publicList = mapper.readTree(mvc.perform(get("/api/public/shop/products?categoryId=" + categoryId))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertNotNull(findOrNull(publicList, productId));

        // 有规格必须选规格；库存不足拦截
        mvc.perform(post("/api/customer/shop/orders").header("Authorization", buyerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("items", List.of(Map.of("productId", productId, "quantity", 1))))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_VARIANT_REQUIRED"));
        mvc.perform(post("/api/customer/shop/orders").header("Authorization", buyerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("items", List.of(Map.of("productId", productId, "variantId", variantId, "quantity", 4))))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_STOCK_INSUFFICIENT"));

        var order = mapper.readTree(mvc.perform(post("/api/customer/shop/orders").header("Authorization", buyerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("items", List.of(Map.of("productId", productId, "variantId", variantId, "quantity", 2))))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        assertEquals(258, order.path("totalAmount").asInt());
        assertEquals("象牙白 N13 35g", order.path("items").get(0).path("variantName").asText());
        long orderId = order.path("id").asLong();

        mvc.perform(post("/api/admin/shop/orders/" + orderId + "/mark-paid").header("Authorization", adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAID"));
        var afterPaid = findProduct(productId);
        assertEquals(1, afterPaid.path("variants").get(1).path("stock").asInt());
        assertEquals(6, afterPaid.path("stock").asInt());
        // 重复确认收款被拒，库存不重复扣
        mvc.perform(post("/api/admin/shop/orders/" + orderId + "/mark-paid").header("Authorization", adminToken))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ORDER_NOT_PAYABLE"));
        assertEquals(1, findProduct(productId).path("variants").get(1).path("stock").asInt());

        // 下架后小程序看不到、不能下单
        mvc.perform(put("/api/admin/shop/products/" + productId + "/status").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("status", "DISABLED", "version", afterPaid.path("version").asLong()))))
                .andExpect(status().isOk());
        assertNull(findOrNull(mapper.readTree(mvc.perform(get("/api/public/shop/products")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()), productId));
        mvc.perform(post("/api/customer/shop/orders").header("Authorization", buyerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("items", List.of(Map.of("productId", productId, "variantId", variantId, "quantity", 1))))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PRODUCT_UNAVAILABLE"));

        // 删分类：商品自动移到其他分类
        var categories = mapper.readTree(mvc.perform(get("/api/admin/shop/categories").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long categoryVersion = -1;
        for (var node : categories) if (node.path("id").asLong() == categoryId) categoryVersion = node.path("version").asLong();
        mvc.perform(delete("/api/admin/shop/categories/" + categoryId + "?version=" + categoryVersion)
                .header("Authorization", adminToken)).andExpect(status().isNoContent());
        assertNotEquals(categoryId, findProduct(productId).path("categoryId").asLong());
    }

    @Test void verifyCodeGeneratedOnPaidAndRedeemOnlyOnce() throws Exception {
        String buyerToken = "Bearer " + accountNode("13900000884", "CUSTOMER").path("accessToken").asText();
        var body = new LinkedHashMap<String, Object>();
        body.put("name", "核销测试商品");
        body.put("price", 50);
        body.put("stock", 3);
        body.put("sortOrder", 1);
        body.put("status", "ACTIVE");
        body.put("imagePaths", List.of(image("99999999-9999-9999-9999-999999999999")));
        var created = mapper.readTree(mvc.perform(post("/api/admin/shop/products").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(body)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long productId = created.path("id").asLong();

        var order = mapper.readTree(mvc.perform(post("/api/customer/shop/orders").header("Authorization", buyerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("items", List.of(Map.of("productId", productId, "quantity", 1))))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long orderId = order.path("id").asLong();
        // 未支付不生成核销码
        assertTrue(order.path("verifyCode").isNull());

        var paid = mapper.readTree(mvc.perform(post("/api/admin/shop/orders/" + orderId + "/mark-paid").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String code = paid.path("verifyCode").asText();
        assertEquals(8, code.length());

        // 按码查单：大小写不敏感
        mvc.perform(get("/api/admin/shop/orders/verify/" + code.toLowerCase()).header("Authorization", adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(orderId))
                .andExpect(jsonPath("$.status").value("PAID"));
        // 错码 404
        mvc.perform(get("/api/admin/shop/orders/verify/ZZZZZZZZ").header("Authorization", adminToken))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("VERIFY_CODE_NOT_FOUND"));

        // 确认核销：变已核销并记录时间与管理员
        mvc.perform(post("/api/admin/shop/orders/verify").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REDEEMED"))
                .andExpect(jsonPath("$.redeemedAt").isNotEmpty())
                .andExpect(jsonPath("$.redeemedByName").isNotEmpty());
        // 重复核销被拦
        mvc.perform(post("/api/admin/shop/orders/verify").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERIFY_CODE_USED"));

        // 买家侧详情能看到已核销状态
        mvc.perform(get("/api/customer/shop/orders/" + orderId).header("Authorization", buyerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REDEEMED"))
                .andExpect(jsonPath("$.verifyCode").value(code));
    }


    @Test void unpaidOrderAutoCancelsAfterTenMinutesAndCannotBePaid() throws Exception {
        String buyerToken = "Bearer " + accountNode("13900000886", "CUSTOMER").path("accessToken").asText();
        var product = createProduct("超时取消测试商品", 100, 5);
        long productId = product.path("id").asLong();
        var order = mapper.readTree(mvc.perform(post("/api/customer/shop/orders").header("Authorization", buyerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("items", List.of(Map.of("productId", productId, "quantity", 1))))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long orderId = order.path("id").asLong();
        assertEquals("UNPAID", order.path("status").asText());

        // 刚下单不足 10 分钟：定时任务不取消
        shopOrderService.cancelExpiredUnpaidOrders();
        assertEquals("UNPAID", orderDetail(buyerToken, orderId).path("status").asText());

        // 把创建时间拨到 11 分钟前：定时任务置为已取消，库存不动（下单不扣库存）
        var saved = shopOrders.findById(orderId).orElseThrow();
        saved.setCreatedAt(Instant.now().minus(11, ChronoUnit.MINUTES));
        shopOrders.saveAndFlush(saved);
        shopOrderService.cancelExpiredUnpaidOrders();
        assertEquals("CANCELLED", orderDetail(buyerToken, orderId).path("status").asText());
        assertEquals(5, findProduct(productId).path("stock").asInt());

        // 已取消订单再发起支付：明确报已取消
        mvc.perform(post("/api/customer/shop/orders/" + orderId + "/pay").header("Authorization", buyerToken))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ORDER_CANCELLED"));
    }

    @Test void partialAndMultipleRefundsFollowStateMachine() throws Exception {
        String buyerToken = "Bearer " + accountNode("13900000885", "CUSTOMER").path("accessToken").asText();
        var product = createProduct("退款测试商品", 100, 3);
        var order = mapper.readTree(mvc.perform(post("/api/customer/shop/orders").header("Authorization", buyerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("items", List.of(Map.of("productId", product.path("id").asLong(), "quantity", 1))))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long orderId = order.path("id").asLong();
        String orderNo = order.path("orderNo").asText();
        var paid = mapper.readTree(mvc.perform(post("/api/admin/shop/orders/" + orderId + "/mark-paid").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String code = paid.path("verifyCode").asText();
        // 已支付不能手动取消，必须走退款
        mvc.perform(put("/api/admin/shop/orders/" + orderId + "/status").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("status", "CANCELLED"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ORDER_STATUS_INVALID"));
        // 线下收款订单不能走微信退款
        mvc.perform(post("/api/admin/shop/orders/" + orderId + "/refunds").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("amount", 10, "reason", "退货", "idempotencyKey", "refund-manual-1"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ORDER_NOT_REFUNDABLE"));
        // 模拟微信支付到账
        var entity = shopOrders.findById(orderId).orElseThrow();
        entity.setTransactionId("wx-tx-refund-test");
        shopOrders.saveAndFlush(entity);
        when(gateway.ready()).thenReturn(true);
        when(gateway.refund(eq(orderNo), anyString(), anyInt(), eq(10000), anyString()))
                .thenAnswer(invocation -> new PaymentGateway.Refund(orderNo, invocation.getArgument(1),
                        "SUCCESS", invocation.getArgument(2), 10000, "CNY", "merchant-test"));
        // 第一次部分退款 40
        var partial = mapper.readTree(mvc.perform(post("/api/admin/shop/orders/" + orderId + "/refunds").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("amount", 40, "reason", "部分退货", "idempotencyKey", "refund-part-1"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals("PARTIALLY_REFUNDED", partial.path("status").asText());
        assertEquals(40, partial.path("refundedAmount").asInt());
        assertEquals(60, partial.path("refundableAmount").asInt());
        assertEquals(40, partial.path("pointsClawedBack").asInt());
        assertEquals(1, partial.path("refunds").size());
        // 同幂等键重试不重复退
        var retry = mapper.readTree(mvc.perform(post("/api/admin/shop/orders/" + orderId + "/refunds").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("amount", 40, "reason", "部分退货", "idempotencyKey", "refund-part-1"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(40, retry.path("refundedAmount").asInt());
        assertEquals(1, retry.path("refunds").size());
        // 超过剩余可退被拦
        mvc.perform(post("/api/admin/shop/orders/" + orderId + "/refunds").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("amount", 61, "reason", "超退", "idempotencyKey", "refund-part-2"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("REFUND_AMOUNT_EXCEEDS"));
        // 第二次退剩余 60，全额退款终态，核销码失效
        var full = mapper.readTree(mvc.perform(post("/api/admin/shop/orders/" + orderId + "/refunds").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("amount", 60, "reason", "退剩余", "idempotencyKey", "refund-part-3"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals("REFUNDED", full.path("status").asText());
        assertEquals(100, full.path("refundedAmount").asInt());
        assertEquals(0, full.path("refundableAmount").asInt());
        assertEquals(100, full.path("pointsClawedBack").asInt());
        assertEquals(2, full.path("refunds").size());
        mvc.perform(post("/api/admin/shop/orders/verify").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VERIFY_ORDER_NOT_PAID"));
    }

    @Test void fullRefundProcessingBlocksRedeemBeforeCallback() throws Exception {
        String buyerToken = "Bearer " + accountNode("13900000886", "CUSTOMER").path("accessToken").asText();
        var product = createProduct("退款中核销测试商品", 100, 3);
        var order = mapper.readTree(mvc.perform(post("/api/customer/shop/orders").header("Authorization", buyerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("items", List.of(Map.of("productId", product.path("id").asLong(), "quantity", 1))))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long orderId = order.path("id").asLong();
        String orderNo = order.path("orderNo").asText();
        var paid = mapper.readTree(mvc.perform(post("/api/admin/shop/orders/" + orderId + "/mark-paid").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String code = paid.path("verifyCode").asText();
        var entity = shopOrders.findById(orderId).orElseThrow();
        entity.setTransactionId("wx-tx-refund-processing-test");
        shopOrders.saveAndFlush(entity);
        when(gateway.ready()).thenReturn(true);
        // 微信已受理全额退款但回调未到：退款记录停在退款中，订单状态仍是已支付
        when(gateway.refund(eq(orderNo), anyString(), anyInt(), eq(10000), anyString()))
                .thenAnswer(invocation -> new PaymentGateway.Refund(orderNo, invocation.getArgument(1),
                        "PROCESSING", invocation.getArgument(2), 10000, "CNY", "merchant-test"));
        var refunding = mapper.readTree(mvc.perform(post("/api/admin/shop/orders/" + orderId + "/refunds").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("amount", 100, "reason", "全额退货", "idempotencyKey", "refund-processing-1"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals("PAID", refunding.path("status").asText());
        assertEquals(0, refunding.path("refundableAmount").asInt());
        // 核销必须被拦，不能等回调落账才失效
        mvc.perform(post("/api/admin/shop/orders/verify").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERIFY_ORDER_REFUNDED"));
    }

    @Test void birthdayBlessingNeedsTemplateAndWechatIdentity() throws Exception {
        var config = mapper.readTree(mvc.perform(get("/api/admin/customers/birthday-config").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertTrue(config.path("blessing").asText().contains("生日快乐"));

        var profile = profiles.findById(customerId).orElseGet(() -> {
            var created = new CustomerProfile();
            created.setUserId(customerId);
            return created;
        });
        profile.setNickname("生日客户");
        profile.setBirthDate(java.time.LocalDate.now());
        profiles.saveAndFlush(profile);

        // 未配模板：明确提示，不报错崩溃
        mvc.perform(post("/api/admin/customers/" + customerId + "/birthday-blessing").header("Authorization", adminToken))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BIRTHDAY_TEMPLATE_NOT_CONFIGURED"));

        // 配了模板但客户没有微信身份：明确提示
        mvc.perform(put("/api/admin/customers/birthday-config").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("templateId", "test-birthday-template", "blessing", "生日快乐！"))))
                .andExpect(status().isOk());
        // 不在这里调用领取接口。生日积分会记到本类共用的客户上，后面的积分断言会变成 45。
        mvc.perform(post("/api/admin/customers/" + customerId + "/birthday-blessing").header("Authorization", adminToken))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BIRTHDAY_NO_WECHAT"));

        // 不是今天生日：拦截
        var shifted = profiles.findById(customerId).orElseThrow();
        shifted.setBirthDate(java.time.LocalDate.now().plusDays(1));
        profiles.saveAndFlush(shifted);
        mvc.perform(post("/api/admin/customers/" + customerId + "/birthday-blessing").header("Authorization", adminToken))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BIRTHDAY_NOT_TODAY"));

        // 小程序可读到模板 ID 用于授权
        var pub = mapper.readTree(mvc.perform(get("/api/public/shop/birthday-template"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals("test-birthday-template", pub.path("templateId").asText());

        // 赠送的东西可单独配置；请求里不带积分时，不改原来的生日积分
        var beforeGift = mapper.readTree(mvc.perform(get("/api/admin/customers/birthday-config").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        int birthdayPoints = beforeGift.path("points").asInt();
        var withGift = new LinkedHashMap<String, Object>();
        withGift.put("templateId", "test-birthday-template");
        withGift.put("blessing", "生日快乐！");
        withGift.put("gift", "一支柔雾唇釉");
        mvc.perform(put("/api/admin/customers/birthday-config").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(withGift)))
                .andExpect(status().isOk());
        var gifted = mapper.readTree(mvc.perform(get("/api/admin/customers/birthday-config").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals("一支柔雾唇釉", gifted.path("gift").asText());
        assertEquals(birthdayPoints, gifted.path("points").asInt());

        // 清理配置，避免影响其他用例
        var clear = new LinkedHashMap<String, Object>();
        clear.put("templateId", null);
        clear.put("blessing", null);
        clear.put("gift", null);
        clear.put("points", birthdayPoints);
        mvc.perform(put("/api/admin/customers/birthday-config").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(clear)))
                .andExpect(status().isOk());
    }

    @Test void adminListsSupportPagingAndKeyword() throws Exception {
        var paged = mapper.readTree(mvc.perform(get("/api/admin/shop/orders?page=0&size=1").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertTrue(paged.has("content") && paged.has("totalElements") && paged.has("totalPages"));
        assertTrue(paged.path("content").size() <= 1);
        assertEquals(1, paged.path("size").asInt());

        var noMatch = mapper.readTree(mvc.perform(get("/api/admin/shop/orders?page=0&size=10&keyword=不存在的关键词xyz").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(0, noMatch.path("totalElements").asLong());

        var products = mapper.readTree(mvc.perform(get("/api/admin/shop/products?page=0&size=2").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertTrue(products.path("content").size() <= 2);

        var customers = mapper.readTree(mvc.perform(get("/api/admin/customers?page=0&size=2").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertTrue(customers.has("totalElements"));

        // 不传 page 时保持全量数组，兼容旧调用
        var legacy = mapper.readTree(mvc.perform(get("/api/admin/shop/orders").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertTrue(legacy.isArray());
    }

    private String image(String id) {
        return "/api/public/media/assets/2026/12/" + id + ".jpg";
    }

    private JsonNode createProduct(String name, int price, int stock) throws Exception {
        return mapper.readTree(mvc.perform(post("/api/admin/shop/products").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("name", name, "price", price, "stock", stock, "sortOrder", 1, "status", "ACTIVE",
                        "imagePaths", List.of(image("99999999-9999-9999-9999-999999999999"))))))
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

    private JsonNode orderDetail(String token, long orderId) throws Exception {
        return mapper.readTree(mvc.perform(get("/api/customer/shop/orders/" + orderId).header("Authorization", token))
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
