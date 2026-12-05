package com.wedding.platform.operations.inquiry.lifecycle;
/** 咨询服务请求数据访问接口，负责咨询服务请求的持久化与查询。 */
public interface InquiryServiceRequestRepository extends org.springframework.data.jpa.repository.JpaRepository<InquiryServiceRequest,Long> {
 /**
  * 按咨询ID查询咨询服务请求，并按ID降序排序。
  *
  * @param inquiryId 咨询ID
  * @return 列表
  */
 java.util.List<InquiryServiceRequest> findByInquiryIdOrderByIdDesc(Long inquiryId);
 /**
  * 按咨询ID和类型和状态判断是否存在咨询服务请求。
  *
  * @param inquiryId 咨询ID
  * @param type 类型
  * @param status 状态
  * @return 是否成功
  */
 boolean existsByInquiryIdAndTypeAndStatus(Long inquiryId,String type,String status);
}
