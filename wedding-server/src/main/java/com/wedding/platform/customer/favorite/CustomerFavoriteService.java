package com.wedding.platform.customer.favorite;

import com.wedding.platform.content.publication.application.PublicCollectionService;
import com.wedding.platform.content.publication.web.PublicCollectionDtos.CollectionSummary;
import com.wedding.platform.platform.web.ApiException;
import com.wedding.platform.shop.application.ShopService;
import com.wedding.platform.system.account.application.AccountService;
import com.wedding.platform.system.account.persistence.repository.SystemUserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CustomerFavoriteService {
    /** 首次收藏奖励积分（只发一次，金额集中在此方便调整）。 */
    static final int FIRST_FAVORITE_REWARD_POINTS = 5;
    static final String FIRST_FAVORITE_REWARD_REASON = "首次收藏奖励";

    private final CustomerFavoriteRepository favorites;
    private final PublicCollectionService collections;
    private final SystemUserRepository users;
    private final AccountService accounts;
    private final ShopService shop;

    public CustomerFavoriteService(CustomerFavoriteRepository favorites, PublicCollectionService collections,
                                   SystemUserRepository users, AccountService accounts, ShopService shop) {
        this.favorites = favorites; this.collections = collections; this.users = users; this.accounts = accounts;
        this.shop = shop;
    }
    public record Item(Long collectionId, CollectionSummary collection, boolean available, Instant favoritedAt) {}
    public record FavoritePage(List<Item> content, int page, int size, long totalElements, int totalPages) {}
    public record State(Long collectionId, boolean favorited) {}

    @Transactional(readOnly = true)
    public List<Long> ids(Long userId) { accounts.getUser(userId); return favorites.activeIds(userId); }

    @Transactional(readOnly = true)
    public FavoritePage list(Long userId, int page, int size) {
        return list(userId, page, size, null);
    }

    @Transactional(readOnly = true)
    public FavoritePage list(Long userId, int page, int size, Long categoryId) {
        accounts.getUser(userId);
        if (page < 0 || size < 1 || size > 60)
            throw new ApiException(HttpStatus.BAD_REQUEST, "PAGE_INVALID", "分页参数无效");
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id")));
        var result = categoryId == null
                ? favorites.findByUserIdAndDeletedFalse(userId, pageable)
                : favorites.findByUserIdAndCategory(userId, categoryId, pageable);
        var visible = collections.collectionsByIds(result.stream().map(CustomerFavorite::getCollectionId).toList())
                .stream().collect(Collectors.toMap(CollectionSummary::id, Function.identity()));
        // A favorite does not grant access to a work that has since become private or unpublished.
        var items = result.stream().map(f -> new Item(f.getCollectionId(), visible.get(f.getCollectionId()),
                visible.containsKey(f.getCollectionId()), f.getUpdatedAt())).toList();
        return new FavoritePage(items, page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public State set(Long userId, Long collectionId, boolean enabled) {
        // Serialize writes for an account, including the first insert and retries from two devices.
        users.lockById(userId).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_NOT_FOUND", "请重新登录"));
        accounts.getUser(userId);
        if (enabled && !collections.isPublicCollection(collectionId))
            throw new ApiException(HttpStatus.NOT_FOUND, "COLLECTION_NOT_FOUND", "该作品暂不可收藏");
        var current = favorites.findByUserIdAndCollectionId(userId, collectionId).orElse(null);
        if (current != null && current.isDeleted() == !enabled) return new State(collectionId, enabled);
        if (current == null && !enabled) return new State(collectionId, false);
        if (enabled && favorites.countByUserIdAndDeletedFalse(userId) >= 1000)
            throw new ApiException(HttpStatus.BAD_REQUEST, "FAVORITE_LIMIT", "最多收藏 1000 份作品，请先整理收藏");
        Instant now = Instant.now();
        if (current == null) {
            current = new CustomerFavorite(); current.setUserId(userId); current.setCollectionId(collectionId); current.setCreatedAt(now);
        }
        current.setDeleted(!enabled); current.setUpdatedAt(now); favorites.save(current);
        if (enabled) {
            // 首次收藏奖励：同一 reason 只发一次（grantSystemReward 内部按流水去重）
            shop.grantSystemReward(userId, FIRST_FAVORITE_REWARD_POINTS, FIRST_FAVORITE_REWARD_REASON);
        }
        return new State(collectionId, enabled);
    }
}
