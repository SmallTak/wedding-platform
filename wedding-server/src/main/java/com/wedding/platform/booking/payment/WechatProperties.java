package com.wedding.platform.booking.payment;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
/** 微信配置属性，绑定微信相关配置项。 */
@Getter @Setter @Component @ConfigurationProperties(prefix="app.wechat")
public class WechatProperties {
    private String appId = "";
    private String appSecret = "";
    private boolean payEnabled;
    private String merchantId = "";
    private String merchantSerialNumber = "";
    private String privateKeyPath = "";
    private String publicKeyPath = "";
    private String publicKeyId = "";
    private String apiV3Key = "";
    private String notifyBaseUrl = "";
}
