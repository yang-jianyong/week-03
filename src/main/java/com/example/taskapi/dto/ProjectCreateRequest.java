package com.example.taskapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 新增项目的入参。
 */
@Schema(description = "新增项目请求")
public record ProjectCreateRequest(

        @Schema(description = "项目名称（唯一）", example = "Java 学习计划",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(groups = OnCreate.class, message = "项目名称不能为空")
        @Size(max = 50, groups = OnCreate.class, message = "项目名称最长 50 个字符")
        String name,

        @Schema(description = "项目描述", example = "第 3 周练习用")
        @Size(max = 500, groups = OnCreate.class, message = "项目描述最长 500 个字符")
        String description
) {
}
