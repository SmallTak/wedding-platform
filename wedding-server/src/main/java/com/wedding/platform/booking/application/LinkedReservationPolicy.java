package com.wedding.platform.booking.application;

import com.wedding.platform.booking.persistence.ReservationOrder;

/** The lifecycle module owns business prerequisites; booking owns the financial ledger. */
public interface LinkedReservationPolicy {
    /** Serialize lifecycle transitions and linked order actions before taking an order lock. */
    void lock(Long inquiryId);
    /** Check the accepted quote, verified date, stage and outstanding obligations. */
    void assertPayable(ReservationOrder order);
}
