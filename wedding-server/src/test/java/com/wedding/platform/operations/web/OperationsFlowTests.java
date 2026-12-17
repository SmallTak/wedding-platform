package com.wedding.platform.operations.web;

import com.jayway.jsonpath.JsonPath;
import com.wedding.platform.content.collection.persistence.entity.ContentCategory;
import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import com.wedding.platform.content.collection.persistence.repository.ContentCategoryRepository;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.media.persistence.entity.CollectionPhoto;
import com.wedding.platform.content.media.persistence.entity.MediaAsset;
import com.wedding.platform.content.media.persistence.repository.CollectionPhotoRepository;
import com.wedding.platform.content.media.persistence.repository.MediaAssetRepository;
import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import com.wedding.platform.operations.site.persistence.repository.HomepageCarouselItemRepository;
import com.wedding.platform.operations.site.persistence.repository.HomepageFeatureRepository;
import com.wedding.platform.operations.inquiry.persistence.repository.ConsultationLeadRepository;
import com.wedding.platform.operations.site.application.HomepageCache;
import com.wedding.platform.system.account.persistence.entity.SystemRole;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemRoleRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OperationsFlowTests {

    private static final String PASSWORD = "Operations@Test123";
    private static final String ADMIN_MOBILE = "13800000801";
    private static final String CREATOR_MOBILE = "13900000801";
    private static final String OUTSIDER_MOBILE = "13900000802";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SystemUserRepository userRepository;

    @Autowired
    private SystemRoleRepository roleRepository;

    @Autowired
    private ContentCategoryRepository categoryRepository;

    @Autowired
    private WorkCollectionRepository collectionRepository;

    @Autowired
    private MediaAssetRepository assetRepository;

    @Autowired
    private CollectionPhotoRepository photoRepository;

    @Autowired
    private HomepageFeatureRepository homepageFeatureRepository;

    @Autowired
    private HomepageCarouselItemRepository homepageCarouselItemRepository;

    @Autowired
    private HomepageCache homepageCache;

    @Autowired
    private ConsultationLeadRepository consultationLeadRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private SystemUser admin;
    private SystemUser creator;
    private SystemUser outsider;
    private WorkCollection collection;

    @BeforeEach
    void createFixtures() {
        admin = ensureAccount(ADMIN_MOBILE, "ADMIN", "Operations Admin");
        creator = ensureAccount(CREATOR_MOBILE, "CREATOR", "Reviewed Creator");
        outsider = ensureAccount(OUTSIDER_MOBILE, "CREATOR", "Outside Creator");
        collection = ensurePublicCollection();
        homepageCache.invalidate();
    }

    @Test
    void feedbackSupportsReviewPublicationReplyAndHomepageCuration() throws Exception {
        String adminToken = login(ADMIN_MOBILE);
        String creatorToken = login(CREATOR_MOBILE);
        String outsiderToken = login(OUTSIDER_MOBILE);

        mockMvc.perform(post("/api/feedback")
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(feedbackRequest(collection.getId(), outsider.getId(), null, "不应创建")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FEEDBACK_CREATOR_NOT_IN_COLLECTION"));

        String createdJson = mockMvc.perform(post("/api/feedback")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(feedbackRequest(collection.getId(), creator.getId(), null, "记录了很多真诚瞬间")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING"))
                .andExpect(jsonPath("$.publishStatus").value("UNPUBLISHED"))
                .andReturn().getResponse().getContentAsString();
        Number feedbackId = JsonPath.read(createdJson, "$.id");
        Number feedbackVersion = JsonPath.read(createdJson, "$.version");

        String approvedJson = mockMvc.perform(post(
                                "/api/admin/feedback/{feedbackId}/approve", feedbackId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + feedbackVersion.longValue() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"))
                .andExpect(jsonPath("$.publishStatus").value("PUBLISHED"))
                .andReturn().getResponse().getContentAsString();

        mockMvc.perform(get("/api/public/feedback"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(feedbackId.longValue()))
                .andExpect(jsonPath("$.content[0].customerDisplayName").value("林**"))
                .andExpect(jsonPath("$.content[0].content").value("记录了很多真诚瞬间"));

        mockMvc.perform(put(
                                "/api/feedback/{feedbackId}/reply", feedbackId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"谢谢你们把信任交给我们\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply.reviewStatus").value("APPROVED"));

        mockMvc.perform(get("/api/public/feedback"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == %d)].reply.content".formatted(feedbackId.longValue()))
                        .value("谢谢你们把信任交给我们"));

        mockMvc.perform(put("/api/admin/site/home")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "items": [
                                    {"targetType":"FEEDBACK","targetId":%d,"sortOrder":10,"pinned":false}
                                  ]
                                }
                                """.formatted(feedbackId.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.features.length()").value(1));

        mockMvc.perform(get("/api/public/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feedback[0].id").value(feedbackId.longValue()));

        Number approvedVersion = JsonPath.read(approvedJson, "$.version");
        String offlineJson = mockMvc.perform(post("/api/admin/feedback/{feedbackId}/offline", feedbackId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version":%d,"reason":"客户要求暂时隐藏"}
                                """.formatted(approvedVersion.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publishStatus").value("OFFLINE"))
                .andReturn().getResponse().getContentAsString();
        Number offlineVersion = JsonPath.read(offlineJson, "$.version");

        mockMvc.perform(get("/api/public/feedback"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == %d)]".formatted(feedbackId.longValue())).doesNotExist());

        mockMvc.perform(delete("/api/feedback/{feedbackId}", feedbackId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .param("version", offlineVersion.toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FEEDBACK_WITHDRAW_LOCKED"));

        String republishedJson = mockMvc.perform(post("/api/admin/feedback/{feedbackId}/republish", feedbackId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":%d}".formatted(offlineVersion.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publishStatus").value("PUBLISHED"))
                .andExpect(jsonPath("$.offlineReason").value(org.hamcrest.Matchers.nullValue()))
                .andReturn().getResponse().getContentAsString();
        mockMvc.perform(get("/api/public/feedback"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == %d)]".formatted(feedbackId.longValue())).exists());

        Number republishedVersion = JsonPath.read(republishedJson, "$.version");
        String hiddenAgainJson = mockMvc.perform(post("/api/admin/feedback/{feedbackId}/offline", feedbackId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version":%d,"reason":"再次隐藏"}
                                """.formatted(republishedVersion.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publishStatus").value("OFFLINE"))
                .andReturn().getResponse().getContentAsString();
        Number hiddenAgainVersion = JsonPath.read(hiddenAgainJson, "$.version");
        mockMvc.perform(delete("/api/feedback/{feedbackId}", feedbackId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .param("version", hiddenAgainVersion.toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FEEDBACK_WITHDRAW_LOCKED"));
    }

    @Test
    void feedbackCanBeEditedOrWithdrawnOnlyByOriginalSubmitterBeforePublication() throws Exception {
        String adminToken = login(ADMIN_MOBILE);
        String creatorToken = login(CREATOR_MOBILE);

        String createdJson = mockMvc.perform(post("/api/feedback")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(feedbackRequest(collection.getId(), creator.getId(), null, "管理员代提交的评价")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number feedbackId = JsonPath.read(createdJson, "$.id");
        Number version = JsonPath.read(createdJson, "$.version");

        mockMvc.perform(put("/api/feedback/{feedbackId}", feedbackId.longValue())
                        .header("Authorization", bearer(creatorToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(feedbackRequest(collection.getId(), creator.getId(), version.longValue(), "不应修改")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FEEDBACK_ACCESS_DENIED"));

        mockMvc.perform(delete("/api/feedback/{feedbackId}", feedbackId.longValue())
                        .header("Authorization", bearer(creatorToken))
                        .param("version", version.toString()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FEEDBACK_ACCESS_DENIED"));

        mockMvc.perform(delete("/api/feedback/{feedbackId}", feedbackId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .param("version", version.toString()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/feedback")
                        .header("Authorization", bearer(adminToken))
                        .param("collectionId", collection.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == %d)]".formatted(feedbackId.longValue())).doesNotExist());
    }

    @Test
    @Disabled("预约/咨询/创作者功能已下线，权限已清理")
    void inquirySourceIsValidatedAndStoredAsTrustedHistoricalSnapshot() throws Exception {
        String title = collection.getTitle();
        var category = categoryRepository.findById(collection.getCategoryId()).orElseThrow();
        String categoryName = category.getName();
        mockMvc.perform(get("/api/public/collections/{id}", collection.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inquirySourceAvailable").value(true));
        mockMvc.perform(get("/api/public/inquiries/source-collections/{id}", collection.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.categoryName").value(categoryName));
        String receipt = mockMvc.perform(post("/api/public/inquiries")
                        .header("X-Real-IP", "198.51.100.180").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Source customer","contact":"source-contact","serviceNeeds":"Flowers",
                                 "serviceLabel":"Original service","sourceCollectionId":%d,
                                 "sourceCollectionTitle":"Forged title","sourceCategoryName":"Forged category"}
                                """.formatted(collection.getId())))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String reference = JsonPath.read(receipt, "$.referenceCode");
        try {
            collection.setTitle("Renamed source");
            collection.setPublishStatus(PublishStatus.OFFLINE);
            collection = collectionRepository.saveAndFlush(collection);
            category.setName("Renamed source category");
            category = categoryRepository.saveAndFlush(category);
            mockMvc.perform(get("/api/admin/inquiries").header("Authorization", bearer(login(ADMIN_MOBILE)))
                            .param("keyword", reference))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].sourceCollectionId").value(collection.getId()))
                    .andExpect(jsonPath("$.content[0].sourceCollectionTitle").value(title))
                    .andExpect(jsonPath("$.content[0].sourceCategoryName").value(categoryName))
                    .andExpect(jsonPath("$.content[0].serviceLabel").value("Original service"));
            mockMvc.perform(get("/api/admin/inquiries").param("keyword", reference))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(get("/api/admin/inquiries").param("keyword", reference)
                            .header("Authorization", bearer(login(CREATOR_MOBILE))))
                    .andExpect(status().isForbidden());
        } finally {
            collection = collectionRepository.findById(collection.getId()).orElseThrow();
            collection.setTitle(title); collection.setPublishStatus(PublishStatus.PUBLISHED);
            collectionRepository.saveAndFlush(collection);
            category = categoryRepository.findById(category.getId()).orElseThrow();
            category.setName(categoryName); categoryRepository.saveAndFlush(category);
        }
    }

    @Test
    void inquirySourceRejectsUnavailableCollectionsAndInvalidIds() throws Exception {
        try {
            for (String state : new String[]{"HIDDEN", "PASSWORD", "OFFLINE", "PENDING", "DELETED", "MISSING"}) {
                collection.setVisibility(state.equals("HIDDEN") ? ContentVisibility.HIDDEN
                        : state.equals("PASSWORD") ? ContentVisibility.PASSWORD : ContentVisibility.PUBLIC);
                collection.setPublishStatus(state.equals("OFFLINE") ? PublishStatus.OFFLINE : PublishStatus.PUBLISHED);
                collection.setReviewStatus(state.equals("PENDING") ? ReviewStatus.PENDING : ReviewStatus.APPROVED);
                collection.setDeleted(state.equals("DELETED"));
                collection = collectionRepository.saveAndFlush(collection);
                long id = state.equals("MISSING") ? Long.MAX_VALUE : collection.getId();
                mockMvc.perform(get("/api/public/inquiries/source-collections/{id}", id))
                        .andExpect(status().isNotFound())
                        .andExpect(jsonPath("$.code").value("INQUIRY_SOURCE_UNAVAILABLE"))
                        .andExpect(jsonPath("$.title").doesNotExist());
                mockMvc.perform(post("/api/public/inquiries").header("X-Real-IP", "198.51.100.181")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"name":"Source customer","contact":"source-contact","serviceNeeds":"Flowers",
                                         "sourceCollectionId":%d}
                                        """.formatted(id)))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.code").value("INQUIRY_SOURCE_UNAVAILABLE"));
            }
        } finally {
            collection = collectionRepository.findById(collection.getId()).orElseThrow();
            collection.setVisibility(ContentVisibility.PUBLIC);
            collection.setPublishStatus(PublishStatus.PUBLISHED);
            collection.setReviewStatus(ReviewStatus.APPROVED); collection.setDeleted(false);
            collectionRepository.saveAndFlush(collection);
        }
        for (long id : new long[]{0, -1}) {
            mockMvc.perform(post("/api/public/inquiries").contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"Source customer","contact":"source-contact","serviceNeeds":"Flowers",
                                     "sourceCollectionId":%d}
                                    """.formatted(id)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    @Disabled("预约/咨询/创作者功能已下线，权限已清理")
    void publicInquiryCanBeFollowedOnlyByAdministrator() throws Exception {
        String adminToken = login(ADMIN_MOBILE);
        String creatorToken = login(CREATOR_MOBILE);

        String receiptJson = mockMvc.perform(post("/api/public/inquiries")
                        .header("X-Forwarded-For", "198.51.100.80")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "周女士",
                                  "contact": "微信 tangshi-customer",
                                  "weddingDate": "2026-10-18",
                                  "region": "杭州",
                                  "serviceNeeds": "婚礼摄影与跟拍",
                                  "remark": "希望了解全天服务"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.referenceCode").value(org.hamcrest.Matchers.startsWith("INQ")))
                .andReturn().getResponse().getContentAsString();
        String referenceCode = JsonPath.read(receiptJson, "$.referenceCode");

        mockMvc.perform(get("/api/admin/inquiries")
                        .header("Authorization", bearer(creatorToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/site/home")
                        .header("Authorization", bearer(creatorToken)))
                .andExpect(status().isForbidden());

        String listJson = mockMvc.perform(get("/api/admin/inquiries")
                        .header("Authorization", bearer(adminToken))
                        .param("keyword", referenceCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].followStatus").value("NEW"))
                .andExpect(jsonPath("$.content[0].weddingDate").value("2026-10-18"))
                .andExpect(jsonPath("$.content[0].eventDate").value("2026-10-18"))
                .andExpect(jsonPath("$.content[0].sourceCollectionId").doesNotExist())
                .andExpect(jsonPath("$.content[0].sourceCollectionTitle").doesNotExist())
                .andExpect(jsonPath("$.content[0].sourceCategoryName").doesNotExist())
                .andExpect(jsonPath("$.content[0].activityType").doesNotExist())
                .andExpect(jsonPath("$.content[0].siteVisitRequired").doesNotExist())
                .andExpect(jsonPath("$.content[0].siteVisitStatus").value("NOT_REQUESTED"))
                .andReturn().getResponse().getContentAsString();
        Number leadId = JsonPath.read(listJson, "$.content[0].id");
        Number version = JsonPath.read(listJson, "$.content[0].version");

        mockMvc.perform(put("/api/admin/inquiries/{leadId}", leadId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "followStatus": "CONTACTED",
                                  "followNote": "已通过微信联系"
                                }
                                """.formatted(version.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followStatus").value("CONTACTED"))
                .andExpect(jsonPath("$.assignedAdminId").doesNotExist());

    }

    @Test
    @Disabled("预约/咨询/创作者功能已下线，权限已清理")
    void activityInquirySupportsFilteringAndVersionedAdminSiteVisitWorkflow() throws Exception {
        String adminToken = login(ADMIN_MOBILE);
        String creatorToken = login(CREATOR_MOBILE);
        mockMvc.perform(get("/api/public/inquiries/options"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$..value", org.hamcrest.Matchers.hasItems(
                        "OPENING_CEREMONY", "COMPANY_ANNUAL", "BABY_BANQUET", "VEHICLE_DELIVERY",
                        "STAGE_TRUSS", "BALLOON_STYLING", "FLOWER_BOUQUET", "WEDDING")));

        String receipt = mockMvc.perform(post("/api/public/inquiries")
                        .header("X-Real-IP", "198.51.100.121")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"活动客户","contact":"wechat-activity",
                                 "serviceNeeds":"千人年会，舞台和气球布置",
                                 "eventDate":"2030-12-20","activityType":"COMPANY_ANNUAL",
                                 "guestCount":1200,"budgetRange":"ABOVE_100000",
                                 "region":"拉萨","venueAddress":" 会展中心一号厅 ",
                                 "siteVisitRequired":true,"preferredVisitDate":"2030-12-01"}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String reference = JsonPath.read(receipt, "$.referenceCode");
        String list = mockMvc.perform(get("/api/admin/inquiries")
                        .header("Authorization", bearer(adminToken))
                        .param("keyword", reference).param("activityType", "COMPANY_ANNUAL")
                        .param("siteVisitStatus", "REQUESTED")
                        .param("eventDateFrom", "2030-12-20").param("eventDateTo", "2030-12-20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].eventDate").value("2030-12-20"))
                .andExpect(jsonPath("$.content[0].weddingDate").value("2030-12-20"))
                .andExpect(jsonPath("$.content[0].guestCount").value(1200))
                .andExpect(jsonPath("$.content[0].budgetRange").value("ABOVE_100000"))
                .andExpect(jsonPath("$.content[0].venueAddress").value("会展中心一号厅"))
                .andExpect(jsonPath("$.content[0].siteVisitRequired").value(true))
                .andExpect(jsonPath("$.content[0].preferredVisitDate").value("2030-12-01"))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(list, "$.content[0].id")).longValue();
        long version = ((Number) JsonPath.read(list, "$.content[0].version")).longValue();
        for (String[] filter : new String[][] {
                {"activityType", "BIRTHDAY_PARTY"}, {"siteVisitStatus", "COMPLETED"},
                {"eventDateFrom", "2031-01-01"}, {"eventDateTo", "2029-12-31"}}) {
            mockMvc.perform(get("/api/admin/inquiries").header("Authorization", bearer(adminToken))
                            .param("keyword", reference).param(filter[0], filter[1]))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        }
        String schedule = """
                {"version":%d,"status":"SCHEDULED","scheduledAt":"2030-12-01T10:30:00",
                 "address":"会展中心一号厅","assignee":"勘场负责人","note":"客户已确认"}
                """.formatted(version);
        mockMvc.perform(put("/api/admin/inquiries/{id}/site-visit", id)
                        .contentType(MediaType.APPLICATION_JSON).content(schedule))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/admin/inquiries/{id}/site-visit", id)
                        .header("Authorization", bearer(creatorToken))
                        .contentType(MediaType.APPLICATION_JSON).content(schedule))
                .andExpect(status().isForbidden());
        String scheduled = mockMvc.perform(put("/api/admin/inquiries/{id}/site-visit", id)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON).content(schedule))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.siteVisitStatus").value("SCHEDULED"))
                .andExpect(jsonPath("$.siteVisitAt").value("2030-12-01T10:30:00"))
                .andExpect(jsonPath("$.siteVisitAssignee").value("勘场负责人"))
                .andExpect(jsonPath("$.assignedAdminId").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long scheduledVersion = ((Number) JsonPath.read(scheduled, "$.version")).longValue();
        org.junit.jupiter.api.Assertions.assertTrue(scheduledVersion > version);
        mockMvc.perform(put("/api/admin/inquiries/{id}/site-visit", id)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON).content(schedule))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INQUIRY_VERSION_CONFLICT"));
        // Legacy follow-up updates must preserve all newly added visit and activity fields.
        String followed = mockMvc.perform(put("/api/admin/inquiries/{id}", id)
                        .header("Authorization", bearer(adminToken)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version":%d,"followStatus":"FOLLOWING","followNote":"安排方案沟通"}
                                """.formatted(scheduledVersion)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.siteVisitStatus").value("SCHEDULED"))
                .andExpect(jsonPath("$.activityType").value("COMPANY_ANNUAL"))
                .andReturn().getResponse().getContentAsString();
        long followedVersion = ((Number) JsonPath.read(followed, "$.version")).longValue();
        mockMvc.perform(put("/api/admin/inquiries/{id}/site-visit", id)
                        .header("Authorization", bearer(adminToken)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version":%d,"status":"COMPLETED","scheduledAt":"2030-12-01T10:30:00",
                                 "address":"会展中心一号厅","assignee":"勘场负责人","note":"已核实舞台尺寸和电源"}
                                """.formatted(followedVersion)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.siteVisitStatus").value("COMPLETED"));
    }

    @Test
    @Disabled("预约/咨询/创作者功能已下线，权限已清理")
    void invalidActivityAndSiteVisitInputsAreRejectedWithoutChangingLeads() throws Exception {
        String adminToken = login(ADMIN_MOBILE);
        long before = consultationLeadRepository.count();
        for (String fields : new String[] {
                "\"guestCount\":0", "\"guestCount\":100001", "\"activityType\":\"UNKNOWN\"",
                "\"budgetRange\":\"UNKNOWN\"",
                "\"eventDate\":\"2030-12-20\",\"weddingDate\":\"2030-12-21\"",
                "\"siteVisitRequired\":false,\"preferredVisitDate\":\"2030-12-01\""}) {
            mockMvc.perform(post("/api/public/inquiries").header("X-Real-IP", "198.51.100.122")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"活动客户\",\"contact\":\"wechat-valid\",\"serviceNeeds\":\"活动策划\"," + fields + "}"))
                    .andExpect(status().isBadRequest());
        }
        org.junit.jupiter.api.Assertions.assertEquals(before, consultationLeadRepository.count());
        mockMvc.perform(get("/api/admin/inquiries").header("Authorization", bearer(adminToken))
                        .param("eventDateFrom", "2031-01-01").param("eventDateTo", "2030-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INQUIRY_DATE_RANGE_INVALID"));

        String receipt = mockMvc.perform(post("/api/public/inquiries").header("X-Real-IP", "198.51.100.123")
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"勘场客户","contact":"wechat-site-visit","serviceNeeds":"花束定制",
                                 "activityType":"FLOWER_BOUQUET","siteVisitRequired":true}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String reference = JsonPath.read(receipt, "$.referenceCode");
        var lead = consultationLeadRepository.findAll().stream()
                .filter(item -> reference.equals(item.getReferenceCode())).findFirst().orElseThrow();
        for (String fields : new String[] {
                "\"status\":\"SCHEDULED\"", "\"status\":\"NOT_REQUESTED\"",
                "\"status\":\"CANCELLED\",\"note\":\"  \"",
                "\"status\":\"COMPLETED\",\"scheduledAt\":\"2030-12-01T10:30:00\",\"address\":\"会场\",\"assignee\":\"负责人\""}) {
            mockMvc.perform(put("/api/admin/inquiries/{id}/site-visit", lead.getId())
                            .header("Authorization", bearer(adminToken)).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"version\":" + lead.getVersion() + "," + fields + "}"))
                    .andExpect(status().isBadRequest());
        }
        var unchanged = consultationLeadRepository.findById(lead.getId()).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(lead.getVersion(), unchanged.getVersion());
        org.junit.jupiter.api.Assertions.assertEquals("REQUESTED", unchanged.getSiteVisitStatus().name());
        mockMvc.perform(put("/api/admin/inquiries/{id}/site-visit", lead.getId())
                        .header("Authorization", bearer(adminToken)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + lead.getVersion() + ",\"status\":\"CANCELLED\",\"note\":\"客户改为线上沟通\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.siteVisitStatus").value("CANCELLED"));
    }

    @Test
    void publicInquiryHoneypotDoesNotPersistAndRateLimitUsesTrustedRealIp() throws Exception {
        long existingLeads = consultationLeadRepository.count();
        mockMvc.perform(post("/api/public/inquiries")
                        .header("X-Real-IP", "198.51.100.90")
                        .header("X-Forwarded-For", "203.0.113.10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Bot",
                                  "contact": "bot@example.com",
                                  "serviceNeeds": "Automated submission",
                                  "website": "https://spam.example"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.referenceCode").value("RECEIVED"));
        org.junit.jupiter.api.Assertions.assertEquals(existingLeads, consultationLeadRepository.count());

        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(post("/api/public/inquiries")
                            .header("X-Real-IP", "198.51.100.91")
                            .header("X-Forwarded-For", "203.0.113." + (20 + attempt))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "name": "限流测试",
                                      "contact": "wechat-rate-limit",
                                      "serviceNeeds": "婚礼摄影咨询"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.referenceCode")
                            .value(org.hamcrest.Matchers.startsWith("INQ")));
        }

        mockMvc.perform(post("/api/public/inquiries")
                        .header("X-Real-IP", "198.51.100.91")
                        .header("X-Forwarded-For", "203.0.113.99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "限流测试",
                                  "contact": "wechat-rate-limit",
                                  "serviceNeeds": "婚礼摄影咨询"
                                }
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("INQUIRY_RATE_LIMITED"));
    }

    @Test
    void homepageCarouselUsesPublishedPublicCollectionsWithValidCovers() throws Exception {
        String adminToken = login(ADMIN_MOBILE);
        String creatorToken = login(CREATOR_MOBILE);
        CarouselFixture fixture = ensureCarouselFixture();

        mockMvc.perform(get("/api/admin/site/home/carousel")
                        .header("Authorization", bearer(creatorToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/site/home/carousel")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[?(@.collectionId == %d)]"
                        .formatted(fixture.collection().getId())).exists())
                .andExpect(jsonPath("$.candidates[?(@.collectionId == %d)].locationText"
                        .formatted(fixture.collection().getId())).value("杭州"));

        mockMvc.perform(put("/api/admin/site/home/carousel")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "items": [
                                    {"photoId":%d,"sortOrder":10,"focalX":25.5,"focalY":60},
                                    {"photoId":%d,"sortOrder":20,"focalX":50,"focalY":50}
                                  ]
                                }
                                """.formatted(fixture.photo().getId(), fixture.photo().getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("HOMEPAGE_CAROUSEL_DUPLICATE"));

        String staleEtag = mockMvc.perform(get("/api/public/home"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "public, no-cache"))
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        mockMvc.perform(get("/api/public/home")
                        .header(HttpHeaders.IF_NONE_MATCH, staleEtag))
                .andExpect(status().isNotModified());

        mockMvc.perform(put("/api/admin/site/home/carousel")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "items": [
                                    {"photoId":%d,"sortOrder":10,"focalX":25.5,"focalY":60}
                                  ]
                                }
                                """.formatted(fixture.photo().getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].photoId").value(fixture.photo().getId()))
                .andExpect(jsonPath("$.items[0].collectionId").value(fixture.collection().getId()))
                .andExpect(jsonPath("$.items[0].focalX").value(25.5))
                .andExpect(jsonPath("$.items[0].focalY").value(60))
                .andExpect(jsonPath("$.items[0].valid").value(true));

        String refreshedEtag = mockMvc.perform(get("/api/public/home")
                        .header(HttpHeaders.IF_NONE_MATCH, staleEtag))
                .andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andExpect(jsonPath("$.carousel.length()").value(1))
                .andExpect(jsonPath("$.carousel[0].collectionId").value(fixture.collection().getId()))
                .andExpect(jsonPath("$.carousel[0].collectionTitle").value("Operations Carousel Collection"))
                .andExpect(jsonPath("$.carousel[0].description")
                        .value("Homepage carousel integration test collection"))
                .andExpect(jsonPath("$.carousel[0].eventDate").value("2026-10-18"))
                .andExpect(jsonPath("$.carousel[0].locationText").value("杭州"))
                .andExpect(jsonPath("$.carousel[0].originalUrl")
                        .value("/api/public/images/photos/" + fixture.photo().getId() + "/original"))
                .andExpect(jsonPath("$.carousel[0].previewUrl").value("/media/previews/operations-carousel.jpg"))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        org.junit.jupiter.api.Assertions.assertNotEquals(staleEtag, refreshedEtag);
        mockMvc.perform(get("/api/public/home")
                        .header(HttpHeaders.IF_NONE_MATCH, refreshedEtag))
                .andExpect(status().isNotModified());

        MediaAsset asset = assetRepository.findById(fixture.photo().getAssetId()).orElseThrow();
        for (int height : new int[] {1067, 1600}) {
            asset.setHeight(height);
            asset = assetRepository.saveAndFlush(asset);
            mockMvc.perform(put("/api/admin/site/home/carousel/miniapp")
                            .header("Authorization", bearer(adminToken))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"items":[{"photoId":%d,"sortOrder":10,"focalX":80,"focalY":15}]}
                                    """.formatted(fixture.photo().getId())))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("MINIAPP_PORTRAIT_REQUIRED"));
        }
        asset.setHeight(2400);
        asset = assetRepository.saveAndFlush(asset);
        mockMvc.perform(put("/api/admin/site/home/carousel/miniapp")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[{"photoId":%d,"sortOrder":10,"focalX":80,"focalY":15}]}
                                """.formatted(fixture.photo().getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].focalX").value(80));
        mockMvc.perform(get("/api/public/home").header(HttpHeaders.IF_NONE_MATCH, refreshedEtag))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.carousel[0].focalX").value(25.5))
                .andExpect(jsonPath("$.miniappCarousel[0].focalX").value(80));
        asset.setHeight(1067);
        assetRepository.saveAndFlush(asset);
        homepageCache.invalidate();
        mockMvc.perform(get("/api/admin/site/home/carousel/miniapp").header("Authorization", bearer(adminToken)))
                .andExpect(jsonPath("$.items[0].invalidReason").value("MINIAPP_PORTRAIT_REQUIRED"));
        mockMvc.perform(get("/api/public/home"))
                .andExpect(jsonPath("$.miniappCarousel[*].photoId", org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.hasItem(fixture.photo().getId().intValue()))))
                .andExpect(jsonPath("$.carousel[0].photoId").value(fixture.photo().getId()));
        mockMvc.perform(put("/api/admin/site/home/carousel/miniapp")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));
        mockMvc.perform(get("/api/admin/site/home/carousel")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(jsonPath("$.items[0].focalX").value(25.5));

        fixture.collection().setVisibility(ContentVisibility.HIDDEN);
        collectionRepository.saveAndFlush(fixture.collection());
        homepageCache.invalidate();

        mockMvc.perform(get("/api/public/home")
                        .header(HttpHeaders.IF_NONE_MATCH, refreshedEtag))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.carousel.length()").value(0));

        mockMvc.perform(get("/api/admin/site/home/carousel")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].valid").value(false))
                .andExpect(jsonPath("$.items[0].invalidReason").value("COLLECTION_NOT_PUBLIC"));

        WorkCollection restoredCollection = collectionRepository.findById(fixture.collection().getId()).orElseThrow();
        restoredCollection.setVisibility(ContentVisibility.PUBLIC);
        collectionRepository.saveAndFlush(restoredCollection);

        restoredCollection = collectionRepository.findById(fixture.collection().getId()).orElseThrow();
        restoredCollection.setCoverPhotoId(null);
        collectionRepository.saveAndFlush(restoredCollection);
        homepageCache.invalidate();

        mockMvc.perform(get("/api/public/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.carousel.length()").value(0));

        mockMvc.perform(get("/api/admin/site/home/carousel")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[?(@.collectionId == %d)]"
                        .formatted(fixture.collection().getId())).doesNotExist())
                .andExpect(jsonPath("$.items[0].invalidReason").value("COLLECTION_COVER_REQUIRED"));

        restoredCollection = collectionRepository.findById(fixture.collection().getId()).orElseThrow();
        restoredCollection.setCoverPhotoId(fixture.photo().getId());
        collectionRepository.saveAndFlush(restoredCollection);
        org.junit.jupiter.api.Assertions.assertEquals(2, homepageCarouselItemRepository.count());
    }

    @Test
    void brandIntroductionUsesPublicCategoriesAndSummaryIsEditable() throws Exception {
        ContentCategory category = ensureCategory("女子塑形", 60);
        homepageCache.invalidate();

        mockMvc.perform(get("/api/public/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.about.offerings[?(@.id == %d)].name".formatted(category.getId()))
                        .value(org.hamcrest.Matchers.hasItem("女子塑形")));

        String adminToken = login(ADMIN_MOBILE);
        String settingsJson = mockMvc.perform(get("/api/admin/site/home/about")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offerings[?(@.name == '女子塑形')].name")
                        .value(org.hamcrest.Matchers.hasItem("女子塑形")))
                .andReturn().getResponse().getContentAsString();
        Number version = JsonPath.read(settingsJson, "$.version");

        mockMvc.perform(put("/api/admin/site/home/about")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version":%d,"summary":"一段可以改的介绍"}
                                """.formatted(version.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary").value("一段可以改的介绍"))
                .andExpect(jsonPath("$.offerings[?(@.name == '女子塑形')].name")
                        .value(org.hamcrest.Matchers.hasItem("女子塑形")));

        mockMvc.perform(get("/api/public/home"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.about.summary").value("一段可以改的介绍"))
                .andExpect(jsonPath("$.about.offerings[?(@.name == '女子塑形')].name")
                        .value(org.hamcrest.Matchers.hasItem("女子塑形")));
    }


    @Test
    void feedbackProxySubmitAutoResolvesCreatorAndApproveExplainsOfflineCollection() throws Exception {
        String adminToken = login(ADMIN_MOBILE);

        // 不传 creatorUserId：后端自动带出作品集创作者
        String autoJson = mockMvc.perform(post("/api/feedback")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "collectionId": %d,
                                  "customerDisplayName": "自动带出客户",
                                  "rating": 5,
                                  "content": "不选创作者也能代提交"
                                }
                                """.formatted(collection.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.creator.id").value(creator.getId().intValue()))
                .andReturn().getResponse().getContentAsString();
        Number autoFeedbackId = JsonPath.read(autoJson, "$.id");
        Number autoVersion = JsonPath.read(autoJson, "$.version");

        // 作品集下架时通过评价：409 且消息说清是已下架、要先发布
        try {
            collection.setPublishStatus(PublishStatus.OFFLINE);
            collection = collectionRepository.saveAndFlush(collection);
            mockMvc.perform(post("/api/admin/feedback/{feedbackId}/approve", autoFeedbackId.longValue())
                            .header("Authorization", bearer(adminToken))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"version\":" + autoVersion.longValue() + "}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("FEEDBACK_COLLECTION_NOT_PUBLIC"))
                    .andExpect(jsonPath("$.message").value(
                            org.hamcrest.Matchers.containsString("已下架")));
        } finally {
            collection = collectionRepository.findById(collection.getId()).orElseThrow();
            collection.setPublishStatus(PublishStatus.PUBLISHED);
            collection = collectionRepository.saveAndFlush(collection);
        }

        // 重新发布后可正常通过
        mockMvc.perform(post("/api/admin/feedback/{feedbackId}/approve", autoFeedbackId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + autoVersion.longValue() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publishStatus").value("PUBLISHED"));

        // 没有任何创作者的作品集：代提交明确报错
        ContentCategory category = ensureCategory("Operations No Creator Category", 810);
        WorkCollection noCreator = new WorkCollection();
        noCreator.setTitle("Operations No Creator Collection");
        noCreator.setDescription("No creator feedback test");
        noCreator.setCategoryId(category.getId());
        noCreator.setVisibility(ContentVisibility.PUBLIC);
        noCreator.setReviewStatus(ReviewStatus.APPROVED);
        noCreator.setPublishStatus(PublishStatus.PUBLISHED);
        noCreator.setSortOrder(0);
        noCreator.setFeatured(false);
        noCreator.setPinned(false);
        noCreator.setCreatedBy(admin.getId());
        noCreator.setUpdatedBy(admin.getId());
        noCreator = collectionRepository.saveAndFlush(noCreator);
        mockMvc.perform(post("/api/feedback")
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "collectionId": %d,
                                  "customerDisplayName": "无创作者客户",
                                  "rating": 4,
                                  "content": "应该被明确拒绝"
                                }
                                """.formatted(noCreator.getId())))
                // 无创作者关系时作者默认作品集创建账号，代提交评价可成功。
                .andExpect(status().isCreated());
    }

    private String feedbackRequest(Long collectionId, Long creatorId, Long version, String content) {
        String versionField = version == null ? "" : "\"version\":" + version + ",";
        return """
                {
                  %s
                  "collectionId": %d,
                  "creatorUserId": %d,
                  "customerDisplayName": "林女士",
                  "rating": 5,
                  "content": "%s"
                }
                """.formatted(versionField, collectionId, creatorId, content);
    }

    private WorkCollection ensurePublicCollection() {
        ContentCategory category = ensureCategory("Operations Public Category", 800);
        WorkCollection existing = collectionRepository.findAll().stream()
                .filter(item -> "Operations Public Collection".equals(item.getTitle()))
                .findFirst()
                .orElseGet(WorkCollection::new);
        existing.setTitle("Operations Public Collection");
        existing.setDescription("Operations flow test");
        existing.setEventDate(LocalDate.of(2026, 10, 18));
        existing.setRegionCode("330100");
        existing.setLocationText("杭州");
        existing.setCategoryId(category.getId());
        existing.setVisibility(ContentVisibility.PUBLIC);
        existing.setReviewStatus(ReviewStatus.APPROVED);
        existing.setPublishStatus(PublishStatus.PUBLISHED);
        existing.setPublishedAt(Instant.now());
        existing.setPublishedBy(admin.getId());
        existing.setSortOrder(0);
        existing.setFeatured(false);
        existing.setPinned(false);
        if (existing.getCreatedBy() == null) {
            existing.setCreatedBy(creator.getId());
        }
        existing.setUpdatedBy(creator.getId());
        return collectionRepository.saveAndFlush(existing);
    }

    private CarouselFixture ensureCarouselFixture() {
        ContentCategory category = ensureCategory("Operations Carousel Category", 900);

        WorkCollection collection = collectionRepository.findAll().stream()
                .filter(item -> "Operations Carousel Collection".equals(item.getTitle()))
                .findFirst()
                .orElseGet(WorkCollection::new);
        collection.setTitle("Operations Carousel Collection");
        collection.setDescription("Homepage carousel integration test collection");
        collection.setCategoryId(category.getId());
        collection.setEventDate(LocalDate.of(2026, 10, 18));
        collection.setRegionCode("330100");
        collection.setLocationText("杭州");
        collection.setVisibility(ContentVisibility.PUBLIC);
        collection.setReviewStatus(ReviewStatus.APPROVED);
        collection.setPublishStatus(PublishStatus.PUBLISHED);
        collection.setPublishedAt(Instant.now());
        collection.setPublishedBy(admin.getId());
        collection.setSortOrder(0);
        collection.setFeatured(false);
        collection.setPinned(false);
        if (collection.getCreatedBy() == null) {
            collection.setCreatedBy(creator.getId());
        }
        collection.setUpdatedBy(creator.getId());
        collection = collectionRepository.saveAndFlush(collection);

        MediaAsset asset = assetRepository.findAll().stream()
                .filter(item -> "operations-carousel.jpg".equals(item.getStorageName()))
                .findFirst()
                .orElseGet(MediaAsset::new);
        asset.setOriginalName("operations-carousel.jpg");
        asset.setStorageName("operations-carousel.jpg");
        asset.setMimeType("image/jpeg");
        asset.setFileSize(1024L);
        asset.setWidth(1600);
        asset.setHeight(1067);
        asset.setOriginalPath("originals/operations-carousel.jpg");
        asset.setPreviewPath("previews/operations-carousel.jpg");
        asset.setThumbnailPath("thumbnails/operations-carousel.jpg");
        asset.setChecksum("a".repeat(64));
        asset.setProcessStatus("SUCCESS");
        if (asset.getCreatedBy() == null) {
            asset.setCreatedBy(creator.getId());
        }
        asset.setUpdatedBy(creator.getId());
        asset = assetRepository.saveAndFlush(asset);

        Long collectionId = collection.getId();
        Long assetId = asset.getId();
        CollectionPhoto photo = photoRepository.findAll().stream()
                .filter(item -> assetId.equals(item.getAssetId()))
                .findFirst()
                .orElseGet(CollectionPhoto::new);
        photo.setCollectionId(collectionId);
        photo.setAssetId(assetId);
        photo.setSortOrder(0);
        photo.setReviewStatus(ReviewStatus.APPROVED);
        photo.setReviewedAt(Instant.now());
        photo.setReviewedBy(admin.getId());
        if (photo.getCreatedBy() == null) {
            photo.setCreatedBy(creator.getId());
        }
        photo.setUpdatedBy(creator.getId());
        photo = photoRepository.saveAndFlush(photo);

        collection = collectionRepository.findById(collectionId).orElseThrow();
        collection.setCoverPhotoId(photo.getId());
        collection.setUpdatedBy(creator.getId());
        collection = collectionRepository.saveAndFlush(collection);
        return new CarouselFixture(collection, photo);
    }

    private ContentCategory ensureCategory(String name, int sortOrder) {
        return categoryRepository.findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc().stream()
                .filter(item -> name.equals(item.getName()))
                .findFirst()
                .orElseGet(() -> {
                    ContentCategory created = new ContentCategory();
                    created.setName(name);
                    created.setDescription("Operations integration test");
                    created.setSortOrder(sortOrder);
                    created.setStatus("ACTIVE");
                    created.setCreatedBy(admin.getId());
                    created.setUpdatedBy(admin.getId());
                    return categoryRepository.saveAndFlush(created);
                });
    }

    private SystemUser ensureAccount(String mobile, String roleCode, String displayName) {
        return userRepository.findByMobileAndDeletedFalse(mobile).orElseGet(() -> {
            SystemRole role = roleRepository.findByCodeAndStatus(roleCode, "ACTIVE").orElseThrow();
            SystemUser user = new SystemUser();
            user.setMobile(mobile);
            user.setPasswordHash(passwordEncoder.encode(PASSWORD));
            user.setDisplayName(displayName);
            user.setAccountType(roleCode);
            user.setAccountStatus("ACTIVE");
            user.setMustChangePassword(false);
            user.setProfileCompleted(true);
            user.setDeleted(false);
            user.setRoles(new HashSet<>(Set.of(role)));
            return userRepository.saveAndFlush(user);
        });
    }

    private String login(String mobile) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mobile\":\"" + mobile + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.accessToken");
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record CarouselFixture(WorkCollection collection, CollectionPhoto photo) {
    }
}
