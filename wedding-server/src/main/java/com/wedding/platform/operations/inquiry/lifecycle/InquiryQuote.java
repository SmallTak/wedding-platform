package com.wedding.platform.operations.inquiry.lifecycle;
import jakarta.persistence.*;
import java.time.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
/** 咨询报价实体，对应数据表 inquiry_quote。 */
@Entity @Table(name="inquiry_quote")
public class InquiryQuote {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
 @Column(name="id", columnDefinition="BIGINT")
 public Long id;
 @Column(name="inquiry_id", columnDefinition="BIGINT")
 public Long inquiryId;
 @Column(name="version_no", columnDefinition="INT")
 public int versionNo;
 @Column(name="title", columnDefinition="VARCHAR(200)")
 public String title;
 @Column(name="scope", columnDefinition="TEXT")
 public String scope;
 @Column(name="exclusions", columnDefinition="TEXT")
 public String exclusions;
 @Column(name="total_fen", columnDefinition="INT")
 public int totalFen;
 @Column(name="booking_fen", columnDefinition="INT")
 public int bookingFen;
 @Column(name="terms", columnDefinition="TEXT")
 public String terms;
 @JdbcTypeCode(SqlTypes.TIMESTAMP)
 @Column(name="valid_until", columnDefinition="DATETIME(6)")
 public Instant validUntil;
 @Column(name="event_date", columnDefinition="DATE")
 public LocalDate eventDate;
 @Column(name="location_text", columnDefinition="VARCHAR(300)")
 public String locationText;
 @JdbcTypeCode(SqlTypes.TIMESTAMP)
 @Column(name="published_at", columnDefinition="DATETIME(6)")
 public Instant publishedAt;
 @JdbcTypeCode(SqlTypes.TIMESTAMP)
 @Column(name="confirmed_at", columnDefinition="DATETIME(6)")
 public Instant confirmedAt;
}
