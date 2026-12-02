package com.wedding.platform.booking.application;
import com.wedding.platform.booking.payment.PaymentGateway;
import com.wedding.platform.booking.persistence.ReservationOrderRepository;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.*;
import org.springframework.data.domain.PageRequest;
@Configuration @EnableScheduling
public class ReservationReconciler {
    private final ReservationService service;
    private final ReservationOrderRepository orders;
    private final PaymentGateway gateway;
    public ReservationReconciler(ReservationService service, ReservationOrderRepository orders, PaymentGateway gateway) {
        this.service=service;this.orders=orders;this.gateway=gateway;
    }
    @Scheduled(fixedDelayString="${app.wechat.reconcile-delay-ms:60000}", initialDelayString="${app.wechat.reconcile-delay-ms:60000}")
    public void reconcile() {
        if(!gateway.ready()) return;
        for(String no:orders.reconciliationCandidates(PageRequest.of(0,50))) {
            try {service.markReconciliationAttempt(no);service.reconcile(no);}
            catch(RuntimeException e) {LoggerFactory.getLogger(getClass()).warn("Reservation {} awaits payment reconciliation",no);}
        }
    }
}
