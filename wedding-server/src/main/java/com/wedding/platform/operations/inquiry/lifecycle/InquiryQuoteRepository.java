package com.wedding.platform.operations.inquiry.lifecycle;
public interface InquiryQuoteRepository extends org.springframework.data.jpa.repository.JpaRepository<InquiryQuote,Long> {
 java.util.List<InquiryQuote> findByInquiryIdOrderByVersionNoDesc(Long inquiryId);
}
