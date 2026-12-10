package com.example.taskapi.common;

import java.time.LocalDateTime;

/**
 * 统一响应外壳：所有接口（成功或失败）都返回这一个结构。
 *
 * <p>字段约定：
 * <ul>
 *   <li>code：业务码，0 表示成功；非 0 表示失败</li>
 *   <li>message：给人看的说明</li>
 *   <li>data：真正的业务数据，失败时为 null</li>
 *   <li>timestamp：服务端时间，排查问题用</li>
 * </ul>
 *
 * <p>注意：业务码不能替代 HTTP 状态码，两者要同时给对。
 */
public record ApiResponse<T>(int code, String message, T data, LocalDateTime timestamp) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(ErrorCode.OK.getCode(), "ok", data, LocalDateTime.now());
    }

    public static ApiResponse<Void> ok() {
        return ok(null);
    }

    public static <T> ApiResponse<T> fail(ErrorCode errorCode) {
        return fail(errorCode, errorCode.getMessage());
    }

    public static <T> ApiResponse<T> fail(ErrorCode errorCode, String message) {
        return new ApiResponse<>(errorCode.getCode(), message, null, LocalDateTime.now());
    }
}
