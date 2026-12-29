package com.wedding.platform.content.review.web;

import com.jayway.jsonpath.JsonPath;
import com.wedding.platform.content.collection.persistence.entity.ContentCategory;
import com.wedding.platform.content.collection.persistence.entity.ContentTag;
import com.wedding.platform.content.collection.persistence.repository.ContentCategoryRepository;
import com.wedding.platform.content.collection.persistence.repository.ContentTagRepository;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.media.application.CollectionPhotoService;
import com.wedding.platform.content.media.persistence.entity.CollectionPhoto;
import com.wedding.platform.content.media.persistence.repository.CollectionPhotoRepository;
import com.wedding.platform.content.media.web.PhotoDtos;
import com.wedding.platform.content.review.application.CollectionReviewService;
import com.wedding.platform.content.review.application.ReviewRevisionService;
import com.wedding.platform.content.review.persistence.entity.ReviewItemType;
import com.wedding.platform.content.review.persistence.entity.ReviewTargetType;
import com.wedding.platform.content.review.persistence.repository.ReviewItemRepository;
import com.wedding.platform.content.shared.ContentVisibility;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.shared.ReviewStatus;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.entity.SystemRole;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemRoleRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CollectionReviewFlowTests {

    private static final String PASSWORD = "Review@Test123";
    private static final String ADMIN_MOBILE = "13800000401";
    private static final String OWNER_MOBILE = "13900000401";
    private static final String OUTSIDER_MOBILE = "13900000402";
    private static final String ACCESS_PASSWORD = "Guest@Test123";

    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private CollectionReviewService reviews;
    @Autowired
    private CollectionPhotoService photoService;
    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SystemUserRepository userRepository;

    @Autowired
    private SystemRoleRepository roleRepository;

    @Autowired
    private ContentCategoryRepository categoryRepository;

    @Autowired
    private ContentTagRepository tagRepository;

    @Autowired
    private WorkCollectionRepository collectionRepository;

    @Autowired
    private CollectionPhotoRepository photoRepository;

    @Autowired
    private ReviewRevisionService reviewRevisionService;

    @Autowired
    private ReviewItemRepository reviewItems;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private SystemUser admin;
    private ContentCategory category;
    private ContentTag tag;

    @BeforeEach
    void createFixtures() {
        admin = ensureAccount(ADMIN_MOBILE, "ADMIN", "Review Admin");
        ensureAccount(OWNER_MOBILE, "CREATOR", "Review Owner");
        ensureAccount(OUTSIDER_MOBILE, "CREATOR", "Review Outsider");
        category = ensureCategory();
        tag = ensureTag();
    }

    @Test
    void collectionCanBeSubmittedReviewedPublishedAndTakenOffline() throws Exception {
        String adminToken = login(ADMIN_MOBILE);
        String ownerToken = login(OWNER_MOBILE);
        String outsiderToken = login(OUTSIDER_MOBILE);

        String collectionJson = mockMvc.perform(post("/api/collections")
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Published Review Story",
                                  "description": "A collection moving through the complete review workflow",
                                  "categoryId": %d,
                                  "tagIds": [%d]
                                }
                                """.formatted(category.getId(), tag.getId())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number collectionId = JsonPath.read(collectionJson, "$.id");

        MockMultipartFile coverFile = new MockMultipartFile(
                "files",
                "cover.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                image(900, 600, new Color(90, 62, 44))
        );
        MockMultipartFile secondaryFile = new MockMultipartFile(
                "files",
                "secondary.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                image(600, 900, new Color(52, 74, 92))
        );
        String uploadJson = mockMvc.perform(multipart(
                                "/api/collections/{collectionId}/photos", collectionId.longValue())
                        .file(coverFile)
                        .file(secondaryFile)
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[0].reviewStatus").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        Number uploadVersion = JsonPath.read(uploadJson, "$.collectionVersion");
        Number coverPhotoId = JsonPath.read(uploadJson, "$.photos[0].id");
        Number rejectedPhotoId = JsonPath.read(uploadJson, "$.photos[1].id");

        String coverJson = mockMvc.perform(put("/api/collections/{collectionId}/cover", collectionId.longValue())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "photoId": %d
                                }
                                """.formatted(uploadVersion.longValue(), coverPhotoId.longValue())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number coverVersion = JsonPath.read(coverJson, "$.collectionVersion");

        mockMvc.perform(post("/api/collections/{collectionId}/submit", collectionId.longValue())
                        .header("Authorization", bearer(outsiderToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + coverVersion + "}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COLLECTION_ACCESS_DENIED"));

        String submitJson = mockMvc.perform(post(
                                "/api/collections/{collectionId}/submit", collectionId.longValue())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + coverVersion + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collection.reviewStatus").value("PENDING"))
                .andExpect(jsonPath("$.collection.publishStatus").value("UNPUBLISHED"))
                .andExpect(jsonPath("$.photoBatch.photos[0].reviewStatus").value("PENDING"))
                .andExpect(jsonPath("$.photoBatch.photos[1].reviewStatus").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        List<String> snapshots = JsonPath.read(submitJson,
                "$.reviewHistory.currentItems[?(@.fieldKey == 'COVER')].snapshotJson");
        java.util.Map<String, Object> legacy = JsonPath.read(snapshots.get(0), "$.value");
        org.junit.jupiter.api.Assertions.assertEquals(
                java.util.Set.of("photoId", "assetId", "originalName", "checksum"), legacy.keySet());
        Number submitVersion = JsonPath.read(submitJson, "$.collection.version");
        List<Number> fieldIds = JsonPath.read(
                submitJson,
                "$.reviewHistory.currentItems[?(@.itemType == 'FIELD')].id"
        );

        String approvedFieldsJson = mockMvc.perform(put(
                                "/api/admin/reviews/collections/{collectionId}/fields",
                                collectionId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "reviewItemIds": [%s],
                                  "decision": "APPROVE"
                                }
                                """.formatted(
                                submitVersion.longValue(),
                                fieldIds.stream().map(String::valueOf).collect(Collectors.joining(","))
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collection.reviewStatus").value("PENDING"))
                .andExpect(jsonPath(
                        "$.reviewHistory.currentItems[?(@.itemType == 'FIELD' && @.status == 'APPROVED')]",
                        hasSize(9)
                ))
                .andReturn().getResponse().getContentAsString();
        Number approvedFieldsVersion = JsonPath.read(approvedFieldsJson, "$.collection.version");

        mockMvc.perform(get("/api/admin/reviews/collections")
                        .header("Authorization", bearer(adminToken))
                        .param("reviewStatus", "PENDING")
                        .param("keyword", "Published Review Story"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].coverPhotoId").value(coverPhotoId.longValue()))
                .andExpect(jsonPath("$.content[0].pendingFields").value(0))
                .andExpect(jsonPath("$.content[0].pendingPhotos").value(2));

        String approvedCoverJson = mockMvc.perform(put(
                                "/api/admin/reviews/collections/{collectionId}/photos",
                                collectionId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "photoIds": [%d],
                                  "decision": "APPROVE"
                                }
                                """.formatted(approvedFieldsVersion.longValue(), coverPhotoId.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collection.reviewStatus").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        Number approvedCoverVersion = JsonPath.read(approvedCoverJson, "$.collection.version");

        String rejectedJson = mockMvc.perform(put(
                                "/api/admin/reviews/collections/{collectionId}/photos",
                                collectionId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "photoIds": [%d],
                                  "decision": "REJECT",
                                  "reason": "The framing needs another selection"
                                }
                                """.formatted(approvedCoverVersion.longValue(), rejectedPhotoId.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collection.reviewStatus").value("PARTIALLY_REJECTED"))
                .andExpect(jsonPath("$.photoBatch.photos[1].reviewStatus").value("REJECTED"))
                .andExpect(jsonPath("$.photoBatch.photos[1].rejectionReason")
                        .value("The framing needs another selection"))
                .andReturn().getResponse().getContentAsString();
        Number rejectedVersion = JsonPath.read(rejectedJson, "$.collection.version");

        mockMvc.perform(get("/api/public/collections/{collectionId}", collectionId.longValue()))
                .andExpect(status().isNotFound());

        String deleteJson = mockMvc.perform(delete(
                                "/api/collections/{collectionId}/photos/{photoId}",
                                collectionId.longValue(),
                                rejectedPhotoId.longValue())
                        .header("Authorization", bearer(ownerToken))
                        .param("version", rejectedVersion.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        Number readyVersion = JsonPath.read(deleteJson, "$.collectionVersion");

        mockMvc.perform(get("/api/collections/{collectionId}", collectionId.longValue())
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"))
                .andExpect(jsonPath("$.publishStatus").value("READY"));

        String publishedJson = mockMvc.perform(post(
                                "/api/admin/reviews/collections/{collectionId}/publish",
                                collectionId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "visibility": "PASSWORD",
                                  "accessPassword": "%s",
                                  "featured": true,
                                  "pinned": false,
                                  "sortOrder": 10
                                }
                                """.formatted(readyVersion.longValue(), ACCESS_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collection.publishStatus").value("PUBLISHED"))
                .andExpect(jsonPath("$.collection.visibility").value("PASSWORD"))
                .andReturn().getResponse().getContentAsString();
        Number publishedVersion = JsonPath.read(publishedJson, "$.collection.version");
        String storedPasswordHash = collectionRepository.findByIdAndDeletedFalse(collectionId.longValue())
                .orElseThrow()
                .getAccessPasswordHash();
        org.junit.jupiter.api.Assertions.assertNotEquals(ACCESS_PASSWORD, storedPasswordHash);
        org.junit.jupiter.api.Assertions.assertTrue(passwordEncoder.matches(ACCESS_PASSWORD, storedPasswordHash));

        mockMvc.perform(get("/api/public/collections")
                        .param("keyword", "Published Review Story"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/public/collections/{collectionId}", collectionId.longValue()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CONTENT_ACCESS_REQUIRED"));

        mockMvc.perform(post("/api/public/collections/{collectionId}/access", collectionId.longValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"Wrong@Test123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("CONTENT_ACCESS_INVALID"));

        String accessCookieHeader = mockMvc.perform(post(
                                "/api/public/collections/{collectionId}/access",
                                collectionId.longValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"" + ACCESS_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Lax")))
                .andExpect(header().string(
                        HttpHeaders.SET_COOKIE,
                        containsString("Path=/api/public/collections/" + collectionId.longValue())))
                .andReturn().getResponse().getHeader(HttpHeaders.SET_COOKIE);
        Cookie accessCookie = accessCookie(accessCookieHeader);

        String publicDetailJson = mockMvc.perform(get("/api/public/collections/{collectionId}", collectionId.longValue())
                        .cookie(accessCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inquirySourceAvailable").value(false))
                .andExpect(jsonPath("$.photos.length()").value(1))
                .andExpect(jsonPath("$.photos[0].id").value(coverPhotoId.longValue()))
                .andExpect(jsonPath("$.collection.coverOriginalUrl")
                        .value(org.hamcrest.Matchers.startsWith("/api/public/images/photos/")))
                .andExpect(jsonPath("$.photos[0].originalUrl")
                        .value(org.hamcrest.Matchers.startsWith("/api/public/images/photos/")))
                .andExpect(jsonPath("$.photos[0].previewUrl")
                        .value(org.hamcrest.Matchers.startsWith("/media/previews/")))
                .andExpect(jsonPath("$.photos[0].originalPath").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        String originalUrl = JsonPath.read(publicDetailJson, "$.photos[0].originalUrl");
        String imageETag = mockMvc.perform(get(originalUrl)
                        .header(HttpHeaders.REFERER, "http://localhost/")
                        .cookie(accessCookie))
                .andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        mockMvc.perform(get(originalUrl)
                        .header(HttpHeaders.REFERER, "http://localhost/")
                        .header(HttpHeaders.IF_NONE_MATCH, imageETag)
                        .cookie(accessCookie))
                .andExpect(status().isNotModified());

        mockMvc.perform(delete("/api/collections/{collectionId}", collectionId.longValue())
                        .header("Authorization", bearer(ownerToken))
                        .param("version", publishedVersion.toString()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COLLECTION_PUBLISHED_LOCKED"));

        mockMvc.perform(put("/api/collections/{collectionId}", collectionId.longValue())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "title": "Locked Story",
                                  "description": "Should remain locked",
                                  "categoryId": %d,
                                  "tagIds": [%d]
                                }
                                """.formatted(publishedVersion.longValue(), category.getId(), tag.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COLLECTION_PUBLISHED_LOCKED"));

        String offlineJson = mockMvc.perform(post(
                                "/api/admin/reviews/collections/{collectionId}/offline",
                                collectionId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "reason": "Seasonal homepage refresh"
                                }
                                """.formatted(publishedVersion.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collection.publishStatus").value("OFFLINE"))
                .andReturn().getResponse().getContentAsString();
        Number offlineVersion = JsonPath.read(offlineJson, "$.collection.version");

        mockMvc.perform(get("/api/public/collections/{collectionId}", collectionId.longValue())
                        .cookie(accessCookie))
                .andExpect(status().isNotFound());

        String unchangedOfflineJson = mockMvc.perform(put(
                                "/api/collections/{collectionId}", collectionId.longValue())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "title": "Published Review Story",
                                  "description": "A collection moving through the complete review workflow",
                                  "categoryId": %d,
                                  "tagIds": [%d]
                                }
                                """.formatted(offlineVersion.longValue(), category.getId(), tag.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("APPROVED"))
                .andExpect(jsonPath("$.publishStatus").value("OFFLINE"))
                .andReturn().getResponse().getContentAsString();
        Number unchangedOfflineVersion = JsonPath.read(unchangedOfflineJson, "$.version");
        org.junit.jupiter.api.Assertions.assertEquals(
                offlineVersion.longValue(),
                unchangedOfflineVersion.longValue()
        );

        String republishedJson = mockMvc.perform(post(
                                "/api/admin/reviews/collections/{collectionId}/publish",
                                collectionId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "visibility": "PUBLIC",
                                  "featured": false,
                                  "pinned": false,
                                  "sortOrder": 0
                                }
                                """.formatted(unchangedOfflineVersion.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collection.publishStatus").value("PUBLISHED"))
                .andReturn().getResponse().getContentAsString();
        Number republishedVersion = JsonPath.read(republishedJson, "$.collection.version");

        String secondOfflineJson = mockMvc.perform(post(
                                "/api/admin/reviews/collections/{collectionId}/offline",
                                collectionId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "reason": "Prepare a reviewed content revision"
                                }
                                """.formatted(republishedVersion.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collection.publishStatus").value("OFFLINE"))
                .andReturn().getResponse().getContentAsString();
        Number secondOfflineVersion = JsonPath.read(secondOfflineJson, "$.collection.version");

        String updatedOfflineJson = mockMvc.perform(put(
                                "/api/collections/{collectionId}", collectionId.longValue())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "title": "Offline Editable Story",
                                  "description": "Editing is available again after offline",
                                  "categoryId": %d,
                                  "tagIds": [%d]
                                }
                                """.formatted(secondOfflineVersion.longValue(), category.getId(), tag.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("DRAFT"))
                .andExpect(jsonPath("$.publishStatus").value("OFFLINE"))
                .andReturn().getResponse().getContentAsString();
        Number updatedOfflineVersion = JsonPath.read(updatedOfflineJson, "$.version");

        mockMvc.perform(post("/api/admin/reviews/collections/{collectionId}/publish", collectionId.longValue())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "visibility": "PUBLIC",
                                  "featured": false,
                                  "pinned": false,
                                  "sortOrder": 0
                                }
                                """.formatted(updatedOfflineVersion.longValue())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COLLECTION_NOT_READY"));

        String resubmitJson = mockMvc.perform(post(
                                "/api/collections/{collectionId}/submit", collectionId.longValue())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + updatedOfflineVersion + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewHistory.revisions.length()").value(2))
                .andExpect(jsonPath("$.reviewHistory.revisions[0].revisionNo").value(2))
                .andExpect(jsonPath("$.reviewHistory.revisions[0].items.length()").value(2))
                .andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertNotNull(resubmitJson);
        mockMvc.perform(get("/api/admin/reviews/collections/{id}", collectionId)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewHistory.revisions[0].items[?(@.fieldKey == 'COVER')]").isEmpty());

        mockMvc.perform(get("/api/admin/dashboard/overview")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publishedCollections").isNumber());
    }

    private org.springframework.test.web.servlet.ResultActions cover(
            String token, long id, long version, long photoId, String extra) throws Exception {
        return mockMvc.perform(put("/api/collections/{id}/cover", id)
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\":" + version + ",\"photoId\":" + photoId + extra + "}"));
    }

    @Test
    void compositionPatchPreservesLegacySettingsAndValidatesMembership() throws Exception {
        String owner = login(OWNER_MOBILE);
        var work = createApprovedOfflineCollection(owner, "Composition Patch");
        var other = createApprovedOfflineCollection(owner, "Foreign Hero");
        long id = work.id(), v = work.version(), first = work.firstPhotoId(), second = work.secondPhotoId();
        String settings = ",\"coverFocusX\":0.25,\"coverFocusY\":1,\"heroPhotoId\":" + second;
        cover(login(OUTSIDER_MOBILE), id, v, first, settings).andExpect(status().isForbidden());
        for (String invalid : List.of(",\"coverFocusX\":0", ",\"coverFocusX\":null,\"coverFocusY\":1",
                ",\"coverFocusX\":1.1,\"coverFocusY\":0", ",\"heroPhotoId\":" + other.firstPhotoId())) {
            cover(owner, id, v, first, invalid).andExpect(status().isBadRequest());
        }
        cover(owner, id, v, first, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.collectionVersion").value(v));
        String saved = cover(owner, id, v, first, settings).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long updated = JsonPath.<Number>read(saved, "$.collectionVersion").longValue();
        cover(owner, id, v, first, settings).andExpect(status().isConflict());
        cover(owner, id, updated, first, "").andExpect(status().isOk())
                .andExpect(jsonPath("$.collectionVersion").value(updated));
        mockMvc.perform(get("/api/collections/{id}/photos", id).header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.coverFocusX").value(0.25))
                .andExpect(jsonPath("$.coverFocusY").value(1.0))
                .andExpect(jsonPath("$.heroPhotoId").value(second));
        String reset = cover(owner, id, updated, first,
                ",\"coverFocusX\":null,\"coverFocusY\":null,\"heroPhotoId\":null")
                .andExpect(status().isOk()).andExpect(jsonPath("$.coverFocusX").doesNotExist())
                .andExpect(jsonPath("$.heroPhotoId").doesNotExist()).andReturn().getResponse().getContentAsString();
        String restored = cover(owner, id, JsonPath.<Number>read(reset, "$.collectionVersion").longValue(),
                first, settings).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String swapped = cover(owner, id, JsonPath.<Number>read(restored, "$.collectionVersion").longValue(),
                second, "").andExpect(status().isOk()).andExpect(jsonPath("$.coverFocusX").doesNotExist())
                .andExpect(jsonPath("$.heroPhotoId").value(second)).andReturn().getResponse().getContentAsString();
        String deleted = mockMvc.perform(delete("/api/collections/{id}/photos/{photo}", id, second)
                        .header("Authorization", bearer(owner))
                        .param("version", JsonPath.read(swapped, "$.collectionVersion").toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.heroPhotoId").doesNotExist())
                .andExpect(jsonPath("$.coverPhotoId").doesNotExist()).andReturn().getResponse().getContentAsString();
        mockMvc.perform(post("/api/collections/{id}/submit", id).header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + JsonPath.read(deleted, "$.collectionVersion") + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photoBatch.coverPhotoId").value(first))
                .andExpect(jsonPath("$.photoBatch.coverFocusY").doesNotExist());
    }

    private long version(long id) {
        return collectionRepository.findById(id).orElseThrow().getVersion();
    }

    private org.springframework.test.web.servlet.ResultActions approve(String token, long id) throws Exception {
        return mockMvc.perform(post("/api/admin/reviews/collections/{id}/approve", id)
                .header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\":" + version(id) + "}"));
    }

    private org.springframework.test.web.servlet.ResultActions publish(String token, long id) throws Exception {
        return mockMvc.perform(post("/api/admin/reviews/collections/{id}/publish", id)
                .header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"version":%d,"visibility":"PUBLIC","featured":false,"pinned":false,"sortOrder":0}
                        """.formatted(version(id))));
    }

    @Test
    void draftRemovalCannotApproveUnsubmittedHero() throws Exception {
        String owner = login(OWNER_MOBILE);
        var work = createApprovedOfflineCollection(owner, "Draft removal");
        long id = work.id();
        String batch = mockMvc.perform(multipart("/api/collections/{id}/photos", id)
                        .file(new MockMultipartFile("files", "draft.jpg", MediaType.IMAGE_JPEG_VALUE,
                                image(640, 480, Color.BLUE))).header("Authorization", bearer(owner)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Number draft = JsonPath.read(batch, "$.photos[2].id");
        cover(owner, id, version(id), work.firstPhotoId(), ",\"heroPhotoId\":" + work.secondPhotoId())
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/collections/{id}/photos/{photo}", id, draft)
                        .header("Authorization", bearer(owner)).param("version", String.valueOf(version(id))))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals(ReviewStatus.DRAFT,
                collectionRepository.findById(id).orElseThrow().getReviewStatus());
        assertCollectionPublishRejected(login(ADMIN_MOBILE), id, version(id));
    }

    @Test
    void unsubmittedFocusCannotBeApprovedAndRevertRestoresApproval() throws Exception {
        String owner = login(OWNER_MOBILE);
        var work = createApprovedOfflineCollection(owner, "Focus approval");
        long id = work.id();
        cover(owner, id, version(id), work.firstPhotoId(), ",\"coverFocusX\":0.6,\"coverFocusY\":0.5")
                .andExpect(status().isOk());
        approve(login(ADMIN_MOBILE), id).andExpect(status().isConflict());
        cover(owner, id, version(id), work.firstPhotoId(), ",\"coverFocusX\":null,\"coverFocusY\":null")
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals(ReviewStatus.APPROVED,
                collectionRepository.findById(id).orElseThrow().getReviewStatus());
    }

    @Test
    void replacingMissingCoverDuringApprovalOrPublishRequiresReview() throws Exception {
        String owner = login(OWNER_MOBILE);
        String admin = login(ADMIN_MOBILE);
        var work = createApprovedOfflineCollection(owner, "Replacement approval");
        var entity = collectionRepository.findById(work.id()).orElseThrow();
        entity.setCoverPhotoId(null);
        collectionRepository.saveAndFlush(entity);
        var first = photoRepository.findById(work.firstPhotoId()).orElseThrow();
        first.setSortOrder(100);
        photoRepository.saveAndFlush(first);
        publish(admin, work.id()).andExpect(status().isConflict());
        approve(admin, work.id()).andExpect(status().isConflict());
        mockMvc.perform(post("/api/collections/{id}/submit", work.id()).header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + version(work.id()) + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photoBatch.coverPhotoId").value(work.secondPhotoId()))
                .andExpect(jsonPath("$.reviewHistory.revisions[0].items[0].fieldKey").value("COVER"));
    }

    @Test
    void matchingLegacyDraftRestoresApprovalWithoutRewritingOldDisplay() throws Exception {
        String owner = login(OWNER_MOBILE);
        var work = createApprovedOfflineCollection(owner, "Legacy restoration");
        var old = reviewItems.findCurrentField(ReviewTargetType.COLLECTION, work.id(), ReviewItemType.FIELD,
                "COVER").orElseThrow();
        old.setSnapshotJson(JsonPath.parse(old.getSnapshotJson()).set("$.display", "first.jpg").jsonString());
        reviewItems.saveAndFlush(old);
        var entity = collectionRepository.findById(work.id()).orElseThrow();
        entity.setReviewStatus(ReviewStatus.DRAFT);
        collectionRepository.saveAndFlush(entity);
        mockMvc.perform(post("/api/collections/{id}/submit", work.id()).header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + version(work.id()) + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collection.reviewStatus").value("APPROVED"))
                .andExpect(jsonPath("$.collection.publishStatus").value("READY"))
                .andExpect(jsonPath("$.reviewHistory.revisions.length()").value(1));
        org.junit.jupiter.api.Assertions.assertEquals(old.getSnapshotJson(),
                reviewItems.findById(old.getId()).orElseThrow().getSnapshotJson());
    }

    @Test
    void compositionChangesOnlyCoverSnapshot() throws Exception {
        String owner = login(OWNER_MOBILE);
        var work = createApprovedOfflineCollection(owner, "Composition Review");
        String saved = cover(owner, work.id(), work.version(), work.firstPhotoId(),
                ",\"coverFocusX\":0,\"coverFocusY\":1,\"heroPhotoId\":" + work.secondPhotoId())
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        mockMvc.perform(post("/api/collections/{id}/submit", work.id()).header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":" + JsonPath.read(saved, "$.collectionVersion") + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewHistory.revisions[0].items.length()").value(1))
                .andExpect(jsonPath("$.reviewHistory.revisions[0].items[0].fieldKey").value("COVER"))
                .andExpect(jsonPath("$.reviewHistory.revisions[0].items[0].snapshotJson", containsString("heroPhotoId")))
                .andExpect(jsonPath("$.reviewHistory.revisions[0].items[0].snapshotJson", containsString("coverFocusX")))
                .andExpect(jsonPath("$.reviewHistory.revisions[0].items[0].displayValue", containsString("主图 #" + work.firstPhotoId())))
                .andExpect(jsonPath("$.reviewHistory.revisions[0].items[0].displayValue", containsString("焦点 (0.0, 1.0)")))
                .andExpect(jsonPath("$.reviewHistory.revisions[0].items[0].displayValue", containsString("横图 #" + work.secondPhotoId())));
        String admin = login(ADMIN_MOBILE);
        approve(admin, work.id()).andExpect(status().isOk());
        try {
            publish(admin, work.id()).andExpect(status().isOk());
            mockMvc.perform(get("/api/public/collections/{id}", work.id()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.collection.heroPhotoUrl").isNotEmpty());
        } finally {
            var entity = collectionRepository.findById(work.id()).orElseThrow();
            entity.setPublishStatus(PublishStatus.OFFLINE);
            collectionRepository.saveAndFlush(entity);
        }
    }

    @Test
    void publicHeroRequiresApprovedPhoto() throws Exception {
        var work = createApprovedOfflineCollection(login(OWNER_MOBILE), "Composition Public");
        var entity = collectionRepository.findById(work.id()).orElseThrow();
        entity.setPublishStatus(PublishStatus.PUBLISHED);
        entity.setHeroPhotoId(work.secondPhotoId());
        entity.setCoverFocusX(0.2);
        entity.setCoverFocusY(0.7);
        entity = collectionRepository.saveAndFlush(entity);
        try {
            cover(login(OWNER_MOBILE), work.id(), entity.getVersion(), work.firstPhotoId(), "")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("COLLECTION_PUBLISHED_LOCKED"));
            String detail = mockMvc.perform(get("/api/public/collections/{id}", work.id()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.collection.coverFocusX").value(0.2))
                    .andReturn().getResponse().getContentAsString();
            org.junit.jupiter.api.Assertions.assertEquals(JsonPath.<String>read(detail, "$.photos[1].previewUrl"),
                    JsonPath.<String>read(detail, "$.collection.heroPhotoUrl"));
            var hero = photoRepository.findById(work.secondPhotoId()).orElseThrow();
            hero.setReviewStatus(ReviewStatus.REJECTED);
            photoRepository.saveAndFlush(hero);
            mockMvc.perform(get("/api/public/collections/{id}", work.id()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.collection.heroPhotoUrl").doesNotExist())
                    .andExpect(jsonPath("$.collection.coverPreviewUrl").isNotEmpty());
        } finally {
            entity.setPublishStatus(PublishStatus.OFFLINE);
            collectionRepository.saveAndFlush(entity);
        }
    }

    @Test
    void approvedCreatorPhotoDeletionAndOrderChangesRequireAnotherReview() throws Exception {
        String adminToken = login(ADMIN_MOBILE);
        String ownerToken = login(OWNER_MOBILE);

        ApprovedOfflineCollection reordered = createApprovedOfflineCollection(
                ownerToken,
                "Approved Offline Reorder Story"
        );
        mockMvc.perform(put("/api/collections/{collectionId}/photos/order", reordered.id())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "photoIds": [%d, %d]
                                }
                                """.formatted(
                                reordered.version(),
                                reordered.firstPhotoId(),
                                reordered.secondPhotoId()
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collectionVersion").value(reordered.version()));

        String reorderedJson = mockMvc.perform(put(
                                "/api/collections/{collectionId}/photos/order", reordered.id())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "photoIds": [%d, %d]
                                }
                                """.formatted(
                                reordered.version(),
                                reordered.secondPhotoId(),
                                reordered.firstPhotoId()
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[0].reviewStatus").value("DRAFT"))
                .andExpect(jsonPath("$.photos[1].reviewStatus").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        Number reorderedVersion = JsonPath.read(reorderedJson, "$.collectionVersion");

        mockMvc.perform(get("/api/collections/{collectionId}", reordered.id())
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("DRAFT"))
                .andExpect(jsonPath("$.publishStatus").value("OFFLINE"));
        assertCollectionPublishRejected(adminToken, reordered.id(), reorderedVersion.longValue());

        ApprovedOfflineCollection deleted = createApprovedOfflineCollection(
                ownerToken,
                "Approved Offline Delete Story"
        );
        String deletedJson = mockMvc.perform(delete(
                                "/api/collections/{collectionId}/photos/{photoId}",
                                deleted.id(),
                                deleted.secondPhotoId())
                        .header("Authorization", bearer(ownerToken))
                        .param("version", String.valueOf(deleted.version())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos.length()").value(1))
                .andExpect(jsonPath("$.photos[0].reviewStatus").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        Number deletedVersion = JsonPath.read(deletedJson, "$.collectionVersion");

        mockMvc.perform(get("/api/collections/{collectionId}", deleted.id())
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("DRAFT"))
                .andExpect(jsonPath("$.publishStatus").value("OFFLINE"));
        assertCollectionPublishRejected(adminToken, deleted.id(), deletedVersion.longValue());

        ApprovedOfflineCollection creatorsChanged = createApprovedOfflineCollection(
                ownerToken,
                "Approved Offline Creator Story"
        );
        SystemUser outsider = userRepository.findByMobileAndDeletedFalse(OUTSIDER_MOBILE).orElseThrow();
        String creatorsChangedJson = mockMvc.perform(put(
                                "/api/admin/collections/{collectionId}/creators", creatorsChanged.id())
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "creatorUserIds": [%d]
                                }
                                """.formatted(creatorsChanged.version(), outsider.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewStatus").value("DRAFT"))
                .andExpect(jsonPath("$.publishStatus").value("OFFLINE"))
                .andReturn().getResponse().getContentAsString();
        Number creatorsChangedVersion = JsonPath.read(creatorsChangedJson, "$.version");
        assertCollectionPublishRejected(
                adminToken,
                creatorsChanged.id(),
                creatorsChangedVersion.longValue()
        );
    }

    private boolean compete(CyclicBarrier ready, long id, long expectedVersion, Runnable change) {
        try {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                // Both transactions must be open before either attempts the write lock.
                // JDBC avoids preloading a stale entity into Hibernate's first-level cache.
                assertEquals(expectedVersion, jdbc.queryForObject(
                        "select version from work_collection where id=?", Long.class, id));
                try {
                    ready.await(15, TimeUnit.SECONDS);
                } catch (Exception e) {
                    throw new AssertionError(e);
                }
                change.run();
            });
            return true;
        } catch (ApiException conflict) {
            assertEquals(409, conflict.getStatus().value());
            assertEquals("COLLECTION_VERSION_CONFLICT", conflict.getCode());
            return false;
        }
    }

    @RepeatedTest(4)
    void sameVersionDoubleApprovalReturnsOneConflict() throws Exception {
        String owner = login(OWNER_MOBILE);
        String adminToken = login(ADMIN_MOBILE);
        var work = createApprovedOfflineCollection(owner, "Double approval");
        long id = work.id();
        cover(owner, id, version(id), work.firstPhotoId(), ",\"coverFocusX\":0.2,\"coverFocusY\":0.3")
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/collections/{id}/submit", id).header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + version(id) + "}"))
                .andExpect(status().isOk());
        long sharedVersion = version(id);
        var taskId = reviewItems.findCurrentField(ReviewTargetType.COLLECTION, id, ReviewItemType.FIELD,
                "COVER").orElseThrow().getTaskId();
        var ready = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        java.util.concurrent.Callable<Integer> action = () -> {
            ready.await(15, TimeUnit.SECONDS);
            var response = mockMvc.perform(post("/api/admin/reviews/collections/{id}/approve", id)
                            .header("Authorization", bearer(adminToken)).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"version\":" + sharedVersion + "}"))
                    .andReturn().getResponse();
            if (response.getStatus() == 409) {
                assertEquals("COLLECTION_VERSION_CONFLICT", JsonPath.read(response.getContentAsString(), "$.code"));
            }
            return response.getStatus();
        };
        try {
            var one = pool.submit(action);
            var two = pool.submit(action);
            var codes = List.of(one.get(30, TimeUnit.SECONDS), two.get(30, TimeUnit.SECONDS));
            assertEquals(List.of(200, 409), codes.stream().sorted().toList());
        } finally {
            pool.shutdownNow();
        }
        assertEquals(sharedVersion + 1, version(id));
        assertEquals(ReviewStatus.APPROVED, collectionRepository.findById(id).orElseThrow().getReviewStatus());
        assertEquals(List.of("APPROVE_ITEM"), jdbc.queryForList(
                "select action from review_action_log where task_id=? and action <> 'SUBMIT_REVISION'",
                String.class, taskId));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from operation_log where business_id=? and action='APPROVE_COLLECTION'",
                Integer.class, id));
        assertEquals(1, jdbc.queryForObject(
                "select count(*) from user_notification where related_id=? and type='COLLECTION_REVIEW_APPROVED'",
                Integer.class, id));
    }

    @RepeatedTest(4)
    void sameVersionCoverAndApprovalCommitExactlyOneTransaction() throws Exception {
        String owner = login(OWNER_MOBILE);
        long ownerId = userRepository.findByMobileAndDeletedFalse(OWNER_MOBILE).orElseThrow().getId();
        var work = createApprovedOfflineCollection(owner, "Simultaneous cover and approval");
        long id = work.id();
        cover(owner, id, version(id), work.firstPhotoId(), ",\"coverFocusX\":0.2,\"coverFocusY\":0.3")
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/collections/{id}/submit", id).header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + version(id) + "}"))
                .andExpect(status().isOk());
        var submitted = reviewItems.findCurrentField(ReviewTargetType.COLLECTION, id, ReviewItemType.FIELD,
                "COVER").orElseThrow();
        long sharedVersion = version(id);
        var request = new PhotoDtos.SetCoverRequest();
        request.setVersion(sharedVersion);
        request.setPhotoId(work.secondPhotoId());
        var ready = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        boolean approved;
        try {
            var edit = pool.submit(() -> compete(ready, id, sharedVersion,
                    () -> photoService.setCover(ownerId, id, request, "127.0.0.1")));
            var approval = pool.submit(() -> compete(ready, id, sharedVersion,
                    () -> reviews.approveCollection(admin.getId(), id,
                            new ReviewDtos.VersionRequest(sharedVersion), "127.0.0.1")));
            approved = approval.get(30, TimeUnit.SECONDS);
            assertEquals(!approved, edit.get(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
        var result = collectionRepository.findById(id).orElseThrow();
        assertEquals(sharedVersion + 1, result.getVersion());
        assertEquals(approved ? ReviewStatus.APPROVED : ReviewStatus.DRAFT, result.getReviewStatus());
        assertEquals(approved ? PublishStatus.READY : PublishStatus.OFFLINE, result.getPublishStatus());
        assertEquals(approved ? work.firstPhotoId() : work.secondPhotoId(), result.getCoverPhotoId());
        assertEquals(approved ? 0.2 : null, result.getCoverFocusX());
        assertEquals(approved ? 0.3 : null, result.getCoverFocusY());
        var item = reviewItems.findById(submitted.getId()).orElseThrow();
        assertEquals(approved, item.getCurrent());
        assertEquals(approved ? "APPROVED" : "PENDING", item.getStatus().name());
        assertEquals(approved ? admin.getId() : null, item.getReviewedBy());
        assertEquals(approved ? "APPROVED" : "CANCELLED", jdbc.queryForObject(
                "select status from review_task where id=?", String.class, item.getTaskId()));
        assertEquals(List.of(approved ? "APPROVE_ITEM" : "CANCEL_SUBMISSION"), jdbc.queryForList(
                "select action from review_action_log where task_id=? and action <> 'SUBMIT_REVISION'",
                String.class, item.getTaskId()));
        assertEquals(approved ? 1 : 0, jdbc.queryForObject(
                "select count(*) from user_notification where related_id=? and type='COLLECTION_REVIEW_APPROVED'",
                Integer.class, id));
        assertEquals(approved ? 1 : 0, jdbc.queryForObject(
                "select count(*) from operation_log where business_id=? and action='APPROVE_COLLECTION'",
                Integer.class, id));
        assertEquals(approved ? 2 : 3, jdbc.queryForObject(
                "select count(*) from operation_log where business_id=? and action='SET_COLLECTION_COVER'",
                Integer.class, id));
    }

    @Test
    void dictionaryEditsDoNotBlockRepublishingOrRewriteHistory() throws Exception {
        String owner = login(OWNER_MOBILE);
        var extra = ensureTag("Dictionary reorder");
        var work = createApprovedOfflineCollection(owner, "Dictionary reorder", List.of(tag.getId(), extra.getId()));
        long id = work.id();
        var oldTags = reviewItems.findCurrentField(ReviewTargetType.COLLECTION, id, ReviewItemType.FIELD,
                "TAGS").orElseThrow();
        extra.setSortOrder(1);
        tagRepository.saveAndFlush(extra);
        try {
            publish(login(ADMIN_MOBILE), id).andExpect(status().isOk());
            org.junit.jupiter.api.Assertions.assertEquals(oldTags.getSnapshotJson(),
                    reviewItems.findById(oldTags.getId()).orElseThrow().getSnapshotJson());
        } finally {
            var entity = collectionRepository.findById(id).orElseThrow();
            entity.setPublishStatus(PublishStatus.OFFLINE);
            collectionRepository.saveAndFlush(entity);
        }
    }

    @Test
    void renamedCategoryKeepsApprovalForSameId() throws Exception {
        String owner = login(OWNER_MOBILE);
        var work = createApprovedOfflineCollection(owner, "Category rename");
        String previous = category.getName();
        category.setName("Renamed category");
        category = categoryRepository.saveAndFlush(category);
        try {
            publish(login(ADMIN_MOBILE), work.id()).andExpect(status().isOk());
        } finally {
            category.setName(previous);
            category = categoryRepository.saveAndFlush(category);
            var entity = collectionRepository.findById(work.id()).orElseThrow();
            entity.setPublishStatus(PublishStatus.OFFLINE);
            collectionRepository.saveAndFlush(entity);
        }
    }

    @Test
    void renamedTagAndLegacyCategoryIdOnlyResubmitChangedCover() throws Exception {
        String owner = login(OWNER_MOBILE);
        var work = createApprovedOfflineCollection(owner, "Legacy category");
        long id = work.id();
        var old = reviewItems.findCurrentField(ReviewTargetType.COLLECTION, id, ReviewItemType.FIELD,
                "CATEGORY").orElseThrow();
        old.setSnapshotJson("{\"value\":" + category.getId() + ",\"display\":\"legacy\"}");
        reviewItems.saveAndFlush(old);
        String previous = tag.getName();
        tag.setName("Renamed tag");
        tag = tagRepository.saveAndFlush(tag);
        try {
            cover(owner, id, version(id), work.firstPhotoId(), ",\"coverFocusX\":0.1,\"coverFocusY\":0.7")
                    .andExpect(status().isOk());
            approve(login(ADMIN_MOBILE), id).andExpect(status().isConflict());
            mockMvc.perform(post("/api/collections/{id}/submit", id).header("Authorization", bearer(owner))
                            .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + version(id) + "}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.reviewHistory.revisions[0].items.length()").value(1))
                    .andExpect(jsonPath("$.reviewHistory.revisions[0].items[0].fieldKey").value("COVER"));
            approve(login(ADMIN_MOBILE), id).andExpect(status().isOk());
        } finally {
            tag.setName(previous);
            tag = tagRepository.saveAndFlush(tag);
        }
    }

    @Test
    void changedAssociationsStillRequireApproval() throws Exception {
        String owner = login(OWNER_MOBILE);
        String adminToken = login(ADMIN_MOBILE);
        var work = createApprovedOfflineCollection(owner, "Changed associations");
        long id = work.id();
        var other = new ContentCategory();
        other.setName("Replacement category");
        other.setCreatedBy(admin.getId());
        other.setUpdatedBy(admin.getId());
        other.setStatus("ACTIVE");
        other.setSortOrder(99);
        other = categoryRepository.saveAndFlush(other);
        var otherTag = ensureTag("Replacement tag");
        mockMvc.perform(put("/api/collections/{id}", id).header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"version":%d,"title":"Changed associations",
                                 "description":"Approved offline photo regression fixture",
                                 "categoryId":%d,"tagIds":[%d]}
                                """.formatted(version(id), other.getId(), otherTag.getId())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.reviewStatus").value("DRAFT"));
        approve(adminToken, id).andExpect(status().isConflict());
        mockMvc.perform(post("/api/collections/{id}/submit", id).header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"version\":" + version(id) + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewHistory.revisions[0].items[*].fieldKey",
                        org.hamcrest.Matchers.containsInAnyOrder("CATEGORY", "TAGS")));
    }

    private ApprovedOfflineCollection createApprovedOfflineCollection(
            String ownerToken,
            String title
    ) throws Exception {
        return createApprovedOfflineCollection(ownerToken, title, List.of(tag.getId()));
    }

    private ApprovedOfflineCollection createApprovedOfflineCollection(
            String ownerToken, String title, List<Long> tags
    ) throws Exception {
        String collectionJson = mockMvc.perform(post("/api/collections")
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "description": "Approved offline photo regression fixture",
                                  "categoryId": %d,
                                  "tagIds": %s
                                }
                                """.formatted(title, category.getId(), tags)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number collectionId = JsonPath.read(collectionJson, "$.id");

        String uploadJson = mockMvc.perform(multipart(
                                "/api/collections/{collectionId}/photos", collectionId.longValue())
                        .file(new MockMultipartFile(
                                "files",
                                "first.jpg",
                                MediaType.IMAGE_JPEG_VALUE,
                                image(640, 480, new Color(84, 62, 44))
                        ))
                        .file(new MockMultipartFile(
                                "files",
                                "second.jpg",
                                MediaType.IMAGE_JPEG_VALUE,
                                image(480, 640, new Color(48, 70, 92))
                        ))
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number uploadVersion = JsonPath.read(uploadJson, "$.collectionVersion");
        Number firstPhotoId = JsonPath.read(uploadJson, "$.photos[0].id");
        Number secondPhotoId = JsonPath.read(uploadJson, "$.photos[1].id");

        mockMvc.perform(put("/api/collections/{collectionId}/cover", collectionId.longValue())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "photoId": %d
                                }
                                """.formatted(uploadVersion.longValue(), firstPhotoId.longValue())))
                .andExpect(status().isOk());

        List<CollectionPhoto> photos = photoRepository
                .findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collectionId.longValue());
        Instant reviewedAt = Instant.now();
        photos.forEach(photo -> {
            photo.setReviewStatus(ReviewStatus.APPROVED);
            photo.setReviewedAt(reviewedAt);
            photo.setReviewedBy(admin.getId());
        });
        photoRepository.saveAllAndFlush(photos);

        var collection = collectionRepository.findByIdAndDeletedFalse(collectionId.longValue()).orElseThrow();
        collection.setReviewStatus(ReviewStatus.APPROVED);
        collection.setPublishStatus(PublishStatus.OFFLINE);
        collection.setVisibility(ContentVisibility.PUBLIC);
        collection.setReviewedAt(reviewedAt);
        collection.setReviewedBy(admin.getId());
        collection.setPublishedAt(reviewedAt);
        collection.setPublishedBy(admin.getId());
        collection.setOfflineReason("Regression fixture");
        collection.setUpdatedBy(admin.getId());
        collection = collectionRepository.saveAndFlush(collection);
        reviewRevisionService.ensureCollectionBaseline(collection, photos);

        return new ApprovedOfflineCollection(
                collection.getId(),
                collection.getVersion(),
                firstPhotoId.longValue(),
                secondPhotoId.longValue()
        );
    }

    private void assertCollectionPublishRejected(
            String adminToken,
            long collectionId,
            long version
    ) throws Exception {
        mockMvc.perform(post("/api/admin/reviews/collections/{collectionId}/publish", collectionId)
                        .header("Authorization", bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "visibility": "PUBLIC",
                                  "featured": false,
                                  "pinned": false,
                                  "sortOrder": 0
                                }
                                """.formatted(version)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COLLECTION_NOT_READY"));
    }

    private byte[] image(int width, int height, Color color) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(color);
            graphics.fillRect(0, 0, width, height);
            graphics.setColor(Color.WHITE);
            graphics.drawLine(0, 0, width - 1, height - 1);
        } finally {
            graphics.dispose();
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        org.junit.jupiter.api.Assertions.assertTrue(ImageIO.write(image, "jpeg", output));
        return output.toByteArray();
    }

    private Cookie accessCookie(String setCookieHeader) {
        org.junit.jupiter.api.Assertions.assertNotNull(setCookieHeader);
        String nameValue = setCookieHeader.split(";", 2)[0];
        String[] parts = nameValue.split("=", 2);
        return new Cookie(parts[0], parts[1]);
    }

    private SystemUser ensureAccount(String mobile, String accountType, String displayName) {
        SystemUser user = userRepository.findByMobileAndDeletedFalse(mobile).orElseGet(() -> {
            SystemRole role = roleRepository.findByCodeAndStatus(accountType, "ACTIVE").orElseThrow();
            SystemUser created = new SystemUser();
            created.setMobile(mobile);
            created.setPasswordHash(passwordEncoder.encode(PASSWORD));
            created.setAccountType(accountType);
            created.setRoles(new HashSet<>(Set.of(role)));
            return created;
        });
        user.setDisplayName(displayName);
        user.setAccountStatus("ACTIVE");
        user.setMustChangePassword(false);
        user.setProfileCompleted(true);
        user.setDeleted(false);
        return userRepository.saveAndFlush(user);
    }

    private ContentCategory ensureCategory() {
        String name = "Review Test Category";
        ContentCategory value = categoryRepository.findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc().stream()
                .filter(item -> name.equals(item.getName()))
                .findFirst()
                .orElseGet(() -> {
                    ContentCategory created = new ContentCategory();
                    created.setName(name);
                    created.setCreatedBy(admin.getId());
                    return created;
                });
        value.setDescription("Review workflow integration test category");
        value.setSortOrder(120);
        value.setStatus("ACTIVE");
        value.setUpdatedBy(admin.getId());
        return categoryRepository.saveAndFlush(value);
    }

    private ContentTag ensureTag() {
        return ensureTag("Review Test Tag");
    }

    private ContentTag ensureTag(String name) {
        ContentTag value = tagRepository.findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc().stream()
                .filter(item -> name.equals(item.getName()))
                .findFirst()
                .orElseGet(() -> {
                    ContentTag created = new ContentTag();
                    created.setName(name);
                    created.setCreatedBy(admin.getId());
                    return created;
                });
        value.setSortOrder(120);
        value.setStatus("ACTIVE");
        value.setUpdatedBy(admin.getId());
        return tagRepository.saveAndFlush(value);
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

    private record ApprovedOfflineCollection(
            long id,
            long version,
            long firstPhotoId,
            long secondPhotoId
    ) {
    }
}
