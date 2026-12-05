package com.wedding.platform.operations.inquiry.persistence.entity;

/** 站点访问状态枚举。 */
public enum SiteVisitStatus {
    NOT_REQUESTED("未申请"),
    REQUESTED("待安排"),
    SCHEDULED("已安排"),
    COMPLETED("已完成"),
    CANCELLED("已取消");

    private final String label;

    SiteVisitStatus(String label) { this.label = label; }
    /**
     * 标注站点访问。
     *
     * @return 字符串结果
     */
    public String label() { return label; }
}
