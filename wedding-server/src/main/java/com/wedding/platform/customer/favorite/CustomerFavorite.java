package com.wedding.platform.customer.favorite;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** 客户收藏实体，对应数据表 customer_favorite。 */
@Entity @Table(name = "customer_favorite") @Getter @Setter
public class CustomerFavorite {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "user_id", nullable = false) private Long userId;
    @Column(name = "collection_id", nullable = false) private Long collectionId;
    @Column(name = "is_deleted", nullable = false) private boolean deleted;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
}
