package com.example.taskapi.common;

/**
 * 业务异常：Service 层表达"业务规则不满足"时抛出，由 GlobalExceptionHandler 统一转成响应。
 *
 * <p>继承 RuntimeException 而不是 Exception，避免 Service 方法签名被 throws 污染。
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
