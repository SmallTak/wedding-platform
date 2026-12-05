package com.wedding.platform.operations.inquiry.persistence.entity;

/** 咨询BudgetRange枚举。 */
public enum InquiryBudgetRange {
    BELOW_5000("5 千元以下"),
    FROM_5000_TO_20000("5 千至 2 万元"),
    FROM_20000_TO_50000("2 万至 5 万元"),
    FROM_50000_TO_100000("5 万至 10 万元"),
    ABOVE_100000("10 万元以上"),
    UNDECIDED("待沟通");

    private final String label;

    InquiryBudgetRange(String label) { this.label = label; }
    /**
     * 标注咨询BudgetRange。
     *
     * @return 字符串结果
     */
    public String label() { return label; }
}
