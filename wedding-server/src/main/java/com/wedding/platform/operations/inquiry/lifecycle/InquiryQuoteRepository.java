package com.wedding.platform.operations.inquiry.lifecycle;
/** 咨询报价数据访问接口，负责咨询报价的持久化与查询。 */
public interface InquiryQuoteRepository extends org.springframework.data.jpa.repository.JpaRepository<InquiryQuote,Long> {
 /**
  * 按咨询ID查询咨询报价，并按版本编号降序排序。
  *
  * @param inquiryId 咨询ID
  * @return 列表
  */
 java.util.List<InquiryQuote> findByInquiryIdOrderByVersionNoDesc(Long inquiryId);
}
