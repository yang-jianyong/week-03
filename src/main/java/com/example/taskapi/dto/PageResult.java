package com.example.taskapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 分页结果的标准形状。
 *
 * <p>为什么不直接把 MyBatis-Plus 的 {@code IPage} 返回给前端：
 * IPage 里带了很多内部字段（pages、orders、optimizeCountSql...），
 * 直接序列化会把实现细节暴露出去，以后换分页库就不是改一行了。
 * 这里只挑前端真正要用的四个字段。
 */
@Schema(description = "分页结果")
public record PageResult<T>(

        @Schema(description = "当前页数据")
        List<T> records,

        @Schema(description = "总条数", example = "37")
        long total,

        @Schema(description = "当前页码，从 1 开始", example = "1")
        long current,

        @Schema(description = "每页条数", example = "10")
        long size
) {
}
