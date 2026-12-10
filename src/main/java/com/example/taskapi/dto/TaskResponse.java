package com.example.taskapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/**
 * 任务出参。
 *
 * <p>第 3 周加了 projectId：前端拿到任务后要知道它属于哪个项目。
 */
@Schema(description = "任务响应")
public record TaskResponse(

        @Schema(description = "任务 ID", example = "1")
        Long id,

        @Schema(description = "所属项目 ID", example = "1")
        Long projectId,

        @Schema(description = "任务标题", example = "写周报")
        String title,

        @Schema(description = "任务描述", example = "周五前提交给组长")
        String description,

        @Schema(description = "任务状态", example = "TODO", allowableValues = {"TODO", "DOING", "DONE"})
        String status,

        @Schema(description = "创建时间", example = "2026-12-10T21:40:00")
        LocalDateTime createdAt,

        @Schema(description = "更新时间", example = "2026-12-10T21:40:00")
        LocalDateTime updatedAt
) {
}
