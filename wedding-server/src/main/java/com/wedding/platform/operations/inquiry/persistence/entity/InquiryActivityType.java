package com.wedding.platform.operations.inquiry.persistence.entity;

/** 咨询Activity类型枚举。 */
public enum InquiryActivityType {
    OPENING_CEREMONY("商业活动", "开业盛典"),
    BRAND_ROADSHOW("商业活动", "品牌活动"),
    COMPANY_ANNUAL("商业活动", "企业年会"),
    ANNIVERSARY("商业活动", "周年庆典"),
    WEDDING("人生喜事", "婚礼定制"),
    ENGAGEMENT_PROPOSAL("人生喜事", "订婚与求婚"),
    BABY_BANQUET("人生喜事", "宝宝庆生"),
    GRADUATION_BANQUET("人生喜事", "升学庆祝"),
    BIRTHDAY_PARTY("人生喜事", "生日庆祝"),
    SPECIAL_CEREMONY("惊喜策划", "专属惊喜"),
    VEHICLE_DELIVERY("惊喜策划", "提车仪式"),
    ROMANTIC_CONFESSION("惊喜策划", "告白布置"),
    STAGE_TRUSS("专项服务", "舞台搭建"),
    BALLOON_STYLING("专项服务", "气球布置"),
    FLOWER_BOUQUET("专项服务", "定制花束"),
    OTHER("其他", "其他需求");

    private final String group;
    private final String label;

    InquiryActivityType(String group, String label) {
        this.group = group;
        this.label = label;
    }

    /**
     * 分组咨询Activity类型。
     *
     * @return 字符串结果
     */
    public String group() { return group; }
    /**
     * 标注咨询Activity类型。
     *
     * @return 字符串结果
     */
    public String label() { return label; }
}
