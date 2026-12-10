package com.example.taskapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * "创建项目并添加首个任务"的入参 —— 本周事务场景的入口。
 *
 * <p>为什么 firstTaskTitle 只标了 @Size，没标 @NotBlank？
 * 因为事务回滚要演示"项目已经插进去了、第二步失败要整体撤销"。
 * 如果这里用 @NotBlank，校验会在进入 Service 之前就拦掉，事务根本不会开启，也就没什么可回滚的。
 * 所以"首个任务标题不能为空"这条规则放在 Service 里、在第一次 insert 之后判断。
 *
 * <p>真实项目里参数校验应该尽量前置；这里是为了让回滚可被观察、可被测试。
 */
@Schema(description = "创建项目并同时添加首个任务")
public record ProjectWithTaskRequest(

        @Schema(description = "项目名称（唯一）", example = "第 4 周综合项目",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(groups = OnCreate.class, message = "项目名称不能为空")
        @Size(max = 50, groups = OnCreate.class, message = "项目名称最长 50 个字符")
        String name,

        @Schema(description = "项目描述", example = "含首个任务")
        @Size(max = 500, groups = OnCreate.class, message = "项目描述最长 500 个字符")
        String description,

        @Schema(description = "首个任务标题", example = "需求梳理")
        @Size(max = 50, groups = OnCreate.class, message = "任务标题最长 50 个字符")
        String firstTaskTitle
) {
}
