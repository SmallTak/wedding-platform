package com.wedding.platform.operations.inquiry.persistence.repository;

import com.wedding.platform.operations.inquiry.persistence.entity.InquiryCustomerEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/** 咨询客户事件数据访问接口，负责咨询客户事件的持久化与查询。 */
public interface InquiryCustomerEventRepository extends JpaRepository<InquiryCustomerEvent, Long> {
    /**
     * 按咨询ID订单按已创建时间AscIDAsc查询查询全部。
     *
     * @param inquiryId 咨询ID
     * @return 咨询客户事件列表
     */
    List<InquiryCustomerEvent> findAllByInquiryIdOrderByCreatedAtAscIdAsc(Long inquiryId);
}
