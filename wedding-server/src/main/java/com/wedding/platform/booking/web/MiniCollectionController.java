package com.wedding.platform.booking.web;
import com.wedding.platform.booking.application.MiniCollectionService;
import com.wedding.platform.content.publication.web.PublicCollectionDtos.CollectionDetail;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
/** 小程序作品集接口控制器，提供小程序作品集相关的 HTTP 接口。 */
@RestController @RequestMapping("/api/public/mini/collections")
public class MiniCollectionController {
    private final MiniCollectionService service;
    /**
     * 构造小程序作品集控制器。
     *
     * @param service 小程序作品集服务
     */
    public MiniCollectionController(MiniCollectionService service) {this.service=service;}
    /**
     * 查询小程序作品集详情。
     *
     * @param id ID
     * @return 作品集详情响应
     */
    @GetMapping("/{id}") public ResponseEntity<CollectionDetail> detail(@PathVariable Long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.detail(id));
    }
}
