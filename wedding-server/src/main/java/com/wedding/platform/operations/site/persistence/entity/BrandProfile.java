package com.wedding.platform.operations.site.persistence.entity;

import com.wedding.platform.platform.persistence.BaseBusinessEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 品牌资料实体，对应数据表 brand_profile。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "brand_profile")
public class BrandProfile extends BaseBusinessEntity {

    @Column(name = "content_json", nullable = false, columnDefinition = "LONGTEXT")
    private String contentJson;
}
