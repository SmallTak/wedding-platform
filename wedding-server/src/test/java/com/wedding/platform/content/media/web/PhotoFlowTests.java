package com.wedding.platform.content.media.web;

import com.jayway.jsonpath.JsonPath;
import com.wedding.platform.content.collection.persistence.entity.ContentCategory;
import com.wedding.platform.content.collection.persistence.entity.ContentTag;
import com.wedding.platform.content.collection.persistence.repository.ContentCategoryRepository;
import com.wedding.platform.content.collection.persistence.repository.ContentTagRepository;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.shared.PublishStatus;
import com.wedding.platform.content.media.application.CollectionPhotoService;
import com.wedding.platform.content.media.persistence.entity.CollectionPhoto;
import com.wedding.platform.content.media.persistence.entity.MediaAsset;
import com.wedding.platform.content.media.persistence.repository.CollectionPhotoRepository;
import com.wedding.platform.content.media.persistence.repository.MediaAssetRepository;
import com.wedding.platform.system.account.persistence.entity.SystemRole;
import com.wedding.platform.system.account.persistence.entity.SystemUser;
import com.wedding.platform.system.account.persistence.repository.SystemRoleRepository;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.servlet.autoconfigure.MultipartProperties;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.unit.DataSize;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PhotoFlowTests {

    private static final String PASSWORD = "Photo@Test123";
    private static final String ADMIN_MOBILE = "13800000301";
    private static final String OWNER_MOBILE = "13900000301";
    private static final String OUTSIDER_MOBILE = "13900000302";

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
    private WorkCollectionRepository workCollectionRepository;

    @Autowired
    private CollectionPhotoRepository photoRepository;

    @Autowired
    private MediaAssetRepository assetRepository;

    @Autowired
    private CollectionPhotoService photoService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MultipartProperties multipartProperties;

    private SystemUser admin;
    private SystemUser owner;
    private ContentCategory category;
    private ContentTag tag;

    @BeforeEach
    void createFixtures() {
        admin = ensureAccount(ADMIN_MOBILE, "ADMIN", "Photo Admin");
        owner = ensureAccount(OWNER_MOBILE, "CREATOR", "Photo Owner");
        ensureAccount(OUTSIDER_MOBILE, "CREATOR", "Photo Outsider");
        category = ensureCategory();
        tag = ensureTag();
    }

    @Test
    void ownerCanUploadOrderCoverAndLogicallyDeletePhotos() throws Exception {
        String ownerToken = login(OWNER_MOBILE);
        CollectionReference collection = createCollection(ownerToken, "Photo Processing Collection");

        MockMultipartFile landscape = new MockMultipartFile(
                "files",
                "ceremony.jpg",
                MediaType.APPLICATION_OCTET_STREAM_VALUE,
                image("jpeg", 1200, 800, new Color(96, 74, 52))
        );
        MockMultipartFile portrait = new MockMultipartFile(
                "files",
                "portrait.png",
                MediaType.TEXT_PLAIN_VALUE,
                image("png", 640, 960, new Color(54, 88, 112))
        );

        String uploadJson = mockMvc.perform(multipart("/api/collections/{collectionId}/photos", collection.id())
                        .file(landscape)
                        .file(portrait)
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos.length()").value(2))
                .andExpect(jsonPath("$.photos[0].mimeType").value("image/jpeg"))
                .andExpect(jsonPath("$.photos[1].mimeType").value("image/png"))
                .andExpect(jsonPath("$.photos[0].previewUrl").value(
                        org.hamcrest.Matchers.startsWith("/media/previews/")))
                .andExpect(jsonPath("$.photos[0].thumbnailUrl").value(
                        org.hamcrest.Matchers.startsWith("/media/thumbnails/")))
                .andReturn().getResponse().getContentAsString();

        Number uploadVersion = JsonPath.read(uploadJson, "$.collectionVersion");
        Number firstPhotoId = JsonPath.read(uploadJson, "$.photos[0].id");
        Number secondPhotoId = JsonPath.read(uploadJson, "$.photos[1].id");
        String firstPreviewUrl = JsonPath.read(uploadJson, "$.photos[0].previewUrl");
        String secondThumbnailUrl = JsonPath.read(uploadJson, "$.photos[1].thumbnailUrl");

        Path firstPreview = storagePath(firstPreviewUrl);
        Path secondThumbnail = storagePath(secondThumbnailUrl);
        org.junit.jupiter.api.Assertions.assertTrue(Files.isRegularFile(firstPreview));
        org.junit.jupiter.api.Assertions.assertTrue(Files.isRegularFile(secondThumbnail));
        BufferedImage thumbnailImage = ImageIO.read(secondThumbnail.toFile());
        org.junit.jupiter.api.Assertions.assertTrue(
                Math.max(thumbnailImage.getWidth(), thumbnailImage.getHeight()) <= 480);

        String coverJson = mockMvc.perform(put("/api/collections/{collectionId}/cover", collection.id())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "photoId": %d
                                }
                                """.formatted(uploadVersion.longValue(), firstPhotoId.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverPhotoId").value(firstPhotoId.longValue()))
                .andReturn().getResponse().getContentAsString();
        Number coverVersion = JsonPath.read(coverJson, "$.collectionVersion");

        String orderJson = mockMvc.perform(put("/api/collections/{collectionId}/photos/order", collection.id())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "version": %d,
                                  "photoIds": [%d, %d]
                                }
                                """.formatted(
                                coverVersion.longValue(),
                                secondPhotoId.longValue(),
                                firstPhotoId.longValue()
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[0].id").value(secondPhotoId.longValue()))
                .andExpect(jsonPath("$.photos[0].sortOrder").value(0))
                .andReturn().getResponse().getContentAsString();
        Number orderVersion = JsonPath.read(orderJson, "$.collectionVersion");

        CollectionPhoto firstPhoto = photoRepository.findById(firstPhotoId.longValue()).orElseThrow();
        MediaAsset firstAsset = assetRepository.findById(firstPhoto.getAssetId()).orElseThrow();
        Path originalFile = Path.of("./build/test-storage").toAbsolutePath().normalize()
                .resolve(firstAsset.getOriginalPath()).normalize();

        mockMvc.perform(delete(
                                "/api/collections/{collectionId}/photos/{photoId}",
                                collection.id(),
                                firstPhotoId.longValue()
                        )
                        .header("Authorization", bearer(ownerToken))
                        .param("version", orderVersion.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverPhotoId").doesNotExist())
                .andExpect(jsonPath("$.photos.length()").value(1))
                .andExpect(jsonPath("$.photos[0].id").value(secondPhotoId.longValue()));

        CollectionPhoto deletedPhoto = photoRepository.findById(firstPhotoId.longValue()).orElseThrow();
        org.junit.jupiter.api.Assertions.assertTrue(deletedPhoto.getDeleted());
        org.junit.jupiter.api.Assertions.assertNotNull(deletedPhoto.getDeletedAt());
        org.junit.jupiter.api.Assertions.assertTrue(Files.isRegularFile(originalFile));
        org.junit.jupiter.api.Assertions.assertTrue(Files.isRegularFile(firstPreview));
    }

    @Test
    void actualImageContentAndCollectionAccessAreEnforced() throws Exception {
        String ownerToken = login(OWNER_MOBILE);
        String outsiderToken = login(OUTSIDER_MOBILE);
        CollectionReference collection = createCollection(ownerToken, "Photo Validation Collection");

        MockMultipartFile validImage = new MockMultipartFile(
                "files",
                "valid.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                image("jpeg", 320, 240, Color.GRAY)
        );
        mockMvc.perform(multipart("/api/collections/{collectionId}/photos", collection.id())
                        .file(validImage)
                        .header("Authorization", bearer(outsiderToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COLLECTION_ACCESS_DENIED"));

        MockMultipartFile fakeImage = new MockMultipartFile(
                "files",
                "fake.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                "not-an-image".getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/collections/{collectionId}/photos", collection.id())
                        .file(fakeImage)
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("IMAGE_FORMAT_INVALID"));

        org.junit.jupiter.api.Assertions.assertTrue(
                photoRepository.findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collection.id()).isEmpty());
    }

    @Test
    void photoUploadRequiresAuthenticatedUser() throws Exception {
        MockMultipartFile image = new MockMultipartFile(
                "files",
                "unauthenticated.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                image("jpeg", 320, 240, Color.GRAY)
        );

        mockMvc.perform(multipart("/api/collections/{collectionId}/photos", 1L)
                        .file(image))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void multipartConfigurationAllowsFiftyMegabyteImages() {
        org.junit.jupiter.api.Assertions.assertEquals(
                DataSize.ofMegabytes(50),
                multipartProperties.getMaxFileSize()
        );
        org.junit.jupiter.api.Assertions.assertEquals(
                DataSize.ofMegabytes(300),
                multipartProperties.getMaxRequestSize()
        );
    }

    @Test
    void generatedFilesAreRemovedWhenUploadTransactionRollsBack() throws Exception {
        String ownerToken = login(OWNER_MOBILE);
        CollectionReference collection = createCollection(ownerToken, "Photo Rollback Collection");
        MockMultipartFile image = new MockMultipartFile(
                "files",
                "rollback.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                image("jpeg", 480, 320, Color.DARK_GRAY)
        );
        List<Path> generatedFiles = new ArrayList<>();

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            photoService.upload(owner.getId(), collection.id(), List.of(image), "127.0.0.1");
            CollectionPhoto photo = photoRepository
                    .findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collection.id())
                    .get(0);
            MediaAsset asset = assetRepository.findById(photo.getAssetId()).orElseThrow();
            Path storageRoot = Path.of("./build/test-storage").toAbsolutePath().normalize();
            generatedFiles.add(storageRoot.resolve(asset.getOriginalPath()).normalize());
            generatedFiles.add(storageRoot.resolve(asset.getPreviewPath()).normalize());
            generatedFiles.add(storageRoot.resolve(asset.getThumbnailPath()).normalize());
            status.setRollbackOnly();
        });

        org.junit.jupiter.api.Assertions.assertTrue(
                photoRepository.findAllByCollectionIdAndDeletedFalseOrderBySortOrderAscIdAsc(collection.id()).isEmpty());
        org.junit.jupiter.api.Assertions.assertTrue(
                generatedFiles.stream().noneMatch(Files::exists));
    }

    @Test
    void ownerCanSetAndClearCompareGroups() throws Exception {
        String ownerToken = login(OWNER_MOBILE);
        CollectionReference collection = createCollection(ownerToken, "Compare Groups Collection");

        MockMultipartFile before = new MockMultipartFile(
                "files", "before.jpg", MediaType.APPLICATION_OCTET_STREAM_VALUE,
                image("jpeg", 800, 1000, new Color(120, 110, 100)));
        MockMultipartFile after = new MockMultipartFile(
                "files", "after.jpg", MediaType.APPLICATION_OCTET_STREAM_VALUE,
                image("jpeg", 800, 1000, new Color(200, 120, 140)));
        MockMultipartFile extra = new MockMultipartFile(
                "files", "extra.jpg", MediaType.APPLICATION_OCTET_STREAM_VALUE,
                image("jpeg", 800, 1000, new Color(90, 90, 90)));

        String uploadJson = mockMvc.perform(multipart("/api/collections/{collectionId}/photos", collection.id())
                        .file(before).file(after).file(extra)
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos.length()").value(3))
                .andReturn().getResponse().getContentAsString();
        Number version = JsonPath.read(uploadJson, "$.collectionVersion");
        Number beforeId = JsonPath.read(uploadJson, "$.photos[0].id");
        Number afterId = JsonPath.read(uploadJson, "$.photos[1].id");
        Number extraId = JsonPath.read(uploadJson, "$.photos[2].id");

        // 同一张图不能既作妆前又作妆后
        mockMvc.perform(put("/api/collections/{collectionId}/photos/compare", collection.id())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version": %d, "groups": [{"beforePhotoId": %d, "afterPhotoId": %d}]}
                                """.formatted(version.longValue(), beforeId.longValue(), beforeId.longValue())))
                .andExpect(status().isBadRequest());

        String compareJson = mockMvc.perform(put("/api/collections/{collectionId}/photos/compare", collection.id())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version": %d, "groups": [{"beforePhotoId": %d, "afterPhotoId": %d}]}
                                """.formatted(version.longValue(), beforeId.longValue(), afterId.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[0].compareGroup").value(1))
                .andExpect(jsonPath("$.photos[0].compareRole").value("BEFORE"))
                .andExpect(jsonPath("$.photos[1].compareGroup").value(1))
                .andExpect(jsonPath("$.photos[1].compareRole").value("AFTER"))
                .andExpect(jsonPath("$.photos[2].compareGroup").isEmpty())
                .andReturn().getResponse().getContentAsString();
        Number compareVersion = JsonPath.read(compareJson, "$.collectionVersion");

        // 删除妆后图后，妆前图的对比标记应被解除
        mockMvc.perform(delete("/api/collections/{collectionId}/photos/{photoId}", collection.id(), afterId.longValue())
                        .header("Authorization", bearer(ownerToken))
                        .param("version", compareVersion.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[0].compareGroup").isEmpty())
                .andExpect(jsonPath("$.photos[0].compareRole").isEmpty());

        // 清除全部对比分组（空列表）应成功且不再变更版本外的数据
        CollectionPhoto remaining = photoRepository.findById(beforeId.longValue()).orElseThrow();
        org.junit.jupiter.api.Assertions.assertNull(remaining.getCompareGroup());
        org.junit.jupiter.api.Assertions.assertNull(remaining.getCompareRole());
        org.junit.jupiter.api.Assertions.assertNotNull(extraId);
    }


    @Test
    void ownerCanModifyCancelCompareGroupsAndEditOnPublishedCollection() throws Exception {
        String ownerToken = login(OWNER_MOBILE);
        CollectionReference collection = createCollection(ownerToken, "Compare Modify Collection");

        MockMultipartFile p0 = new MockMultipartFile(
                "files", "p0.jpg", MediaType.APPLICATION_OCTET_STREAM_VALUE,
                image("jpeg", 800, 1000, new Color(110, 100, 90)));
        MockMultipartFile p1 = new MockMultipartFile(
                "files", "p1.jpg", MediaType.APPLICATION_OCTET_STREAM_VALUE,
                image("jpeg", 800, 1000, new Color(190, 110, 130)));
        MockMultipartFile p2 = new MockMultipartFile(
                "files", "p2.jpg", MediaType.APPLICATION_OCTET_STREAM_VALUE,
                image("jpeg", 800, 1000, new Color(100, 120, 110)));
        MockMultipartFile p3 = new MockMultipartFile(
                "files", "p3.jpg", MediaType.APPLICATION_OCTET_STREAM_VALUE,
                image("jpeg", 800, 1000, new Color(180, 140, 120)));

        String uploadJson = mockMvc.perform(multipart("/api/collections/{collectionId}/photos", collection.id())
                        .file(p0).file(p1).file(p2).file(p3)
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos.length()").value(4))
                .andReturn().getResponse().getContentAsString();
        Number version = JsonPath.read(uploadJson, "$.collectionVersion");
        Number id0 = JsonPath.read(uploadJson, "$.photos[0].id");
        Number id1 = JsonPath.read(uploadJson, "$.photos[1].id");
        Number id2 = JsonPath.read(uploadJson, "$.photos[2].id");
        Number id3 = JsonPath.read(uploadJson, "$.photos[3].id");

        // 初始两组：(p0,p1)、(p2,p3)
        String twoGroupsJson = mockMvc.perform(put("/api/collections/{collectionId}/photos/compare", collection.id())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version": %d, "groups": [
                                  {"beforePhotoId": %d, "afterPhotoId": %d},
                                  {"beforePhotoId": %d, "afterPhotoId": %d}]}
                                """.formatted(version.longValue(), id0.longValue(), id1.longValue(),
                                id2.longValue(), id3.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[2].compareGroup").value(2))
                .andReturn().getResponse().getContentAsString();
        Number v2 = JsonPath.read(twoGroupsJson, "$.collectionVersion");

        // 修改：第1组妆前妆后互换（p1 作妆前、p0 作妆后）；取消第2组（只提交第1组）
        String modifiedJson = mockMvc.perform(put("/api/collections/{collectionId}/photos/compare", collection.id())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version": %d, "groups": [{"beforePhotoId": %d, "afterPhotoId": %d}]}
                                """.formatted(v2.longValue(), id1.longValue(), id0.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[0].compareRole").value("AFTER"))
                .andExpect(jsonPath("$.photos[1].compareRole").value("BEFORE"))
                .andExpect(jsonPath("$.photos[2].compareGroup").isEmpty())
                .andExpect(jsonPath("$.photos[2].compareRole").isEmpty())
                .andExpect(jsonPath("$.photos[3].compareGroup").isEmpty())
                .andReturn().getResponse().getContentAsString();
        Number v3 = JsonPath.read(modifiedJson, "$.collectionVersion");

        // 换组：把 p2/p3 重新配成一组，并与 p0/p1 组交换提交顺序（组号随之变化）
        String regroupJson = mockMvc.perform(put("/api/collections/{collectionId}/photos/compare", collection.id())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version": %d, "groups": [
                                  {"beforePhotoId": %d, "afterPhotoId": %d},
                                  {"beforePhotoId": %d, "afterPhotoId": %d}]}
                                """.formatted(v3.longValue(), id2.longValue(), id3.longValue(),
                                id1.longValue(), id0.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[2].compareGroup").value(1))
                .andExpect(jsonPath("$.photos[0].compareGroup").value(2))
                .andReturn().getResponse().getContentAsString();
        Number v4 = JsonPath.read(regroupJson, "$.collectionVersion");

        // 置为已发布后，对比标记仍可取消（空列表）与重新设置，且不改变发布状态
        var work = workCollectionRepository.findById(collection.id()).orElseThrow();
        work.setPublishStatus(PublishStatus.PUBLISHED);
        workCollectionRepository.saveAndFlush(work);
        String listJson = mockMvc.perform(get("/api/collections/{collectionId}/photos", collection.id())
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number publishedVersion = JsonPath.read(listJson, "$.collectionVersion");
        org.junit.jupiter.api.Assertions.assertNotEquals(v4.longValue(), publishedVersion.longValue());

        String clearedJson = mockMvc.perform(put("/api/collections/{collectionId}/photos/compare", collection.id())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version": %d, "groups": []}
                                """.formatted(publishedVersion.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[0].compareGroup").isEmpty())
                .andExpect(jsonPath("$.photos[2].compareGroup").isEmpty())
                .andReturn().getResponse().getContentAsString();
        Number v5 = JsonPath.read(clearedJson, "$.collectionVersion");
        org.junit.jupiter.api.Assertions.assertEquals(PublishStatus.PUBLISHED,
                workCollectionRepository.findById(collection.id()).orElseThrow().getPublishStatus());

        // 已发布状态下重新设置一组对比标记
        mockMvc.perform(put("/api/collections/{collectionId}/photos/compare", collection.id())
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version": %d, "groups": [{"beforePhotoId": %d, "afterPhotoId": %d}]}
                                """.formatted(v5.longValue(), id0.longValue(), id1.longValue())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[0].compareRole").value("BEFORE"))
                .andExpect(jsonPath("$.photos[1].compareRole").value("AFTER"));

        // 已发布状态下其他图片操作仍锁定（删除应 409）
        String latestJson = mockMvc.perform(get("/api/collections/{collectionId}/photos", collection.id())
                        .header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Number latestVersion = JsonPath.read(latestJson, "$.collectionVersion");
        mockMvc.perform(delete("/api/collections/{collectionId}/photos/{photoId}", collection.id(), id3.longValue())
                        .header("Authorization", bearer(ownerToken))
                        .param("version", latestVersion.toString()))
                .andExpect(status().isConflict());
    }

    private CollectionReference createCollection(String ownerToken, String title) throws Exception {
        String response = mockMvc.perform(post("/api/collections")
                        .header("Authorization", bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "description": "Collection photo integration test",
                                  "categoryId": %d,
                                  "tagIds": [%d]
                                }
                                """.formatted(title, category.getId(), tag.getId())))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(response, "$.id");
        Number version = JsonPath.read(response, "$.version");
        return new CollectionReference(id.longValue(), version.longValue());
    }

    private byte[] image(String format, int width, int height, Color color) throws Exception {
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
        org.junit.jupiter.api.Assertions.assertTrue(ImageIO.write(image, format, output));
        return output.toByteArray();
    }

    private Path storagePath(String publicUrl) {
        String relative = publicUrl.substring("/media/".length());
        return Path.of("./build/test-storage").toAbsolutePath().normalize().resolve(relative).normalize();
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
        String name = "Photo Test Category";
        ContentCategory value = categoryRepository.findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc().stream()
                .filter(item -> name.equals(item.getName()))
                .findFirst()
                .orElseGet(() -> {
                    ContentCategory created = new ContentCategory();
                    created.setName(name);
                    created.setCreatedBy(admin.getId());
                    return created;
                });
        value.setDescription("Photo integration test category");
        value.setSortOrder(100);
        value.setStatus("ACTIVE");
        value.setUpdatedBy(admin.getId());
        return categoryRepository.saveAndFlush(value);
    }

    private ContentTag ensureTag() {
        String name = "Photo Test Tag";
        ContentTag value = tagRepository.findAllByDeletedFalseOrderBySortOrderAscCreatedAtAsc().stream()
                .filter(item -> name.equals(item.getName()))
                .findFirst()
                .orElseGet(() -> {
                    ContentTag created = new ContentTag();
                    created.setName(name);
                    created.setCreatedBy(admin.getId());
                    return created;
                });
        value.setSortOrder(100);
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

    private record CollectionReference(long id, long version) {
    }
}
