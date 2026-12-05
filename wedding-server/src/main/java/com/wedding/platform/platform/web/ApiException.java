package com.wedding.platform.platform.web;

import org.springframework.http.HttpStatus;

/** API异常，表示API相关的业务错误。 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    /**
     * 构造API异常。
     *
     * @param status 状态
     * @param code 编码
     * @param message 消息
     */
    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    /**
     * 获取状态。
     *
     * @return HTTP状态
     */
    public HttpStatus getStatus() {
        return status;
    }

    /**
     * 获取编码。
     *
     * @return 字符串结果
     */
    public String getCode() {
        return code;
    }
}
