package com.wedding.platform.operations.inquiry.lifecycle;
public interface InquiryLifecycleCommandRepository extends org.springframework.data.jpa.repository.JpaRepository<InquiryLifecycleCommand,Long> {
 java.util.Optional<InquiryLifecycleCommand> findByInquiryIdAndActorIdAndRequestId(Long inquiryId,Long actorId,String requestId);
}
