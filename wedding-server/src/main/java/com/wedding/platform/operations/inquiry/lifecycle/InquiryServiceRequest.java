package com.wedding.platform.operations.inquiry.lifecycle;
import jakarta.persistence.*;
import java.time.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
/** 咨询服务请求实体，对应数据表 inquiry_service_request。 */
@Entity @Table(name="inquiry_service_request")
public class InquiryServiceRequest {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
 @Column(name="id", columnDefinition="BIGINT")
 public Long id;
 @Column(name="inquiry_id", columnDefinition="BIGINT")
 public Long inquiryId;
 @Column(name="type", columnDefinition="VARCHAR(20)")
 public String type;
 @Column(name="status", columnDefinition="VARCHAR(20)")
 public String status;
 @Column(name="reason", columnDefinition="TEXT")
 public String reason;
 @Column(name="requested_date", columnDefinition="DATE")
 public LocalDate requestedDate;
 @Column(name="reply", columnDefinition="TEXT")
 public String reply;
 @JdbcTypeCode(SqlTypes.TIMESTAMP)
 @Column(name="created_at", columnDefinition="DATETIME(6)")
 public Instant createdAt;
 @JdbcTypeCode(SqlTypes.TIMESTAMP)
 @Column(name="handled_at", columnDefinition="DATETIME(6)")
 public Instant handledAt;
}
