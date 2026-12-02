package com.wedding.platform.content.media.web;

import com.wedding.platform.content.collection.persistence.entity.*;
import com.wedding.platform.content.collection.persistence.repository.*;
import com.wedding.platform.content.media.application.*;
import com.wedding.platform.content.shared.*;
import com.wedding.platform.platform.file.MediaStorage;
import com.wedding.platform.platform.security.JwtService;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.system.account.persistence.entity.*;
import com.wedding.platform.system.account.persistence.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import java.net.URI;
import java.nio.file.*;
import java.time.Instant;
import java.sql.Timestamp;
import java.security.MessageDigest;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.storage.direct-upload.worker-enabled=false")
@AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class PhotoUploadFlowTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PhotoUploadService uploads;
    @Autowired PhotoUploadWorker worker;
    @Autowired JdbcTemplate jdbc;
    @Autowired SystemUserRepository users;
    @Autowired SystemRoleRepository roles;
    @Autowired WorkCollectionRepository collections;
    @Autowired ContentCategoryRepository categories;
    @Autowired JwtService jwt;
    @MockitoBean MediaStorage storage;
    Long owner, outsider, customer, collection;
    String token, otherToken, customerToken;
    byte[] image;

    @BeforeEach void setup() throws Exception {
        owner = user("CREATOR"); outsider = user("CREATOR"); customer = user("CUSTOMER");
        token = token(owner, List.of("/content/collections"));
        otherToken = token(outsider, List.of("/content/collections"));
        customerToken = token(customer, List.of());
        ContentCategory category = new ContentCategory();
        category.setName("Direct upload " + UUID.randomUUID());category.setStatus("ACTIVE");category.setSortOrder(0);
        category.setCreatedBy(owner);category.setUpdatedBy(owner);category = categories.saveAndFlush(category);
        WorkCollection work = new WorkCollection();
        work.setTitle("Direct upload test");work.setCategoryId(category.getId());work.setCreatedBy(owner);work.setUpdatedBy(owner);
        work.setVisibility(ContentVisibility.HIDDEN);work.setReviewStatus(ReviewStatus.DRAFT);work.setPublishStatus(PublishStatus.UNPUBLISHED);
        work.setSortOrder(0);work.setFeatured(false);work.setPinned(false);collection=collections.saveAndFlush(work).getId();
        var bytes = new ByteArrayOutputStream();ImageIO.write(new BufferedImage(12, 18, BufferedImage.TYPE_INT_RGB), "png", bytes);image=bytes.toByteArray();
        when(storage.isCos()).thenReturn(true);
        when(storage.uploadUrl(anyString(), anyLong(), anyString(), anyString(), any())).thenReturn(URI.create("https://test.invalid/upload"));
        doAnswer(inv -> { Files.write(inv.getArgument(1, Path.class), image);return null; })
                .when(storage).downloadUpload(anyString(), any(), anyLong(), anyString());
    }

    @Test void requiresLoginPermissionParticipationAndExactJobOwnership() throws Exception {
        String path = path();String payload = mapper.writeValueAsString(request());
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isUnauthorized());
        mvc.perform(post(path).header("Authorization",customerToken).contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isForbidden());
        mvc.perform(post(path).header("Authorization",otherToken).contentType(MediaType.APPLICATION_JSON).content(payload)).andExpect(status().isForbidden());
        String id=create().id();
        for(String action:List.of("authorize","complete","retry")) {
            mvc.perform(post(path+"/"+id+"/"+action).header("Authorization",otherToken)).andExpect(status().isForbidden());
        }
        Long admin=user("ADMIN");String adminToken=token(admin,List.of("/content/collections"));
        mvc.perform(get(path+"/"+id).header("Authorization",adminToken)).andExpect(status().isNotFound());
        mvc.perform(delete(path+"/"+id).header("Authorization",adminToken)).andExpect(status().isNotFound());
        mvc.perform(get(path).header("Authorization",adminToken)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test void directUploadIsIdempotentAndOnlyAttachesValidatedImagesOnce() throws Exception {
        var request=request();var grant=uploads.create(owner,collection,request,"test");String id=grant.job().id();
        assertEquals(id,uploads.create(owner,collection,request,"test").job().id());
        mvc.perform(post(path()).header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(request)))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"));
        assertEquals("QUEUED",uploads.complete(owner,collection,id).status());
        assertEquals("QUEUED",uploads.complete(owner,collection,id).status());
        assertEquals(0,photoCount());
        var job=uploads.claim(UUID.randomUUID().toString());assertNotNull(job);assertNull(uploads.claim(UUID.randomUUID().toString()));
        worker.process(job);
        var completed=uploads.get(owner,collection,id);assertEquals("SUCCESS",completed.status());assertNotNull(completed.photoId());
        assertEquals(1,photoCount());assertEquals(completed.photoId(),uploads.complete(owner,collection,id).photoId());
        assertEquals(1,photoCount());
        verify(storage).copyUpload(anyString(),startsWith("originals/"),anyString(),eq("image/png"));
        verify(storage,never()).put(startsWith("originals/"),any(),anyString());
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM operation_log WHERE business_id=? AND action='UPLOAD_PHOTOS'",Integer.class,collection));
    }

    @Test void rejectsMetadataMismatchAndDoesNotQueueIncompleteUploads() {
        String id=create().id();
        doThrow(new ApiException(org.springframework.http.HttpStatus.CONFLICT,"UPLOAD_NOT_RECEIVED","Not received"))
                .when(storage).verifyUpload(anyString(),anyLong(),anyString());
        assertThrows(ApiException.class,()->uploads.complete(owner,collection,id));
        assertEquals("UPLOADING",uploads.get(owner,collection,id).status());assertNull(uploads.claim(UUID.randomUUID().toString()));
    }

    @Test void validatesSizeMimeRequestReuseQuotaAndExpiry() throws Exception {
        var r=request();String id=uploads.create(owner,collection,r,"test").job().id();
        assertThrows(ApiException.class,()->uploads.create(owner,collection,new PhotoUploadDtos.CreateRequest(r.requestId(),"other.png",r.fileSize(),r.contentType(),r.contentMd5()),"test"));
        var invalid=new PhotoUploadDtos.CreateRequest(UUID.randomUUID().toString(),"large.png",52428801L,"image/png",r.contentMd5());
        mvc.perform(post(path()).header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
        invalid=new PhotoUploadDtos.CreateRequest(UUID.randomUUID().toString(),"bad.svg",10L,"image/svg+xml",r.contentMd5());
        mvc.perform(post(path()).header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
        for(int i=1;i<50;i++)create();
        assertEquals("UPLOAD_QUEUE_FULL",assertThrows(ApiException.class,this::create).getCode());
        jdbc.update("UPDATE photo_upload_job SET expires_at=? WHERE id=?",Timestamp.from(Instant.now().minusSeconds(1)),id);
        assertEquals("UPLOAD_EXPIRED",assertThrows(ApiException.class,()->uploads.renew(owner,collection,id)).getCode());
    }

    @Test void processingFailureCanRetryWithoutUploadingAgain() throws Exception {
        String id=create().id();uploads.complete(owner,collection,id);
        doThrow(new java.io.IOException("temporary failure")).doAnswer(inv->{Files.write(inv.getArgument(1,Path.class),image);return null;})
                .when(storage).downloadUpload(anyString(),any(),anyLong(),anyString());
        worker.process(uploads.claim(UUID.randomUUID().toString()));assertEquals("FAILED",uploads.get(owner,collection,id).status());
        uploads.retry(owner,collection,id);worker.process(uploads.claim(UUID.randomUUID().toString()));
        assertEquals("SUCCESS",uploads.get(owner,collection,id).status());assertEquals(1,photoCount());
        verify(storage,times(1)).uploadUrl(anyString(),anyLong(),anyString(),anyString(),any());
    }

    @Test void invalidImageFailsBeforePublicationAndReleasedPermissionsAreRechecked() throws Exception {
        String id=create().id();uploads.complete(owner,collection,id);
        doAnswer(inv->{Files.writeString(inv.getArgument(1,Path.class),"not an image");return null;})
                .when(storage).downloadUpload(anyString(),any(),anyLong(),anyString());
        worker.process(uploads.claim(UUID.randomUUID().toString()));
        assertEquals("FAILED",uploads.get(owner,collection,id).status());assertEquals(0,photoCount());
        verify(storage,never()).copyUpload(anyString(),anyString(),anyString(),anyString());
        uploads.retry(owner,collection,id);
        var account=users.findById(owner).orElseThrow();account.setAccountStatus("DISABLED");users.saveAndFlush(account);
        worker.process(uploads.claim(UUID.randomUUID().toString()));assertEquals(0,photoCount());
    }

    @Test void publishedCollectionAndRevokedParticipationCannotAcceptPendingWork() {
        String id=create().id();uploads.complete(owner,collection,id);
        var work=collections.findById(collection).orElseThrow();work.setPublishStatus(PublishStatus.PUBLISHED);collections.saveAndFlush(work);
        worker.process(uploads.claim(UUID.randomUUID().toString()));
        assertEquals("FAILED",uploads.get(owner,collection,id).status());assertEquals(0,photoCount());
        assertThrows(ApiException.class,()->uploads.retry(owner,collection,id));
        work.setPublishStatus(PublishStatus.UNPUBLISHED);work.setCreatedBy(outsider);collections.saveAndFlush(work);
        assertThrows(ApiException.class,()->uploads.renew(owner,collection,id));
    }

    @Test void expiredWorkerLeaseRecoversAndFencesThePreviousAttempt() {
        String id=create().id();uploads.complete(owner,collection,id);
        var old=uploads.claim(UUID.randomUUID().toString());
        jdbc.update("UPDATE photo_upload_job SET lease_until=? WHERE id=?",Timestamp.from(Instant.now().minusSeconds(1)),id);
        var fresh=uploads.claim(UUID.randomUUID().toString());assertNotNull(fresh);assertNotEquals(old.workerToken(),fresh.workerToken());
        assertFalse(uploads.finish(old,null));
        uploads.fail(old,"old failure");assertEquals("PROCESSING",uploads.get(owner,collection,id).status());
        worker.process(fresh);assertEquals("SUCCESS",uploads.get(owner,collection,id).status());
        assertFalse(uploads.finish(fresh,null));assertEquals(1,photoCount());
    }

    @Test void cancellationAndExpiryCleanOnlyStagedObjectsAfterGrantGracePeriod() throws Exception {
        String id=create().id();uploads.cancel(owner,collection,id);uploads.cleanupExpired();
        verify(storage,never()).delete(anyString());
        jdbc.update("UPDATE photo_upload_job SET expires_at=? WHERE id=?",Timestamp.from(Instant.now().minusSeconds(7200)),id);
        uploads.cleanupExpired();verify(storage).delete("uploads/"+id);
        uploads.cleanupExpired();verify(storage,times(1)).delete(anyString());assertEquals(0,photoCount());
    }

    private String path(){return "/api/collections/"+collection+"/photo-uploads";}
    private int photoCount(){return jdbc.queryForObject("SELECT COUNT(*) FROM collection_photo WHERE collection_id=?",Integer.class,collection);}
    private PhotoUploadDtos.JobResponse create(){return uploads.create(owner,collection,request(),"test").job();}
    private PhotoUploadDtos.CreateRequest request(){
        try{return new PhotoUploadDtos.CreateRequest(UUID.randomUUID().toString(),"photo.png",(long)image.length,"image/png",Base64.getEncoder().encodeToString(MessageDigest.getInstance("MD5").digest(image)));}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    private Long user(String type){var u=new SystemUser();u.setAccountType(type);u.setAccountStatus("ACTIVE");u.setDisplayName(type);u.setPasswordHash("not-a-login");u.setMustChangePassword(false);u.setProfileCompleted(true);u.getRoles().add(roles.findByCodeAndStatus(type,"ACTIVE").orElseThrow());return users.saveAndFlush(u).getId();}
    private String token(Long id,List<String> p){return "Bearer "+jwt.issue(users.findById(id).orElseThrow(),p).value();}
}
