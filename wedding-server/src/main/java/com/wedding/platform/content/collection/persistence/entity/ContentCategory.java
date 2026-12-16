package com.wedding.platform.content.collection.persistence.entity;

import com.wedding.platform.platform.persistence.BaseBusinessEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 内容分类实体，对应数据表 content_category。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "content_category")
public class ContentCategory extends BaseBusinessEntity {

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder;

    @Column(nullable = false, length = 32)
    private String status;

    /** 是否在首页项目中展示；沙龙等只后台可选的分类为 false。 */
    @Column(name = "show_on_home", nullable = false)
    private Boolean showOnHome = true;

    /** 这个分类的作品没写自己的一句时，妆后用这句。 */
    @Column(name = "after_line", length = 40)
    private String afterLine;
}
