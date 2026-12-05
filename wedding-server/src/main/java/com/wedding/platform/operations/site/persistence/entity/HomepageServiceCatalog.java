package com.wedding.platform.operations.site.persistence.entity;

import com.wedding.platform.platform.persistence.BaseBusinessEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 首页服务目录实体，对应数据表 homepage_service_catalog。 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "homepage_service_catalog")
public class HomepageServiceCatalog extends BaseBusinessEntity {
    @Column(name = "content_json", nullable = false, columnDefinition = "LONGTEXT")
    private String contentJson;
}
