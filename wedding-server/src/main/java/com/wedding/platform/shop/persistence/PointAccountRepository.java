package com.wedding.platform.shop.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/** 积分账号数据访问接口，负责积分账号的持久化与查询。 */
public interface PointAccountRepository extends JpaRepository<PointAccount, Long> {

    /**
     * 加锁积分账号。
     *
     * @param userId 用户ID
     * @return 积分账号（可能为空）
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from PointAccount a where a.userId = :userId")
    Optional<PointAccount> lock(@Param("userId") Long userId);
}
