package com.wedding.platform.operations.inquiry.persistence.repository;

import com.wedding.platform.operations.inquiry.persistence.entity.InquiryCustomerEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface InquiryCustomerEventRepository extends JpaRepository<InquiryCustomerEvent, Long> {
    List<InquiryCustomerEvent> findAllByInquiryIdOrderByCreatedAtAscIdAsc(Long inquiryId);
}
