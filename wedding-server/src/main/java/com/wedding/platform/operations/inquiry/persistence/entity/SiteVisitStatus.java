package com.wedding.platform.operations.inquiry.persistence.entity;

public enum SiteVisitStatus {
    NOT_REQUESTED("未申请"),
    REQUESTED("待安排"),
    SCHEDULED("已安排"),
    COMPLETED("已完成"),
    CANCELLED("已取消");

    private final String label;

    SiteVisitStatus(String label) { this.label = label; }
    public String label() { return label; }
}
