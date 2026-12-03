package com.wedding.platform.system.account.persistence.repository;

import com.wedding.platform.system.account.persistence.entity.SystemUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SystemUserRepository extends JpaRepository<SystemUser, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT u FROM SystemUser u WHERE u.id = :id")
    Optional<SystemUser> lockById(@org.springframework.data.repository.query.Param("id") Long id);

    Optional<SystemUser> findByMobileAndDeletedFalse(String mobile);

    boolean existsByMobile(String mobile);

    boolean existsByAccountTypeAndDeletedFalse(String accountType);

    List<SystemUser> findAllByAccountTypeAndDeletedFalseOrderByCreatedAtDesc(String accountType);
    long countByAccountTypeAndDeletedFalse(String accountType);
}
