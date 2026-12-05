package com.wedding.platform.operations.feedback.persistence.repository;

import com.wedding.platform.operations.feedback.persistence.entity.FeedbackReply;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 反馈回复数据访问接口，负责反馈回复的持久化与查询。 */
public interface FeedbackReplyRepository extends JpaRepository<FeedbackReply, Long> {

    /**
     * 按反馈ID和未删除查询反馈回复。
     *
     * @param feedbackId 反馈ID
     * @return 反馈回复（可能为空）
     */
    Optional<FeedbackReply> findByFeedbackIdAndDeletedFalse(Long feedbackId);

    /**
     * 按反馈ID在范围内和未删除查询查询全部。
     *
     * @param feedbackIds 反馈ID列表
     * @return 反馈回复列表
     */
    List<FeedbackReply> findAllByFeedbackIdInAndDeletedFalse(List<Long> feedbackIds);
}
