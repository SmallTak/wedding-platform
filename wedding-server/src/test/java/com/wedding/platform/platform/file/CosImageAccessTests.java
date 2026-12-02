package com.wedding.platform.platform.file;

import com.wedding.platform.content.collection.persistence.entity.WorkCollection;
import com.wedding.platform.content.collection.persistence.repository.WorkCollectionRepository;
import com.wedding.platform.content.media.persistence.entity.CollectionPhoto;
import com.wedding.platform.content.media.persistence.entity.MediaAsset;
import com.wedding.platform.content.media.persistence.repository.CollectionPhotoRepository;
import com.wedding.platform.content.media.persistence.repository.MediaAssetRepository;
import com.wedding.platform.content.media.web.PublicMediaController;
import com.wedding.platform.content.publication.application.PublicContentAccessService;
import com.wedding.platform.content.publication.web.PublicOriginalImageController;
import com.wedding.platform.content.shared.*;
import com.wedding.platform.platform.web.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.net.URI;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CosImageAccessTests {
    private final MediaStorage storage = mock(MediaStorage.class);
    private final CollectionPhotoRepository photos = mock(CollectionPhotoRepository.class);
    private final MediaAssetRepository assets = mock(MediaAssetRepository.class);
    private final WorkCollectionRepository collections = mock(WorkCollectionRepository.class);
    private final PublicContentAccessService access = mock(PublicContentAccessService.class);
    private final WorkCollection collection = new WorkCollection();
    private final CollectionPhoto photo = new CollectionPhoto();
    private final String filename = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee.jpg";
    private PublicOriginalImageController controller;
    private MockHttpServletRequest request;

    @BeforeEach
    void setup() {
        controller = new PublicOriginalImageController(storage, photos, assets, collections, access,
                new BrandedImagePathResolver("originals", "branded"));
        photo.setId(1L); photo.setAssetId(2L); photo.setCollectionId(3L); photo.setReviewStatus(ReviewStatus.APPROVED);
        collection.setId(3L); collection.setVisibility(ContentVisibility.PUBLIC); collection.setVersion(1L);
        MediaAsset asset = new MediaAsset();
        asset.setId(2L); asset.setProcessStatus("SUCCESS"); asset.setOriginalPath("originals/2026/10/" + filename);
        when(photos.findById(1L)).thenReturn(Optional.of(photo));
        when(assets.findById(2L)).thenReturn(Optional.of(asset));
        when(collections.findByIdAndDeletedFalseAndPublishStatus(3L, PublishStatus.PUBLISHED)).thenReturn(Optional.of(collection));
        when(storage.signedUrl(anyString())).thenReturn(Optional.of(URI.create("https://cos.example/image?signature=test")));
        request = new MockHttpServletRequest();
        request.addHeader("Referer", "https://vlinkbox.cn/");
    }

    @Test
    void authorizedImageRedirectIsNotCachedAndDoesNotReadLocalFiles() {
        request.addHeader("If-None-Match", "*");
        var response = controller.original(1L, null, request);
        assertEquals(302, response.getStatusCode().value());
        assertEquals("no-store", response.getHeaders().getCacheControl());
        assertEquals("Referer, Cookie", response.getHeaders().getFirst("Vary"));
        assertNotNull(response.getHeaders().getLocation());
        verify(storage).signedUrl("branded/2026/10/" + filename);
        verify(storage, never()).localResource(anyString());
    }

    @Test
    void passwordAndHiddenContentCannotMintUrlsWithoutAccess() {
        collection.setVisibility(ContentVisibility.PASSWORD);
        assertThrows(ApiException.class, () -> controller.original(1L, null, request));
        verifyNoInteractions(storage);
        when(access.isValid("allowed", PublicContentAccessService.ContentType.COLLECTION, 3L, 1L)).thenReturn(true);
        assertEquals(302, controller.original(1L, "allowed", request).getStatusCode().value());
        clearInvocations(storage);
        collection.setVisibility(ContentVisibility.HIDDEN);
        assertThrows(ApiException.class, () -> controller.original(1L, "allowed", request));
        verifyNoInteractions(storage);
    }

    @Test
    void missingRefererOfflineDeletedOrUnapprovedImagesCannotMintUrls() {
        assertThrows(ApiException.class, () -> controller.original(1L, null, new MockHttpServletRequest()));
        photo.setDeleted(true);
        assertThrows(ApiException.class, () -> controller.original(1L, null, request));
        photo.setDeleted(false); photo.setReviewStatus(ReviewStatus.DRAFT);
        assertThrows(ApiException.class, () -> controller.original(1L, null, request));
        photo.setReviewStatus(ReviewStatus.APPROVED);
        when(collections.findByIdAndDeletedFalseAndPublishStatus(3L, PublishStatus.PUBLISHED)).thenReturn(Optional.empty());
        assertThrows(ApiException.class, () -> controller.original(1L, null, request));
        verifyNoInteractions(storage);
    }

    @Test
    void publicDerivativeRouteCannotSignOriginalsOrOtherPaths() {
        PublicMediaController media = new PublicMediaController(storage);
        for (String kind : new String[]{"originals", "avatars", "..", "qujijing"}) {
            assertThrows(ApiException.class, () -> media.image(kind, "2026", "10", filename));
        }
        assertThrows(ApiException.class, () -> media.image("previews", "2026", "10", "../secret.jpg"));
        verifyNoInteractions(storage);
        assertEquals(302, media.image("previews", "2026", "10", filename).getStatusCode().value());
    }

    @Test
    void brandAssetsCanUsePngWithoutExpandingAccessToRawFilesOrOtherExtensions() {
        PublicMediaController media = new PublicMediaController(storage);
        String png = filename.replace(".jpg", ".png");
        var response = media.image("assets", "2026", "10", png);
        assertEquals(302, response.getStatusCode().value());
        assertEquals("no-store", response.getHeaders().getCacheControl());
        verify(storage).signedUrl("assets/2026/10/" + png);
        verify(storage, never()).localResource(anyString());
        clearInvocations(storage);
        assertThrows(ApiException.class, () -> media.image("originals", "2026", "10", png));
        assertThrows(ApiException.class, () -> media.image("previews", "2026", "10", png));
        assertThrows(ApiException.class, () -> media.image("assets", "2026", "10", "../private.png"));
        assertThrows(ApiException.class, () -> media.image("assets", "2026", "10", filename.replace(".jpg", ".svg")));
        verifyNoInteractions(storage);
    }
}
