package com.card.learn.common.exception;

/**
 * 业务异常（用于可预期的业务错误，如参数校验失败、资源不存在等）
 */
public class BusinessException extends RuntimeException {

    private final Integer code;

    public BusinessException(String message) {
        super(message);
        this.code = 500;
    }

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    public Integer getCode() {
        return code;
    }
}
