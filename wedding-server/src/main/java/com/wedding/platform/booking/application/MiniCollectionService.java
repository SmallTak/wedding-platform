package com.wedding.platform.booking.application;
import com.wedding.platform.content.publication.application.PublicCollectionService;
import com.wedding.platform.content.publication.web.PublicCollectionDtos.*;
import com.wedding.platform.content.media.persistence.repository.*;
import com.wedding.platform.platform.file.*;
import com.wedding.platform.platform.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
/** 小程序作品集业务服务，处理小程序作品集相关业务逻辑。 */
@Service
public class MiniCollectionService {
    private final PublicCollectionService collections;
    private final CollectionPhotoRepository photos;
    private final MediaAssetRepository assets;
    private final MediaStorage storage;
    private final BrandedImagePathResolver branded;
    /**
     * 构造小程序作品集服务。
     *
     * @param collections 公开作品集服务
     * @param photos 照片
     * @param assets 资源列表
     * @param storage 存储
     * @param branded 品牌化
     */
    public MiniCollectionService(PublicCollectionService collections,CollectionPhotoRepository photos,MediaAssetRepository assets,
        MediaStorage storage,BrandedImagePathResolver branded) {
        this.collections=collections;this.photos=photos;this.assets=assets;this.storage=storage;this.branded=branded;
    }
    /**
     * 查询小程序作品集详情。
     *
     * @param id ID
     * @return 作品集详情
     */
    @Transactional(readOnly=true)
    public CollectionDetail detail(Long id) {
        if(!collections.isPublicCollection(id)) throw new ApiException(HttpStatus.NOT_FOUND,"PUBLIC_COLLECTION_NOT_FOUND","作品已下架或不可公开访问");
        var detail=collections.collection(id,null);
        var signed=detail.photos().stream().map(p->{
            var asset=photos.findById(p.id()).flatMap(photo->assets.findById(photo.getAssetId()))
                .filter(a->!Boolean.TRUE.equals(a.getDeleted()) && "SUCCESS".equals(a.getProcessStatus()));
            if(asset.isEmpty()) return null;
            String url=asset.flatMap(a->storage.signedUrl(branded.relativePath(a.getOriginalPath())))
                .map(Object::toString).orElse(p.previewUrl());
            return new PublicPhoto(p.id(),p.width(),p.height(),url,p.previewUrl(),p.thumbnailUrl(),p.sortOrder(),p.compareGroup(),p.compareRole());
        }).filter(java.util.Objects::nonNull).toList();
        return new CollectionDetail(detail.collection(),signed,detail.inquirySourceAvailable(),detail.afterLine());
    }
}
