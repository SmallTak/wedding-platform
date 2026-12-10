package com.wedding.platform.booking.application;

import com.wedding.platform.booking.payment.WechatProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 微信订阅消息发送客户端：access_token 内存缓存（提前 5 分钟刷新），
 * 发送失败只返回 false 并记日志，由调用方决定是否阻塞业务（咨询单提交不阻塞）。
 */
@Component
public class WechatSubscribeClient {
    private static final Logger log = LoggerFactory.getLogger(WechatSubscribeClient.class);

    private final WechatProperties properties;
    private final ObjectMapper mapper;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private volatile String cachedToken;
    private volatile Instant tokenExpiresAt = Instant.EPOCH;

    /**
     * 构造微信订阅客户端。
     *
     * @param properties 微信配置属性
     * @param mapper 对象映射器
     */
    public WechatSubscribeClient(WechatProperties properties, ObjectMapper mapper) {
        this.properties = properties;
        this.mapper = mapper;
    }

    /**
     * 查询已配置。
     *
     * @return 是否成功
     */
    public boolean configured() {
        return !properties.getAppId().isBlank() && !properties.getAppSecret().isBlank();
    }

    /** 订阅消息发送结果：errcode 为微信返回码，0 成功，-1 为本地/网络失败。 */
    public record SendResult(boolean sent, int errcode, String errmsg) {}

    /**
     * 发送一条订阅消息。data 为模板字段名 -> 值（值会被截断到 20 字符以内由调用方处理）。
     * 返回 true 表示微信返回 errcode=0。
     */
    public boolean send(String openId, String templateId, String page, Map<String, String> data) {
        return sendResult(openId, templateId, page, data).sent();
    }

    /** 发送一条订阅消息并返回微信错误码，供调用方区分未授权与模板问题。 */
    public SendResult sendResult(String openId, String templateId, String page, Map<String, String> data) {
        if (!configured() || openId == null || openId.isBlank() || templateId == null || templateId.isBlank()) {
            return new SendResult(false, -1, "not configured");
        }
        try {
            String token = accessToken();
            if (token == null) return new SendResult(false, -1, "access_token failed");
            Map<String, Object> fields = new LinkedHashMap<>();
            data.forEach((key, value) -> fields.put(key, Map.of("value", value == null ? "" : value)));
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("touser", openId);
            body.put("template_id", templateId);
            if (page != null && !page.isBlank()) body.put("page", page);
            body.put("data", fields);
            String json = mapper.writeValueAsString(body);
            var response = client.send(
                    HttpRequest.newBuilder(URI.create("https://api.weixin.qq.com/cgi-bin/message/subscribe/send?access_token=" + enc(token)))
                            .timeout(Duration.ofSeconds(10))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("subscribe send http status {}", response.statusCode());
                return new SendResult(false, -1, "http " + response.statusCode());
            }
            var node = mapper.readTree(response.body());
            int errcode = node.path("errcode").asInt(-1);
            if (errcode != 0) {
                log.warn("subscribe send failed errcode={} errmsg={}", errcode, node.path("errmsg").asText(""));
                if (errcode == 40001 || errcode == 42001) {
                    cachedToken = null;
                    tokenExpiresAt = Instant.EPOCH;
                }
                return new SendResult(false, errcode, node.path("errmsg").asText(""));
            }
            return new SendResult(true, 0, "ok");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new SendResult(false, -1, "interrupted");
        } catch (Exception e) {
            log.warn("subscribe send error", e);
            return new SendResult(false, -1, String.valueOf(e.getMessage()));
        }
    }

    /**
     * 生成不限量小程序码（wxacode.getUnlimited）。scene 会作为页面参数 scene 传给目标页面，
     * 最大 32 个可见字符。成功返回图片字节；失败（未配置、token 失败、微信报错）返回 null 并记日志。
     */
    public byte[] getUnlimitedCode(String scene, String page, String envVersion) {
        if (!configured() || scene == null || scene.isBlank() || page == null || page.isBlank()) {
            return null;
        }
        try {
            String token = accessToken();
            if (token == null) return null;
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("scene", scene);
            body.put("page", page);
            body.put("width", 430);
            body.put("check_path", false);
            if (envVersion != null && !envVersion.isBlank()) body.put("env_version", envVersion);
            String json = mapper.writeValueAsString(body);
            var response = client.send(
                    HttpRequest.newBuilder(URI.create("https://api.weixin.qq.com/wxa/getwxacodeunlimit?access_token=" + enc(token)))
                            .timeout(Duration.ofSeconds(15))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                            .build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) {
                log.warn("wxacode http status {}", response.statusCode());
                return null;
            }
            String contentType = response.headers().firstValue("Content-Type").orElse("");
            if (!contentType.contains("image")) {
                var node = mapper.readTree(response.body());
                int errcode = node.path("errcode").asInt(-1);
                log.warn("wxacode failed errcode={} errmsg={}", errcode, node.path("errmsg").asText(""));
                if (errcode == 40001 || errcode == 42001) {
                    cachedToken = null;
                    tokenExpiresAt = Instant.EPOCH;
                }
                return null;
            }
            return response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            log.warn("wxacode error", e);
            return null;
        }
    }

    private synchronized String accessToken() {
        if (cachedToken != null && Instant.now().isBefore(tokenExpiresAt)) return cachedToken;
        try {
            String url = "https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid="
                    + enc(properties.getAppId()) + "&secret=" + enc(properties.getAppSecret());
            var response = client.send(
                    HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return null;
            var node = mapper.readTree(response.body());
            String token = node.path("access_token").asText("");
            if (token.isBlank()) {
                log.warn("access_token fetch failed errcode={} errmsg={}", node.path("errcode").asInt(-1), node.path("errmsg").asText(""));
                return null;
            }
            long expiresIn = node.path("expires_in").asLong(7200);
            cachedToken = token;
            tokenExpiresAt = Instant.now().plusSeconds(Math.max(60, expiresIn - 300));
            return token;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            log.warn("access_token fetch error", e);
            return null;
        }
    }

    private String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
