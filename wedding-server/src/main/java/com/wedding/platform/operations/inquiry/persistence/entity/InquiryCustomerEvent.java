package com.wedding.platform.operations.inquiry.persistence.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/** 咨询客户事件实体，对应数据表 inquiry_customer_event。 */
@Getter @Setter @Entity @Table(name="inquiry_customer_event")
public class InquiryCustomerEvent {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="inquiry_id",nullable=false) private Long inquiryId;
    @Enumerated(EnumType.STRING) @Column(name="follow_status",nullable=false,length=32) private InquiryFollowStatus followStatus;
    @Column(nullable=false,length=2000) private String message;
    @Column(name="created_at",nullable=false) private Instant createdAt;
}
