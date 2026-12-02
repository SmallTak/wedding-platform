package com.wedding.platform.operations.inquiry.lifecycle;
public interface InquiryLifecycleEventRepository extends org.springframework.data.jpa.repository.JpaRepository<InquiryLifecycleEvent,Long> {
 java.util.List<InquiryLifecycleEvent> findByInquiryIdOrderByIdAsc(Long inquiryId);
}
