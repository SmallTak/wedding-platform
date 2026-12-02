package com.wedding.platform.content.media.web;

import com.wedding.platform.content.media.application.PhotoUploadService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/collections/{collectionId}/photo-uploads")
@PreAuthorize("hasAuthority('/content/collections')")
public class PhotoUploadController {
    private final PhotoUploadService uploads;
    public PhotoUploadController(PhotoUploadService uploads) { this.uploads = uploads; }
    private Long uid(Jwt jwt) { return Long.valueOf(jwt.getClaimAsString("uid")); }

    @PostMapping
    public ResponseEntity<PhotoUploadDtos.UploadGrant> create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId,
            @Valid @RequestBody PhotoUploadDtos.CreateRequest request, HttpServletRequest http) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(uploads.create(uid(jwt), collectionId, request, http.getRemoteAddr()));
    }
    @GetMapping
    public List<PhotoUploadDtos.JobResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId) {
        return uploads.list(uid(jwt), collectionId);
    }
    @GetMapping("/{id}")
    public PhotoUploadDtos.JobResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId, @PathVariable String id) {
        return uploads.get(uid(jwt), collectionId, id);
    }
    @PostMapping("/{id}/authorize")
    public ResponseEntity<PhotoUploadDtos.UploadGrant> renew(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId, @PathVariable String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(uploads.renew(uid(jwt), collectionId, id));
    }
    @PostMapping("/{id}/complete")
    public PhotoUploadDtos.JobResponse complete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId, @PathVariable String id) {
        return uploads.complete(uid(jwt), collectionId, id);
    }
    @PostMapping("/{id}/retry")
    public PhotoUploadDtos.JobResponse retry(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId, @PathVariable String id) {
        return uploads.retry(uid(jwt), collectionId, id);
    }
    @DeleteMapping("/{id}")
    public void cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long collectionId, @PathVariable String id) {
        uploads.cancel(uid(jwt), collectionId, id);
    }
}
