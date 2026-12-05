package com.wedding.platform.booking.persistence;
import org.springframework.data.jpa.repository.JpaRepository;
/** 预约设置数据访问接口，负责预约设置的持久化与查询。 */
public interface ReservationSettingsRepository extends JpaRepository<ReservationSettings, Long> { }
