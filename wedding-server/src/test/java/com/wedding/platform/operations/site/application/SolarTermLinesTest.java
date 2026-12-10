package com.wedding.platform.operations.site.application;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SolarTermLinesTest {
    @Test void lidongAndDaxueUseTheSharedLines() {
        var lidong = SolarTermLines.on(LocalDate.of(2026, 11, 7));
        assertEquals("立冬", lidong.name());
        assertEquals("唇色可以深一点", lidong.line());

        var daxue = SolarTermLines.on(LocalDate.of(2026, 12, 7));
        assertEquals("大雪", daxue.name());
        assertEquals("屋里的灯黄，妆就暖", daxue.line());
    }

    @Test void qixiOverridesTheSolarTermThatDay() {
        var qixi = SolarTermLines.on(LocalDate.of(2026, 8, 19));
        assertEquals("七夕", qixi.name());
        assertEquals("把喜欢的那件收进灵感册", qixi.line());
        assertNull(SolarTermLines.on(LocalDate.of(2026, 8, 18)).line());
    }

    @Test void onlyOnTheTermDayItself() {
        assertNull(SolarTermLines.on(LocalDate.of(2026, 1, 4)).line());
        assertEquals("小寒", SolarTermLines.on(LocalDate.of(2026, 1, 5)).name());
        assertNull(SolarTermLines.on(LocalDate.of(2026, 12, 8)).line());
        assertNull(SolarTermLines.on(LocalDate.of(2026, 12, 10)).line());
        assertNull(SolarTermLines.on(LocalDate.of(2026, 12, 20)).line());
        assertEquals("冬至", SolarTermLines.on(LocalDate.of(2026, 12, 21)).name());
    }
}
