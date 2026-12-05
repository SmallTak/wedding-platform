package com.wedding.platform.booking.persistence;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
/** 预约设置实体，对应数据表 reservation_settings。 */
@Getter @Setter @Entity @Table(name = "reservation_settings")
public class ReservationSettings {
    @Id private Long id;
    @Column(nullable = false) private Boolean enabled;
    @Column(name = "amount_fen", nullable = false) private Integer amountFen;
    @Column(name = "payment_label", nullable = false, length = 40) private String paymentLabel;
    @Column(nullable = false, columnDefinition = "TEXT") private String terms;
    @Version private Long version;
}
