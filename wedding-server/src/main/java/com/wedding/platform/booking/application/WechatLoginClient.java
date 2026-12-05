package com.wedding.platform.booking.application;
import com.wedding.platform.booking.payment.WechatProperties;
import com.wedding.platform.platform.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
/** 微信登录客户端，封装对微信登录外部接口的调用。 */
@Component
public class WechatLoginClient {
    private final WechatProperties properties;
    private final ObjectMapper mapper;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    /**
     * 构造微信登录客户端。
     *
     * @param properties 微信配置属性
     * @param mapper 对象映射器
     */
    public WechatLoginClient(WechatProperties properties, ObjectMapper mapper) { this.properties=properties; this.mapper=mapper; }
    /**
     * 交换微信登录。
     *
     * @param code 编码
     * @return 字符串结果
     */
    public String exchange(String code) {
        if (properties.getAppId().isBlank() || properties.getAppSecret().isBlank())
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"WECHAT_LOGIN_UNAVAILABLE","微信登录尚未开通");
        try {
            String url="https://api.weixin.qq.com/sns/jscode2session?appid="+enc(properties.getAppId())+"&secret="+enc(properties.getAppSecret())
                +"&js_code="+enc(code)+"&grant_type=authorization_code";
            var response=client.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()!=200) throw new IllegalStateException();
            var json=mapper.readTree(response.body());
            if(json.path("errcode").asInt(0)!=0 || json.path("openid").asText("").isBlank())
                throw new ApiException(HttpStatus.BAD_REQUEST,"WECHAT_LOGIN_FAILED","微信登录已过期，请重新登录");
            return json.path("openid").asText();
        } catch (ApiException e) { throw e; }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw unavailable(); }
        catch (Exception e) { throw unavailable(); }
    }
    private String enc(String value) { return URLEncoder.encode(value,StandardCharsets.UTF_8); }
    private ApiException unavailable() { return new ApiException(HttpStatus.BAD_GATEWAY,"WECHAT_LOGIN_FAILED","微信登录暂不可用，请稍后重试"); }
}
