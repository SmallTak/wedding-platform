package com.wedding.platform.operations.site.application;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

/**
 * 首页一行小字。二十四节气按公历月日的常用交节日起算（上海时区），
 * 不追交节的具体时刻。七夕是农历七月初七，按下表覆盖当天的节气；
 * 表收到 2037 年，之后回到节气那一句。
 */
public final class SolarTermLines {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    /** 官网和小程序共用。 */
    public record Line(String name, String line) {}

    private record Term(int month, int day, String name, String line) {}

    private static final Term[] TERMS = {
            new Term(1, 5, "小寒", "把围巾的颜色留到唇上"),
            new Term(1, 20, "大寒", "今天适合一件暖一点的妆"),
            new Term(2, 4, "立春", "眉梢可以软一点"),
            new Term(2, 18, "雨水", "妆面清一点，像刚洗过的天"),
            new Term(3, 5, "惊蛰", "眼尾醒一醒"),
            new Term(3, 20, "春分", "一半干净，一半甜"),
            new Term(4, 5, "清明", "淡一点，也记得住"),
            new Term(4, 20, "谷雨", "花色可以贴着皮肤"),
            new Term(5, 5, "立夏", "把喜欢的颜色留在袖口"),
            new Term(5, 21, "小满", "唇色刚好，不必再加"),
            new Term(6, 5, "芒种", "头发别起来，露出耳朵"),
            new Term(6, 21, "夏至", "白日长，妆可以轻"),
            new Term(7, 7, "小暑", "遮一下晒痕就好"),
            new Term(7, 23, "大暑", "底妆薄一点，让皮肤呼吸"),
            new Term(8, 7, "立秋", "袖口的颜色可以带到眼下"),
            new Term(8, 23, "处暑", "热退了，红可以回来"),
            new Term(9, 7, "白露", "早上的光很干净"),
            new Term(9, 23, "秋分", "白天和夜里，各留一种红"),
            new Term(10, 8, "寒露", "指尖凉了，唇可以暖"),
            new Term(10, 23, "霜降", "这一季的红，适合夜里"),
            new Term(11, 7, "立冬", "唇色可以深一点"),
            new Term(11, 22, "小雪", "第一场雪的日子，妆淡一点"),
            new Term(12, 7, "大雪", "屋里的灯黄，妆就暖"),
            new Term(12, 21, "冬至", "夜最长，把喜欢的颜色留到明天"),
    };

    /** 农历七月初七的公历日期，对照香港天文台与万年历，收到 2037。 */
    private static final Set<LocalDate> QIXI = Set.of(
            LocalDate.of(2024, 8, 10),
            LocalDate.of(2025, 8, 29),
            LocalDate.of(2026, 8, 19),
            LocalDate.of(2027, 8, 8),
            LocalDate.of(2028, 8, 26),
            LocalDate.of(2029, 8, 16),
            LocalDate.of(2030, 8, 5),
            LocalDate.of(2031, 8, 24),
            LocalDate.of(2032, 8, 12),
            LocalDate.of(2033, 8, 1),
            LocalDate.of(2034, 8, 20),
            LocalDate.of(2035, 8, 10),
            LocalDate.of(2036, 8, 28),
            LocalDate.of(2037, 8, 17)
    );

    private SolarTermLines() {}

    public static Line today() {
        return on(LocalDate.now(ZONE));
    }

    public static Line on(LocalDate date) {
        if (QIXI.contains(date)) {
            return new Line("七夕", "把喜欢的那件收进灵感册");
        }
        Term current = TERMS[TERMS.length - 1];
        int monthDay = date.getMonthValue() * 100 + date.getDayOfMonth();
        for (Term term : TERMS) {
            if (monthDay >= term.month * 100 + term.day) {
                current = term;
            }
        }
        return new Line(current.name, current.line);
    }
}
