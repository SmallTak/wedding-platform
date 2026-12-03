package com.wedding.platform.customer;

import com.wedding.platform.content.collection.persistence.entity.*;
import com.wedding.platform.content.collection.persistence.repository.*;
import com.wedding.platform.content.shared.*;
import com.wedding.platform.customer.favorite.*;
import com.wedding.platform.platform.security.JwtService;
import com.wedding.platform.shop.persistence.PointAccountRepository;
import com.wedding.platform.shop.persistence.PointLedgerRepository;
import com.wedding.platform.system.account.persistence.entity.*;
import com.wedding.platform.system.account.persistence.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class CustomerFeaturesFlowTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired SystemUserRepository users;
    @Autowired SystemRoleRepository roles;
    @Autowired ContentCategoryRepository categories;
    @Autowired WorkCollectionRepository collections;
    @Autowired CustomerFavoriteRepository favorites;
    @Autowired PointLedgerRepository pointLedger;
    @Autowired PointAccountRepository pointAccounts;
    @Autowired JwtService jwt;
    Long customer, other, admin;
    String token, otherToken, adminToken;
    WorkCollection work;
    @BeforeEach void setup() {
        customer = user("CUSTOMER"); other = user("CUSTOMER"); admin = user("ADMIN");
        token = token(customer); otherToken = token(other); adminToken = token(admin);
        var category = new ContentCategory(); category.setName("Favorite " + UUID.randomUUID());
        category.setStatus("ACTIVE"); category.setSortOrder(0); category.setCreatedBy(admin); category.setUpdatedBy(admin); categories.saveAndFlush(category);
        work = new WorkCollection(); work.setTitle("不能向其他账号泄露的作品"); work.setCategoryId(category.getId());
        work.setCreatedBy(admin); work.setUpdatedBy(admin); work.setVisibility(ContentVisibility.PUBLIC);
        work.setPublishStatus(PublishStatus.PUBLISHED); work.setReviewStatus(ReviewStatus.APPROVED);
        work.setSortOrder(0); work.setFeatured(false); work.setPinned(false); collections.saveAndFlush(work);
    }
    @Test void favoritesRequireCustomerIdentityAndNeverAcceptAnotherOwner() throws Exception {
        String path = "/api/customer/favorites/" + work.getId();
        mvc.perform(get("/api/customer/favorites")).andExpect(status().isUnauthorized());
        mvc.perform(put(path).header("Authorization", adminToken)).andExpect(status().isForbidden());
        mvc.perform(put(path+"?userId="+other).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/api/customer/favorites").header("Authorization", otherToken)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(delete(path).header("Authorization", otherToken)).andExpect(status().isOk());
        mvc.perform(get("/api/customer/favorites/ids").header("Authorization", token)).andExpect(jsonPath("$[0]").value(work.getId()));
        var disabled = users.findById(customer).orElseThrow(); disabled.setAccountStatus("DISABLED"); users.saveAndFlush(disabled);
        mvc.perform(get("/api/customer/favorites").header("Authorization", token)).andExpect(status().isUnauthorized());
    }
    @Test void retriesAndRestoringADeletedFavoriteKeepOneRecord() throws Exception {
        String path = "/api/customer/favorites/" + work.getId();
        for (int i=0; i<2; i++) mvc.perform(put(path).header("Authorization", token)).andExpect(jsonPath("$.favorited").value(true));
        var first = favorites.findByUserIdAndCollectionId(customer, work.getId()).orElseThrow();
        Long id = first.getId(); var createdAt = first.getCreatedAt();
        mvc.perform(get("/api/customer/favorites?page=0&size=1").header("Authorization", token))
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].available").value(true));
        for (int i=0; i<2; i++) mvc.perform(delete(path).header("Authorization", token)).andExpect(jsonPath("$.favorited").value(false));
        assertTrue(favorites.findById(id).orElseThrow().isDeleted());
        mvc.perform(put(path).header("Authorization", token)).andExpect(status().isOk());
        var restored = favorites.findByUserIdAndCollectionId(customer, work.getId()).orElseThrow();
        assertEquals(id, restored.getId()); assertEquals(createdAt, restored.getCreatedAt());
        assertEquals(1, favorites.countByUserIdAndDeletedFalse(customer));
        mvc.perform(get("/api/customer/favorites?size=61").header("Authorization", token)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/customer/favorites?page=-1").header("Authorization", token)).andExpect(status().isBadRequest());
    }
    @Test void savedWorkLosingPublicAccessExposesNoMetadataButCanBeRemoved() throws Exception {
        String path = "/api/customer/favorites/" + work.getId();
        mvc.perform(put(path).header("Authorization", token)).andExpect(status().isOk());
        for (String state : List.of("PASSWORD", "OFFLINE", "DELETED")) {
            work.setVisibility(state.equals("PASSWORD") ? ContentVisibility.PASSWORD : ContentVisibility.PUBLIC);
            work.setPublishStatus(state.equals("OFFLINE") ? PublishStatus.OFFLINE : PublishStatus.PUBLISHED);
            work.setDeleted(state.equals("DELETED")); collections.saveAndFlush(work);
            mvc.perform(put(path).header("Authorization", otherToken)).andExpect(status().isNotFound());
            mvc.perform(get("/api/customer/favorites").header("Authorization", token))
                    .andExpect(jsonPath("$.content[0].available").value(false)).andExpect(jsonPath("$.content[0].collection").isEmpty());
        }
        mvc.perform(delete(path).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/api/customer/favorites").header("Authorization", token)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(put("/api/customer/favorites/9223372036854775807").header("Authorization", token)).andExpect(status().isNotFound());
    }
    @Test void firstFavoriteGrantsFivePointsOnlyOnce() throws Exception {
        String path = "/api/customer/favorites/" + work.getId();
        mvc.perform(put(path).header("Authorization", token)).andExpect(status().isOk());
        var entries = pointLedger.findAllByUserIdOrderByCreatedAtDescIdDesc(customer);
        assertEquals(1, entries.size());
        assertEquals(5, entries.get(0).getDelta());
        assertEquals("首次收藏奖励", entries.get(0).getReason());
        assertEquals(5, pointAccounts.findById(customer).orElseThrow().getBalance());

        // 取消后再次收藏、以及收藏第二件作品，都不应重复发奖
        mvc.perform(delete(path).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(put(path).header("Authorization", token)).andExpect(status().isOk());
        var second = new WorkCollection(); second.setTitle("第二件作品"); second.setCategoryId(work.getCategoryId());
        second.setCreatedBy(admin); second.setUpdatedBy(admin); second.setVisibility(ContentVisibility.PUBLIC);
        second.setPublishStatus(PublishStatus.PUBLISHED); second.setReviewStatus(ReviewStatus.APPROVED);
        second.setSortOrder(0); second.setFeatured(false); second.setPinned(false); collections.saveAndFlush(second);
        mvc.perform(put("/api/customer/favorites/" + second.getId()).header("Authorization", token)).andExpect(status().isOk());
        assertEquals(1, pointLedger.findAllByUserIdOrderByCreatedAtDescIdDesc(customer).size());
        assertEquals(5, pointAccounts.findById(customer).orElseThrow().getBalance());
    }
    @Test void favoritesCanBeFilteredByCategory() throws Exception {
        var otherCategory = new ContentCategory(); otherCategory.setName("Other " + UUID.randomUUID());
        otherCategory.setStatus("ACTIVE"); otherCategory.setSortOrder(1); otherCategory.setCreatedBy(admin); otherCategory.setUpdatedBy(admin);
        categories.saveAndFlush(otherCategory);
        var second = new WorkCollection(); second.setTitle("其他分类作品"); second.setCategoryId(otherCategory.getId());
        second.setCreatedBy(admin); second.setUpdatedBy(admin); second.setVisibility(ContentVisibility.PUBLIC);
        second.setPublishStatus(PublishStatus.PUBLISHED); second.setReviewStatus(ReviewStatus.APPROVED);
        second.setSortOrder(0); second.setFeatured(false); second.setPinned(false); collections.saveAndFlush(second);

        mvc.perform(put("/api/customer/favorites/" + work.getId()).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(put("/api/customer/favorites/" + second.getId()).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/api/customer/favorites?categoryId=" + work.getCategoryId()).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].collectionId").value(work.getId()));
        mvc.perform(get("/api/customer/favorites").header("Authorization", token))
                .andExpect(jsonPath("$.totalElements").value(2));
    }
    @Test void profileFieldsPersistAndLegacyNicknameOnlyUpdatePreservesOptionalFields() throws Exception {
        String avatar = "/api/public/avatars/" + customer + "/" + UUID.randomUUID() + ".png";
        String body = mapper.writeValueAsString(Map.of("nickname", "我的昵称", "contactPhone", "13912345678", "city", "西藏拉萨", "avatarPath", avatar, "version", users.findById(customer).orElseThrow().getVersion()));
        mvc.perform(put("/api/account/customer-profile").header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.city").value("西藏拉萨")).andExpect(jsonPath("$.contactPhone").value("13912345678"))
                .andExpect(jsonPath("$.avatarPath").value(avatar)).andExpect(jsonPath("$.mobile").isEmpty());
        mvc.perform(put("/api/account/customer-profile").header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/account/customer-profile").header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"网站修改昵称\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.contactPhone").value("13912345678")).andExpect(jsonPath("$.city").value("西藏拉萨"));
        mvc.perform(get("/api/auth/me").header("Authorization", otherToken)).andExpect(jsonPath("$.contactPhone").isEmpty()).andExpect(jsonPath("$.avatarPath").isEmpty());
        mvc.perform(put("/api/account/customer-profile").header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"清空选填\",\"contactPhone\":\"\",\"city\":\"\",\"avatarPath\":\"\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.contactPhone").isEmpty()).andExpect(jsonPath("$.city").isEmpty()).andExpect(jsonPath("$.avatarPath").isEmpty());
    }
    @Test void profileRejectsForeignAvatarsInvalidPhoneAndNonCustomers() throws Exception {
        for (String body : List.of("{\"nickname\":\" \"}", "{\"nickname\":\"客户\",\"contactPhone\":\"123\"}",
                mapper.writeValueAsString(Map.of("nickname", "客户", "avatarPath", "/api/public/avatars/"+other+"/"+UUID.randomUUID()+".jpg")),
                "{\"nickname\":\"客户\",\"avatarPath\":\"https://other.example/avatar.jpg\"}")) {
            mvc.perform(put("/api/account/customer-profile").header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        mvc.perform(put("/api/account/customer-profile").header("Authorization", adminToken).contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"客户\"}")).andExpect(status().isForbidden());
    }
    private Long user(String type) {
        var u = new SystemUser(); u.setAccountType(type); u.setAccountStatus("ACTIVE"); u.setDisplayName(type); u.setPasswordHash("test-unusable");
        u.setMustChangePassword(false); u.setProfileCompleted(true); u.getRoles().add(roles.findByCodeAndStatus(type,"ACTIVE").orElseThrow());
        return users.saveAndFlush(u).getId();
    }
    private String token(Long id) { return "Bearer " + jwt.issue(users.findById(id).orElseThrow(), List.of()).value(); }
}
