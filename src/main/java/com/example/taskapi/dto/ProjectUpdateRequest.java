package com.example.taskapi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 修改项目的入参：所有字段可空，传了才改（部分更新）。
 *
 * <p>与第 2 周 TaskUpdateRequest 同样的坑：约束都标在 OnUpdate 分组，
 * 控制器必须写 {@code @Validated(OnUpdate.class)}，否则 Default 组不生效。
 */
@Schema(description = "修改项目请求（只需传要改的字段）")
public record ProjectUpdateRequest(

        @Schema(description = "项目名称", example = "Java 学习计划（改）")
        @Size(max = 50, groups = OnUpdate.class, message = "项目名称最长 50 个字符")
        @Pattern(regexp = "(?s).*\\S.*", groups = OnUpdate.class, message = "项目名称不能为空白")
        String name,

        @Schema(description = "项目描述", example = "第 3-4 周使用")
        @Size(max = 500, groups = OnUpdate.class, message = "项目描述最长 500 个字符")
        String description
) {
}
