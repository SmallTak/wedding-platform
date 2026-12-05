package com.wedding.platform.operations.inquiry.lifecycle;
import jakarta.persistence.*;
import java.time.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
/** 咨询生命周期实体，对应数据表 inquiry_lifecycle。 */
@Entity @Table(name="inquiry_lifecycle")
public class InquiryLifecycle {
 @Id
 @Column(name="inquiry_id", columnDefinition="BIGINT")
 public Long inquiryId;
 @Version
 @Column(name="version", columnDefinition="BIGINT")
 public Long version;
 @Column(name="status", columnDefinition="VARCHAR(20)")
 public String status = "OPEN";
 @Column(name="current_quote_id", columnDefinition="BIGINT")
 public Long currentQuoteId;
 @Column(name="accepted_quote_id", columnDefinition="BIGINT")
 public Long acceptedQuoteId;
 @Column(name="schedule_status", columnDefinition="VARCHAR(20)")
 public String scheduleStatus = "UNVERIFIED";
 @Column(name="event_date", columnDefinition="DATE")
 public LocalDate eventDate;
 @Column(name="location_text", columnDefinition="VARCHAR(300)")
 public String locationText;
 @Column(name="schedule_note", columnDefinition="TEXT")
 public String scheduleNote;
 @JdbcTypeCode(SqlTypes.TIMESTAMP)
 @Column(name="schedule_confirmed_at", columnDefinition="DATETIME(6)")
 public Instant scheduleConfirmedAt;
 @Column(name="execution_status", columnDefinition="VARCHAR(20)")
 public String executionStatus = "NOT_STARTED";
 @JdbcTypeCode(SqlTypes.TIMESTAMP)
 @Column(name="scheduled_at", columnDefinition="DATETIME(6)")
 public Instant scheduledAt;
 @Column(name="arrangements", columnDefinition="TEXT")
 public String arrangements;
 @Column(name="internal_note", columnDefinition="TEXT")
 public String internalNote;
 @JdbcTypeCode(SqlTypes.TIMESTAMP)
 @Column(name="completed_at", columnDefinition="DATETIME(6)")
 public Instant completedAt;
 @JdbcTypeCode(SqlTypes.TIMESTAMP)
 @Column(name="updated_at", columnDefinition="DATETIME(6)")
 public Instant updatedAt;
}
