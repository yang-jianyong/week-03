package com.example.taskapi.common;

import org.springframework.http.HttpStatus;

/**
 * 错误码枚举。
 *
 * <p>编码规则：5 位数字 = 3 位 HTTP 状态码 + 2 位业务序号。
 * 例如 40401 表示 HTTP 404，业务含义是"任务不存在"。
 * 这样看一眼错误码就知道该返什么 HTTP 状态码。
 */
public enum ErrorCode {

    OK(0, "成功", HttpStatus.OK),

    PARAM_INVALID(40001, "参数校验失败", HttpStatus.BAD_REQUEST),
    REQUEST_BODY_INVALID(40002, "请求体格式不正确", HttpStatus.BAD_REQUEST),
    PARAM_TYPE_MISMATCH(40003, "参数类型不正确", HttpStatus.BAD_REQUEST),

    TASK_NOT_FOUND(40401, "任务不存在", HttpStatus.NOT_FOUND),
    API_NOT_FOUND(40402, "接口不存在", HttpStatus.NOT_FOUND),
    PROJECT_NOT_FOUND(40403, "项目不存在", HttpStatus.NOT_FOUND),

    METHOD_NOT_ALLOWED(40501, "请求方法不支持", HttpStatus.METHOD_NOT_ALLOWED),

    /** 唯一索引冲突：project.name 上有 uk_project_name */
    PROJECT_NAME_DUPLICATE(40901, "项目名称已存在", HttpStatus.CONFLICT),

    INTERNAL_ERROR(50000, "服务器内部错误", HttpStatus.INTERNAL_SERVER_ERROR);

    private final int code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(int code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}
