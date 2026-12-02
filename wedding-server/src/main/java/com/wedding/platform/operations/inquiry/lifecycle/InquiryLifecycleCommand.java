package com.wedding.platform.operations.inquiry.lifecycle;
import jakarta.persistence.*;
import java.time.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
@Entity @Table(name="inquiry_lifecycle_command")
public class InquiryLifecycleCommand {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
 @Column(name="id", columnDefinition="BIGINT")
 public Long id;
 @Column(name="inquiry_id", columnDefinition="BIGINT")
 public Long inquiryId;
 @Column(name="actor_id", columnDefinition="BIGINT")
 public Long actorId;
 @Column(name="request_id", columnDefinition="VARCHAR(64)")
 public String requestId;
 @Column(name="request_hash", columnDefinition="VARCHAR(64)")
 public String requestHash;
 @Column(name="result_order_no", columnDefinition="VARCHAR(64)")
 public String resultOrderNo;
 @JdbcTypeCode(SqlTypes.TIMESTAMP)
 @Column(name="created_at", columnDefinition="DATETIME(6)")
 public Instant createdAt;
}
