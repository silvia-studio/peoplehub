package com.silviastudio.peoplehub.common.exception;

import org.springframework.http.HttpStatus;

/** 业务异常：message 面向最终用户，可直接展示。 */
public class BizException extends RuntimeException {

    private final HttpStatus status;

    public BizException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public BizException(String message) {
        this(HttpStatus.BAD_REQUEST, message);
    }

    public static BizException badRequest(String message) {
        return new BizException(HttpStatus.BAD_REQUEST, message);
    }

    public static BizException notFound(String what) {
        return new BizException(HttpStatus.NOT_FOUND, what + "不存在");
    }

    public static BizException forbidden(String message) {
        return new BizException(HttpStatus.FORBIDDEN, message);
    }

    public HttpStatus getStatus() {
        return status;
    }
}
