package com.example.taskapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 项目出参。
 */
@Schema(description = "项目响应")
public record ProjectResponse(

        @Schema(description = "项目 ID", example = "1")
        Long id,

        @Schema(description = "项目名称", example = "Java 学习计划")
        String name,

        @Schema(description = "项目描述", example = "第 3 周练习用")
        String description,

        @Schema(description = "创建时间", example = "2026-12-10T21:40:00")
        LocalDateTime createdAt,

        @Schema(description = "更新时间", example = "2026-12-10T21:40:00")
        LocalDateTime updatedAt
) {
}
