package com.wedding.platform.system.account.persistence.repository;

import com.wedding.platform.system.account.persistence.entity.SystemUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 系统用户数据访问接口，负责系统用户的持久化与查询。 */
public interface SystemUserRepository extends JpaRepository<SystemUser, Long> {

    /**
     * 加锁系统用户。
     *
     * @param PESSIMISTIC_WRITE PESSIMISTIC写入
     * @return 结果
     */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT u FROM SystemUser u WHERE u.id = :id")
    Optional<SystemUser> lockById(@org.springframework.data.repository.query.Param("id") Long id);

    /**
     * 按手机号和未删除查询系统用户。
     *
     * @param mobile 手机号
     * @return 系统用户（可能为空）
     */
    Optional<SystemUser> findByMobileAndDeletedFalse(String mobile);

    /**
     * 按手机号判断是否存在系统用户。
     *
     * @param mobile 手机号
     * @return 是否成功
     */
    boolean existsByMobile(String mobile);

    /**
     * 按账号类型和未删除判断是否存在系统用户。
     *
     * @param accountType 账号类型
     * @return 是否成功
     */
    boolean existsByAccountTypeAndDeletedFalse(String accountType);

    /**
     * 按账号类型和已删除False订单按已创建时间Desc查询查询全部。
     *
     * @param accountType 账号类型
     * @return 系统用户列表
     */
    List<SystemUser> findAllByAccountTypeAndDeletedFalseOrderByCreatedAtDesc(String accountType);

    List<SystemUser> findAllByAccountTypeInAndDeletedFalseOrderByCreatedAtDesc(java.util.Collection<String> accountTypes);
    /**
     * 按账号类型和未删除统计数量系统用户。
     *
     * @param accountType 账号类型
     * @return 数量
     */
    long countByAccountTypeAndDeletedFalse(String accountType);
}
