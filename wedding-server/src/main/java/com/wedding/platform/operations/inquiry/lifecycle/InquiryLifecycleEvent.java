package com.wedding.platform.operations.inquiry.lifecycle;
import jakarta.persistence.*;
import java.time.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
/** 咨询生命周期事件实体，对应数据表 inquiry_lifecycle_event。 */
@Entity @Table(name="inquiry_lifecycle_event")
public class InquiryLifecycleEvent {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
 @Column(name="id", columnDefinition="BIGINT")
 public Long id;
 @Column(name="inquiry_id", columnDefinition="BIGINT")
 public Long inquiryId;
 @Column(name="type", columnDefinition="VARCHAR(40)")
 public String type;
 @Column(name="message", columnDefinition="TEXT")
 public String message;
 @JdbcTypeCode(SqlTypes.TIMESTAMP)
 @Column(name="created_at", columnDefinition="DATETIME(6)")
 public Instant createdAt;
}
