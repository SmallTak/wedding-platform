package com.wedding.platform.shop.application;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LunarDatesTest {
    @Test
    void knownSolarDatesMatchTheAlmanac() {
        assertLunar(1900, 1, 31, 1900, 1, 1, false);
        assertLunar(1987, 11, 1, 1987, 9, 10, false);
        assertLunar(2023, 1, 22, 2023, 1, 1, false);
        assertLunar(2024, 2, 10, 2024, 1, 1, false);
        assertLunar(2025, 1, 29, 2025, 1, 1, false);
        assertLunar(2026, 2, 17, 2026, 1, 1, false);
        assertLunar(2024, 8, 10, 2024, 7, 7, false);
        assertLunar(2025, 6, 25, 2025, 6, 1, false);
        assertLunar(2025, 7, 24, 2025, 6, 30, false);
        assertLunar(2025, 7, 25, 2025, 6, 1, true);
        assertLunar(2026, 12, 7, 2026, 10, 29, false);
        assertNull(LunarDates.fromSolar(LocalDate.of(1900, 1, 30)));
    }

    @Test
    void qixiDatesAreLunarMonthSevenDaySeven() {
        List<LocalDate> qixi = List.of(
                LocalDate.of(2024, 8, 10), LocalDate.of(2025, 8, 29), LocalDate.of(2026, 8, 19),
                LocalDate.of(2027, 8, 8), LocalDate.of(2028, 8, 26), LocalDate.of(2029, 8, 16),
                LocalDate.of(2030, 8, 5), LocalDate.of(2031, 8, 24), LocalDate.of(2032, 8, 12),
                LocalDate.of(2033, 8, 1), LocalDate.of(2034, 8, 20), LocalDate.of(2035, 8, 10),
                LocalDate.of(2036, 8, 28), LocalDate.of(2037, 8, 17));
        for (LocalDate date : qixi) {
            LunarDates.Lunar lunar = LunarDates.fromSolar(date);
            assertEquals(7, lunar.month(), date.toString());
            assertEquals(7, lunar.day(), date.toString());
            assertFalse(lunar.leap(), date.toString());
        }
    }

    @Test
    void birthdayFollowsLunarMonthAndDay() {
        LocalDate today = LocalDate.of(2026, 12, 7);
        assertTrue(LunarDates.isBirthday(today, today));
        assertFalse(LunarDates.isBirthday(today.plusDays(1), today));
        assertTrue(LunarDates.isBirthday(today, LocalDate.of(2027, 11, 26)));
        assertFalse(LunarDates.isBirthday(today, LocalDate.of(2027, 12, 7)));
        assertFalse(LunarDates.isBirthday(null, today));
    }

    @Test
    void leapMonthIsNotTheRegularMonth() {
        LocalDate leapFirst = LocalDate.of(2025, 7, 25);
        LocalDate regularFirst = LocalDate.of(2025, 6, 25);
        LocalDate nextRegularFirst = LocalDate.of(2026, 7, 14);
        assertTrue(LunarDates.isBirthday(leapFirst, leapFirst));
        assertFalse(LunarDates.isBirthday(leapFirst, regularFirst));
        assertFalse(LunarDates.isBirthday(regularFirst, leapFirst));
        assertTrue(LunarDates.isBirthday(leapFirst, nextRegularFirst));
        assertTrue(LunarDates.isBirthday(regularFirst, nextRegularFirst));
        assertFalse(LunarDates.isBirthday(leapFirst, LocalDate.of(2026, 8, 12)));
    }

    @Test
    void dayThirtyFallsOnDayTwentyNineWhenTheMonthIsShorter() {
        LocalDate bornOnThirty = LocalDate.of(2024, 10, 2);
        assertTrue(LunarDates.isBirthday(bornOnThirty, LocalDate.of(2025, 10, 20)));
        assertFalse(LunarDates.isBirthday(bornOnThirty, LocalDate.of(2025, 10, 19)));
        assertTrue(LunarDates.isBirthday(bornOnThirty, LocalDate.of(2029, 10, 7)));
        assertFalse(LunarDates.isBirthday(bornOnThirty, LocalDate.of(2029, 10, 6)));

        LocalDate bornInLongLeap = LocalDate.of(2017, 8, 21);
        assertTrue(LunarDates.isBirthday(bornInLongLeap, LocalDate.of(2036, 8, 21)));
        assertTrue(LunarDates.isBirthday(bornInLongLeap, LocalDate.of(2025, 8, 22)));
        assertFalse(LunarDates.isBirthday(bornInLongLeap, LocalDate.of(2025, 7, 24)));
        assertTrue(LunarDates.isBirthday(bornInLongLeap, LocalDate.of(2026, 8, 12)));
        assertFalse(LunarDates.isBirthday(bornInLongLeap, LocalDate.of(2026, 8, 11)));
    }

    @Test
    void datesOutsideTheTableUseTheSolarAnniversary() {
        LocalDate born = LocalDate.of(1896, 5, 4);
        assertTrue(LunarDates.isBirthday(born, LocalDate.of(2000, 5, 4)));
        assertFalse(LunarDates.isBirthday(born, LocalDate.of(2000, 5, 5)));
        LocalDate leapDay = LocalDate.of(1896, 2, 29);
        assertTrue(LunarDates.isBirthday(leapDay, LocalDate.of(2023, 2, 28)));
        assertTrue(LunarDates.isBirthday(leapDay, LocalDate.of(2024, 2, 29)));
        assertFalse(LunarDates.isBirthday(leapDay, LocalDate.of(2024, 2, 28)));
    }

    private static void assertLunar(int year, int month, int day, int lunarYear, int lunarMonth, int lunarDay, boolean leap) {
        assertEquals(new LunarDates.Lunar(lunarYear, lunarMonth, lunarDay, leap),
                LunarDates.fromSolar(LocalDate.of(year, month, day)));
    }
}
