package com.wedding.platform.booking.web;
import com.wedding.platform.booking.application.MiniCollectionService;
import com.wedding.platform.content.publication.web.PublicCollectionDtos.CollectionDetail;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/public/mini/collections")
public class MiniCollectionController {
    private final MiniCollectionService service;
    public MiniCollectionController(MiniCollectionService service) {this.service=service;}
    @GetMapping("/{id}") public ResponseEntity<CollectionDetail> detail(@PathVariable Long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.detail(id));
    }
}
