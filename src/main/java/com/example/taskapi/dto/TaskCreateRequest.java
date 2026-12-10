package com.example.taskapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 新增任务的入参。
 *
 * <p>相比第 2 周多了一个 projectId：任务必须挂在某个项目下。
 * projectId 由客户端指定（"把任务加到哪个项目"），
 * 但任务归属项目之后就不允许修改，所以 TaskUpdateRequest 里没有这个字段。
 */
@Schema(description = "新增任务请求")
public record TaskCreateRequest(

        @Schema(description = "所属项目 ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(groups = OnCreate.class, message = "所属项目不能为空")
        @Positive(groups = OnCreate.class, message = "所属项目 ID 必须为正整数")
        Long projectId,

        @Schema(description = "任务标题", example = "写周报", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(groups = OnCreate.class, message = "标题不能为空")
        @Size(max = 50, groups = OnCreate.class, message = "标题最长 50 个字符")
        String title,

        @Schema(description = "任务描述", example = "周五前提交给组长")
        @Size(max = 500, groups = OnCreate.class, message = "描述最长 500 个字符")
        String description
) {
}
