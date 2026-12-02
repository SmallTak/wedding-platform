package com.wedding.platform.operations.inquiry.lifecycle;
public interface InquiryServiceRequestRepository extends org.springframework.data.jpa.repository.JpaRepository<InquiryServiceRequest,Long> {
 java.util.List<InquiryServiceRequest> findByInquiryIdOrderByIdDesc(Long inquiryId);
 boolean existsByInquiryIdAndTypeAndStatus(Long inquiryId,String type,String status);
}
