package com.wedding.platform.operations.inquiry.lifecycle;
/** 咨询生命周期Command数据访问接口，负责咨询生命周期Command的持久化与查询。 */
public interface InquiryLifecycleCommandRepository extends org.springframework.data.jpa.repository.JpaRepository<InquiryLifecycleCommand,Long> {
 /**
  * 按咨询ID和ActorID和请求ID查询咨询生命周期Command。
  *
  * @param inquiryId 咨询ID
  * @param actorId actorID
  * @param requestId 请求ID
  * @return 结果
  */
 java.util.Optional<InquiryLifecycleCommand> findByInquiryIdAndActorIdAndRequestId(Long inquiryId,Long actorId,String requestId);
}
