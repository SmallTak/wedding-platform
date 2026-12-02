package com.wedding.platform.operations.inquiry.application;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.assertEquals;

class InquiryTaskWindowTests {
    @Test
    void sevenNaturalDaysUseShanghaiMidnightRatherThanUtcOrRollingHours() {
        assertEquals(LocalDateTime.parse("2026-10-18T00:00:00"),
                ConsultationLeadService.visitWindowEnd(Instant.parse("2026-10-11T15:59:59Z")));
        assertEquals(LocalDateTime.parse("2026-10-19T00:00:00"),
                ConsultationLeadService.visitWindowEnd(Instant.parse("2026-10-11T16:00:00Z")));
    }
}
