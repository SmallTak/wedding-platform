package com.wedding.platform.operations.web;

import com.jayway.jsonpath.JsonPath;
import com.wedding.platform.content.collection.persistence.entity.ContentCategory;
import com.wedding.platform.content.collection.persistence.repository.ContentCategoryRepository;
import com.wedding.platform.operations.inquiry.persistence.entity.InquiryActivityType;
import com.wedding.platform.operations.inquiry.persistence.repository.ConsultationLeadRepository;
import com.wedding.platform.operations.site.application.HomepageCache;
import com.wedding.platform.operations.site.persistence.repository.HomepageServiceCatalogRepository;
import com.wedding.platform.operations.site.web.ServiceCatalogDtos.*;
import com.wedding.platform.platform.audit.OperationLogRepository;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemRoleRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ServiceCatalogFlowTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired HomepageServiceCatalogRepository catalogs;
    @Autowired HomepageCache cache;
    @Autowired ContentCategoryRepository categories;
    @Autowired SystemUserRepository users;
    @Autowired SystemRoleRepository roles;
    @Autowired PasswordEncoder passwords;
    @Autowired OperationLogRepository logs;
    @Autowired ConsultationLeadRepository leads;
    private String original;
    private String adminToken;
    private String creatorToken;
    private Long adminId;

    @BeforeEach
    void setup() throws Exception {
        original = catalogs.findById(1L).orElseThrow().getContentJson();
        adminId = account("13800000971", "ADMIN").getId();
        account("13900000971", "CREATOR");
        adminToken = login("13800000971");
        creatorToken = login("13900000971");
        cache.invalidate();
    }

    @AfterEach
    void restore() {
        var catalog = catalogs.findById(1L).orElseThrow();
        catalog.setContentJson(original);
        catalogs.saveAndFlush(catalog);
        cache.invalidate();
    }

    @Test
    void serviceSettingsRequireAdminPermissionAndRejectStaleWrites() throws Exception {
        mvc.perform(get("/api/admin/site/home/services")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/site/home/services").header("Authorization", creatorToken)).andExpect(status().isForbidden());
        var before = settings();
        var payload = mapper.writeValueAsString(new UpdateRequest(before.version(), before.groups()));
        mvc.perform(put("/api/admin/site/home/services").header("Authorization", creatorToken)
                .contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/site/home/services").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isOk());
        mvc.perform(put("/api/admin/site/home/services").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
    }

    @Test
    void publishesCopyOrderVisibilityAndIdBasedCategoriesAndInvalidatesCache() throws Exception {
        var category = new ContentCategory();
        category.setName("Service ID mapping " + UUID.randomUUID()); category.setSortOrder(0); category.setStatus("ACTIVE");
        category.setCreatedBy(adminId); category.setUpdatedBy(adminId); categories.saveAndFlush(category);
        String etag = mvc.perform(get("/api/public/home")).andReturn().getResponse().getHeader("ETag");
        var before = settings();
        var changed = new ArrayList<Group>(before.groups());
        var first = changed.get(0);
        var items = new ArrayList<Item>(first.options());
        var hidden = items.remove(0);
        items.add(new Item(hidden.id(), hidden.label(), hidden.value(), false));
        items.add(0, new Item("custom-service", "定制发布会", InquiryActivityType.OTHER, true));
        changed.set(0, new Group(first.id(), "品牌活动定制", "Brand events", "后台维护的介绍", true, List.of(category.getId()), items));
        Collections.swap(changed, 0, 1);
        var last = changed.get(3);
        changed.set(3, new Group(last.id(), last.label(), last.english(), last.description(), false, last.categoryIds(), last.options()));
        mvc.perform(put("/api/admin/site/home/services").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(new UpdateRequest(before.version(), changed))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/public/home").header("If-None-Match", etag))
                .andExpect(status().isOk()).andExpect(jsonPath("$.serviceGroups.length()").value(3))
                .andExpect(jsonPath("$.serviceGroups[0].id").value("life"))
                .andExpect(jsonPath("$.serviceGroups[1].label").value("品牌活动定制"))
                .andExpect(jsonPath("$.serviceGroups[1].options[0].label").value("定制发布会"))
                .andExpect(jsonPath("$.serviceGroups[1].options[?(@.id == 'OPENING_CEREMONY')]").isEmpty())
                .andExpect(jsonPath("$.serviceGroups[1].categoryIds[0]").value(category.getId()));
        category.setName("Renamed " + UUID.randomUUID()); category = categories.saveAndFlush(category); cache.invalidate();
        mvc.perform(get("/api/public/home")).andExpect(jsonPath("$.serviceGroups[1].categoryIds[0]").value(category.getId()));
        category.setStatus("INACTIVE"); categories.saveAndFlush(category); cache.invalidate();
        mvc.perform(get("/api/public/home")).andExpect(jsonPath("$.serviceGroups[1].categoryIds").isEmpty());
        assertTrue(logs.findAll().stream().anyMatch(log -> "UPDATE_SERVICES".equals(log.getAction()) && adminId.equals(log.getOperatorId())));
        assertFalse(settings().groups().get(3).visible(), "Hidden configuration remains editable");
    }

    @Test
    void invalidOrIncompleteSettingsNeverPartiallyPublishAndAllGroupsCanBeHidden() throws Exception {
        var before = settings();
        var changed = new ArrayList<Group>(before.groups());
        var first = changed.get(0);
        changed.set(0, new Group(first.id(), first.label(), first.english(), first.description(), true, List.of(Long.MAX_VALUE), first.options()));
        mvc.perform(put("/api/admin/site/home/services").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(new UpdateRequest(before.version(), changed))))
                .andExpect(status().isBadRequest());
        changed.set(0, new Group(first.id(), " ", first.english(), first.description(), true, first.categoryIds(), first.options()));
        mvc.perform(put("/api/admin/site/home/services").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(new UpdateRequest(before.version(), changed))))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/site/home/services").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(new UpdateRequest(before.version(), List.of()))))
                .andExpect(status().isBadRequest());
        assertEquals(before.version(), settings().version());
        assertEquals(original, catalogs.findById(1L).orElseThrow().getContentJson());
        var hidden = before.groups().stream().map(g -> new Group(g.id(), g.label(), g.english(), g.description(), false, g.categoryIds(), g.options())).toList();
        mvc.perform(put("/api/admin/site/home/services").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(new UpdateRequest(before.version(), hidden))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/public/home")).andExpect(jsonPath("$.serviceGroups").isEmpty());
        assertEquals(4, settings().groups().size());
    }

    @Test
    @Disabled("预约/咨询/创作者功能已下线，权限已清理")
    void inquiryKeepsSelectedServiceNameWhenCatalogChanges() throws Exception {
        mvc.perform(post("/api/public/inquiries").header("X-Real-IP", "192.0.2.171")
                .contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"服务测试", "contact":"isolated-test-contact", "serviceNeeds":"布置需求",
                 "activityType":"OTHER", "serviceLabel":"定制发布会"}
                """)).andExpect(status().isCreated());
        mvc.perform(get("/api/admin/inquiries").header("Authorization", adminToken).param("keyword", "isolated-test-contact"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].serviceLabel").value("定制发布会"))
                .andExpect(jsonPath("$.content[0].serviceNeeds").value("布置需求"));
        var before = settings();
        var changed = new ArrayList<Group>(before.groups()); var first = changed.get(0);
        changed.set(0, new Group(first.id(), "名称已经更改", first.english(), first.description(), false, first.categoryIds(), first.options()));
        mvc.perform(put("/api/admin/site/home/services").header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(new UpdateRequest(before.version(), changed))))
                .andExpect(status().isOk());
        assertTrue(leads.findAll().stream().anyMatch(lead -> "定制发布会".equals(lead.getServiceLabel())));
    }

    private Settings settings() throws Exception {
        String json = mvc.perform(get("/api/admin/site/home/services").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readValue(json, Settings.class);
    }

    private SystemUser account(String mobile, String role) {
        return users.findByMobileAndDeletedFalse(mobile).orElseGet(() -> {
            var user = new SystemUser(); user.setMobile(mobile); user.setDisplayName("Service test");
            user.setPasswordHash(passwords.encode("Service@Test123")); user.setAccountType(role);
            user.setAccountStatus("ACTIVE"); user.setMustChangePassword(false); user.setProfileCompleted(true); user.setDeleted(false);
            user.setRoles(new HashSet<>(Set.of(roles.findByCodeAndStatus(role, "ACTIVE").orElseThrow())));
            return users.saveAndFlush(user);
        });
    }

    private String login(String mobile) throws Exception {
        String json = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"mobile\":\"" + mobile + "\",\"password\":\"Service@Test123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(json, "$.accessToken");
    }
}
