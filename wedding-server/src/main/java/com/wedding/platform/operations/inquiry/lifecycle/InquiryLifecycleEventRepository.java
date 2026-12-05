package com.wedding.platform.operations.inquiry.lifecycle;
/** 咨询生命周期事件数据访问接口，负责咨询生命周期事件的持久化与查询。 */
public interface InquiryLifecycleEventRepository extends org.springframework.data.jpa.repository.JpaRepository<InquiryLifecycleEvent,Long> {
 /**
  * 按咨询ID查询咨询生命周期事件，并按ID升序排序。
  *
  * @param inquiryId 咨询ID
  * @return 列表
  */
 java.util.List<InquiryLifecycleEvent> findByInquiryIdOrderByIdAsc(Long inquiryId);
}
